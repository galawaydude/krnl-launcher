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
import com.krnl.launcher.data.model.compactSpeed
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
import kotlinx.coroutines.withContext

sealed interface LauncherNavEvent {
    data object OpenSystemDeck : LauncherNavEvent
    data object CloseOverlays : LauncherNavEvent
    data object OpenDrawer : LauncherNavEvent
    data object OpenSettings : LauncherNavEvent
    data class Toast(val message: String) : LauncherNavEvent
}

@Immutable
data class NetSpeedState(
    val down: String = "0K",
    val up: String = "0K"
)

@Immutable
data class DrawerUiState(
    val query: String = "",
    val cliResult: CliResult = CliResult.None,
    val showHiddenVault: Boolean = false,
    val filteredApps: List<AppEntry> = emptyList(),
    val allAppsCount: Int = 0,
    val sharedLabels: Set<String> = emptySet()
)

@Immutable
data class LauncherUiState(
    val settings: KrnlSettings = KrnlSettings(),
    val pinSlots: List<AppEntry?> = List(KrnlSettings.MAX_PINS) { null },
    val telemetry: SystemTelemetry = SystemTelemetry(),
    val wellbeing: DigitalWellbeingSnapshot = DigitalWellbeingSnapshot(),
    val media: MediaPlaybackInfo = MediaPlaybackInfo(),
    val stage: StageState = StageState.APPS,
    val pendingGuardedApp: AppEntry? = null,
    val selectedActionApp: AppEntry? = null
) {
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
    private val _drawerOpen = MutableStateFlow(false)
    private val _telemetry = MutableStateFlow(SystemTelemetry())
    private val _netSpeed = MutableStateFlow(NetSpeedState())
    private val _wellbeing = MutableStateFlow(DigitalWellbeingSnapshot())
    private val _pendingGuardedApp = MutableStateFlow<AppEntry?>(null)
    private val _selectedActionApp = MutableStateFlow<AppEntry?>(null)
    private val _nowMs = MutableStateFlow(System.currentTimeMillis())

    val netSpeed: StateFlow<NetSpeedState> = _netSpeed.asStateFlow()

    private val _events = MutableSharedFlow<LauncherNavEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LauncherNavEvent> = _events.asSharedFlow()

    private var scratchpadSaveJob: Job? = null
    private var wellbeingJob: Job? = null
    private var resumeJob: Job? = null

    private val _scratchpadDraft = MutableStateFlow(settingsRepo.settings.value.scratchpad)
    val scratchpadDraft: StateFlow<String> = _scratchpadDraft.asStateFlow()

    val uiState: StateFlow<LauncherUiState> = combine(
        settingsRepo.settings,
        appRepo.apps,
        _telemetry,
        _wellbeing,
        mediaRepo.playback,
        _pendingGuardedApp,
        _selectedActionApp,
        _nowMs
    ) { values ->
        val settings = values[0] as KrnlSettings
        @Suppress("UNCHECKED_CAST")
        val apps = values[1] as List<AppEntry>
        val telemetry = values[2] as SystemTelemetry
        val wellbeing = values[3] as DigitalWellbeingSnapshot
        val media = values[4] as MediaPlaybackInfo
        val pendingGuarded = values[5] as AppEntry?
        val actionApp = values[6] as AppEntry?
        val nowMs = values[7] as Long

        val slots = List(KrnlSettings.MAX_PINS) { i ->
            val key = settings.pinnedKeys.getOrNull(i)
            if (key == null || key in settings.hiddenKeys) null else apps.firstOrNull { it.key == key }
        }

        val stage = StageResolver.resolve(
            mode = settings.playerMode,
            isPlaying = media.isPlaying,
            lastPlayedAtMs = settings.lastMediaAtMs,
            nowMs = nowMs
        )

        LauncherUiState(
            settings = settings,
            pinSlots = slots,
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
        initialValue = LauncherUiState(settings = settingsRepo.settings.value)
    )

    val drawerState: StateFlow<DrawerUiState> = combine(
        _drawerOpen,
        settingsRepo.settings,
        appRepo.apps,
        _query,
        _showHiddenVault
    ) { open, settings, apps, query, showHidden ->
        if (!open) {
            return@combine DrawerUiState(query = query, showHiddenVault = showHidden)
        }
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
        val shared = apps.groupingBy { it.displayLabel(settings.aliases).lowercase(java.util.Locale.US) }
            .eachCount()
            .filterValues { it > 1 }
            .keys
        DrawerUiState(
            query = query,
            cliResult = cliResult,
            showHiddenVault = showHidden,
            filteredApps = filtered,
            allAppsCount = apps.size,
            sharedLabels = shared
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DrawerUiState()
    )

    init {
        viewModelScope.launch {
            appRepo.apps.collect { apps ->
                if (apps.isNotEmpty()) {
                    if (!settingsRepo.settings.value.hasInitializedDefaults) {
                        val defaults = withContext(Dispatchers.IO) { appRepo.resolveDefaultSlots(apps) }
                        settingsRepo.initializeDefaultPinsIfNeeded(defaults)
                    }
                    refreshWellbeing()
                }
            }
        }
        viewModelScope.launch {
            var lastKey = ""
            var lastPlaying = false
            var lastWriteMs = 0L
            mediaRepo.playback.collect { info ->
                if (info.title.isBlank()) {
                    lastPlaying = false
                    return@collect
                }
                val now = System.currentTimeMillis()
                val key = "${info.packageName}|${info.title}|${info.artist}"
                val changed = key != lastKey || info.isPlaying != lastPlaying
                val stale = info.isPlaying && now - lastWriteMs > MEDIA_WRITE_INTERVAL_MS
                if ((info.isPlaying || lastPlaying) && (changed || stale)) {
                    settingsRepo.recordMedia(info.title, info.artist, info.packageName, now)
                    lastWriteMs = now
                }
                lastKey = key
                lastPlaying = info.isPlaying
            }
        }
        mediaRepo.refreshSessions()
    }

    fun setDrawerOpen(open: Boolean) {
        _drawerOpen.value = open
        if (open) appRepo.ensureAllLabelsResolved()
    }

    fun refreshTelemetry(includeSystemStats: Boolean = false) {
        _nowMs.value = System.currentTimeMillis()
        if (includeSystemStats) {
            viewModelScope.launch(Dispatchers.IO) {
                _telemetry.value = telemetryRepo.snapshot()
            }
        }
        refreshWellbeing()
        mediaRepo.refreshSessions()
    }

    fun onHomePressed() {
        _query.value = ""
        _drawerOpen.value = false
        _selectedActionApp.value = null
        _showHiddenVault.value = false
        if (_pendingGuardedApp.value != null) resistGuardedLaunch()
        _events.tryEmit(LauncherNavEvent.CloseOverlays)
    }

    fun refreshNetworkSpeed() {
        viewModelScope.launch(Dispatchers.IO) {
            val (rx, tx) = telemetryRepo.sampleNetworkSpeed()
            val next = NetSpeedState(compactSpeed(rx), compactSpeed(tx))
            if (_netSpeed.value != next) _netSpeed.value = next
        }
    }

    private fun refreshWellbeing() {
        if (wellbeingJob?.isActive == true) return
        wellbeingJob = viewModelScope.launch(Dispatchers.IO) {
            _wellbeing.value = runCatching { usageRepo.snapshotToday() }.getOrElse { _wellbeing.value }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        val settings = settingsRepo.settings.value
        val trimmed = newQuery.trim()
        if (settings.autoLaunchSingleMatch &&
            trimmed.length >= 2 &&
            !trimmed.startsWith(">") &&
            !trimmed.startsWith("/") &&
            !trimmed.startsWith("=") &&
            CommandParser.parse(trimmed) is CliResult.None
        ) {
            val matches = computeInstantMatches(trimmed, settings)
            if (matches.size == 1) {
                requestLaunch(matches.first())
                _query.value = ""
                _drawerOpen.value = false
                _events.tryEmit(LauncherNavEvent.CloseOverlays)
            }
        }
    }

    private fun computeInstantMatches(query: String, settings: KrnlSettings): List<AppEntry> {
        val apps = appRepo.apps.value
        val showHidden = _showHiddenVault.value
        val matches = ArrayList<AppEntry>(2)
        for (app in apps) {
            val hidden = settings.hiddenKeys.contains(app.key)
            if (hidden != showHidden) continue
            val display = app.displayLabel(settings.aliases)
            if (FuzzyMatcher.score(query, display) > 0 || FuzzyMatcher.score(query, app.label) > 0) {
                matches.add(app)
                if (matches.size > 1) return matches
            }
        }
        return matches
    }

    fun submitQuery() {
        val dState = drawerState.value
        when (val result = dState.cliResult) {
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
                _drawerOpen.value = false
                _events.tryEmit(LauncherNavEvent.OpenSystemDeck)
            }
            is CliResult.OpenSettings -> {
                _query.value = ""
                _drawerOpen.value = false
                _events.tryEmit(LauncherNavEvent.OpenSettings)
            }
            is CliResult.CalcOutput -> Unit
            is CliResult.InfoMessage -> Unit
            is CliResult.None -> {
                val top = dState.filteredApps.firstOrNull()
                if (top != null) {
                    requestLaunch(top)
                    _query.value = ""
                    _drawerOpen.value = false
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
        if (settingsRepo.settings.value.guardedKeys.contains(app.key)) {
            _pendingGuardedApp.value = app
        } else {
            launchNow(app)
        }
    }

    private fun launchNow(app: AppEntry) {
        if (!appRepo.launch(app)) {
            val name = app.displayLabel(settingsRepo.settings.value.aliases)
            _events.tryEmit(LauncherNavEvent.Toast("Can't open $name"))
        }
    }

    fun confirmGuardedLaunch() {
        val app = _pendingGuardedApp.value ?: return
        _pendingGuardedApp.value = null
        settingsRepo.recordGuardedOpened()
        launchNow(app)
    }

    fun resistGuardedLaunch() {
        if (_pendingGuardedApp.value != null) {
            _pendingGuardedApp.value = null
            settingsRepo.recordGuardedResisted()
            _events.tryEmit(LauncherNavEvent.Toast("Skipped · nice"))
        }
    }

    fun openAppActions(app: AppEntry) {
        _selectedActionApp.value = app
    }

    fun dismissAppActions() {
        _selectedActionApp.value = null
    }

    fun togglePin(app: AppEntry) {
        val settings = settingsRepo.settings.value
        if (settings.pinnedKeys.contains(app.key)) {
            settingsRepo.unpin(app.key)
        } else {
            val installed = appRepo.apps.value.mapTo(HashSet()) { it.key }
            val ok = settingsRepo.pin(app.key) { it in installed && it !in settings.hiddenKeys }
            if (!ok) _events.tryEmit(LauncherNavEvent.Toast("Home is full · unpin a tile first"))
        }
    }

    fun setSlot(index: Int, app: AppEntry) {
        if (settingsRepo.settings.value.hiddenKeys.contains(app.key)) settingsRepo.toggleHidden(app.key)
        settingsRepo.setSlot(index, app.key)
        _query.value = ""
        _showHiddenVault.value = false
    }

    fun setQueryOnly(newQuery: String) {
        _query.value = newQuery
    }

    fun movePin(app: AppEntry, delta: Int) = settingsRepo.movePin(app.key, delta)
    fun toggleHidden(app: AppEntry) = settingsRepo.toggleHidden(app.key)
    fun toggleGuarded(app: AppEntry) = settingsRepo.toggleGuarded(app.key)
    fun setAlias(app: AppEntry, alias: String) = settingsRepo.setAlias(app.key, alias)

    fun openAppInfo(app: AppEntry) = appRepo.openAppInfo(app)
    fun requestUninstall(app: AppEntry) = appRepo.requestUninstall(app)
    fun openCalendar() = appRepo.openDefaultCalendar()
    fun openDefaultHomeSettings() = appRepo.openDefaultHomeSettings()
    fun openUsageAccessSettings() = usageRepo.openUsageAccessSettings()

    fun mediaTogglePlayPause() {
        if (mediaRepo.playback.value.hasActiveSession) {
            mediaRepo.togglePlayPause()
            return
        }
        mediaRepo.resume()
        resumeJob?.cancel()
        resumeJob = viewModelScope.launch {
            delay(1_200L)
            mediaRepo.refreshSessions()
            if (!mediaRepo.playback.value.isPlaying) mediaOpenPlayer()
        }
    }

    fun mediaSkipNext() = mediaRepo.skipNext()
    fun mediaSkipPrevious() = mediaRepo.skipPrevious()
    fun mediaOpenPlayer() = mediaRepo.openPlayer(settingsRepo.settings.value.lastMediaPackage)
    fun openNotificationAccessSettings() = mediaRepo.openNotificationAccessSettings()

    fun onScratchpadChange(text: String) {
        _scratchpadDraft.value = text
        scratchpadSaveJob?.cancel()
        scratchpadSaveJob = viewModelScope.launch {
            delay(350L)
            settingsRepo.updateScratchpad(text)
        }
    }

    fun setTheme(themeId: KrnlThemeId) = settingsRepo.setTheme(themeId)
    fun setHaptics(enabled: Boolean) = settingsRepo.setHaptics(enabled)
    fun setAutoLaunchSingleMatch(enabled: Boolean) = settingsRepo.setAutoLaunchSingleMatch(enabled)
    fun setShowNetworkSpeed(enabled: Boolean) = settingsRepo.setShowNetworkSpeed(enabled)
    fun setGuardDelaySeconds(seconds: Int) = settingsRepo.setGuardDelaySeconds(seconds)
    fun setDailyBudgetMinutes(minutes: Int) = settingsRepo.setDailyBudgetMinutes(minutes)
    fun setPlayerMode(mode: PlayerMode) = settingsRepo.setPlayerMode(mode)

    private companion object {
        const val MEDIA_WRITE_INTERVAL_MS = 60_000L
    }
}
