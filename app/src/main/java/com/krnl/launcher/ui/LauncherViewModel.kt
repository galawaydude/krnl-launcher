package com.krnl.launcher.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.data.model.SystemTelemetry
import com.krnl.launcher.data.repository.DigitalWellbeingSnapshot
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.domain.CommandParser
import com.krnl.launcher.domain.FuzzyMatcher
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.domain.StageResolver
import com.krnl.launcher.domain.StageState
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
    val usualApps: List<AppEntry> = emptyList(),
    val filteredApps: List<AppEntry> = emptyList(),
    val query: String = "",
    val cliResult: CliResult = CliResult.None,
    val showHiddenVault: Boolean = false,
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val wellbeing: DigitalWellbeingSnapshot = DigitalWellbeingSnapshot(),
    val media: MediaPlaybackInfo = MediaPlaybackInfo(),
    val stage: StageState = StageState.APPS,
    val pendingGuardedApp: AppEntry? = null,
    val selectedActionApp: AppEntry? = null
) {
    val primaryPins: List<AppEntry?>
        get() = List(KrnlSettings.PRIMARY_PINS) { pinnedApps.getOrNull(it) }

    val stagePins: List<AppEntry?>
        get() = List(KrnlSettings.MAX_PINS - KrnlSettings.PRIMARY_PINS) { pinnedApps.getOrNull(KrnlSettings.PRIMARY_PINS + it) }

    val nowPlayingTitle: String
        get() = media.title.ifBlank { settings.lastMediaTitle }

    val nowPlayingArtist: String
        get() = if (media.title.isNotBlank()) media.artist else settings.lastMediaArtist
}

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
    private val _pendingGuardedApp = MutableStateFlow<AppEntry?>(null)
    private val _selectedActionApp = MutableStateFlow<AppEntry?>(null)

    private val _events = MutableSharedFlow<LauncherNavEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LauncherNavEvent> = _events.asSharedFlow()

    private var scratchpadSaveJob: Job? = null
    private var wellbeingJob: Job? = null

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
        val pendingGuarded = values[7] as AppEntry?
        val actionApp = values[8] as AppEntry?

        val appByKey = apps.associateBy { it.key }
        val pinned = settings.pinnedKeys.mapNotNull { appByKey[it] }.take(KrnlSettings.MAX_PINS)

        val stage = StageResolver.resolve(
            mode = settings.playerMode,
            isPlaying = media.isPlaying,
            lastPlayedAtMs = settings.lastMediaAtMs,
            nowMs = System.currentTimeMillis()
        )

        val visiblePinKeys = buildSet {
            pinned.take(KrnlSettings.PRIMARY_PINS).forEach { add(it.packageName) }
            if (stage == StageState.APPS) pinned.drop(KrnlSettings.PRIMARY_PINS).forEach { add(it.packageName) }
        }
        val appByPackage = apps.filterNot { it.isWorkProfile }.associateBy { it.packageName }
        val usual = wellbeing.usualPackages
            .asSequence()
            .filterNot { it in visiblePinKeys || it in settings.suggestionBlocklist }
            .mapNotNull { appByPackage[it] }
            .filterNot { settings.hiddenKeys.contains(it.key) }
            .take(4)
            .toList()

        val cliResult = CommandParser.parse(query)

        val visibleApps = if (showHidden) {
            apps.filter { settings.hiddenKeys.contains(it.key) }
        } else {
            apps.filterNot { settings.hiddenKeys.contains(it.key) }
        }

        val trimmedQuery = query.trimStart()
        val filtered = if (query.isBlank() || trimmedQuery.startsWith(">") || trimmedQuery.startsWith("/") || trimmedQuery.startsWith("=")) {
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
            usualApps = usual,
            filteredApps = filtered,
            query = query,
            cliResult = cliResult,
            showHiddenVault = showHidden,
            telemetry = telemetry,
            wellbeing = wellbeing,
            media = media,
            stage = stage,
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
        viewModelScope.launch {
            var wasPlaying = false
            mediaRepo.playback.collect { info ->
                if (info.title.isNotBlank() && (info.isPlaying || wasPlaying)) {
                    settingsRepo.recordMedia(info.title, info.artist, info.packageName, System.currentTimeMillis())
                }
                wasPlaying = info.isPlaying && info.title.isNotBlank()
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

    fun refreshNetworkSpeed() {
        viewModelScope.launch(Dispatchers.IO) {
            val (rx, tx) = telemetryRepo.sampleNetworkSpeed()
            _telemetry.value = _telemetry.value.copy(rxBytesPerSec = rx, txBytesPerSec = tx)
        }
    }

    private fun refreshWellbeing(apps: List<AppEntry>) {
        if (wellbeingJob?.isActive == true) return
        wellbeingJob = viewModelScope.launch(Dispatchers.IO) {
            val labels = apps.associate { it.packageName to it.label }
            val launchable = apps.mapTo(HashSet()) { it.packageName }
            _wellbeing.value = usageRepo.snapshotToday(labels, launchable)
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
            CommandParser.parse(trimmed) is CliResult.None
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
            is CliResult.SwitchTheme -> {
                setTheme(result.themeId)
                _query.value = ""
                _events.tryEmit(LauncherNavEvent.Toast("Theme · ${result.themeId.displayName}"))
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
        if (uiState.value.settings.guardedKeys.contains(app.key)) {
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
            _events.tryEmit(LauncherNavEvent.Toast("Skipped · nice"))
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
    fun toggleSuggestionBlocked(app: AppEntry) = viewModelScope.launch { settingsRepo.toggleSuggestionBlocked(app.packageName) }
    fun setAlias(app: AppEntry, alias: String) = viewModelScope.launch { settingsRepo.setAlias(app.key, alias) }

    fun openAppInfo(app: AppEntry) = appRepo.openAppInfo(app)
    fun requestUninstall(app: AppEntry) = appRepo.requestUninstall(app)
    fun openCalendar() = appRepo.openDefaultCalendar()
    fun openDefaultHomeSettings() = appRepo.openDefaultHomeSettings()
    fun openUsageAccessSettings() = usageRepo.openUsageAccessSettings()

    fun mediaTogglePlayPause() {
        val media = uiState.value.media
        if (media.hasActiveSession) mediaRepo.togglePlayPause() else mediaRepo.resume()
    }

    fun mediaResume() = mediaRepo.resume()
    fun mediaSkipNext() = mediaRepo.skipNext()
    fun mediaSkipPrevious() = mediaRepo.skipPrevious()
    fun mediaOpenPlayer() = mediaRepo.openPlayer(uiState.value.settings.lastMediaPackage)
    fun openNotificationAccessSettings() = mediaRepo.openNotificationAccessSettings()

    fun onScratchpadChange(text: String) {
        _scratchpadDraft.value = text
        scratchpadSaveJob?.cancel()
        scratchpadSaveJob = viewModelScope.launch {
            delay(350L)
            settingsRepo.updateScratchpad(text)
        }
    }

    fun setTheme(themeId: KrnlThemeId) = viewModelScope.launch { settingsRepo.setTheme(themeId) }
    fun setHaptics(enabled: Boolean) = viewModelScope.launch { settingsRepo.setHaptics(enabled) }
    fun setAutoLaunchSingleMatch(enabled: Boolean) = viewModelScope.launch { settingsRepo.setAutoLaunchSingleMatch(enabled) }
    fun setShowNetworkSpeed(enabled: Boolean) = viewModelScope.launch { settingsRepo.setShowNetworkSpeed(enabled) }
    fun setGuardDelaySeconds(seconds: Int) = viewModelScope.launch { settingsRepo.setGuardDelaySeconds(seconds) }
    fun setDailyBudgetMinutes(minutes: Int) = viewModelScope.launch { settingsRepo.setDailyBudgetMinutes(minutes) }
    fun setPlayerMode(mode: PlayerMode) = viewModelScope.launch { settingsRepo.setPlayerMode(mode) }
}
