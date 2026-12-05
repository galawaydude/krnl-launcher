package com.krnl.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.ui.theme.LocalKrnlColors
import java.util.Locale

private enum class MinimalGlyph {
    PHONE, MESSAGES, CAMERA, BROWSER, MUSIC, MAPS, NOTES, TERMINAL,
    CALENDAR, CLOCK, MAIL, PHOTOS, FILES, SETTINGS, VIDEO, CALCULATOR, MONOGRAM
}

private fun resolveGlyph(app: AppEntry, displayName: String): MinimalGlyph {
    val hay = "${displayName.lowercase()} ${app.packageName.lowercase()}"
    return when {
        hay.contains("phone") || hay.contains("dialer") || hay.contains("telecom") -> MinimalGlyph.PHONE
        hay.contains("messag") || hay.contains("whatsapp") || hay.contains("signal") ||
            hay.contains("telegram") || hay.contains("sms") || hay.contains("discord") ||
            hay.contains("slack") -> MinimalGlyph.MESSAGES
        hay.contains("camera") -> MinimalGlyph.CAMERA
        hay.contains("browser") || hay.contains("chrome") || hay.contains("brave") ||
            hay.contains("firefox") || hay.contains("duckduckgo") || hay.contains("vivaldi") -> MinimalGlyph.BROWSER
        hay.contains("music") || hay.contains("spotify") || hay.contains("tidal") ||
            hay.contains("soundcloud") || hay.contains("podcast") -> MinimalGlyph.MUSIC
        hay.contains("maps") || hay.contains("waze") || hay.contains("osmand") -> MinimalGlyph.MAPS
        hay.contains("note") || hay.contains("obsidian") || hay.contains("keep") ||
            hay.contains("notion") || hay.contains("logseq") -> MinimalGlyph.NOTES
        hay.contains("termux") || hay.contains("terminal") || hay.contains("ssh") ||
            hay.contains("github") || hay.contains("code") -> MinimalGlyph.TERMINAL
        hay.contains("calendar") -> MinimalGlyph.CALENDAR
        hay.contains("clock") || hay.contains("deskclock") || hay.contains("alarm") -> MinimalGlyph.CLOCK
        hay.contains("mail") || hay.contains("gmail") || hay.contains("protonmail") -> MinimalGlyph.MAIL
        hay.contains("photo") || hay.contains("gallery") -> MinimalGlyph.PHOTOS
        hay.contains("file") || hay.contains("drive") -> MinimalGlyph.FILES
        hay.contains("settings") -> MinimalGlyph.SETTINGS
        hay.contains("youtube") || hay.contains("video") || hay.contains("netflix") ||
            hay.contains("twitch") -> MinimalGlyph.VIDEO
        hay.contains("calc") -> MinimalGlyph.CALCULATOR
        else -> MinimalGlyph.MONOGRAM
    }
}

/**
 * Cohesive minimalist hardware squircle app icon that matches every KRNL theme colorway.
 * Guarded apps receive a subtle accent hairline border.
 */
