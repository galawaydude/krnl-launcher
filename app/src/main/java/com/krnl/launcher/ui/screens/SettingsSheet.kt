package com.krnl.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.ui.components.KrnlChipButton
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.ui.theme.paletteFor
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.util.Haptics

@Composable
fun SettingsOverlay(
    settings: KrnlSettings,
    hasAudioPermission: Boolean,
    hasUsagePermission: Boolean,
    onClose: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onEnableAudioDeck: () -> Unit,
    onEnableUsageAccess: () -> Unit,
    onSelectTheme: (KrnlThemeId) -> Unit,
    onToggleNetworkSpeed: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAutoLaunch: (Boolean) -> Unit,
    onSetGuardDelay: (Int) -> Unit,
    onSetBudget: (Int) -> Unit,
    onSetPlayerMode: (PlayerMode) -> Unit
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = settings.hapticsEnabled
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            KrnlChipButton(
                label = "DONE",
                onClick = {
                    Haptics.tick(context, haptics)
                    onClose()
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KrnlChipButton(
                    label = "SET KRNL AS DEFAULT HOME LAUNCHER",
                    highlighted = true,
                    onClick = {
                        Haptics.click(context, haptics)
                        onSetDefaultLauncher()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                KrnlChipButton(
                    label = if (hasUsagePermission) "SCREEN TIME · ACTIVE" else "ENABLE SCREEN TIME (USAGE ACCESS)",
                    highlighted = !hasUsagePermission,
                    onClick = {
                        Haptics.click(context, haptics)
                        onEnableUsageAccess()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                KrnlChipButton(
                    label = if (hasAudioPermission) "PLAYER TILE · ACTIVE" else "ENABLE PLAYER TILE (NOTIFICATION ACCESS)",
                    highlighted = !hasAudioPermission,
                    onClick = {
                        Haptics.click(context, haptics)
                        onEnableAudioDeck()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            SectionHeader(tag = "COLORWAYS", title = "${KrnlThemeId.entries.size} MATTE FINISHES")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KrnlThemeId.entries.forEach { theme ->
                    val preview = paletteFor(theme)
                    val selected = settings.themeId == theme
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(colors.surface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.border,
                                shape = shape
                            )
                            .clickable {
                                Haptics.click(context, haptics)
                                onSelectTheme(theme)
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, preview.borderStrong, RoundedCornerShape(8.dp))
                                .background(preview.bg)
                                .padding(5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(preview.accent))
                            Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(preview.textPrimary))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) colors.accent else colors.textPrimary
                            )
                            Text(
                                text = theme.tagline,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        if (selected) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            SectionHeader(tag = "BEHAVIOR", title = "INTERACTION & SHIELD")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingToggleRow(
                    title = "Live Network Speed",
                    subtitle = "Show ↓ / ↑ transfer rate in top header",
                    checked = settings.showNetworkSpeed,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleNetworkSpeed(!settings.showNetworkSpeed)
                    }
                )
                SettingToggleRow(
                    title = "Auto-Launch Single Match",
                    subtitle = "Open immediately when 1 app matches search",
                    checked = settings.autoLaunchSingleMatch,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleAutoLaunch(!settings.autoLaunchSingleMatch)
                    }
                )
                SettingToggleRow(
                    title = "Tactile Haptics",
                    subtitle = "Subtle mechanical feedback on taps",
                    checked = settings.hapticsEnabled,
                    onToggle = {
                        Haptics.tick(context, !settings.hapticsEnabled)
                        onToggleHaptics(!settings.hapticsEnabled)
                    }
                )

                val cardShape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surface)
                        .border(1.dp, colors.border, cardShape)
                        .padding(14.dp)
                ) {
                    Text(
                        text = "Mindful Pause Duration",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Countdown before opening apps you marked for Mindful Pause",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 5, 10, 15).forEach { sec ->
                            KrnlChipButton(
                                label = "${sec}S",
                                highlighted = settings.guardDelaySeconds == sec,
                                onClick = {
                                    Haptics.tick(context, haptics)
                                    onSetGuardDelay(sec)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            SectionHeader(tag = "HOME", title = "TILES")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceCard(
                    title = "Player Tile",
                    subtitle = "Auto shows the record while audio plays or was paused in the last 12h, otherwise four app tiles",
                    options = PlayerMode.entries.map { it.label },
                    selectedIndex = settings.playerMode.ordinal,
                    onSelect = { i ->
                        Haptics.tick(context, haptics)
                        onSetPlayerMode(PlayerMode.entries[i])
                    }
                )
                val budgets = listOf(60, 120, 180, 240, 360)
                ChoiceCard(
                    title = "Daily Screen Time Budget",
                    subtitle = "Drives the 12-block meter on the screen time tile",
                    options = budgets.map { "${it / 60}H" },
                    selectedIndex = budgets.indexOf(settings.dailyBudgetMinutes),
                    onSelect = { i ->
                        Haptics.tick(context, haptics)
                        onSetBudget(budgets[i])
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "100% OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "KRNL requests zero network permissions. No telemetry, no cloud sync, no ads. All wellbeing & usage data stays strictly on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    subtitle: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalKrnlColors.current
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(14.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Spacer(Modifier.height(3.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textMuted)
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, label ->
                KrnlChipButton(
                    label = label,
                    highlighted = i == selectedIndex,
                    onClick = { onSelect(i) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    val colors = LocalKrnlColors.current
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, if (checked) colors.borderStrong else colors.border, shape)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (checked) "ON" else "OFF",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (checked) colors.accent else colors.textMuted
        )
    }
}
