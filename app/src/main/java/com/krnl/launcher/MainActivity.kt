package com.krnl.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krnl.launcher.ui.LauncherNavEvent
import com.krnl.launcher.ui.LauncherViewModel
import com.krnl.launcher.ui.components.AppActionOverlay
import com.krnl.launcher.ui.components.GuardedPauseOverlay
import com.krnl.launcher.ui.screens.AppDrawerScreen
import com.krnl.launcher.ui.screens.HomeScreen
import com.krnl.launcher.ui.screens.SettingsOverlay
import com.krnl.launcher.ui.screens.SystemDeckScreen
import com.krnl.launcher.ui.theme.KrnlText
import com.krnl.launcher.ui.theme.KrnlTheme
import com.krnl.launcher.ui.theme.KrnlType
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.ui.theme.paletteFor
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            viewModel.onHomePressed()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val scratchpad by viewModel.scratchpadDraft.collectAsStateWithLifecycle()
            val palette = paletteFor(state.settings.themeId)

            LaunchedEffect(palette.isLight) {
                enableEdgeToEdge(
                    statusBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    }
                )
            }

            KrnlTheme(themeId = state.settings.themeId) {
                KrnlLauncherRoot(
                    viewModel = viewModel,
                    scratchpad = scratchpad
                )
            }
        }
    }
}

