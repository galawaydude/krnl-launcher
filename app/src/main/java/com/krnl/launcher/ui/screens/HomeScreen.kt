package com.krnl.launcher.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.components.NowPlayingDeck
import com.krnl.launcher.ui.components.SectionHeader
import com.krnl.launcher.ui.components.SegmentedBar
import com.krnl.launcher.ui.components.WellbeingWindow
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Single unified, distraction-free Home Screen (no multi-page clutter):
 * - Top tiling-WM status strip
 * - Hero monospace clock & date
 * - Integrated Digital Wellbeing Window (screen time + top app-wise breakdown)
 * - Auto-appearing Now Playing Audio Deck & Focus Lock banner
 * - Curated Essential Apps (max 6; everything else lives in the slide-up App Launcher)
 * - Bottom Command Prompt bar (`> `) & swipe-up gesture for instant App Launcher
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
    onTapClock: () -> Unit,
    onTapDate: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val haptics = state.settings.hapticsEnabled

    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(state.settings.showSeconds) {
        while (true) {
            now = LocalDateTime.now()
            delay(if (state.settings.showSeconds) 1_000L else 15_000L)
        }
    }

    val timePattern = remember(state.settings.use24Hour, state.settings.showSeconds) {
        when {
            state.settings.use24Hour && state.settings.showSeconds -> "HH:mm:ss"
            state.settings.use24Hour -> "HH:mm"
            state.settings.showSeconds -> "hh:mm:ss a"
            else -> "hh:mm a"
        }
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd // EEE", Locale.US) }
    val timeText = remember(now, timePattern) {
        now.format(DateTimeFormatter.ofPattern(timePattern, Locale.US))
    }
    val dateText = remember(now) { now.format(dateFormatter).uppercase(Locale.US) }

    val cursorTransition = rememberInfiniteTransition(label = "cursor")
    val cursorAlpha by cursorTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlpha"
    )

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
                        if (totalDrag < -85f) {
                            Haptics.tick(context, haptics)
                            onOpenDrawer()
                        }
                    }
                )
            }
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Top Tiling-WM Status Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(3.dp))
                .background(colors.surface.copy(alpha = 0.86f), RoundedCornerShape(3.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable {
                    Haptics.tick(context, haptics)
                    onOpenWellbeingDeck()
                }
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(colors.accent, RoundedCornerShape(1.dp))
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = "KRNL // TTY0",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val batSuffix = if (state.telemetry.isCharging) "+" else ""
                Text(
                    text = "BAT ${state.telemetry.batteryPercent}%$batSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.telemetry.batteryPercent <= 15 && !state.telemetry.isCharging) {
                        colors.danger
                    } else {
                        colors.textSecondary
                    }
                )
                Text(
                    text = if (state.focusSession.isActive) "[${state.focusSession.formattedRemaining}]" else "[FOCUS]",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (state.focusSession.isActive) colors.accent else colors.textSecondary,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onOpenWellbeingDeck()
                    }
                )
                Text(
                    text = "[CFG]",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.accent,
                    modifier = Modifier.clickable {
                        Haptics.tick(context, haptics)
                        onOpenSettings()
                    }
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        // Hero Monospace Clock & Date
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge,
                color = colors.textPrimary,
                maxLines = 1,
                modifier = Modifier.clickable {
                    Haptics.tick(context, haptics)
                    onTapClock()
                }
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = dateText,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                modifier = Modifier.clickable {
                    Haptics.tick(context, haptics)
                    onTapDate()
                }
            )
        }

        Spacer(Modifier.height(14.dp))

        // Dedicated Digital Wellbeing Window (Screen Time + App-wise usage right on Home)
        WellbeingWindow(
            wellbeing = state.wellbeing,
            resistedToday = state.settings.resistedToday,
            hapticsEnabled = haptics,
            onGrantPermission = onGrantUsageAccess,
            onOpenDetails = onOpenWellbeingDeck
        )

        // Dynamic Now Playing Audio Deck (auto-appears ONLY when music/media is active)
        AnimatedVisibility(
            visible = state.media.hasActiveSession,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column {
                Spacer(Modifier.height(10.dp))
                NowPlayingDeck(
                    media = state.media,
                    hapticsEnabled = haptics,
                    onPrev = onMediaPrev,
                    onPlayPause = onMediaPlayPause,
                    onNext = onMediaNext,
                    onOpenPlayer = onMediaOpenPlayer
                )
            }
        }

        // Active Focus Banner (auto-appears when deep work timer is running)
        if (state.focusSession.isActive) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.accentDim)
                    .border(1.dp, colors.accent, RoundedCornerShape(3.dp))
                    .clickable {
                        Haptics.tick(context, haptics)
                        onOpenWellbeingDeck()
                    }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● DEEP FOCUS LOCKED",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.accent
                    )
                    Text(
                        text = state.focusSession.formattedRemaining,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                }
                Spacer(Modifier.height(6.dp))
                SegmentedBar(
                    progress = state.focusSession.progress,
                    segments = 24,
                    height = 4.dp,
                    activeColor = colors.accent,
                    inactiveColor = colors.borderStrong
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        SectionHeader(
            tag = "ESSENTIALS",
            title = "PINNED",
            trailing = "${state.pinnedApps.size}/6",
            activeLed = true
        )

        Spacer(Modifier.height(6.dp))

        // Curated Essential Apps (strictly essentials on Home; everything else inside App Launcher)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            if (state.pinnedApps.isEmpty()) {
                Text(
                    text = "No essential apps pinned.\nSwipe up -> long-press any app to pin.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    state.pinnedApps.forEachIndexed { index, app ->
                        PinnedAppRow(
                            index = index + 1,
                            app = app,
                            displayName = app.displayLabel(state.settings.aliases),
                            showIndex = state.settings.showIndexNumbers,
                            isGuarded = state.settings.guardedKeys.contains(app.key),
                            onClick = {
                                Haptics.click(context, haptics)
                                onLaunchApp(app)
                            },
                            onLongClick = {
                                Haptics.heavy(context, haptics)
                                onLongPressApp(app)
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Bottom Docked Command Prompt & App Launcher Trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(colors.surfaceElevated.copy(alpha = 0.92f))
                .border(1.dp, colors.borderStrong, RoundedCornerShape(3.dp))
                .clickable {
                    Haptics.tick(context, haptics)
                    onOpenDrawer()
                }
                .padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ">",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.accent
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = "apps, =calc, or >cmd  [↑]",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textMuted,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .height(16.dp)
                    .alpha(cursorAlpha)
                    .background(colors.accent)
            )
        }
    }
}

@Composable
private fun PinnedAppRow(
    index: Int,
    app: AppEntry,
    displayName: String,
    showIndex: Boolean,
    isGuarded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val colors = LocalKrnlColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showIndex) {
            Text(
                text = String.format(Locale.US, "%02d", index),
                style = MaterialTheme.typography.labelMedium,
                color = colors.accent,
                modifier = Modifier.width(28.dp)
            )
        }
        Text(
            text = displayName.uppercase(Locale.US),
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (app.isWorkProfile) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "[WRK]",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        if (isGuarded) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "[GRD]",
                style = MaterialTheme.typography.labelSmall,
                color = colors.accent
            )
        }
    }
}