@Composable
fun MinimalAppTile(
    app: AppEntry,
    displayName: String,
    isGuarded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val glyph = resolveGlyph(app, displayName)
    val tileShape = RoundedCornerShape(2.dp)

    Column(
        modifier = modifier
            .clip(tileShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(tileShape)
                .background(colors.surface)
                .border(
                    width = 1.5.dp,
                    color = if (isGuarded) colors.accent else colors.borderStrong,
                    shape = tileShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (glyph == MinimalGlyph.MONOGRAM) {
                val letters = displayName.trim()
                    .split(Regex("\\s+"))
                    .filter { it.isNotEmpty() }
                    .let { parts ->
                        when {
                            parts.size >= 2 -> "${parts[0][0]}${parts[1][0]}"
                            parts.size == 1 -> parts[0].take(2)
                            else -> "AP"
                        }
                    }
                    .uppercase(Locale.US)
                Text(
                    text = letters,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                    ),
                    color = colors.textPrimary
                )
            } else {
                Canvas(modifier = Modifier.size(23.dp)) {
                    drawMinimalGlyph(glyph, colors.textPrimary)
                }
            }
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = displayName,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun DrawScope.drawMinimalGlyph(glyph: MinimalGlyph, color: Color) {
    val stroke = Stroke(width = 1.75.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val w = size.width
    val h = size.height

    when (glyph) {
        MinimalGlyph.PHONE -> {
            val p = Path().apply {
                moveTo(w * 0.28f, h * 0.14f)
                lineTo(w * 0.42f, h * 0.14f)
                lineTo(w * 0.48f, h * 0.34f)
                lineTo(w * 0.36f, h * 0.44f)
                quadraticTo(w * 0.44f, h * 0.60f, w * 0.56f, h * 0.64f)
                lineTo(w * 0.66f, h * 0.52f)
                lineTo(w * 0.86f, h * 0.58f)
                lineTo(w * 0.86f, h * 0.72f)
                quadraticTo(w * 0.86f, h * 0.86f, w * 0.70f, h * 0.86f)
                quadraticTo(w * 0.24f, h * 0.80f, w * 0.14f, h * 0.30f)
                quadraticTo(w * 0.14f, h * 0.14f, w * 0.28f, h * 0.14f)
                close()
            }
            drawPath(p, color, style = stroke)
        }
        MinimalGlyph.MESSAGES -> {
            val p = Path().apply {
                moveTo(w * 0.15f, h * 0.20f)
                lineTo(w * 0.85f, h * 0.20f)
                lineTo(w * 0.85f, h * 0.68f)
                lineTo(w * 0.40f, h * 0.68f)
                lineTo(w * 0.15f, h * 0.86f)
                close()
            }
            drawPath(p, color, style = stroke)
        }
        MinimalGlyph.CAMERA -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.10f, h * 0.28f),
                size = Size(w * 0.80f, h * 0.54f),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = stroke
            )
            drawLine(color, Offset(w * 0.34f, h * 0.28f), Offset(w * 0.40f, h * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.40f, h * 0.16f), Offset(w * 0.60f, h * 0.16f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.60f, h * 0.16f), Offset(w * 0.66f, h * 0.28f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(color, radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.55f), style = stroke)
        }
        MinimalGlyph.BROWSER -> {
            drawCircle(color, radius = w * 0.40f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
            drawLine(color, Offset(w * 0.10f, h * 0.50f), Offset(w * 0.90f, h * 0.50f), strokeWidth = stroke.width)
            drawOval(
                color = color,
                topLeft = Offset(w * 0.32f, h * 0.10f),
                size = Size(w * 0.36f, h * 0.80f),
                style = stroke
            )
        }
        MinimalGlyph.MUSIC -> {
            drawLine(color, Offset(w * 0.38f, h * 0.72f), Offset(w * 0.38f, h * 0.22f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.38f, h * 0.22f), Offset(w * 0.82f, h * 0.14f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.82f, h * 0.14f), Offset(w * 0.82f, h * 0.64f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.26f, h * 0.74f), style = stroke)
            drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.70f, h * 0.66f), style = stroke)
        }
        MinimalGlyph.MAPS -> {
            val p = Path().apply {
                moveTo(w * 0.50f, h * 0.88f)
                quadraticTo(w * 0.16f, h * 0.58f, w * 0.18f, h * 0.40f)
                quadraticTo(w * 0.20f, h * 0.14f, w * 0.50f, h * 0.14f)
                quadraticTo(w * 0.80f, h * 0.14f, w * 0.82f, h * 0.40f)
                quadraticTo(w * 0.84f, h * 0.58f, w * 0.50f, h * 0.88f)
                close()
            }
            drawPath(p, color, style = stroke)
            drawCircle(color, radius = w * 0.12f, center = Offset(w * 0.50f, h * 0.40f), style = stroke)
        }
        MinimalGlyph.NOTES -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.20f, h * 0.12f),
                size = Size(w * 0.60f, h * 0.76f),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = stroke
            )
            drawLine(color, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.66f, h * 0.36f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.34f, h * 0.52f), Offset(w * 0.66f, h * 0.52f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.34f, h * 0.68f), Offset(w * 0.54f, h * 0.68f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        MinimalGlyph.TERMINAL -> {
            val p = Path().apply {
                moveTo(w * 0.18f, h * 0.28f)
                lineTo(w * 0.44f, h * 0.50f)
                lineTo(w * 0.18f, h * 0.72f)
            }
            drawPath(p, color, style = stroke)
            drawLine(color, Offset(w * 0.52f, h * 0.74f), Offset(w * 0.84f, h * 0.74f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        MinimalGlyph.CALENDAR -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.22f),
                size = Size(w * 0.72f, h * 0.66f),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = stroke
            )
            drawLine(color, Offset(w * 0.14f, h * 0.42f), Offset(w * 0.86f, h * 0.42f), strokeWidth = stroke.width)
            drawLine(color, Offset(w * 0.34f, h * 0.12f), Offset(w * 0.34f, h * 0.26f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.66f, h * 0.12f), Offset(w * 0.66f, h * 0.26f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        MinimalGlyph.CLOCK -> {
            drawCircle(color, radius = w * 0.40f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
            drawLine(color, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.28f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(color, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.68f, h * 0.58f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        MinimalGlyph.MAIL -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.12f, h * 0.22f),
                size = Size(w * 0.76f, h * 0.56f),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = stroke
            )
            val p = Path().apply {
                moveTo(w * 0.14f, h * 0.26f)
                lineTo(w * 0.50f, h * 0.54f)
                lineTo(w * 0.86f, h * 0.26f)
            }
            drawPath(p, color, style = stroke)
        }
        MinimalGlyph.PHOTOS -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.14f, h * 0.18f),
                size = Size(w * 0.72f, h * 0.64f),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = stroke
            )
            val p = Path().apply {
                moveTo(w * 0.18f, h * 0.72f)
                lineTo(w * 0.42f, h * 0.48f)
                lineTo(w * 0.58f, h * 0.64f)
                lineTo(w * 0.70f, h * 0.52f)
                lineTo(w * 0.84f, h * 0.72f)
            }
            drawPath(p, color, style = stroke)
            drawCircle(color, radius = w * 0.06f, center = Offset(w * 0.66f, h * 0.34f))
        }
        MinimalGlyph.FILES -> {
            val p = Path().apply {
                moveTo(w * 0.14f, h * 0.22f)
                lineTo(w * 0.42f, h * 0.22f)
                lineTo(w * 0.50f, h * 0.32f)
                lineTo(w * 0.86f, h * 0.32f)
                lineTo(w * 0.86f, h * 0.78f)
                lineTo(w * 0.14f, h * 0.78f)
                close()
            }
            drawPath(p, color, style = stroke)
        }
        MinimalGlyph.SETTINGS -> {
            drawCircle(color, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.50f), style = stroke)
            drawCircle(color, radius = w * 0.36f, center = Offset(w * 0.50f, h * 0.50f), style = Stroke(width = 1.75.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
        }
        MinimalGlyph.VIDEO -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.12f, h * 0.22f),
                size = Size(w * 0.76f, h * 0.56f),
                cornerRadius = CornerRadius(4.dp.toPx()),
                style = stroke
            )
            val p = Path().apply {
                moveTo(w * 0.42f, h * 0.38f)
                lineTo(w * 0.64f, h * 0.50f)
                lineTo(w * 0.42f, h * 0.62f)
                close()
            }
            drawPath(p, color, style = stroke)
        }
        MinimalGlyph.CALCULATOR -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(w * 0.20f, h * 0.12f),
                size = Size(w * 0.60f, h * 0.76f),
                cornerRadius = CornerRadius(2.5.dp.toPx()),
                style = stroke
            )
            drawLine(color, Offset(w * 0.32f, h * 0.32f), Offset(w * 0.68f, h * 0.32f), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawCircle(color, radius = 1.6.dp.toPx(), center = Offset(w * 0.36f, h * 0.54f))
            drawCircle(color, radius = 1.6.dp.toPx(), center = Offset(w * 0.64f, h * 0.54f))
            drawCircle(color, radius = 1.6.dp.toPx(), center = Offset(w * 0.36f, h * 0.72f))
            drawCircle(color, radius = 1.6.dp.toPx(), center = Offset(w * 0.64f, h * 0.72f))
        }
        MinimalGlyph.MONOGRAM -> Unit
    }
}
