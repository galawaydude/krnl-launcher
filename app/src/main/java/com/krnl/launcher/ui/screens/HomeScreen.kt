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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.domain.StageState
import com.krnl.launcher.ui.LauncherUiState
import com.krnl.launcher.ui.NetSpeedState
import com.krnl.launcher.ui.components.DateTile
import com.krnl.launcher.ui.components.DeckMode
import com.krnl.launcher.ui.components.NetTile
import com.krnl.launcher.ui.components.PinTile
import com.krnl.launcher.ui.components.RailTile
import com.krnl.launcher.ui.components.SearchTile
import com.krnl.launcher.ui.components.VinylTile
import com.krnl.launcher.ui.components.WellbeingTile
import com.krnl.launcher.ui.components.spanWidth
import com.krnl.launcher.util.Haptics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Gap = 8.dp
private val StatusH = 44.dp
private val RailH = 52.dp

@Composable
fun HomeScreen(
    state: LauncherUiState,
    netSpeedFlow: StateFlow<NetSpeedState>,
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
    isVisible: Boolean,
    onPickSlot: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = state.settings.hapticsEnabled
    val aliases = state.settings.aliases

    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(isVisible) {
        if (!isVisible) return@LaunchedEffect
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
    fun Pin(index: Int, accent: Boolean, mod: Modifier) {
        val app = state.pinSlots[index]
        PinTile(
            app = app,
            displayName = app?.displayLabel(aliases).orEmpty(),
            accent = accent,
            guarded = app != null && state.settings.guardedKeys.contains(app.key),
            onClick = { app?.let(launch) },
            onLongClick = { app?.let(longPress) },
            onEmptyClick = {
                Haptics.tick(context, haptics)
                onPickSlot(index)
            },
            modifier = mod
        )
    }

    val baseDensity = LocalDensity.current
    val cappedDensity = remember(baseDensity) {
        Density(baseDensity.density, baseDensity.fontScale.coerceAtMost(MAX_FONT_SCALE))
    }

    CompositionLocalProvider(LocalDensity provides cappedDensity) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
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
                },
            contentAlignment = Alignment.TopCenter
        ) {
            val w = (minOf(maxWidth, MAX_CONTENT_WIDTH) - Gap * 2).coerceAtLeast(120.dp)
            val layout = HomeLayout.solve(width = w, height = (maxHeight - Gap * 2).coerceAtLeast(120.dp))
            val colW = layout.colW
            val stageW = spanWidth(colW, Gap, 4)
            val stageH = layout.stageH
            val wellH = layout.wellH
            val appRowH = layout.appRowH
            val scroll = rememberScrollState()

            Column(
                modifier = Modifier
                    .width(w + Gap * 2)
                    .then(if (layout.scrolls) Modifier.verticalScroll(scroll) else Modifier)
                    .padding(Gap),
                verticalArrangement = Arrangement.spacedBy(Gap)
            ) {
                Row(modifier = Modifier.height(StatusH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                    if (state.settings.showNetworkSpeed) {
                        DateTile(dow, md, onClick = onTapDate, modifier = Modifier.width(spanWidth(colW, Gap, 3)).fillMaxHeight())
                        LiveNetTile(netSpeedFlow, Modifier.weight(1f).fillMaxHeight())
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
                            val cellW = (stageW - Gap) / 2
                            val cellH = (stageH - Gap) / 2
                            Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                                for (row in 0 until 2) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(Gap)) {
                                        for (col in 0 until 2) {
                                            Pin(KrnlSettings.PRIMARY_PINS + row * 2 + col, false, Modifier.size(cellW, cellH))
                                        }
                                    }
                                }
                            }
                        } else {
                            val media = state.media
                            val mode = when {
                                state.stage == StageState.PLAYING -> DeckMode.PLAYING
                                media.hasActiveSession -> DeckMode.PAUSED_SESSION
                                !media.hasPermission && state.settings.lastMediaAtMs == 0L -> DeckMode.NEEDS_ACCESS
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
                                animate = isVisible,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Gap)) {
                        Pin(0, false, Modifier.weight(1f).fillMaxWidth())
                        Pin(1, true, Modifier.weight(1f).fillMaxWidth())
                    }
                }

                WellbeingTile(
                    wellbeing = state.wellbeing,
                    budgetMinutes = state.settings.dailyBudgetMinutes,
                    onOpen = {
                        Haptics.tick(context, haptics)
                        onOpenWellbeingDeck()
                    },
                    onGrant = onGrantUsageAccess,
                    modifier = Modifier.fillMaxWidth().height(wellH)
                )

                val two = spanWidth(colW, Gap, 2)
                for (row in 0 until 2) {
                    Row(modifier = Modifier.height(appRowH), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        val base = 2 + row * 3
                        Pin(base, false, Modifier.width(two).fillMaxHeight())
                        Pin(base + 1, false, Modifier.width(two).fillMaxHeight())
                        Pin(base + 2, false, Modifier.weight(1f).fillMaxHeight())
                    }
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
}

@Composable
private fun LiveNetTile(netSpeedFlow: StateFlow<NetSpeedState>, modifier: Modifier) {
    val speed by netSpeedFlow.collectAsStateWithLifecycle()
    NetTile(down = speed.down, up = speed.up, modifier = modifier)
}

private const val MAX_FONT_SCALE = 1.3f
private val MAX_CONTENT_WIDTH = 520.dp

internal data class HomeLayout(
    val colW: Dp,
    val stageH: Dp,
    val wellH: Dp,
    val appRowH: Dp,
    val scrolls: Boolean
) {
    companion object {
        private val MinAppRow = 76.dp
        private val MinWell = 132.dp
        private val MinStage = 168.dp
        private val MaxWell = 248.dp

        fun solve(width: Dp, height: Dp): HomeLayout {
            val colW = ((width - Gap * 5) / 6).coerceAtLeast(1.dp)
            val stageW = spanWidth(colW, Gap, 4)
            val flexible = height - StatusH - RailH - Gap * 5
            val minNeeded = MinStage + MinWell + MinAppRow * 2
            if (flexible < minNeeded) {
                return HomeLayout(colW, minOf(stageW, 220.dp).coerceAtLeast(MinStage), 196.dp, 96.dp, scrolls = true)
            }
            var stageH = minOf(stageW, flexible * 0.42f).coerceAtLeast(MinStage)
            var rest = flexible - stageH
            var wellH = (rest * 0.52f).coerceIn(MinWell, MaxWell)
            var appRowH = (rest - wellH) / 2
            if (appRowH < MinAppRow) {
                wellH = (rest - MinAppRow * 2).coerceAtLeast(MinWell)
                appRowH = (rest - wellH) / 2
            }
            if (appRowH < MinAppRow) {
                stageH = (flexible - MinWell - MinAppRow * 2).coerceAtLeast(MinStage)
                rest = flexible - stageH
                wellH = MinWell
                appRowH = (rest - wellH) / 2
            }
            if (appRowH > 132.dp) {
                val extra = (appRowH - 132.dp) * 2
                appRowH = 132.dp
                wellH = minOf(wellH + extra, MaxWell + 40.dp)
            }
            return HomeLayout(colW, stageH, wellH, appRowH, scrolls = false)
        }
    }
}
