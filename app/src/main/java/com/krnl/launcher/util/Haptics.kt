package com.krnl.launcher.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object Haptics {

    fun tick(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, effectId = VibrationEffect.EFFECT_TICK, fallbackMs = 8L)
    }

    fun click(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, effectId = VibrationEffect.EFFECT_CLICK, fallbackMs = 14L)
    }

    fun heavy(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, effectId = VibrationEffect.EFFECT_HEAVY_CLICK, fallbackMs = 24L)
    }

    @Suppress("DEPRECATION")
    private fun vibrate(context: Context, effectId: Int, fallbackMs: Long) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val mgr = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                mgr?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(effectId))
            } else {
                vibrator.vibrate(VibrationEffect.createOneShot(fallbackMs, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }
}
