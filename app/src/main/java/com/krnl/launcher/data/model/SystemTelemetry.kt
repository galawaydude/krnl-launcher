package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class SystemTelemetry(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val batteryTempC: Float = 0f,
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 1L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 1f,
    val uptimeFormatted: String = "00:00",
    val kernelVersion: String = "linux",
    val rxBytesPerSec: Long = 0L,
    val txBytesPerSec: Long = 0L
) {
    val ramRatio: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsedRatio: Float
        get() = if (totalStorageGb > 0f) ((totalStorageGb - freeStorageGb) / totalStorageGb).coerceIn(0f, 1f) else 0f

    val formattedDownSpeed: String
        get() = formatSpeed(rxBytesPerSec)

    val formattedUpSpeed: String
        get() = formatSpeed(txBytesPerSec)

    val compactDown: String
        get() = compactSpeed(rxBytesPerSec)

    val compactUp: String
        get() = compactSpeed(txBytesPerSec)
}

fun compactSpeed(bytesPerSec: Long): String {
    val b = bytesPerSec.coerceAtLeast(0L)
    return when {
        b >= 1_048_576L * 100 -> "${b / 1_048_576L}M"
        b >= 1_048_576L -> String.format(Locale.US, "%.1fM", b / 1_048_576f)
        b >= 1_024L -> "${b / 1_024L}K"
        else -> "${b}B"
    }
}

private fun formatSpeed(bytesPerSec: Long): String {
    val b = bytesPerSec.coerceAtLeast(0L)
    return when {
        b >= 1_048_576L -> String.format(Locale.US, "%.1f MB/s", b / 1_048_576f)
        b >= 1_024L -> String.format(Locale.US, "%d KB/s", b / 1_024L)
        b > 0L -> "${b} B/s"
        else -> "0 KB/s"
    }
}
