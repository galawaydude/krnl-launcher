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
import com.krnl.launcher.domain.Intervals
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
    val historyDays: Int = 0,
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

    private class Session(val pkg: String, val start: Long, val end: Long)

    private class History(
        val dayStartMs: Long,
        val computedAtMs: Long,
        val pastDayBuckets: List<LongArray>
    )

    @Volatile
    private var history: History? = null

    fun trimCaches() {
        history = null
    }

    fun snapshotToday(labelByPackage: Map<String, String>): DigitalWellbeingSnapshot {
        val manager = usageStatsManager
        if (!hasUsagePermission() || manager == null) {
            return DigitalWellbeingSnapshot(hasPermission = false)
        }

        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val nowMs = now.toInstant().toEpochMilli()
        val today = now.toLocalDate()
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        if (nowMs <= dayStart) {
            return DigitalWellbeingSnapshot(hasPermission = true, currentHour = now.hour)
        }

        var unlocks = 0
        val sessions = collectSessions(manager, dayStart, minOf(dayEnd, nowMs), nowMs) { ts ->
            if (ts >= dayStart) unlocks++
        }

        val perApp = HashMap<String, Long>()
        sessions.forEach { perApp[it.pkg] = (perApp[it.pkg] ?: 0L) + (it.end - it.start) }
        val counted = perApp.filterValues { it >= MIN_APP_MS }.keys
        val countedSessions = sessions.filter { it.pkg in counted }

        val hourly = LongArray(24)
        countedSessions.forEach { HourlyBuckets.add(hourly, zone, dayStart, dayEnd, it.start, it.end) }
        val totalMs = Intervals.unionLength(countedSessions.map { it.start to it.end })

        val pm = context.packageManager
        val topApps = perApp.entries
            .filter { it.key in counted }
            .sortedByDescending { it.value }
            .take(8)
            .map { (pkg, ms) ->
                val label = labelByPackage[pkg] ?: runCatching {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                AppUsageStat(packageName = pkg, label = label, durationMs = ms)
            }

        val hist = historyFor(manager, zone, today, dayStart, nowMs)
        val elapsed = nowMs - dayStart
        val avgSoFar = if (hist.pastDayBuckets.isEmpty()) 0L else {
            hist.pastDayBuckets.map { usedBefore(it, elapsed) }.average().toLong()
        }

        return DigitalWellbeingSnapshot(
            hasPermission = true,
            totalScreenTimeMs = totalMs,
            unlockCount = unlocks,
            topApps = topApps,
            hourlyMs = hourly.toList(),
            avgSoFarMs = avgSoFar,
            historyDays = hist.pastDayBuckets.size,
            currentHour = now.hour
        )
    }

    private fun historyFor(
        manager: UsageStatsManager,
        zone: ZoneId,
        today: LocalDate,
        todayStart: Long,
        nowMs: Long
    ): History {
        val cached = history
        if (cached != null && cached.dayStartMs == todayStart && nowMs - cached.computedAtMs < HISTORY_TTL_MS) {
            return cached
        }
        val days = mutableListOf<LongArray>()
        for (back in 1..HISTORY_DAYS) {
            val day = today.minusDays(back.toLong())
            val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val sessions = collectSessions(manager, start, end, nowMs) {}
            val perApp = HashMap<String, Long>()
            sessions.forEach { perApp[it.pkg] = (perApp[it.pkg] ?: 0L) + (it.end - it.start) }
            val counted = sessions.filter { (perApp[it.pkg] ?: 0L) >= MIN_APP_MS }
            if (counted.isEmpty()) continue
            val buckets = LongArray(24)
            val merged = mergeIntervals(counted.map { it.start to it.end })
            merged.forEach { (s, e) -> HourlyBuckets.add(buckets, zone, start, end, s, e) }
            days += buckets
        }
        return History(todayStart, nowMs, days).also { history = it }
    }

    private fun mergeIntervals(intervals: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        val sorted = intervals.sortedBy { it.first }
        val out = mutableListOf<Pair<Long, Long>>()
        for (iv in sorted) {
            val last = out.lastOrNull()
            if (last != null && iv.first <= last.second) {
                out[out.lastIndex] = last.first to maxOf(last.second, iv.second)
            } else {
                out += iv
            }
        }
        return out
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

    private fun isCountable(pkg: String): Boolean =
        pkg != context.packageName &&
            pkg != "com.android.systemui" &&
            pkg != "android" &&
            !pkg.startsWith("com.krnl.launcher")

    private fun collectSessions(
        manager: UsageStatsManager,
        fromMs: Long,
        toMs: Long,
        nowMs: Long,
        onUnlock: (Long) -> Unit
    ): List<Session> {
        if (toMs <= fromMs) return emptyList()
        val out = mutableListOf<Session>()
        val resumed = HashMap<String, MutableSet<String>>()
        val starts = HashMap<String, Long>()

        fun close(pkg: String, at: Long) {
            val start = starts.remove(pkg) ?: return
            resumed.remove(pkg)
            val s = maxOf(start, fromMs)
            val e = minOf(at, start + MAX_SESSION_MS, toMs)
            if (e > s && isCountable(pkg)) out += Session(pkg, s, e)
        }

        fun closeAll(at: Long) {
            starts.keys.toList().forEach { close(it, at) }
        }

        val events = runCatching { manager.queryEvents(fromMs - MAX_SESSION_MS, toMs) }.getOrNull() ?: return emptyList()
        val event = UsageEvents.Event()
        var lastTs = Long.MIN_VALUE
        while (events.hasNextEvent()) {
            if (!events.getNextEvent(event)) break
            val ts = event.timeStamp
            if (ts < lastTs) continue
            lastTs = ts
            val pkg = event.packageName ?: continue
            val activity = event.className ?: pkg
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val set = resumed.getOrPut(pkg) { HashSet() }
                    if (set.isEmpty()) starts[pkg] = ts
                    set += activity
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                EVENT_ACTIVITY_STOPPED -> {
                    val set = resumed[pkg]
                    if (set != null) {
                        set -= activity
                        if (set.isEmpty()) close(pkg, ts)
                    }
                }
                EVENT_SCREEN_NON_INTERACTIVE, EVENT_KEYGUARD_SHOWN, EVENT_DEVICE_SHUTDOWN -> closeAll(ts)
                EVENT_KEYGUARD_HIDDEN -> onUnlock(ts)
            }
        }
        closeAll(minOf(toMs, nowMs))
        return out
    }

    private companion object {
        const val HOUR_MS = 3_600_000L
        const val MAX_SESSION_MS = 4 * HOUR_MS
        const val MIN_APP_MS = 30_000L
        const val HISTORY_DAYS = 7
        const val HISTORY_TTL_MS = 30 * 60_000L
        const val EVENT_ACTIVITY_STOPPED = 23
        const val EVENT_SCREEN_NON_INTERACTIVE = 16
        const val EVENT_KEYGUARD_SHOWN = 17
        const val EVENT_KEYGUARD_HIDDEN = 18
        const val EVENT_DEVICE_SHUTDOWN = 26
    }
}
