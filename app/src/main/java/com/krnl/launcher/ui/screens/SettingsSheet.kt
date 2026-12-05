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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import com.krnl.launcher.data.model.WallpaperPreset
import com.krnl.launcher.ui.components.KrnlChipButton
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.ui.theme.paletteFor
import com.krnl.launcher.util.Haptics

@Composable
fun SettingsOverlay(
    settings: KrnlSettings,
    hasAudioPermission: Boolean,
    onClose: () -> Unit,
    onSetDefaultLauncher: () -> Unit,
    onEnableAudioDeck: () -> Unit,
    onSelectTheme: (KrnlThemeId) -> Unit,
    onSelectWallpaperPreset: (WallpaperPreset) -> Unit,
    onPickCustomWallpaper: () -> Unit,
    onOpenWallhaven: () -> Unit,
    onWallpaperScrimChange: (Float) -> Unit,
    onToggleCrt: (Boolean) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleAutoLaunch: (Boolean) -> Unit,
    onToggleSeconds: (Boolean) -> Unit,
    onToggle24Hour: (Boolean) -> Unit,
    onToggleIndexNumbers: (Boolean) -> Unit,
    onSetGuardDelay: (Int) -> Unit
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
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "// CFG.00  KRNL SETTINGS",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent
            )
            KrnlChipButton(
                label = "DONE [×]",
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
            // Core Setup Actions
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
                    label = if (hasAudioPermission) {
                        "NOW PLAYING AUDIO DECK [ACTIVE]"
                    } else {
                        "ENABLE NOW PLAYING AUDIO DECK"
                    },
                    highlighted = !hasAudioPermission,
                    onClick = {
                        Haptics.click(context, haptics)
                        onEnableAudioDeck()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Anime Wallpaper & Backdrop Studio
            SectionHeader(tag = "WALLPAPER", title = "ANIME BACKDROPS")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WallpaperPreset.entries.forEach { preset ->
                    val selected = settings.wallpaperPreset == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.border,
                                shape = RoundedCornerShape(3.dp)
                            )
                            .clickable {
                                Haptics.click(context, haptics)
                                if (preset == WallpaperPreset.CUSTOM && settings.customWallpaperUri.isBlank()) {
                                    onPickCustomWallpaper()
                                } else {
                                    onSelectWallpaperPreset(preset)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) colors.accent else colors.textPrimary
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted
                            )
                        }
                        if (selected) {
                            Text(
                                text = "[ON]",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KrnlChipButton(
                        label = "PICK FROM GALLERY",
                        highlighted = true,
                        onClick = {
                            Haptics.click(context, haptics)
                            onPickCustomWallpaper()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    KrnlChipButton(
                        label = "WALLHAVEN ANIME ↗",
                        onClick = {
                            Haptics.tick(context, haptics)
                            onOpenWallhaven()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (settings.wallpaperPreset != WallpaperPreset.NONE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface)
                            .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "HUD DIMMER / LEGIBILITY",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${(settings.wallpaperScrimAlpha * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                        }
                        Slider(
                            value = settings.wallpaperScrimAlpha,
                            onValueChange = onWallpaperScrimChange,
                            valueRange = 0.25f..0.90f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.borderStrong
                            )
                        )
                    }
                }
            }

            // Theme Picker (10 Legendary Linux/Cyberdeck Palettes)
            SectionHeader(tag = "VISUAL", title = "COLOR PALETTES (${KrnlThemeId.entries.size})")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KrnlThemeId.entries.forEach { theme ->
                    val preview = paletteFor(theme)
                    val selected = settings.themeId == theme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.surface)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.border,
                                shape = RoundedCornerShape(3.dp)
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
                                .border(1.dp, preview.borderStrong, RoundedCornerShape(2.dp))
                                .background(preview.bg, RoundedCornerShape(2.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(Modifier.size(12.dp).background(preview.accent))
                            Box(Modifier.size(12.dp).background(preview.textPrimary))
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
                                text = "[ON]",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            // Display & Atmosphere
            SectionHeader(tag = "DISPLAY", title = "ATMOSPHERE & CLOCK")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingToggleRow(
                    title = "CRT SCANLINES",
                    subtitle = "Ultra-subtle retro display filter",
                    checked = settings.crtScanlines,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleCrt(!settings.crtScanlines)
                    }
                )
                SettingToggleRow(
                    title = "ARCHITECTURAL DOT GRID",
                    subtitle = "Subtle cyberdeck coordinate backdrop",
                    checked = settings.showGridOverlay,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleGrid(!settings.showGridOverlay)
                    }
                )
                SettingToggleRow(
                    title = "PIN INDEX NUMBERS",
                    subtitle = "Show 01..08 prefixes on pinned dock",
                    checked = settings.showIndexNumbers,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleIndexNumbers(!settings.showIndexNumbers)
                    }
                )
                SettingToggleRow(
                    title = "24-HOUR CLOCK",
                    subtitle = "ISO 24h time vs 12h AM/PM",
                    checked = settings.use24Hour,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggle24Hour(!settings.use24Hour)
                    }
                )
                SettingToggleRow(
                    title = "SHOW SECONDS",
                    subtitle = "Display live :SS precision clock",
                    checked = settings.showSeconds,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleSeconds(!settings.showSeconds)
                    }
                )
            }

            // Behavior & Distraction Shield
            SectionHeader(tag = "SHIELD", title = "INTERACTION & FOCUS")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingToggleRow(
                    title = "AUTO-LAUNCH SINGLE MATCH",
                    subtitle = "Open immediately when 1 app matches search",
                    checked = settings.autoLaunchSingleMatch,
                    onToggle = {
                        Haptics.tick(context, haptics)
                        onToggleAutoLaunch(!settings.autoLaunchSingleMatch)
                    }
                )
                SettingToggleRow(
                    title = "TACTILE HAPTICS",
                    subtitle = "Crisp mechanical tick on interactions",
                    checked = settings.hapticsEnabled,
                    onToggle = {
                        Haptics.tick(context, !settings.hapticsEnabled)
                        onToggleHaptics(!settings.hapticsEnabled)
                    }
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(colors.surface)
                        .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = "MINDFUL PAUSE DURATION",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Countdown before launching guarded apps",
                        style = MaterialTheme.typography.labelSmall,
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

            // Privacy Guarantee Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surface)
                    .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "// PRIVACY MANIFEST",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "KRNL requests ZERO network permissions. No telemetry, no cloud sync, no ads. Everything stays on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            Spacer(Modifier.height(16.dp))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surface)
            .border(1.dp, if (checked) colors.borderStrong else colors.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = if (checked) "[ ON ]" else "[OFF]",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (checked) colors.accent else colors.textMuted
        )
    }
}
