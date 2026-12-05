package com.krnl.launcher.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.data.model.SystemTelemetry
import com.krnl.launcher.data.model.WallpaperPreset
import com.krnl.launcher.data.repository.DigitalWellbeingSnapshot
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.domain.CommandParser
import com.krnl.launcher.domain.FuzzyMatcher
import com.krnl.launcher.media.MediaPlaybackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class FocusSessionState(
    val isActive: Boolean = false,
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60
) {
    val progress: Float
        get() = if (totalSeconds > 0) {
            ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val formattedRemaining: String
        get() {
            val mins = remainingSeconds / 60
            val secs = remainingSeconds % 60
            return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
        }
}

sealed interface LauncherNavEvent {
    data object OpenSystemDeck : LauncherNavEvent
    data object CloseOverlays : LauncherNavEvent
    data object OpenDrawer : LauncherNavEvent
    data object OpenSettings : LauncherNavEvent
    data class Toast(val message: String) : LauncherNavEvent
}

@Immutable
data class LauncherUiState(
    val settings: KrnlSettings = KrnlSettings(),
    val allApps: List<AppEntry> = emptyList(),
    val pinnedApps: List<AppEntry> = emptyList(),
    val filteredApps: List<AppEntry> = emptyList(),
    val query: String = "",
    val cliResult: CliResult = CliResult.None,
    val showHiddenVault: Boolean = false,
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val wellbeing: DigitalWellbeingSnapshot = DigitalWellbeingSnapshot(),
    val media: MediaPlaybackInfo = MediaPlaybackInfo(),
    val focusSession: FocusSessionState = FocusSessionState(),
    val pendingGuardedApp: AppEntry? = null,
    val selectedActionApp: AppEntry? = null
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val krnlApp = application as KrnlApplication
    private val appRepo = krnlApp.appRepository
    private val settingsRepo = krnlApp.settingsRepository
    private val telemetryRepo = krnlApp.telemetryRepository
    private val mediaRepo = krnlApp.mediaRepository
    private val usageRepo = krnlApp.usageStatsRepository

    private val _query = MutableStateFlow("")
    private val _showHiddenVault = MutableStateFlow(false)
    private val _telemetry = MutableStateFlow(telemetryRepo.snapshot())
    private val _wellbeing = MutableStateFlow(DigitalWellbeingSnapshot())
    private val _focusSession = MutableStateFlow(FocusSessionState())
    private val _pendingGuardedApp = MutableStateFlow<AppEntry?>(null)
    private val _selectedActionApp = MutableStateFlow<AppEntry?>(null)

    private val _events = MutableSharedFlow<LauncherNavEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LauncherNavEvent> = _events.asSharedFlow()

    private var focusTimerJob: Job? = null
    private var scratchpadSaveJob: Job? = null

    private val _scratchpadDraft = MutableStateFlow("")
    val scratchpadDraft: StateFlow<String> = _scratchpadDraft.asStateFlow()
    private var scratchpadHydrated = false

    val uiState: StateFlow<LauncherUiState> = combine(
        settingsRepo.settings,
        appRepo.apps,
        _query,
        _showHiddenVault,
        _telemetry,
        _wellbeing,
        mediaRepo.playback,
        _focusSession,
        _pendingGuardedApp,
        _selectedActionApp
    ) { values ->
        val settings = values[0] as KrnlSettings
        @Suppress("UNCHECKED_CAST")
        val apps = values[1] as List<AppEntry>
        val query = values[2] as String
        val showHidden = values[3] as Boolean
        val telemetry = values[4] as SystemTelemetry
        val wellbeing = values[5] as DigitalWellbeingSnapshot
        val media = values[6] as MediaPlaybackInfo
        val focus = values[7] as FocusSessionState
        val pendingGuarded = values[8] as AppEntry?
        val actionApp = values[9] as AppEntry?

        val appByKey = apps.associateBy { it.key }
        val pinned = settings.pinnedKeys.mapNotNull { appByKey[it] }.take(6)
        val cliResult = CommandParser.parse(query)

        val visibleApps = if (showHidden) {
            apps.filter { settings.hiddenKeys.contains(it.key) }
        } else {
            apps.filterNot { settings.hiddenKeys.contains(it.key) }
        }

        val filtered = if (query.isBlank() || query.trimStart().startsWith(">") || query.trimStart().startsWith("/") || query.trimStart().startsWith("=")) {
            visibleApps.sortedBy { it.displayLabel(settings.aliases).lowercase() }
        } else {
            visibleApps
                .mapNotNull { app ->
                    val display = app.displayLabel(settings.aliases)
                    val s = maxOf(
                        FuzzyMatcher.score(query, display),
                        FuzzyMatcher.score(query, app.label)
                    )
                    if (s > 0) app to s else null
                }
                .sortedWith(
                    compareByDescending<Pair<AppEntry, Int>> { it.second }
                        .thenBy { it.first.displayLabel(settings.aliases).lowercase() }
                )
                .map { it.first }
        }

        LauncherUiState(
            settings = settings,
            allApps = apps,
            pinnedApps = pinned,
            filteredApps = filtered,
            query = query,
            cliResult = cliResult,
            showHiddenVault = showHidden,
            telemetry = telemetry,
            wellbeing = wellbeing,
            media = media,
            focusSession = focus,
            pendingGuardedApp = pendingGuarded,
            selectedActionApp = actionApp
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState()
    )

    init {
        viewModelScope.launch {
            appRepo.apps.collect { apps ->
                if (apps.isNotEmpty()) {
                    settingsRepo.initializeDefaultPinsIfNeeded(apps)
                    refreshWellbeing(apps)
                }
            }
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { settings ->
                if (!scratchpadHydrated) {
                    _scratchpadDraft.value = settings.scratchpad
                    scratchpadHydrated = true
                }
            }
        }
        mediaRepo.refreshSessions()
    }

    fun refreshTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            _telemetry.value = telemetryRepo.snapshot()
        }
        refreshWellbeing(appRepo.apps.value)
        mediaRepo.refreshSessions()
    }

    private fun refreshWellbeing(apps: List<AppEntry>) {
        viewModelScope.launch(Dispatchers.IO) {
            val labels = apps.associate { it.packageName to it.label }
            _wellbeing.value = usageRepo.snapshotToday(labels)
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        val state = uiState.value
        val trimmed = newQuery.trim()
        if (state.settings.autoLaunchSingleMatch &&
            trimmed.length >= 2 &&
            !trimmed.startsWith(">") &&
            !trimmed.startsWith("/") &&
            !trimmed.startsWith("=") &&
            state.cliResult is CliResult.None
        ) {
            val matches = computeInstantMatches(trimmed, state)
            if (matches.size == 1) {
                requestLaunch(matches.first())
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.CloseOverlays)
            }
        }
    }

    private fun computeInstantMatches(query: String, state: LauncherUiState): List<AppEntry> {
        val visible = if (state.showHiddenVault) {
            state.allApps.filter { state.settings.hiddenKeys.contains(it.key) }
        } else {
            state.allApps.filterNot { state.settings.hiddenKeys.contains(it.key) }
        }
        return visible.filter { app ->
            val display = app.displayLabel(state.settings.aliases)
            FuzzyMatcher.score(query, display) > 0 || FuzzyMatcher.score(query, app.label) > 0
        }
    }

    fun submitQuery() {
        val state = uiState.value
        when (val result = state.cliResult) {
            is CliResult.StartFocus -> {
                startFocusSession(result.minutes)
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("FOCUS ARMED // ${result.minutes}M"))
                _events.tryEmit(LauncherNavEvent.CloseOverlays)
            }
            is CliResult.StopFocus -> {
                stopFocusSession()
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("FOCUS TERMINATED"))
                _events.tryEmit(LauncherNavEvent.CloseOverlays)
            }
            is CliResult.SwitchTheme -> {
                setTheme(result.themeId)
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("THEME -> ${result.themeId.displayName}"))
            }
            is CliResult.SwitchWallpaper -> {
                setWallpaperPreset(result.preset)
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("WALLPAPER -> ${result.preset.displayName}"))
            }
            is CliResult.ToggleHiddenVault -> {
                toggleHiddenVault()
                _query.value = ""
            }
            is CliResult.OpenSystemDeck -> {
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.OpenSystemDeck)
            }
            is CliResult.OpenSettings -> {
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.OpenSettings)
            }
            is CliResult.ToggleCrt -> {
                val next = !state.settings.crtScanlines
                setCrtScanlines(next)
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("CRT SCANLINES // ${if (next) "ON" else "OFF"}"))
            }
            is CliResult.CalcOutput -> Unit
            is CliResult.InfoMessage -> Unit
            is CliResult.None -> {
                val top = state.filteredApps.firstOrNull()
                if (top != null) {
                    requestLaunch(top)
                    _query.value = ""
                    _events.tryEmit(LauncherNavEvent.CloseOverlays)
                }
            }
        }
    }

    fun clearQuery() {
        _query.value = ""
    }

    fun toggleHiddenVault() {
        _showHiddenVault.value = !_showHiddenVault.value
    }

    fun requestLaunch(app: AppEntry) {
        val settings = uiState.value.settings
        val isGuarded = settings.guardedKeys.contains(app.key) ||
            (_focusSession.value.isActive && !settings.pinnedKeys.contains(app.key))

        if (isGuarded) {
            _pendingGuardedApp.value = app
        } else {
            appRepo.launch(app)
        }
    }

    fun confirmGuardedLaunch() {
        val app = _pendingGuardedApp.value ?: return
        _pendingGuardedApp.value = null
        viewModelScope.launch { settingsRepo.recordGuardedOpened() }
        appRepo.launch(app)
    }

    fun resistGuardedLaunch() {
        if (_pendingGuardedApp.value != null) {
            _pendingGuardedApp.value = null
            viewModelScope.launch { settingsRepo.recordGuardedResisted() }
            _events.tryEmit(LauncherNavEvent.Toast("IMPULSE BLOCKED // STAY LOCKED IN"))
        }
    }

    fun openAppActions(app: AppEntry) {
        _selectedActionApp.value = app
    }

    fun dismissAppActions() {
        _selectedActionApp.value = null
    }

    fun togglePin(app: AppEntry) = viewModelScope.launch { settingsRepo.togglePin(app.key) }
    fun movePin(app: AppEntry, delta: Int) = viewModelScope.launch { settingsRepo.movePin(app.key, delta) }
    fun toggleHidden(app: AppEntry) = viewModelScope.launch { settingsRepo.toggleHidden(app.key) }
    fun toggleGuarded(app: AppEntry) = viewModelScope.launch { settingsRepo.toggleGuarded(app.key) }
    fun setAlias(app: AppEntry, alias: String) = viewModelScope.launch { settingsRepo.setAlias(app.key, alias) }

    fun openAppInfo(app: AppEntry) = appRepo.openAppInfo(app)
    fun requestUninstall(app: AppEntry) = appRepo.requestUninstall(app)
    fun openClock() = appRepo.openDefaultClock()
    fun openCalendar() = appRepo.openDefaultCalendar()
    fun openDefaultHomeSettings() = appRepo.openDefaultHomeSettings()
    fun openUsageAccessSettings() = usageRepo.openUsageAccessSettings()

    // Media controls
    fun mediaTogglePlayPause() = mediaRepo.togglePlayPause()
    fun mediaSkipNext() = mediaRepo.skipNext()
    fun mediaSkipPrevious() = mediaRepo.skipPrevious()
    fun mediaOpenActivePlayer() = mediaRepo.openActivePlayer()
    fun openNotificationAccessSettings() = mediaRepo.openNotificationAccessSettings()

    fun openWallhavenAnime() {
        runCatching {
            val url = "https://wallhaven.cc/search?categories=010&purity=100&ratios=portrait&sorting=favorites&order=desc"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            krnlApp.startActivity(intent)
        }
    }

    // Focus Pomodoro Engine
    fun startFocusSession(minutes: Int) {
        focusTimerJob?.cancel()
        val totalSec = (minutes.coerceIn(1, 180)) * 60
        _focusSession.value = FocusSessionState(
            isActive = true,
            totalSeconds = totalSec,
            remainingSeconds = totalSec
        )
        focusTimerJob = viewModelScope.launch {
            while (_focusSession.value.isActive && _focusSession.value.remainingSeconds > 0) {
                delay(1000L)
                val current = _focusSession.value
                val next = (current.remainingSeconds - 1).coerceAtLeast(0)
                if (next == 0) {
                    _focusSession.value = FocusSessionState(isActive = false, totalSeconds = totalSec, remainingSeconds = 0)
                    settingsRepo.recordFocusCompleted()
                    _events.tryEmit(LauncherNavEvent.Toast("FOCUS COMPLETE // +1 SESSION"))
                } else {
                    _focusSession.value = current.copy(remainingSeconds = next)
                }
            }
        }
    }

    fun stopFocusSession() {
        focusTimerJob?.cancel()
        _focusSession.value = FocusSessionState(isActive = false)
    }

    fun onScratchpadChange(text: String) {
        _scratchpadDraft.value = text
        scratchpadSaveJob?.cancel()
        scratchpadSaveJob = viewModelScope.launch {
            delay(350L)
            settingsRepo.updateScratchpad(text)
        }
    }

    // Settings mutators
    fun setTheme(themeId: KrnlThemeId) = viewModelScope.launch { settingsRepo.setTheme(themeId) }
    fun setWallpaperPreset(preset: WallpaperPreset) = viewModelScope.launch { settingsRepo.setWallpaperPreset(preset) }
    fun setCustomWallpaperUri(uri: String) = viewModelScope.launch {
        settingsRepo.setCustomWallpaperUri(uri)
        _events.tryEmit(LauncherNavEvent.Toast("CUSTOM WALLPAPER APPLIED"))
    }
    fun setWallpaperScrimAlpha(alpha: Float) = viewModelScope.launch { settingsRepo.setWallpaperScrimAlpha(alpha) }
    fun setCrtScanlines(enabled: Boolean) = viewModelScope.launch { settingsRepo.setCrtScanlines(enabled) }
    fun setGridOverlay(enabled: Boolean) = viewModelScope.launch { settingsRepo.setGridOverlay(enabled) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHaptics(enabled) }
    fun setAutoLaunchSingleMatch(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoLaunchSingleMatch(enabled) }
    fun setShowSeconds(enabled: Boolean) = viewModelScope.launch { settingsRepo.setShowSeconds(enabled) }
    fun setUse24Hour(enabled: Boolean) = viewModelScope.launch { settingsRepo.setUse24Hour(enabled) }
    fun setShowIndexNumbers(enabled: Boolean) = viewModelScope.launch { settingsRepo.setShowIndexNumbers(enabled) }
    fun setGuardDelaySeconds(seconds: Int) = viewModelScope.launch { settingsRepo.setGuardDelaySeconds(seconds) }
}