@Composable
private fun KrnlLauncherRoot(
    viewModel: LauncherViewModel,
    scratchpad: String
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val drawer by viewModel.drawerState.collectAsStateWithLifecycle()
    val colors = LocalKrnlColors.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showDrawer by remember { mutableStateOf(false) }
    var drawerFocusSearch by remember { mutableStateOf(false) }
    var pickSlot by remember { mutableStateOf<Int?>(null) }
    var showWellbeingDeck by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isResumed by remember { mutableStateOf(true) }

    LaunchedEffect(showDrawer) {
        viewModel.setDrawerOpen(showDrawer)
    }

    LaunchedEffect(showWellbeingDeck) {
        if (showWellbeingDeck) viewModel.refreshTelemetry(includeSystemStats = true)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    viewModel.refreshTelemetry(includeSystemStats = showWellbeingDeck)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    isResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val homeActive = isResumed && !showDrawer && !showSettings && !showWellbeingDeck

    LaunchedEffect(homeActive, state.settings.showNetworkSpeed) {
        if (homeActive && state.settings.showNetworkSpeed) {
            while (true) {
                delay(2_000L)
                viewModel.refreshNetworkSpeed()
            }
        }
    }

    LaunchedEffect(isResumed, showWellbeingDeck) {
        if (!isResumed) return@LaunchedEffect
        while (true) {
            delay(60_000L)
            viewModel.refreshTelemetry(includeSystemStats = showWellbeingDeck)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                LauncherNavEvent.OpenSystemDeck -> {
                    showDrawer = false
                    showSettings = false
                    showWellbeingDeck = true
                }
                LauncherNavEvent.CloseOverlays -> {
                    pickSlot = null
                    showDrawer = false
                    showWellbeingDeck = false
                    showSettings = false
                }
                LauncherNavEvent.OpenDrawer -> {
                    showWellbeingDeck = false
                    showSettings = false
                    showDrawer = true
                }
                LauncherNavEvent.OpenSettings -> {
                    showDrawer = false
                    showWellbeingDeck = false
                    showSettings = true
                }
                is LauncherNavEvent.Toast -> toastMessage = event.message
            }
        }
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(2_200L)
            toastMessage = null
        }
    }

    BackHandler {
        when {
            showSettings -> showSettings = false
            state.pendingGuardedApp != null -> viewModel.resistGuardedLaunch()
            state.selectedActionApp != null -> viewModel.dismissAppActions()
            drawer.query.isNotEmpty() -> viewModel.clearQuery()
            showDrawer -> {
                pickSlot = null
                showDrawer = false
            }
            showWellbeingDeck -> showWellbeingDeck = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        HomeScreen(
            state = state,
            netSpeedFlow = viewModel.netSpeed,
            onLaunchApp = viewModel::requestLaunch,
            onLongPressApp = viewModel::openAppActions,
            onOpenDrawer = {
                pickSlot = null
                drawerFocusSearch = false
                showDrawer = true
            },
            onOpenSearch = {
                pickSlot = null
                drawerFocusSearch = true
                showDrawer = true
            },
            onOpenWellbeingDeck = { showWellbeingDeck = true },
            onGrantUsageAccess = viewModel::openUsageAccessSettings,
            onGrantNotificationAccess = viewModel::openNotificationAccessSettings,
            onOpenSettings = { showSettings = true },
            onTapDate = viewModel::openCalendar,
            onMediaPrev = viewModel::mediaSkipPrevious,
            onMediaPlayPause = viewModel::mediaTogglePlayPause,
            onMediaNext = viewModel::mediaSkipNext,
            onMediaOpenPlayer = viewModel::mediaOpenPlayer,
            isVisible = homeActive,
            onPickSlot = { slot ->
                viewModel.clearQuery()
                pickSlot = slot
                drawerFocusSearch = true
                showDrawer = true
            }
        )

        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut()
        ) {
            val picking = pickSlot
            AppDrawerScreen(
                drawer = drawer,
                settings = state.settings,
                onClose = {
                    viewModel.clearQuery()
                    pickSlot = null
                    showDrawer = false
                },
                onQueryChange = if (picking != null) viewModel::setQueryOnly else viewModel::onQueryChange,
                onSubmitQuery = {
                    if (picking != null) {
                        drawer.filteredApps.firstOrNull()?.let { app ->
                            viewModel.setSlot(picking, app)
                            pickSlot = null
                            showDrawer = false
                        }
                    } else {
                        viewModel.submitQuery()
                    }
                },
                onClearQuery = viewModel::clearQuery,
                onToggleHiddenVault = viewModel::toggleHiddenVault,
                onLaunchApp = { app ->
                    if (picking != null) {
                        viewModel.setSlot(picking, app)
                        pickSlot = null
                    } else {
                        viewModel.requestLaunch(app)
                        viewModel.clearQuery()
                    }
                    showDrawer = false
                },
                onLongPressApp = { app -> if (picking == null) viewModel.openAppActions(app) },
                autoFocusSearch = drawerFocusSearch,
                pickingSlot = picking
            )
        }

        AnimatedVisibility(
            visible = showWellbeingDeck,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SystemDeckScreen(
                state = state,
                scratchpad = scratchpad,
                onClose = { showWellbeingDeck = false },
                onScratchpadChange = viewModel::onScratchpadChange,
                onGrantUsageAccess = viewModel::openUsageAccessSettings,
                onEnableAudioDeck = viewModel::openNotificationAccessSettings,
                onOpenSettings = {
                    showWellbeingDeck = false
                    showSettings = true
                }
            )
        }

        val actionApp = state.selectedActionApp
        if (actionApp != null) {
            AppActionOverlay(
                app = actionApp,
                settings = state.settings,
                onDismiss = viewModel::dismissAppActions,
                onTogglePin = { viewModel.togglePin(actionApp) },
                onMovePin = { delta -> viewModel.movePin(actionApp, delta) },
                onReplace = { slot ->
                    viewModel.clearQuery()
                    pickSlot = slot
                    drawerFocusSearch = true
                    showDrawer = true
                },
                onToggleGuarded = { viewModel.toggleGuarded(actionApp) },
                onToggleHidden = { viewModel.toggleHidden(actionApp) },
                onSaveAlias = { alias -> viewModel.setAlias(actionApp, alias) },
                onOpenInfo = { viewModel.openAppInfo(actionApp) },
                onUninstall = { viewModel.requestUninstall(actionApp) }
            )
        }

        val guardedApp = state.pendingGuardedApp
        if (guardedApp != null) {
            GuardedPauseOverlay(
                app = guardedApp,
                displayName = guardedApp.displayLabel(state.settings.aliases),
                delaySeconds = state.settings.guardDelaySeconds,
                hapticsEnabled = state.settings.hapticsEnabled,
                onAbort = viewModel::resistGuardedLaunch,
                onProceed = viewModel::confirmGuardedLaunch
            )
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SettingsOverlay(
                settings = state.settings,
                hasAudioPermission = state.media.hasPermission,
                hasUsagePermission = state.wellbeing.hasPermission,
                onClose = { showSettings = false },
                onSetDefaultLauncher = viewModel::openDefaultHomeSettings,
                onEnableAudioDeck = viewModel::openNotificationAccessSettings,
                onEnableUsageAccess = viewModel::openUsageAccessSettings,
                onSelectTheme = viewModel::setTheme,
                onToggleNetworkSpeed = viewModel::setShowNetworkSpeed,
                onToggleHaptics = viewModel::setHaptics,
                onToggleAutoLaunch = viewModel::setAutoLaunchSingleMatch,
                onSetGuardDelay = viewModel::setGuardDelaySeconds,
                onSetBudget = viewModel::setDailyBudgetMinutes,
                onSetPlayerMode = viewModel::setPlayerMode
            )
        }

        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 78.dp)
        ) {
            val msg = toastMessage.orEmpty()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                KrnlText(text = msg, style = KrnlType.labelMedium, color = colors.accent)
            }
        }
    }
}
