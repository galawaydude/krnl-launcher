package com.krnl.launcher.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.krnl.launcher.KrnlApplication
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.repository.StartPrefs
import com.krnl.launcher.data.repository.TileIcon
import com.krnl.launcher.domain.AppGroups
import com.krnl.launcher.domain.StartLayout
import com.krnl.launcher.domain.StartTile
import com.krnl.launcher.domain.TileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class StartUi(
    val prefs: StartPrefs = StartPrefs(),
    val tiles: List<Pair<StartTile, AppEntry>> = emptyList(),
    val groups: List<Pair<String, List<AppEntry>>> = emptyList(),
    val pinned: Set<String> = emptySet(),
    val loaded: Boolean = false
)

class StartViewModel(app: Application) : AndroidViewModel(app) {

    private val krnl = app as KrnlApplication
    private val apps = krnl.appRepository
    private val start = krnl.startRepository
    private val icons = krnl.tileIconCache

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages

    val ui: StateFlow<StartUi> = combine(apps.apps, start.state) { list, prefs ->
        val byKey = list.associateBy { it.key }
        StartUi(
            prefs = prefs,
            tiles = prefs.tiles.mapNotNull { t -> byKey[t.key]?.let { t to it } },
            groups = AppGroups.group(list) { it.label },
            pinned = prefs.tiles.mapTo(HashSet()) { it.key },
            loaded = list.isNotEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StartUi(prefs = start.state.value))

    init {
        viewModelScope.launch {
            apps.apps.collect { list ->
                if (list.isEmpty()) return@collect
                if (!start.state.value.initialized) {
                    val slots = withContext(Dispatchers.IO) { apps.resolveDefaultSlots(list) }
                    val taken = HashSet<String>()
                    fun pick(spec: String): String? {
                        val key = if (spec.startsWith("#")) {
                            slots.getOrNull(spec.drop(1).toInt())
                        } else {
                            spec.split(',').firstNotNullOfOrNull { pkg -> list.firstOrNull { it.packageName == pkg && it.key !in taken }?.key }
                        }
                        return key?.takeIf { taken.add(it) }
                    }
                    val seeded = MOSAIC.mapNotNull { (spec, size) -> pick(spec)?.let { it to size } }
                    val fill = slots.filterNotNull().filter { it !in taken }.map { it to TileSize.SMALL }
                    start.seedIfNeeded(seeded + fill)
                } else {
                    val installed = list.mapTo(HashSet()) { it.key }
                    start.updateTiles { StartLayout.prune(it) { k -> k in installed } }
                }
            }
        }
    }

    fun peekIcon(app: AppEntry): TileIcon? = icons.peek(app)

    suspend fun icon(app: AppEntry): TileIcon? = withContext(Dispatchers.IO) { icons.load(app) }

    fun launch(app: AppEntry) {
        if (!apps.launch(app)) _messages.tryEmit("can't open ${app.label.lowercase()}")
    }

    fun pin(app: AppEntry) {
        if (app.key in ui.value.pinned) return
        if (start.state.value.tiles.size >= StartLayout.MAX_TILES) {
            _messages.tryEmit("start is full")
            return
        }
        start.updateTiles { StartLayout.pin(it, app.key) }
    }

    fun unpin(key: String) = start.updateTiles { StartLayout.unpin(it, key) }
    fun resize(key: String) = start.updateTiles { StartLayout.resize(it, key) }
    fun move(key: String, toIndex: Int) = start.updateTiles { StartLayout.move(it, key, toIndex) }

    fun setAccent(name: String) = start.setAccent(name)
    fun setLight(light: Boolean) = start.setLight(light)
    fun setMoreTiles(more: Boolean) = start.setMoreTiles(more)
    fun setHaptics(on: Boolean) = start.setHaptics(on)
    fun setAppColors(on: Boolean) = start.setAppColors(on)

    fun appInfo(app: AppEntry) = apps.openAppInfo(app)
    fun uninstall(app: AppEntry) = apps.requestUninstall(app)
    fun openHomeSettings() = apps.openDefaultHomeSettings()
    fun resolveAllLabels() = apps.ensureAllLabelsResolved()

    fun lastWallpaperArgb() = start.lastWallpaperArgb()
    fun setLastWallpaperArgb(argb: Int) = start.setLastWallpaperArgb(argb)

    private companion object {
        private val S = TileSize.SMALL
        private val M = TileSize.MEDIUM
        private val W = TileSize.WIDE
        val MOSAIC: List<Pair<String, TileSize>> = listOf(
            "#0" to S, "#1" to S, "com.whatsapp,org.thoughtcrime.securesms" to S, "com.google.android.gm" to S,
            "#2" to M,
            "com.spotify.music,com.google.android.apps.youtube.music" to M,
            "#5" to M,
            "com.google.android.youtube" to S, "org.telegram.messenger,com.instagram.android" to S, "#7" to S, "#10" to S,
            "com.anthropic.claude,com.openai.chatgpt" to M,
            "#6" to S, "#4" to S, "com.google.android.calendar" to S, "#9" to S,
            "#11" to M,
            "com.openai.chatgpt,com.deepseek.chat" to S, "com.google.android.apps.youtube.music" to S, "in.swiggy.android" to S, "com.application.zomato" to S,
            "#3" to W,
            "com.android.vending" to M,
            "org.lichess.mobileV2,com.chess" to S, "com.myntra.android" to S, "#8" to S, "com.grofers.customerapp,com.zeptoconsumerapp" to S,
            "com.instagram.android,com.twitter.android,com.reddit.frontpage,com.nextbillion.groww" to M,
            "com.google.android.apps.bard,com.deepseek.chat" to M,
            "com.rapido.passenger,com.ubercab" to S, "com.Dominos,com.ril.ajio" to S, "com.google.android.apps.authenticator2" to S, "com.digilocker.android,com.mygate.user" to S,
            "com.deepseek.chat,money.fold.marble" to M
        )
    }
}
