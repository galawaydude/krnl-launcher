package com.krnl.launcher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.krnl.launcher.ui.LauncherNavEvent
import com.krnl.launcher.ui.LauncherViewModel
import com.krnl.launcher.ui.components.AppActionOverlay
import com.krnl.launcher.ui.components.GuardedPauseOverlay
import com.krnl.launcher.ui.components.RetroAtmosphereLayer
import com.krnl.launcher.ui.components.WallpaperBackdrop
import com.krnl.launcher.ui.screens.AppDrawerScreen
import com.krnl.launcher.ui.screens.HomeScreen
import com.krnl.launcher.ui.screens.SettingsOverlay
import com.krnl.launcher.ui.screens.SystemDeckScreen
import com.krnl.launcher.ui.theme.KrnlTheme
import com.krnl.launcher.ui.theme.LocalKrnlColors
import com.krnl.launcher.ui.theme.paletteFor
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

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
    val colors = LocalKrnlColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showDrawer by remember { mutableStateOf(false) }
    var showWellbeingDeck by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    var isResumed by remember { mutableStateOf(true) }

    // Permission-free persistent gallery/Wallhaven wallpaper picker
    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.setCustomWallpaperUri(uri.toString())
        }
    }

    // Refresh telemetry, wellbeing & media sessions on resume & periodically only while visible
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isResumed = true
                    viewModel.refreshTelemetry()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isResumed = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isResumed) {
        while (isResumed) {
            delay(20_000L)
            viewModel.refreshTelemetry()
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
            state.query.isNotEmpty() -> viewModel.clearQuery()
            showDrawer -> showDrawer = false
            showWellbeingDeck -> showWellbeingDeck = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Native Anime / Custom Wallpaper Backdrop with Legibility Scrim
        WallpaperBackdrop(
            preset = state.settings.wallpaperPreset,
            customUri = state.settings.customWallpaperUri,
            scrimAlpha = state.settings.wallpaperScrimAlpha
        )

        // Subtle architectural grid & optional CRT scanline texture
        RetroAtmosphereLayer(
            showGrid = state.settings.showGridOverlay,
            showScanlines = state.settings.crtScanlines
        )

        // Single, Unified Main Home Screen (No Multi-Page Bloat)
        HomeScreen(
            state = state,
            onLaunchApp = viewModel::requestLaunch,
            onLongPressApp = viewModel::openAppActions,
            onOpenDrawer = { showDrawer = true },
            onOpenWellbeingDeck = { showWellbeingDeck = true },
            onGrantUsageAccess = viewModel::openUsageAccessSettings,
            onOpenSettings = { showSettings = true },
            onTapClock = viewModel::openClock,
            onTapDate = viewModel::openCalendar,
            onMediaPrev = viewModel::mediaSkipPrevious,
            onMediaPlayPause = viewModel::mediaTogglePlayPause,
            onMediaNext = viewModel::mediaSkipNext,
            onMediaOpenPlayer = viewModel::mediaOpenActivePlayer
        )

        // Slide-up App Launcher Overlay (BIN // APPS)
        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut()
        ) {
            AppDrawerScreen(
                state = state,
                onClose = {
                    viewModel.clearQuery()
                    showDrawer = false
                },
                onQueryChange = viewModel::onQueryChange,
                onSubmitQuery = viewModel::submitQuery,
                onClearQuery = viewModel::clearQuery,
                onToggleHiddenVault = viewModel::toggleHiddenVault,
                onLaunchApp = { app ->
                    viewModel.requestLaunch(app)
                    viewModel.clearQuery()
                    showDrawer = false
                },
                onLongPressApp = viewModel::openAppActions
            )
        }

        // Full Digital Wellbeing & Focus Console Overlay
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
                onStartFocus = viewModel::startFocusSession,
                onStopFocus = viewModel::stopFocusSession,
                onGrantUsageAccess = viewModel::openUsageAccessSettings,
                onMediaPrev = viewModel::mediaSkipPrevious,
                onMediaPlayPause = viewModel::mediaTogglePlayPause,
                onMediaNext = viewModel::mediaSkipNext,
                onMediaOpenPlayer = viewModel::mediaOpenActivePlayer,
                onEnableAudioDeck = viewModel::openNotificationAccessSettings,
                onOpenSettings = {
                    showWellbeingDeck = false
                    showSettings = true
                }
            )
        }

        // App Context Action Sheet
        val actionApp = state.selectedActionApp
        if (actionApp != null) {
            AppActionOverlay(
                app = actionApp,
                settings = state.settings,
                onDismiss = viewModel::dismissAppActions,
                onTogglePin = { viewModel.togglePin(actionApp) },
                onMovePin = { delta -> viewModel.movePin(actionApp, delta) },
                onToggleGuarded = { viewModel.toggleGuarded(actionApp) },
                onToggleHidden = { viewModel.toggleHidden(actionApp) },
                onSaveAlias = { alias -> viewModel.setAlias(actionApp, alias) },
                onOpenInfo = { viewModel.openAppInfo(actionApp) },
                onUninstall = { viewModel.requestUninstall(actionApp) }
            )
        }

        // Mindful Interception Shield Overlay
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

        // Full Settings Overlay
        AnimatedVisibility(
            visible = showSettings,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SettingsOverlay(
                settings = state.settings,
                hasAudioPermission = state.media.hasPermission,
                onClose = { showSettings = false },
                onSetDefaultLauncher = viewModel::openDefaultHomeSettings,
                onEnableAudioDeck = viewModel::openNotificationAccessSettings,
                onSelectTheme = viewModel::setTheme,
                onSelectWallpaperPreset = viewModel::setWallpaperPreset,
                onPickCustomWallpaper = { wallpaperPicker.launch(arrayOf("image/*")) },
                onOpenWallhaven = viewModel::openWallhavenAnime,
                onWallpaperScrimChange = viewModel::setWallpaperScrimAlpha,
                onToggleCrt = viewModel::setCrtScanlines,
                onToggleGrid = viewModel::setGridOverlay,
                onToggleHaptics = viewModel::setHaptics,
                onToggleAutoLaunch = viewModel::setAutoLaunchSingleMatch,
                onToggleSeconds = viewModel::setShowSeconds,
                onToggle24Hour = viewModel::setUse24Hour,
                onToggleIndexNumbers = viewModel::setShowIndexNumbers,
                onSetGuardDelay = viewModel::setGuardDelaySeconds
            )
        }

        // Terminal Status Toast Banner
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 72.dp)
        ) {
            val msg = toastMessage.orEmpty()
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.accent, RoundedCornerShape(3.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    text = "[KRNL] $msg",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.accent
                )
            }
        }
    }
}
