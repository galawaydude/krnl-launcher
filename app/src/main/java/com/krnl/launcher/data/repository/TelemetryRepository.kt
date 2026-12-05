package com.krnl.launcher.data.repository

import android.app.ActivityManager
import android.content.Context
import android.net.TrafficStats
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.krnl.launcher.data.model.SystemTelemetry
import java.util.Locale

class TelemetryRepository(private val context: Context) {

    private var lastRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var lastTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var lastSampleElapsedMs: Long = SystemClock.elapsedRealtime()

    @Synchronized
    fun sampleNetworkSpeed(): Pair<Long, Long> {
        val nowMs = SystemClock.elapsedRealtime()
        val rx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val tx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
        val dtMs = (nowMs - lastSampleElapsedMs).coerceAtLeast(1L)

        val rxSpeed = if (rx >= lastRxBytes && dtMs in 200L..15_000L) ((rx - lastRxBytes) * 1000L) / dtMs else 0L
        val txSpeed = if (tx >= lastTxBytes && dtMs in 200L..15_000L) ((tx - lastTxBytes) * 1000L) / dtMs else 0L

        lastRxBytes = rx
        lastTxBytes = tx
        lastSampleElapsedMs = nowMs
        return rxSpeed to txSpeed
    }

    fun snapshot(): SystemTelemetry {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val (freeGb, totalGb) = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes / (1024f * 1024f * 1024f)
            val free = stat.availableBytes / (1024f * 1024f * 1024f)
            free to total.coerceAtLeast(1f)
        }.getOrDefault(0f to 1f)

        val totalMinutes = SystemClock.elapsedRealtime() / 60_000L
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val mins = totalMinutes % 60
        val uptimeStr = if (days > 0) {
            String.format(Locale.US, "%dd %02dh %02dm", days, hours, mins)
        } else {
            String.format(Locale.US, "%02dh %02dm", hours, mins)
        }

        val kernel = System.getProperty("os.version")?.substringBefore("-")?.take(12) ?: "linux"

        return SystemTelemetry(
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeGb,
            totalStorageGb = totalGb,
            uptimeFormatted = uptimeStr,
            kernelVersion = kernel
        )
    }
}
