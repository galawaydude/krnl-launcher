package com.krnl.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krnl.launcher.ui.theme.LocalKrnlColors

/**
 * Lightweight, allocation-free retro-futuristic visual texture layer:
 * subtle architectural dot grid + optional CRT scanlines.
 */
@Composable
fun RetroAtmosphereLayer(
    showGrid: Boolean,
    showScanlines: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    if (!showGrid && !showScanlines) return

    Canvas(modifier = modifier.fillMaxSize()) {
        if (showGrid) {
            val stepPx = 28.dp.toPx()
            val dotColor = colors.border.copy(alpha = if (colors.isLight) 0.45f else 0.35f)
            var y = stepPx
            while (y < size.height) {
                var x = stepPx
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = 1.dp.toPx(),
                        center = Offset(x, y)
                    )
                    x += stepPx
                }
                y += stepPx
            }
        }
        if (showScanlines) {
            val spacingPx = 4.dp.toPx()
            val lineColor = if (colors.isLight) {
                Color.Black.copy(alpha = 0.025f)
            } else {
                Color.White.copy(alpha = 0.028f)
            }
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = lineColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
                y += spacingPx
            }
        }
    }
}

@Composable
fun SectionHeader(
    tag: String,
    title: String,
    trailing: String? = null,
    activeLed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (activeLed) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(colors.accent, RoundedCornerShape(1.dp))
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = "// $tag",
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(colors.border)
        )
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
fun SegmentedBar(
    progress: Float,
    segments: Int = 20,
    activeColor: Color = LocalKrnlColors.current.accent,
    inactiveColor: Color = LocalKrnlColors.current.border,
    height: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val filled = (progress.coerceIn(0f, 1f) * segments).toInt()
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        for (i in 0 until segments) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .background(
                        color = if (i < filled) activeColor else inactiveColor,
                        shape = RoundedCornerShape(1.dp)
                    )
            )
        }
    }
}

@Composable
fun KrnlChipButton(
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val borderColor = when {
        !enabled -> colors.border
        danger -> colors.danger
        highlighted -> colors.accent
        else -> colors.borderStrong
    }
    val bgColor = when {
        !enabled -> colors.surface
        danger -> colors.danger.copy(alpha = 0.14f)
        highlighted -> colors.accentDim
        else -> colors.surfaceElevated
    }
    val textColor = when {
        !enabled -> colors.textMuted
        danger -> colors.danger
        highlighted -> colors.accent
        else -> colors.textPrimary
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = textColor
        )
    }
}
