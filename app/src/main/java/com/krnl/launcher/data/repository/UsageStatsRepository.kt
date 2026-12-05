package com.krnl.launcher.data.repository

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.compose.runtime.Immutable
import com.krnl.launcher.domain.HourlyBuckets
import com.krnl.launcher.domain.UsualApps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@Immutable
data class AppUsageStat(
    val packageName: String,
    val label: String,
    val durationMs: Long
) {
    val formattedDuration: String
        get() = formatDuration(durationMs)
}

@Immutable
data class DigitalWellbeingSnapshot(
    val hasPermission: Boolean = false,
    val totalScreenTimeMs: Long = 0L,
    val unlockCount: Int = 0,
    val topApps: List<AppUsageStat> = emptyList(),
    val hourlyMs: List<Long> = List(24) { 0L },
    val avgSoFarMs: Long = 0L,
    val usualPackages: List<String> = emptyList(),
    val currentHour: Int = 0
) {
    val formattedTotal: String
        get() = formatDuration(totalScreenTimeMs)
}

fun formatDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 -> String.format(Locale.US, "%dh %dm", hours, mins)
        totalMinutes > 0 -> String.format(Locale.US, "%dm", mins)
        ms >= 10_000L -> "<1m"
        else -> "0m"
    }
}

class UsageStatsRepository(private val context: Context) {

    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    fun hasUsagePermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    private class History(
        val computedAtMs: Long,
        val launchHistogram: Map<String, List<Int>>,
        val pastDayBuckets: List<LongArray>
    )

    @Volatile
    private var history: History? = null

    fun snapshotToday(labelByPackage: Map<String, String>, launchablePackages: Set<String>): DigitalWellbeingSnapshot {
        val manager = usageStatsManager
        if (!hasUsagePermission() || manager == null) {
            return DigitalWellbeingSnapshot(hasPermission = false)
        }

        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val startOfDayMs = now.toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()
        if (nowMs <= startOfDayMs) {
            return DigitalWellbeingSnapshot(hasPermission = true, currentHour = now.hour)
        }

        val myPkg = context.packageName
        val durations = mutableMapOf<String, Long>()
        val hourly = LongArray(24)
        var unlocks = 0

        walkSessions(manager, startOfDayMs, nowMs, onUnlock = { unlocks++ }) { pkg, start, end ->
            if (isCountable(pkg, myPkg)) {
                durations[pkg] = (durations[pkg] ?: 0L) + (end - start)
                HourlyBuckets.add(hourly, startOfDayMs, start, end)
            }
        }

        val filtered = durations
            .filterValues { it >= 30_000L }
            .entries
            .sortedByDescending { it.value }

        val totalMs = filtered.sumOf { it.value }
        val pm = context.packageManager

        val topApps = filtered.take(8).map { (pkg, ms) ->
            val label = labelByPackage[pkg] ?: runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))
            AppUsageStat(packageName = pkg, label = label, durationMs = ms)
        }

        val hist = historyFor(manager, zone, nowMs, startOfDayMs)
        val elapsedMs = nowMs - startOfDayMs
        val avgSoFar = if (hist.pastDayBuckets.isEmpty()) 0L else {
            hist.pastDayBuckets.map { usedBefore(it, elapsedMs) }.average().toLong()
        }
        val usual = UsualApps.rank(
            histogram = hist.launchHistogram.filterKeys { it in launchablePackages },
            hour = now.hour,
            limit = 10
        )

        return DigitalWellbeingSnapshot(
            hasPermission = true,
            totalScreenTimeMs = totalMs,
            unlockCount = unlocks,
            topApps = topApps,
            hourlyMs = hourly.toList(),
            avgSoFarMs = avgSoFar,
            usualPackages = usual,
            currentHour = now.hour
        )
    }

    private fun historyFor(manager: UsageStatsManager, zone: ZoneId, nowMs: Long, todayStartMs: Long): History {
        val cached = history
        if (cached != null && nowMs - cached.computedAtMs < HISTORY_TTL_MS && cached.computedAtMs >= todayStartMs) {
            return cached
        }
        val today = LocalDate.now(zone)
        val myPkg = context.packageName
        val counts = mutableMapOf<String, IntArray>()
        val dayBuckets = mutableListOf<LongArray>()

        for (back in 1..HISTORY_DAYS) {
            val day = today.minusDays(back.toLong())
            val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val buckets = LongArray(24)
            var any = false
            var lastPkg: String? = null
            walkSessions(manager, dayStart, dayEnd, onUnlock = { lastPkg = null }) { pkg, start, end ->
                if (!isCountable(pkg, myPkg)) return@walkSessions
                any = true
                if (back <= AVG_DAYS) HourlyBuckets.add(buckets, dayStart, start, end)
                if (pkg != lastPkg) {
                    val hour = Instant.ofEpochMilli(start).atZone(zone).hour
                    counts.getOrPut(pkg) { IntArray(24) }[hour]++
                    lastPkg = pkg
                }
            }
            if (any && back <= AVG_DAYS) dayBuckets += buckets
        }

        val built = History(
            computedAtMs = nowMs,
            launchHistogram = counts.mapValues { it.value.toList() },
            pastDayBuckets = dayBuckets
        )
        history = built
        return built
    }

    private fun usedBefore(buckets: LongArray, elapsedMs: Long): Long {
        val fullHours = (elapsedMs / HOUR_MS).toInt().coerceIn(0, 24)
        var sum = 0L
        for (i in 0 until fullHours) sum += buckets[i]
        if (fullHours < 24) {
            val frac = (elapsedMs % HOUR_MS).toDouble() / HOUR_MS
            sum += (buckets[fullHours] * frac).toLong()
        }
        return sum
    }

    private fun isCountable(pkg: String, myPkg: String): Boolean =
        pkg != myPkg && pkg != "com.android.systemui" && !pkg.startsWith("com.krnl.launcher")

    private inline fun walkSessions(
        manager: UsageStatsManager,
        fromMs: Long,
        toMs: Long,
        onUnlock: () -> Unit,
        onSession: (pkg: String, start: Long, end: Long) -> Unit
    ) {
        val activeStarts = mutableMapOf<String, Long>()
        val events = runCatching { manager.queryEvents(fromMs, toMs) }.getOrNull() ?: return
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            if (!events.getNextEvent(event)) break
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!activeStarts.containsKey(pkg)) activeStarts[pkg] = event.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val start = activeStarts.remove(pkg)
                    if (start != null && event.timeStamp > start) {
                        val end = minOf(event.timeStamp, start + MAX_SESSION_MS)
                        onSession(pkg, start, end)
                    }
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> onUnlock()
            }
        }
        val tail = minOf(toMs, System.currentTimeMillis())
        for ((pkg, start) in activeStarts) {
            if (tail > start) onSession(pkg, start, minOf(tail, start + MAX_SESSION_MS))
        }
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val MAX_SESSION_MS = 4 * HOUR_MS
        const val HISTORY_DAYS = 14
        const val AVG_DAYS = 7
        const val HISTORY_TTL_MS = 30 * 60_000L
    }
}
