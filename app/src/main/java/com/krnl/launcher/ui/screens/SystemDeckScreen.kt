package com.krnl.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.components.KrnlChipButton
import com.krnl.launcher.ui.components.NowPlayingDeck
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.components.SegmentedBar
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import java.util.Locale

/**
 * Full Digital Wellbeing, Deep Focus, Scratchpad & System Telemetry Console overlay.
 * Opened from the main screen's Digital Wellbeing window or [FOCUS] status button.
 */
@Composable
fun SystemDeckScreen(
    state: LauncherUiState,
    scratchpad: String,
    onClose: () -> Unit,
    onScratchpadChange: (String) -> Unit,
    onStartFocus: (Int) -> Unit,
    onStopFocus: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    onEnableAudioDeck: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = state.settings.hapticsEnabled
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg.copy(alpha = 0.96f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        // Top Close Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "// SYS.00  WELLBEING & FOCUS",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent
            )
            KrnlChipButton(
                label = "HOME [×]",
                onClick = {
                    Haptics.tick(context, haptics)
                    onClose()
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Module 1: Full App-wise Digital Wellbeing Breakdown
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.borderStrong, RoundedCornerShape(3.dp))
                    .padding(14.dp)
            ) {
                SectionHeader(
                    tag = "WELLBEING.01",
                    title = "APP-WISE SCREEN TIME",
                    trailing = if (state.wellbeing.hasPermission) state.wellbeing.formattedTotal else "OFF",
                    activeLed = state.wellbeing.hasPermission
                )
                Spacer(Modifier.height(12.dp))

                if (!state.wellbeing.hasPermission) {
                    Text(
                        text = "Grant Usage Access so KRNL can display your real screen time and per-app usage breakdown offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    KrnlChipButton(
                        label = "GRANT USAGE ACCESS",
                        highlighted = true,
                        onClick = {
                            Haptics.click(context, haptics)
                            onGrantUsageAccess()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatCell(
                            value = state.wellbeing.formattedTotal,
                            label = "SCREEN TIME",
                            highlight = true,
                            modifier = Modifier.weight(1f)
                        )
                        StatCell(
                            value = state.wellbeing.unlockCount.toString(),
                            label = "UNLOCKS",
                            highlight = false,
                            modifier = Modifier.weight(1f)
                        )
                        StatCell(
                            value = state.settings.resistedToday.toString(),
                            label = "BLOCKED",
                            highlight = state.settings.resistedToday > 0,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (state.wellbeing.topApps.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        val maxMs = state.wellbeing.topApps.first().durationMs.coerceAtLeast(1L)
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            state.wellbeing.topApps.forEach { app ->
                                val ratio = (app.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0.06f, 1f)
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = app.label.uppercase(Locale.US),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = app.formattedDuration,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    SegmentedBar(progress = ratio, segments = 24, height = 5.dp)
                                }
                            }
                        }
                    }
                }
            }

            // Module 2: Deep Focus Pomodoro Engine
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surface)
                    .border(
                        1.dp,
                        if (state.focusSession.isActive) colors.accent else colors.border,
                        RoundedCornerShape(3.dp)
                    )
                    .padding(14.dp)
            ) {
                SectionHeader(
                    tag = "FOCUS.02",
                    title = "DEEP WORK TIMER",
                    trailing = if (state.focusSession.isActive) "LOCKED" else "${state.settings.focusSessionsToday} DONE",
                    activeLed = state.focusSession.isActive
                )
                Spacer(Modifier.height(12.dp))

                if (state.focusSession.isActive) {
                    Text(
                        text = state.focusSession.formattedRemaining,
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.accent
                    )
                    Spacer(Modifier.height(8.dp))
                    SegmentedBar(
                        progress = state.focusSession.progress,
                        segments = 24,
                        height = 8.dp
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Non-pinned apps require mindful pause until timer ends.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    KrnlChipButton(
                        label = "ABORT SESSION",
                        danger = true,
                        onClick = {
                            Haptics.heavy(context, haptics)
                            onStopFocus()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Arm a focus lock. Unpinned apps get intercepted with a breathing pause.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 25, 50, 90).forEach { mins ->
                            KrnlChipButton(
                                label = "${mins}M",
                                highlighted = mins == 25,
                                onClick = {
                                    Haptics.click(context, haptics)
                                    onStartFocus(mins)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Module 3: Audio Deck (Now Playing or 1-tap enable)
            if (state.media.hasActiveSession) {
                NowPlayingDeck(
                    media = state.media,
                    hapticsEnabled = haptics,
                    onPrev = onMediaPrev,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext,
                    onOpenPlayer = onMediaOpenPlayer
                )
            } else if (!state.media.hasPermission) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                        .padding(14.dp)
                ) {
                    SectionHeader(tag = "AUDIO.03", title = "NOW PLAYING DECK", trailing = "OFF")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Enable Notification Access to display live track controls & equalizer bars when music plays.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    KrnlChipButton(
                        label = "ENABLE AUDIO DECK",
                        highlighted = true,
                        onClick = {
                            Haptics.click(context, haptics)
                            onEnableAudioDeck()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Module 4: Quick Scratchpad (~/notes.md)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                    .padding(14.dp)
            ) {
                SectionHeader(
                    tag = "MEM.04",
                    title = "~/NOTES.MD",
                    trailing = "${scratchpad.length}B"
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bg, RoundedCornerShape(2.dp))
                        .border(1.dp, colors.border, RoundedCornerShape(2.dp))
                        .padding(10.dp)
                ) {
                    if (scratchpad.isEmpty()) {
                        Text(
                            text = "# Quick capture...\n- Jot down thoughts without opening distracting apps.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted
                        )
                    }
                    BasicTextField(
                        value = scratchpad,
                        onValueChange = onScratchpadChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        minLines = 3,
                        maxLines = 7,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Module 5: Linux-style Hardware Telemetry (htop)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                    .padding(14.dp)
            ) {
                SectionHeader(
                    tag = "HTOP.05",
                    title = "SYS TELEMETRY",
                    trailing = "KRNL ${state.telemetry.kernelVersion}"
                )
                Spacer(Modifier.height(12.dp))

                TelemetryRow(
                    label = "BAT",
                    value = String.format(
                        Locale.US,
                        "%d%% %s // %.1f°C",
                        state.telemetry.batteryPercent,
                        if (state.telemetry.isCharging) "CHG" else "DIS",
                        state.telemetry.batteryTempC
                    ),
                    ratio = state.telemetry.batteryPercent / 100f
                )
                Spacer(Modifier.height(10.dp))
                TelemetryRow(
                    label = "RAM",
                    value = "${state.telemetry.usedRamMb} / ${state.telemetry.totalRamMb} MB",
                    ratio = state.telemetry.ramRatio
                )
                Spacer(Modifier.height(10.dp))
                TelemetryRow(
                    label = "DISK",
                    value = String.format(
                        Locale.US,
                        "%.1f GB FREE / %.0f GB",
                        state.telemetry.freeStorageGb,
                        state.telemetry.totalStorageGb
                    ),
                    ratio = state.telemetry.storageUsedRatio
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "UPTIME",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                    Text(
                        text = state.telemetry.uptimeFormatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                }
            }

            KrnlChipButton(
                label = "OPEN KRNL CONFIGURATION [CFG]",
                onClick = {
                    Haptics.tick(context, haptics)
                    onOpenSettings()
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(colors.bg)
            .border(1.dp, if (highlight) colors.accent else colors.border, RoundedCornerShape(2.dp))
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = if (highlight) colors.accent else colors.textPrimary,
            maxLines = 1
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted
        )
    }
}

@Composable
private fun TelemetryRow(
    label: String,
    value: String,
    ratio: Float
) {
    val colors = LocalKrnlColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        Spacer(Modifier.height(5.dp))
        SegmentedBar(
            progress = ratio,
            segments = 24,
            height = 6.dp
        )
    }
}
