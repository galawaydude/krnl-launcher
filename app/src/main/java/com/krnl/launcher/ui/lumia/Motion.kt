package com.krnl.launcher.ui.lumia

import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Matrix
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.PathInterpolator

val MetroEase = PathInterpolator(0.1f, 0.9f, 0.2f, 1f)
val MetroExit = PathInterpolator(0.7f, 0f, 1f, 0.5f)

private const val MAX_TILT = 14f
private const val PRESS_SCALE = 0.97f

class FloatAnim(initial: Float = 0f) {
    var value: Float = initial
        private set
    private var startVal: Float = initial
    var target: Float = initial
        private set
    private var startMs: Long = 0L
    private var durationMs: Long = 0L
    private var delayMs: Long = 0L
    private var ease: PathInterpolator? = null
    var active: Boolean = false
        private set

    fun snap(v: Float) {
        value = v
        startVal = v
        target = v
        active = false
    }

    fun animateTo(to: Float, duration: Long, nowMs: Long = SystemClock.uptimeMillis(), interpolator: PathInterpolator? = null, delay: Long = 0L) {
        if (target == to && (active || value == to)) return
        startVal = value
        target = to
        startMs = nowMs + delay
        durationMs = duration.coerceAtLeast(1L)
        delayMs = delay
        ease = interpolator
        active = true
    }

    fun step(nowMs: Long): Boolean {
        if (!active) return false
        if (nowMs < startMs) return true
        val elapsed = nowMs - startMs
        if (elapsed >= durationMs) {
            value = target
            active = false
            return false
        }
        val raw = elapsed.toFloat() / durationMs.toFloat()
        val f = ease?.getInterpolation(raw) ?: raw
        value = startVal + (target - startVal) * f
        return true
    }
}

class TiltAnim {
    val rx = FloatAnim(0f)
    val ry = FloatAnim(0f)
    val sc = FloatAnim(1f)

    fun press(localX: Float, localY: Float, w: Float, h: Float, density: Float, nowMs: Long = SystemClock.uptimeMillis()) {
        val safeW = w.coerceAtLeast(1f)
        val safeH = h.coerceAtLeast(1f)
        val nx = ((localX / safeW) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
        val ny = ((localY / safeH) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
        val gain = (220f / maxOf(safeW, safeH) * density).coerceIn(0.35f, 1f)
        ry.animateTo(nx * MAX_TILT * gain, 90L, nowMs, null)
        rx.animateTo(-ny * MAX_TILT * gain, 90L, nowMs, null)
        sc.animateTo(PRESS_SCALE, 90L, nowMs, null)
    }

    fun release(nowMs: Long = SystemClock.uptimeMillis()) {
        rx.animateTo(0f, 220L, nowMs, MetroEase)
        ry.animateTo(0f, 220L, nowMs, MetroEase)
        sc.animateTo(1f, 220L, nowMs, MetroEase)
    }

    fun step(nowMs: Long): Boolean {
        val a = rx.step(nowMs)
        val b = ry.step(nowMs)
        val c = sc.step(nowMs)
        return a || b || c
    }

    val isIdentity: Boolean
        get() = !rx.active && !ry.active && !sc.active && rx.value == 0f && ry.value == 0f && sc.value == 1f
}

fun Canvas.concat3D(
    camera: Camera,
    matrix: Matrix,
    pivotX: Float,
    pivotY: Float,
    rotX: Float = 0f,
    rotY: Float = 0f,
    rotZ: Float = 0f,
    scale: Float = 1f,
    cameraZ: Float = -9f
) {
    if (rotX == 0f && rotY == 0f && rotZ == 0f && scale == 1f) return
    camera.save()
    camera.setLocation(0f, 0f, cameraZ)
    if (rotX != 0f) camera.rotateX(rotX)
    if (rotY != 0f) camera.rotateY(-rotY)
    if (rotZ != 0f) camera.rotateZ(-rotZ)
    matrix.reset()
    camera.getMatrix(matrix)
    camera.restore()
    if (scale != 1f) matrix.preScale(scale, scale)
    matrix.preTranslate(-pivotX, -pivotY)
    matrix.postTranslate(pivotX, pivotY)
    concat(matrix)
}

fun View.attachTilt() {
    val density = resources.displayMetrics.density
    cameraDistance = 9f * density * density * 72f
    setOnTouchListener { v, ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val w = v.width.toFloat().coerceAtLeast(1f)
                val h = v.height.toFloat().coerceAtLeast(1f)
                val nx = ((ev.x / w) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
                val ny = ((ev.y / h) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
                val gain = (220f / maxOf(w, h) * density).coerceIn(0.35f, 1f)
                v.animate().cancel()
                v.animate()
                    .rotationY(nx * MAX_TILT * gain)
                    .rotationX(-ny * MAX_TILT * gain)
                    .scaleX(PRESS_SCALE)
                    .scaleY(PRESS_SCALE)
                    .setDuration(90L)
                    .setInterpolator(null)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate()
                    .rotationX(0f)
                    .rotationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(220L)
                    .setInterpolator(MetroEase)
                    .start()
            }
        }
        false
    }
}
