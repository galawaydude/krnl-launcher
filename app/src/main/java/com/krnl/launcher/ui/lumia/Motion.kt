package com.krnl.launcher.ui.lumia

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

val MetroEase = CubicBezierEasing(0.1f, 0.9f, 0.2f, 1f)
val MetroExit = CubicBezierEasing(0.7f, 0f, 1f, 0.5f)

private const val MAX_TILT = 14f
private const val PRESS_SCALE = 0.97f

fun Modifier.tilt(enabled: Boolean = true): Modifier = composed {
    val scope = rememberCoroutineScope()
    val rx = remember { Animatable(0f) }
    val ry = remember { Animatable(0f) }
    val sc = remember { Animatable(1f) }
    this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                fun target(p: Offset) {
                    val nx = ((p.x / w) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
                    val ny = ((p.y / h) - 0.5f).coerceIn(-0.5f, 0.5f) * 2f
                    val gain = (220f / maxOf(w, h) * density).coerceIn(0.35f, 1f)
                    scope.launch { ry.animateTo(nx * MAX_TILT * gain, tween(90)) }
                    scope.launch { rx.animateTo(-ny * MAX_TILT * gain, tween(90)) }
                    scope.launch { sc.animateTo(PRESS_SCALE, tween(90)) }
                }
                target(down.position)
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                scope.launch { rx.animateTo(0f, tween(220, easing = MetroEase)) }
                scope.launch { ry.animateTo(0f, tween(220, easing = MetroEase)) }
                scope.launch { sc.animateTo(1f, tween(220, easing = MetroEase)) }
            }
        }
        .graphicsLayer {
            rotationX = rx.value
            rotationY = ry.value
            scaleX = sc.value
            scaleY = sc.value
            cameraDistance = 9f * density
        }
}

fun Modifier.turnstile(angle: Float, alpha: Float): Modifier = graphicsLayer {
    rotationY = angle
    this.alpha = alpha
    transformOrigin = TransformOrigin(0f, 0.5f)
    cameraDistance = 6f * density
}
