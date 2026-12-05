package com.krnl.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.components.HardwareDeckRow
import com.krnl.launcher.ui.components.MinimalAppTile
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * KRNL Home Screen — Nokia Lumia Live Tiles x Retro Nokia Hardware x Omarchy Minimalism:
 * - Zero redundant clock/battery (already in Android status bar)
 * - Inverted Date badge + live Omarchy-style Network Speed (↓ / ↑)
 * - Sharp 2-Square Live Tile Deck: Retro Vinyl Record Player (with animated tonearm) + Digital Wellbeing
 * - Sharp 4x2 Metro/Retro essential app tiles
 * - Classic Nokia softkey bottom bar (SETTINGS / APPS)
 */
@Composable
fun HomeScreen(
    state: LauncherUiState,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenWellbeingDeck: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onTapDate: () -> Unit,
    onStartQuickFocus: () -> Unit,
    onStopFocus: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = state.settings.hapticsEnabled

    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000L)
        }
    }

    val dateBadgeText = remember(today) {
        today.format(DateTimeFormatter.ofPattern("EEE MMM dd", Locale.US)).uppercase(Locale.US)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount -> totalDrag += dragAmount },
                    onDragEnd = {
                        if (totalDrag < -80f) {
                            Haptics.tick(context, haptics)
                            onOpenDrawer()
                        }
                    }
                )
            }
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        // Top Retro Bar: Inverted Date Pill + Live Omarchy Network Speed (No redundant clock/battery)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .background(colors.accent)
                    .clickable {
                        Haptics.tick(context, haptics)
                        onTapDate()
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = dateBadgeText,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent
                )
            }

            if (state.settings.showNetworkSpeed) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "↓ ${state.telemetry.formattedDownSpeed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "↑ ${state.telemetry.formattedUpSpeed}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(colors.borderStrong)
        )

        Spacer(Modifier.height(16.dp))

        // Sharp Lumia-style 2-Square Live Tile Deck (Retro Record Player + Digital Wellbeing)
        HardwareDeckRow(
            media = state.media,
            focus = state.focusSession,
            wellbeing = state.wellbeing,
            resistedToday = state.settings.resistedToday,
            hapticsEnabled = haptics,
            onMediaPrev = onMediaPrev,
            onMediaPlayPause = onMediaPlayPause,
            onMediaNext = onMediaNext,
            onMediaOpenPlayer = onMediaOpenPlayer,
            onStartQuickFocus = onStartQuickFocus,
            onStopFocus = onStopFocus,
            onGrantUsageAccess = onGrantUsageAccess,
            onOpenWellbeingDetails = onOpenWellbeingDeck
        )

        Spacer(Modifier.weight(1f))

        // 4x2 Sharp Retro / Lumia Essential App Tiles
        if (state.pinnedApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Swipe up or tap APPS -> long-press to pin essentials.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            }
        } else {
            val rows = state.pinnedApps.take(8).chunked(4)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                rows.forEach { rowApps ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowApps.forEach { app ->
                            MinimalAppTile(
                                app = app,
                                displayName = app.displayLabel(state.settings.aliases),
                                isGuarded = state.settings.guardedKeys.contains(app.key),
                                onClick = {
                                    Haptics.click(context, haptics)
                                    onLaunchApp(app)
                                },
                                onLongClick = {
                                    Haptics.heavy(context, haptics)
                                    onLongPressApp(app)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(4 - rowApps.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        // Classic Retro Nokia Softkey Bar (SETTINGS on left, APPS on right)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.border)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SoftkeyAction(
                label = "SETTINGS",
                accentBar = false,
                onClick = {
                    Haptics.tick(context, haptics)
                    onOpenSettings()
                }
            )
            SoftkeyAction(
                label = "APPS",
                accentBar = true,
                onClick = {
                    Haptics.tick(context, haptics)
                    onOpenDrawer()
                }
            )
        }
    }
}

@Composable
private fun SoftkeyAction(
    label: String,
    accentBar: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalKrnlColors.current
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = if (accentBar) Alignment.End else Alignment.Start
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (accentBar) colors.accent else colors.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(2.5.dp)
                .background(if (accentBar) colors.accent else colors.textPrimary)
        )
    }
}
