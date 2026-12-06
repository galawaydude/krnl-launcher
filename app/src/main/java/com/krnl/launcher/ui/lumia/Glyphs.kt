package com.krnl.launcher.ui.lumia

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Glyph { SEARCH, PIN, UNPIN, RESIZE, GLOBE, BACK, MORE, CHECK, START, PHONE, MESSAGE, CAMERA, SETTINGS, APP, LIST }

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, size: Dp, modifier: Modifier = Modifier, weight: Float = 0.075f) {
    Canvas(modifier.size(size)) { drawGlyph(glyph, color, weight) }
}

fun DrawScope.drawGlyph(glyph: Glyph, color: Color, weight: Float = 0.075f) {
    val s = size.minDimension
    val sw = s * weight
    val stroke = Stroke(width = sw, cap = StrokeCap.Square, join = StrokeJoin.Miter)
    fun p(x: Float, y: Float) = Offset(x * s, y * s)
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) = drawLine(color, p(x1, y1), p(x2, y2), sw, StrokeCap.Square)
    fun path(vararg pts: Pair<Float, Float>, close: Boolean = false) {
        val path = Path()
        pts.forEachIndexed { i, (x, y) -> if (i == 0) path.moveTo(x * s, y * s) else path.lineTo(x * s, y * s) }
        if (close) path.close()
        drawPath(path, color, style = stroke)
    }
    when (glyph) {
        Glyph.SEARCH -> {
            drawCircle(color, radius = s * 0.24f, center = p(0.58f, 0.42f), style = stroke)
            line(0.40f, 0.60f, 0.16f, 0.84f)
        }
        Glyph.PIN, Glyph.UNPIN -> {
            path(0.36f to 0.16f, 0.64f to 0.16f, 0.60f to 0.44f, 0.72f to 0.56f, 0.28f to 0.56f, 0.40f to 0.44f, close = true)
            line(0.5f, 0.56f, 0.5f, 0.86f)
            if (glyph == Glyph.UNPIN) line(0.20f, 0.20f, 0.80f, 0.80f)
        }
        Glyph.RESIZE -> {
            line(0.26f, 0.74f, 0.74f, 0.26f)
            path(0.44f to 0.26f, 0.74f to 0.26f, 0.74f to 0.56f)
        }
        Glyph.GLOBE -> {
            drawCircle(color, radius = s * 0.34f, center = p(0.5f, 0.5f), style = stroke)
            drawOval(color, topLeft = p(0.34f, 0.16f), size = Size(s * 0.32f, s * 0.68f), style = stroke)
            line(0.16f, 0.5f, 0.84f, 0.5f)
        }
        Glyph.BACK -> {
            line(0.20f, 0.5f, 0.80f, 0.5f)
            path(0.44f to 0.26f, 0.20f to 0.5f, 0.44f to 0.74f)
        }
        Glyph.MORE -> listOf(0.3f, 0.5f, 0.7f).forEach { drawCircle(color, radius = sw * 0.75f, center = p(it, 0.5f)) }
        Glyph.CHECK -> path(0.22f to 0.52f, 0.42f to 0.72f, 0.80f to 0.30f)
        Glyph.START -> {
            val g = 0.04f
            for (x in 0..1) for (y in 0..1) {
                drawRect(color, topLeft = p(0.22f + x * (0.28f + g), 0.22f + y * (0.28f + g)), size = Size(s * 0.28f, s * 0.28f))
            }
        }
        Glyph.PHONE -> {
            val path = Path().apply {
                moveTo(0.28f * s, 0.18f * s); lineTo(0.40f * s, 0.18f * s); lineTo(0.46f * s, 0.34f * s)
                lineTo(0.38f * s, 0.42f * s); cubicTo(0.44f * s, 0.54f * s, 0.48f * s, 0.58f * s, 0.60f * s, 0.64f * s)
                lineTo(0.68f * s, 0.56f * s); lineTo(0.84f * s, 0.62f * s); lineTo(0.84f * s, 0.74f * s)
                cubicTo(0.80f * s, 0.84f * s, 0.70f * s, 0.86f * s, 0.60f * s, 0.82f * s)
                cubicTo(0.40f * s, 0.74f * s, 0.26f * s, 0.60f * s, 0.18f * s, 0.40f * s)
                cubicTo(0.14f * s, 0.30f * s, 0.18f * s, 0.20f * s, 0.28f * s, 0.18f * s); close()
            }
            drawPath(path, color, style = stroke)
        }
        Glyph.MESSAGE -> path(0.16f to 0.22f, 0.84f to 0.22f, 0.84f to 0.66f, 0.40f to 0.66f, 0.26f to 0.82f, 0.26f to 0.66f, 0.16f to 0.66f, close = true)
        Glyph.CAMERA -> {
            path(0.14f to 0.32f, 0.36f to 0.32f, 0.42f to 0.22f, 0.58f to 0.22f, 0.64f to 0.32f, 0.86f to 0.32f, 0.86f to 0.76f, 0.14f to 0.76f, close = true)
            drawCircle(color, radius = s * 0.13f, center = p(0.5f, 0.54f), style = stroke)
        }
        Glyph.SETTINGS -> {
            drawCircle(color, radius = s * 0.14f, center = p(0.5f, 0.5f), style = stroke)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val c = kotlin.math.cos(a).toFloat()
                val n = kotlin.math.sin(a).toFloat()
                line(0.5f + c * 0.24f, 0.5f + n * 0.24f, 0.5f + c * 0.34f, 0.5f + n * 0.34f)
            }
            drawCircle(color, radius = s * 0.24f, center = p(0.5f, 0.5f), style = stroke)
        }
        Glyph.LIST -> listOf(0.26f, 0.5f, 0.74f).forEach { y ->
            drawRect(color, topLeft = p(0.14f, y - 0.06f), size = Size(s * 0.12f, s * 0.12f))
            line(0.38f, y, 0.86f, y)
        }
        Glyph.APP -> drawRect(color, topLeft = p(0.26f, 0.26f), size = Size(s * 0.48f, s * 0.48f), style = stroke)
    }
}

@Composable
fun RoundGlyph(glyph: Glyph, fg: Color, bg: Color, size: Dp = 34.dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(bg, radius = r)
        drawCircle(fg, radius = r - this.size.minDimension * 0.05f, style = Stroke(this.size.minDimension * 0.07f))
        inset(this.size.minDimension * 0.24f) { drawGlyph(glyph, fg, 0.10f) }
    }
}
