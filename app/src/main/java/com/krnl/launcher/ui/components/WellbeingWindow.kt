package com.krnl.launcher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.repository.DigitalWellbeingSnapshot
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import java.util.Locale

/**
 * Compact, high-signal Digital Wellbeing Window shown directly on the single Home screen.
 * Displays today's total screen time, top 3 app-wise durations, and mindful shield blocks.
 */
@Composable
fun WellbeingWindow(
    wellbeing: DigitalWellbeingSnapshot,
    resistedToday: Int,
    hapticsEnabled: Boolean,
    onGrantPermission: () -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surface.copy(alpha = 0.86f))
            .border(1.dp, colors.borderStrong, RoundedCornerShape(3.dp))
            .clickable {
                Haptics.tick(context, hapticsEnabled)
                if (wellbeing.hasPermission) onOpenDetails() else onGrantPermission()
            }
            .padding(horizontal = 12.dp, vertical = 11.dp)
    ) {
        SectionHeader(
            tag = "WELLBEING",
            title = "SCREEN TIME",
            trailing = if (wellbeing.hasPermission) "DETAILS ↗" else "SETUP",
            activeLed = wellbeing.hasPermission
        )

        Spacer(Modifier.height(9.dp))

        if (!wellbeing.hasPermission) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Enable Usage Access to track daily screen time & per-app usage.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                KrnlChipButton(
                    label = "ENABLE",
                    highlighted = true,
                    onClick = {
                        Haptics.click(context, hapticsEnabled)
                        onGrantPermission()
                    }
                )
            }
        } else {
            // Summary Row: Total Screen Time + Unlocks + Shield Blocks
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = wellbeing.formattedTotal,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "TODAY",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (wellbeing.unlockCount > 0) {
                        Text(
                            text = "${wellbeing.unlockCount} UNLOCKS",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    if (resistedToday > 0) {
                        Text(
                            text = "${resistedToday} BLOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                    }
                }
            }

            if (wellbeing.topApps.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                val maxAppMs = wellbeing.topApps.first().durationMs.coerceAtLeast(1L)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    wellbeing.topApps.take(3).forEach { app ->
                        val ratio = (app.durationMs.toFloat() / maxAppMs.toFloat()).coerceIn(0.08f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = app.label.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(104.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            SegmentedBar(
                                progress = ratio,
                                segments = 12,
                                height = 5.dp,
                                activeColor = colors.accent,
                                inactiveColor = colors.border,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = app.formattedDuration,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary,
                                modifier = Modifier.width(46.dp)
                            )
                        }
                    }
                }
            } else {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Clean slate today. Stay intentional.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted
                )
            }
        }
    }
}
