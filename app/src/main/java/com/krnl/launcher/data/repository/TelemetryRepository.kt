package com.krnl.launcher.data.repository

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import com.krnl.launcher.data.model.SystemTelemetry
import java.util.Locale

class TelemetryRepository(private val context: Context) {

    fun snapshot(): SystemTelemetry {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val tempC = tempTenths / 10f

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

        val uptimeMs = SystemClock.elapsedRealtime()
        val totalMinutes = uptimeMs / 60_000L
        val days = totalMinutes / (60 * 24)
        val hours = (totalMinutes % (60 * 24)) / 60
        val mins = totalMinutes % 60
        val uptimeStr = if (days > 0) {
            String.format(Locale.US, "%dd %02dh %02dm", days, hours, mins)
        } else {
            String.format(Locale.US, "%02dh %02dm", hours, mins)
        }

        val kernel = System.getProperty("os.version")
            ?.substringBefore("-")
            ?.take(12)
            ?: "linux"

        return SystemTelemetry(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            usedRamMb = usedRamMb,
            totalRamMb = totalRamMb,
            freeStorageGb = freeGb,
            totalStorageGb = totalGb,
            uptimeFormatted = uptimeStr,
            kernelVersion = kernel
        )
    }
}
