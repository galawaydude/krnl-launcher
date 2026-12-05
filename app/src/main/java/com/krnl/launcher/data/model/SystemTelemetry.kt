package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable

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
    val kernelVersion: String = "linux"
) {
    val ramRatio: Float
        get() = if (totalRamMb > 0L) (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageUsedRatio: Float
        get() = if (totalStorageGb > 0f) ((totalStorageGb - freeStorageGb) / totalStorageGb).coerceIn(0f, 1f) else 0f
}
