package com.krnl.launcher.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.domain.StageState
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.components.DateTile
import com.krnl.launcher.ui.components.DeckMode
import com.krnl.launcher.ui.components.NetTile
import com.krnl.launcher.ui.components.PinTile
import com.krnl.launcher.ui.components.RailTile
import com.krnl.launcher.ui.components.SearchTile
import com.krnl.launcher.ui.components.UsualTile
import com.krnl.launcher.ui.components.VinylTile
import com.krnl.launcher.ui.components.WellbeingTile
import com.krnl.launcher.ui.components.spanWidth
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Gap = 8.dp
private val StatusH = 44.dp
private val RailH = 52.dp

@Composable
fun HomeScreen(
    state: LauncherUiState,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenWellbeingDeck: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onGrantNotificationAccess: () -> Unit,
    onOpenSettings: () -> Unit,
    onTapDate: () -> Unit,
    onMediaPrev: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = state.settings.hapticsEnabled
    val aliases = state.settings.aliases

    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000L)
        }
    }
    val dow = remember(today) { today.format(DateTimeFormatter.ofPattern("EEE", Locale.US)).uppercase(Locale.US) }
    val md = remember(today) { today.format(DateTimeFormatter.ofPattern("MMM dd", Locale.US)).uppercase(Locale.US) }

    val launch: (AppEntry) -> Unit = { app ->
        Haptics.click(context, haptics)
        onLaunchApp(app)
    }
    val longPress: (AppEntry) -> Unit = { app ->
        Haptics.heavy(context, haptics)
        onLongPressApp(app)
    }
    val openDrawer = {
        Haptics.tick(context, haptics)
        onOpenDrawer()
    }

    @Composable
    fun Pin(app: AppEntry?, accent: Boolean, mod: Modifier) {
        PinTile(
            app = app,
            displayName = app?.displayLabel(aliases).orEmpty(),
            accent = accent,
            guarded = app != null && state.settings.guardedKeys.contains(app.key),
            onClick = { app?.let(launch) },
            onLongClick = { app?.let(longPress) },
            onEmptyClick = openDrawer,
            modifier = mod
        )
    }

    BoxWithConstraints(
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
            .padding(Gap)
    ) {
        val w = maxWidth
        val h = maxHeight
        val colW = (w - Gap * 5) / 6
        val stageW = spanWidth(colW, Gap, 4)
        val flexible = h - StatusH - RailH - Gap * 5
        val stageH = minOf(stageW, flexible * 0.42f)
        val rest = flexible - stageH
        val wellH = clampDp(rest * 0.52f, 150.dp, 240.dp)
        val appRowH = (rest - wellH) / 2

        Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
            Row(modifier = Modifier.height(StatusH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                if (state.settings.showNetworkSpeed) {
                    DateTile(dow, md, onClick = onTapDate, modifier = Modifier.width(spanWidth(colW, Gap, 3)).fillMaxHeight())
                    NetTile(
                        down = state.telemetry.compactDown,
                        up = state.telemetry.compactUp,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                } else {
                    DateTile(dow, md, onClick = onTapDate, modifier = Modifier.fillMaxSize())
                }
            }

            Row(modifier = Modifier.height(stageH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                AnimatedContent(
                    targetState = state.stage == StageState.APPS,
                    transitionSpec = {
                        (fadeIn(tween(280)) + slideInVertically(tween(320)) { it / 8 }) togetherWith fadeOut(tween(180))
                    },
                    modifier = Modifier.size(stageW, stageH),
                    label = "stage"
                ) { showApps ->
                    if (showApps) {
                        val quad = state.stagePins
                        val cellW = (stageW - Gap) / 2
                        val cellH = (stageH - Gap) / 2
                        Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                            for (row in 0 until 2) {
                                Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                                    for (col in 0 until 2) {
                                        Pin(quad[row * 2 + col], false, Modifier.size(cellW, cellH))
                                    }
                                }
                            }
                        }
                    } else {
                        val media = state.media
                        val mode = when {
                            state.stage == StageState.PLAYING -> DeckMode.PLAYING
                            media.hasActiveSession -> DeckMode.PAUSED_SESSION
                            !media.hasPermission && state.settings.playerMode == PlayerMode.ALWAYS && state.settings.lastMediaAtMs == 0L -> DeckMode.NEEDS_ACCESS
                            else -> DeckMode.PAUSED_MEMORY
                        }
                        VinylTile(
                            mode = mode,
                            title = state.nowPlayingTitle,
                            artist = state.nowPlayingArtist,
                            onOpenPlayer = {
                                Haptics.tick(context, haptics)
                                if (mode == DeckMode.NEEDS_ACCESS) onGrantNotificationAccess() else onMediaOpenPlayer()
                            },
                            onPrev = {
                                Haptics.tick(context, haptics)
                                onMediaPrev()
                            },
                            onCenter = {
                                Haptics.click(context, haptics)
                                if (mode == DeckMode.NEEDS_ACCESS) onGrantNotificationAccess() else onMediaPlayPause()
                            },
                            onNext = {
                                Haptics.tick(context, haptics)
                                onMediaNext()
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap)) {
                    Pin(state.primaryPins[0], false, Modifier.weight(1f).fillMaxWidth())
                    Pin(state.primaryPins[1], true, Modifier.weight(1f).fillMaxWidth())
                }
            }

            WellbeingTile(
                wellbeing = state.wellbeing,
                budgetMinutes = state.settings.dailyBudgetMinutes,
                resistedToday = state.settings.resistedToday,
                onOpen = {
                    Haptics.tick(context, haptics)
                    onOpenWellbeingDeck()
                },
                onGrant = onGrantUsageAccess,
                modifier = Modifier.fillMaxWidth().height(wellH)
            )

            val two = spanWidth(colW, Gap, 2)
            Row(modifier = Modifier.height(appRowH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Pin(state.primaryPins[2], false, Modifier.width(two).fillMaxHeight())
                Pin(state.primaryPins[3], false, Modifier.width(two).fillMaxHeight())
                Pin(state.primaryPins[4], false, Modifier.weight(1f).fillMaxHeight())
            }

            Row(modifier = Modifier.height(appRowH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                UsualTile(
                    apps = state.usualApps,
                    labelFor = { it.displayLabel(aliases) },
                    hour = state.wellbeing.currentHour,
                    hasPermission = state.wellbeing.hasPermission,
                    onLaunch = launch,
                    onLongPress = longPress,
                    onGrant = onGrantUsageAccess,
                    modifier = Modifier.width(spanWidth(colW, Gap, 4)).fillMaxHeight()
                )
                Pin(state.primaryPins[5], false, Modifier.weight(1f).fillMaxHeight())
            }

            Row(modifier = Modifier.height(RailH).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                SearchTile(modifier = Modifier.width(spanWidth(colW, Gap, 3)).fillMaxHeight()) {
                    Haptics.tick(context, haptics)
                    onOpenSearch()
                }
                RailTile("APPS →", accent = true, modifier = Modifier.width(two).fillMaxHeight(), onClick = openDrawer)
                RailTile("CFG", accent = false, modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Haptics.tick(context, haptics)
                    onOpenSettings()
                }
            }
        }
    }
}

private fun clampDp(v: Dp, lo: Dp, hi: Dp): Dp = if (v < lo) lo else if (v > hi) hi else v
