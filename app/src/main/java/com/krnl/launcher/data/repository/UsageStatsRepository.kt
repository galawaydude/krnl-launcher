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
import java.time.LocalDate
import java.time.ZoneId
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
    val topApps: List<AppUsageStat> = emptyList()
) {
    val formattedTotal: String
        get() = formatDuration(totalScreenTimeMs)
}

fun formatDuration(ms: Long): String {
    val totalMinutes = (ms / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, mins)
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

    /**
     * Computes today's accurate screen time & per-app breakdown from midnight to now
     * using UsageEvents (foreground resumed -> paused/stopped), excluding KRNL itself.
     */
    fun snapshotToday(labelByPackage: Map<String, String>): DigitalWellbeingSnapshot {
        val manager = usageStatsManager
        if (!hasUsagePermission() || manager == null) {
            return DigitalWellbeingSnapshot(hasPermission = false)
        }

        val startOfDayMs = LocalDate.now()
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val nowMs = System.currentTimeMillis()
        if (nowMs <= startOfDayMs) {
            return DigitalWellbeingSnapshot(hasPermission = true)
        }

        val durations = mutableMapOf<String, Long>()
        val activeStarts = mutableMapOf<String, Long>()
        var unlocks = 0

        runCatching {
            val events = manager.queryEvents(startOfDayMs, nowMs)
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activeStarts[pkg] = event.timeStamp
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val start = activeStarts.remove(pkg)
                        if (start != null && event.timeStamp > start) {
                            val delta = (event.timeStamp - start).coerceAtMost(4 * 3_600_000L)
                            durations[pkg] = (durations[pkg] ?: 0L) + delta
                        }
                    }
                    UsageEvents.Event.KEYGUARD_HIDDEN -> {
                        unlocks++
                    }
                }
            }
        }

        val myPkg = context.packageName
        val filtered = durations
            .filterKeys { it != myPkg && it != "com.android.systemui" }
            .filterValues { it >= 30_000L } // Ignore sub-30s transient flashes
            .entries
            .sortedByDescending { it.value }

        val totalMs = filtered.sumOf { it.value }
        val pm = context.packageManager

        val topApps = filtered.take(8).map { (pkg, ms) ->
            val label = labelByPackage[pkg] ?: runCatching {
                val appInfo = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg.substringAfterLast('.'))

            AppUsageStat(
                packageName = pkg,
                label = label,
                durationMs = ms
            )
        }

        return DigitalWellbeingSnapshot(
            hasPermission = true,
            totalScreenTimeMs = totalMs,
            unlockCount = unlocks,
            topApps = topApps
        )
    }
}
