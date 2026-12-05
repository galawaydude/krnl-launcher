package com.krnl.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun GuardedPauseOverlay(
    app: AppEntry,
    displayName: String,
    delaySeconds: Int,
    hapticsEnabled: Boolean,
    onAbort: () -> Unit,
    onProceed: () -> Unit
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val totalMs = delaySeconds * 1000
    var elapsedMs by remember(app.key) { mutableIntStateOf(0) }

    LaunchedEffect(app.key, totalMs) {
        val step = 100
        while (elapsedMs < totalMs) {
            delay(step.toLong())
            elapsedMs = (elapsedMs + step).coerceAtMost(totalMs)
        }
        Haptics.tick(context, hapticsEnabled)
    }

    val remainingSec = ((totalMs - elapsedMs) + 999) / 1000
    val progress = if (totalMs > 0) elapsedMs.toFloat() / totalMs.toFloat() else 1f
    val unlocked = elapsedMs >= totalMs

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg.copy(alpha = 0.94f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surface)
                .border(1.dp, colors.accent, RoundedCornerShape(4.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                tag = "SHIELD",
                title = "MINDFUL INTERCEPT",
                trailing = if (unlocked) "READY" else "${remainingSec}S",
                activeLed = true
            )

            Text(
                text = displayName.uppercase(Locale.US),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )

            Text(
                text = "Take one slow breath.\nIs opening this process intentional right now?",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            SegmentedBar(
                progress = progress,
                segments = 20,
                height = 8.dp,
                activeColor = colors.accent,
                inactiveColor = colors.border
            )

            Spacer(Modifier.height(4.dp))

            KrnlChipButton(
                label = "ABORT // STAY FOCUSED",
                highlighted = true,
                onClick = {
                    Haptics.click(context, hapticsEnabled)
                    onAbort()
                },
                modifier = Modifier.fillMaxWidth()
            )

            KrnlChipButton(
                label = if (unlocked) "PROCEED ANYWAY" else "WAIT ${remainingSec}S...",
                enabled = unlocked,
                onClick = {
                    Haptics.tick(context, hapticsEnabled)
                    onProceed()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
