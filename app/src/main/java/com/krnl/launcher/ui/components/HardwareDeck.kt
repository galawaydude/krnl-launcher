package com.krnl.launcher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.repository.DigitalWellbeingSnapshot
import com.krnl.launcher.media.MediaPlaybackInfo
import com.krnl.launcher.ui.FocusSessionState
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Nokia Lumia Live Tiles x Retro Hardware 2-Square Deck:
 * - Left Square: Retro Vinyl Record Player (spinning platter + animated pivoting tonearm stylus)
 *   with integrated Focus toggle when idle.
 * - Right Square: Digital Wellbeing Live Tile (bold screen time + sharp 1-bit app bars).
 */
@Composable
fun HardwareDeckRow(
    media: MediaPlaybackInfo,
    focus: FocusSessionState,
    wellbeing: DigitalWellbeingSnapshot,
    resistedToday: Int,
    hapticsEnabled: Boolean,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    onStartQuickFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onOpenWellbeingDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RecordPlayerSquare(
            media = media,
            focus = focus,
            resistedToday = resistedToday,
            hapticsEnabled = hapticsEnabled,
            onMediaPrev = onMediaPrev,
            onMediaPlayPause = onMediaPlayPause,
            onMediaNext = onMediaNext,
            onMediaOpenPlayer = onMediaOpenPlayer,
            onStartQuickFocus = onStartQuickFocus,
            onStopFocus = onStopFocus,
            onOpenFocusDetails = onOpenWellbeingDetails,
            modifier = Modifier.weight(1f)
        )
        WellbeingLiveTile(
            wellbeing = wellbeing,
            resistedToday = resistedToday,
            hapticsEnabled = hapticsEnabled,
            onGrantPermission = onGrantUsageAccess,
            onOpenDetails = onOpenWellbeingDetails,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun RecordPlayerSquare(
    media: MediaPlaybackInfo,
    focus: FocusSessionState,
    resistedToday: Int,
    hapticsEnabled: Boolean,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    onStartQuickFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onOpenFocusDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(2.dp)

    Column(
        modifier = modifier
            .aspectRatio(0.88f)
            .clip(shape)
            .background(colors.surface)
            .border(
                width = 1.5.dp,
                color = if (media.isPlaying || focus.isActive) colors.accent else colors.borderStrong,
                shape = shape
            )
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (media.hasActiveSession) "TURNTABLE" else "DECK",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            Text(
                text = when {
                    media.isPlaying -> "33 RPM"
                    focus.isActive -> focus.formattedRemaining
                    else -> "IDLE"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (media.isPlaying || focus.isActive) colors.accent else colors.textMuted
            )
        }

        // Real Retro Vinyl Record Player with Pivoting Tonearm Needle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable {
                    Haptics.tick(context, hapticsEnabled)
                    if (media.hasActiveSession) onMediaOpenPlayer() else onOpenFocusDetails()
                },
            contentAlignment = Alignment.Center
        ) {
            RetroTurntableCanvas(
                isSpinning = media.isPlaying,
                accentColor = colors.accent,
                inkColor = colors.textPrimary,
                grooveColor = colors.borderStrong,
                platterBg = colors.bg
            )
        }

        // Bottom Info + Tactile Retro Controls
        if (media.hasActiveSession) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RetroKey(
                        label = "|<",
                        inverted = false,
                        onClick = {
                            Haptics.tick(context, hapticsEnabled)
                            onMediaPrev()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    RetroKey(
                        label = if (media.isPlaying) "||" else "▶",
                        inverted = true,
                        onClick = {
                            Haptics.click(context, hapticsEnabled)
                            onMediaPlayPause()
                        },
                        modifier = Modifier.weight(1.2f)
                    )
                    RetroKey(
                        label = ">|",
                        inverted = false,
                        onClick = {
                            Haptics.tick(context, hapticsEnabled)
                            onMediaNext()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            // Focus quick control when turntable is idle
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (focus.isActive) "FOCUS LOCKED" else "NO AUDIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1
                )
                Spacer(Modifier.height(6.dp))
                RetroKey(
                    label = if (focus.isActive) "STOP FOCUS" else "FOCUS 25M",
                    inverted = focus.isActive,
                    onClick = {
                        Haptics.click(context, hapticsEnabled)
                        if (focus.isActive) onStopFocus() else onStartQuickFocus()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Animated retro vinyl turntable:
 * - Concentric vinyl grooves & rotating specular notch at 33 RPM while playing
 * - Pivoting tonearm that swings smoothly onto the vinyl groove when playing & lifts to rest when paused
 */
@Composable
private fun RetroTurntableCanvas(
    isSpinning: Boolean,
    accentColor: Color,
    inkColor: Color,
    grooveColor: Color,
    platterBg: Color
) {
    val infinite = rememberInfiniteTransition(label = "turntable")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "vinylSpin"
    )
    val armAngle by animateFloatAsState(
        targetValue = if (isSpinning) 24f else 4f,
        animationSpec = tween(durationMillis = 420),
        label = "tonearmAngle"
    )
    val groovePulse by infinite.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "stylusGlow"
    )

    val angle = if (isSpinning) spinDeg else 35f

    Canvas(modifier = Modifier.size(92.dp)) {
        val w = size.width
        val h = size.height

        // Vinyl platter shifted slightly left so tonearm sits cleanly on the right
        val center = Offset(w * 0.44f, h * 0.52f)
        val radius = w * 0.39f

        // Platter body
        drawCircle(color = platterBg, radius = radius, center = center)
        drawCircle(color = inkColor.copy(alpha = 0.85f), radius = radius, center = center, style = Stroke(1.6.dp.toPx()))

        // Vinyl grooves
        drawCircle(color = grooveColor.copy(alpha = 0.70f), radius = radius * 0.80f, center = center, style = Stroke(1.dp.toPx()))
        drawCircle(color = grooveColor.copy(alpha = 0.55f), radius = radius * 0.62f, center = center, style = Stroke(1.dp.toPx()))
        drawCircle(color = grooveColor.copy(alpha = 0.45f), radius = radius * 0.46f, center = center, style = Stroke(1.dp.toPx()))

        // Rotating vinyl label & motion markers
        drawCircle(color = accentColor, radius = radius * 0.28f, center = center)
        drawCircle(color = platterBg, radius = radius * 0.08f, center = center)

        val rad1 = angle * (PI / 180.0)
        val rad2 = (angle + 180f) * (PI / 180.0)
        drawLine(
            color = inkColor.copy(alpha = if (isSpinning) 0.75f else 0.35f),
            start = Offset(
                center.x + (cos(rad1) * radius * 0.44f).toFloat(),
                center.y + (sin(rad1) * radius * 0.44f).toFloat()
            ),
            end = Offset(
                center.x + (cos(rad1) * radius * 0.86f).toFloat(),
                center.y + (sin(rad1) * radius * 0.86f).toFloat()
            ),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Square
        )
        drawLine(
            color = grooveColor.copy(alpha = 0.65f),
            start = Offset(
                center.x + (cos(rad2) * radius * 0.50f).toFloat(),
                center.y + (sin(rad2) * radius * 0.50f).toFloat()
            ),
            end = Offset(
                center.x + (cos(rad2) * radius * 0.82f).toFloat(),
                center.y + (sin(rad2) * radius * 0.82f).toFloat()
            ),
            strokeWidth = 1.2.dp.toPx(),
            cap = StrokeCap.Square
        )

        // Tonearm pivot on top-right
        val pivot = Offset(w * 0.88f, h * 0.18f)
        drawCircle(color = inkColor, radius = 4.dp.toPx(), center = pivot)
        drawCircle(color = platterBg, radius = 1.6.dp.toPx(), center = pivot)

        // Pivoting tonearm shaft + headshell stylus
        val armRad = (90f + armAngle) * (PI / 180.0)
        val armLen = h * 0.56f
        val elbow = Offset(
            pivot.x + (cos(armRad) * armLen * 0.78f).toFloat(),
            pivot.y + (sin(armRad) * armLen * 0.78f).toFloat()
        )
        val tipRad = (90f + armAngle + 14f) * (PI / 180.0)
        val tip = Offset(
            elbow.x + (cos(tipRad) * armLen * 0.28f).toFloat(),
            elbow.y + (sin(tipRad) * armLen * 0.28f).toFloat()
        )

        drawLine(color = inkColor, start = pivot, end = elbow, strokeWidth = 2.dp.toPx(), cap = StrokeCap.Square)
        drawLine(color = inkColor, start = elbow, end = tip, strokeWidth = 2.8.dp.toPx(), cap = StrokeCap.Square)

        // Stylus contact indicator
        drawCircle(
            color = if (isSpinning) accentColor.copy(alpha = groovePulse) else grooveColor,
            radius = 2.4.dp.toPx(),
            center = tip
        )
    }
}

@Composable
private fun RetroKey(
    label: String,
    inverted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val shape = RoundedCornerShape(2.dp)
    Box(
        modifier = modifier
            .height(26.dp)
            .clip(shape)
            .background(if (inverted) colors.accent else colors.bg)
            .border(1.2.dp, if (inverted) colors.accent else colors.borderStrong, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (inverted) colors.onAccent else colors.textPrimary
        )
    }
}

@Composable
private fun WellbeingLiveTile(
    wellbeing: DigitalWellbeingSnapshot,
    resistedToday: Int,
    hapticsEnabled: Boolean,
    onGrantPermission: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(2.dp)

    Column(
        modifier = modifier
            .aspectRatio(0.88f)
            .clip(shape)
            .background(colors.surface)
            .border(1.5.dp, colors.borderStrong, shape)
            .clickable {
                Haptics.tick(context, hapticsEnabled)
                if (wellbeing.hasPermission) onOpenDetails() else onGrantPermission()
            }
            .padding(11.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "WELLBEING",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
            Text(
                text = if (resistedToday > 0) "${resistedToday} BLK" else "TODAY",
                style = MaterialTheme.typography.labelSmall,
                color = if (resistedToday > 0) colors.accent else colors.textMuted
            )
        }

        if (!wellbeing.hasPermission) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "SCREEN TIME",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Grant Usage Access for app-wise screen time.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            RetroKey(
                label = "ENABLE",
                inverted = true,
                onClick = {
                    Haptics.click(context, hapticsEnabled)
                    onGrantPermission()
                },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            // Bold Nokia Lumia-style primary metric
            Column {
                Text(
                    text = wellbeing.formattedTotal,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary,
                    maxLines = 1
                )
                if (wellbeing.unlockCount > 0) {
                    Text(
                        text = "${wellbeing.unlockCount} UNLOCKS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }

            // Sharp 1-bit app-wise breakdown
            val top3 = wellbeing.topApps.take(3)
            val maxMs = top3.firstOrNull()?.durationMs?.coerceAtLeast(1L) ?: 1L
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (top3.isEmpty()) {
                    Text(
                        text = "Clean slate today.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                } else {
                    top3.forEach { app ->
                        val ratio = (app.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.10f, 1f)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = app.label.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = app.formattedDuration,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary
                                )
                            }
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(colors.bg)
                                    .border(0.8.dp, colors.borderStrong)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(4.dp)
                                        .background(colors.accent)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
