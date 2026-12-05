package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class SystemTelemetry(
    val usedRamMb: Long = 0L,
    val totalRamMb: Long = 1L,
    val freeStorageGb: Float = 0f,
    val totalStorageGb: Float = 1f,
    val uptimeFormatted: String = "00:00",
    val kernelVersion: String = "linux"
) {
    val ramRatio: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsedRatio: Float
        get() = if (totalStorageGb > 0f) ((totalStorageGb - freeStorageGb) / totalStorageGb).coerceIn(0f, 1f) else 0f
}

fun compactSpeed(bytesPerSec: Long): String {
    val b = bytesPerSec.coerceAtLeast(0L)
    return when {
        b >= 1_048_576L * 100 -> "${b / 1_048_576L}M"
        b >= 1_048_576L -> String.format(Locale.US, "%.1fM", b / 1_048_576f)
        else -> "${b / 1_024L}K"
    }
}
