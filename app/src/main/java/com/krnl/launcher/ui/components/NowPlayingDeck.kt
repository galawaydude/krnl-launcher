package com.krnl.launcher.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.media.MediaPlaybackInfo
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Retro-futuristic cassette / cyberdeck Now Playing audio module.
 * Shows live equalizer bars while playing + crisp hardware transport buttons.
 */
@Composable
fun NowPlayingDeck(
    media: MediaPlaybackInfo,
    hapticsEnabled: Boolean,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surface.copy(alpha = 0.88f))
            .border(
                width = 1.dp,
                color = if (media.isPlaying) colors.accent else colors.borderStrong,
                shape = RoundedCornerShape(3.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        Haptics.tick(context, hapticsEnabled)
                        onOpenPlayer()
                    }
            ) {
                RetroAudioEqualizer(isPlaying = media.isPlaying)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = media.artist,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (media.isPlaying) colors.accent else colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            // Hardware transport buttons
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TransportKey(
                    symbol = "|<",
                    highlighted = false,
                    onClick = {
                        Haptics.tick(context, hapticsEnabled)
                        onPrev()
                    }
                )
                TransportKey(
                    symbol = if (media.isPlaying) "||" else "▶",
                    highlighted = media.isPlaying,
                    onClick = {
                        Haptics.click(context, hapticsEnabled)
                        onPlayPause()
                    }
                )
                TransportKey(
                    symbol = ">|",
                    highlighted = false,
                    onClick = {
                        Haptics.tick(context, hapticsEnabled)
                        onNext()
                    }
                )
            }
        }
    }
}

@Composable
private fun TransportKey(
    symbol: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalKrnlColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(2.dp))
            .background(if (highlighted) colors.accentDim else colors.surfaceElevated)
            .border(
                1.dp,
                if (highlighted) colors.accent else colors.borderStrong,
                RoundedCornerShape(2.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (highlighted) colors.accent else colors.textPrimary
        )
    }
}

@Composable
private fun RetroAudioEqualizer(isPlaying: Boolean) {
    val colors = LocalKrnlColors.current
    val transition = rememberInfiniteTransition(label = "eq")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(18.dp)
    ) {
        val offsets = listOf(0.0f, 1.3f, 2.5f, 0.7f, 1.9f)
        offsets.forEachIndexed { idx, offset ->
            val heightFrac = if (isPlaying) {
                val wave = abs(sin((phase + offset).toDouble())).toFloat()
                0.25f + wave * 0.75f
            } else {
                0.22f + (idx % 2) * 0.12f
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((18f * heightFrac).dp)
                    .background(
                        color = if (isPlaying) colors.accent else colors.textMuted,
                        shape = RoundedCornerShape(1.dp)
                    )
            )
        }
    }
}
