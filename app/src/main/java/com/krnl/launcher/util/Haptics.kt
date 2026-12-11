package com.krnl.launcher.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object Haptics {

    private var vibrator: Vibrator? = null
    private val support = HashMap<Int, Boolean>(4)

    fun tick(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, VibrationEffect.EFFECT_TICK, 14L, 110)
    }

    fun click(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, VibrationEffect.EFFECT_CLICK, 20L, 170)
    }

    fun heavy(context: Context, enabled: Boolean) {
        if (!enabled) return
        vibrate(context, VibrationEffect.EFFECT_HEAVY_CLICK, 32L, 255)
    }

    @Suppress("DEPRECATION")
    private fun vibratorFor(context: Context): Vibrator? {
        vibrator?.let { return it }
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.applicationContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator = v
        return v
    }

    private fun supported(v: Vibrator, effectId: Int): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return support.getOrPut(effectId) {
            v.areEffectsSupported(effectId).firstOrNull() == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
        }
    }

    private fun vibrate(context: Context, effectId: Int, ms: Long, amplitude: Int) {
        runCatching {
            val v = vibratorFor(context) ?: return
            if (!v.hasVibrator()) return
            val effect = if (supported(v, effectId)) {
                VibrationEffect.createPredefined(effectId)
            } else {
                VibrationEffect.createOneShot(ms, if (v.hasAmplitudeControl()) amplitude else VibrationEffect.DEFAULT_AMPLITUDE)
            }
            v.vibrate(effect)
        }
    }
}
