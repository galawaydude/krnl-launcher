package com.krnl.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.domain.PinSlots
import com.krnl.launcher.domain.PlayerMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("krnl_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<KrnlSettings> = _settings.asStateFlow()

    @Synchronized
    private fun readSettings(): KrnlSettings {
        val today = LocalDate.now().toString()
        val sameDay = prefs.getString(KEY_STATS_DATE, "") == today
        return KrnlSettings(
            themeId = prefs.getString(KEY_THEME_ID, null)?.let { KrnlThemeId.fromCliName(it) } ?: KrnlThemeId.TOKYO_NIGHT,
            pinnedKeys = decodePins(prefs.getString(KEY_PINNED_LIST, null)),
            hasInitializedDefaults = prefs.getBoolean(KEY_HAS_INIT_DEFAULTS, false),
            hiddenKeys = prefs.getStringSet(KEY_HIDDEN_SET, null)?.toSet() ?: emptySet(),
            guardedKeys = prefs.getStringSet(KEY_GUARDED_SET, null)?.toSet() ?: emptySet(),
            aliases = decodeMap(prefs.getString(KEY_ALIASES_RAW, null)),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            autoLaunchSingleMatch = prefs.getBoolean(KEY_AUTO_LAUNCH_SINGLE, true),
            showNetworkSpeed = prefs.getBoolean(KEY_SHOW_NET_SPEED, true),
            guardDelaySeconds = prefs.getInt(KEY_GUARD_DELAY_SEC, 5).coerceIn(3, 15),
            dailyBudgetMinutes = prefs.getInt(KEY_DAILY_BUDGET_MIN, 180).coerceIn(30, 720),
            playerMode = PlayerMode.from(prefs.getString(KEY_PLAYER_MODE, null)),
            lastMediaTitle = prefs.getString(KEY_LAST_MEDIA_TITLE, "") ?: "",
            lastMediaArtist = prefs.getString(KEY_LAST_MEDIA_ARTIST, "") ?: "",
            lastMediaPackage = prefs.getString(KEY_LAST_MEDIA_PKG, "") ?: "",
            lastMediaAtMs = prefs.getLong(KEY_LAST_MEDIA_AT, 0L),
            scratchpad = prefs.getString(KEY_SCRATCHPAD, "") ?: "",
            resistedToday = if (sameDay) prefs.getInt(KEY_RESISTED_TODAY, 0) else 0,
            guardedOpenedToday = if (sameDay) prefs.getInt(KEY_GUARDED_OPENED_TODAY, 0) else 0,
            statsDate = today
        )
    }

    private fun edit(block: (SharedPreferences.Editor, KrnlSettings) -> Unit) = synchronized(this) {
        val current = _settings.value
        val editor = prefs.edit()
        block(editor, current)
        editor.apply()
        _settings.value = readSettings()
    }

    fun initializeDefaultPinsIfNeeded(defaults: List<String?>) {
        edit { editor, current ->
            if (current.hasInitializedDefaults) return@edit
            val slots = PinSlots.normalize(defaults.map { it ?: PinSlots.EMPTY }, KrnlSettings.MAX_PINS)
            editor.putString(KEY_PINNED_LIST, encodePins(slots))
            editor.putBoolean(KEY_HAS_INIT_DEFAULTS, true)
        }
    }

    fun setTheme(themeId: KrnlThemeId) = edit { e, _ -> e.putString(KEY_THEME_ID, themeId.cliName) }

    @Synchronized
    fun pin(appKey: String, isInstalled: (String) -> Boolean): Boolean {
        val current = _settings.value
        val updated = PinSlots.add(current.pinnedKeys, appKey, isInstalled, KrnlSettings.MAX_PINS) ?: return false
        prefs.edit()
            .putString(KEY_PINNED_LIST, encodePins(updated))
            .putBoolean(KEY_HAS_INIT_DEFAULTS, true)
            .apply()
        _settings.value = readSettings()
        return true
    }

    fun setSlot(index: Int, appKey: String) = edit { e, c ->
        e.putString(KEY_PINNED_LIST, encodePins(PinSlots.set(c.pinnedKeys, index, appKey, KrnlSettings.MAX_PINS)))
        e.putBoolean(KEY_HAS_INIT_DEFAULTS, true)
    }

    fun unpin(appKey: String) = edit { e, c ->
        e.putString(KEY_PINNED_LIST, encodePins(PinSlots.remove(c.pinnedKeys, appKey, KrnlSettings.MAX_PINS)))
        e.putBoolean(KEY_HAS_INIT_DEFAULTS, true)
    }

    fun movePin(appKey: String, delta: Int) = edit { e, c ->
        e.putString(KEY_PINNED_LIST, encodePins(PinSlots.move(c.pinnedKeys, appKey, delta, KrnlSettings.MAX_PINS)))
    }

    fun toggleHidden(appKey: String) = edit { e, c ->
        val next = c.hiddenKeys.toMutableSet()
        if (!next.add(appKey)) {
            next.remove(appKey)
        } else {
            e.putString(KEY_PINNED_LIST, encodePins(PinSlots.remove(c.pinnedKeys, appKey, KrnlSettings.MAX_PINS)))
        }
        e.putStringSet(KEY_HIDDEN_SET, next)
    }

    fun toggleGuarded(appKey: String) = edit { e, c ->
        val next = c.guardedKeys.toMutableSet()
        if (!next.add(appKey)) next.remove(appKey)
        e.putStringSet(KEY_GUARDED_SET, next)
    }

    fun setAlias(appKey: String, alias: String) = edit { e, c ->
        val next = c.aliases.toMutableMap()
        val clean = alias.trim().replace("\n", " ").replace("|", "").replace("=", "")
        if (clean.isEmpty()) next.remove(appKey) else next[appKey] = clean
        e.putString(KEY_ALIASES_RAW, encodeMap(next))
    }

    fun setDailyBudgetMinutes(minutes: Int) = edit { e, _ -> e.putInt(KEY_DAILY_BUDGET_MIN, minutes.coerceIn(30, 720)) }
    fun setPlayerMode(mode: PlayerMode) = edit { e, _ -> e.putString(KEY_PLAYER_MODE, mode.name) }
    fun setHaptics(enabled: Boolean) = edit { e, _ -> e.putBoolean(KEY_HAPTICS, enabled) }
    fun setAutoLaunchSingleMatch(enabled: Boolean) = edit { e, _ -> e.putBoolean(KEY_AUTO_LAUNCH_SINGLE, enabled) }
    fun setShowNetworkSpeed(enabled: Boolean) = edit { e, _ -> e.putBoolean(KEY_SHOW_NET_SPEED, enabled) }
    fun setGuardDelaySeconds(seconds: Int) = edit { e, _ -> e.putInt(KEY_GUARD_DELAY_SEC, seconds.coerceIn(3, 15)) }
    fun updateScratchpad(text: String) = edit { e, _ -> e.putString(KEY_SCRATCHPAD, text.take(4000)) }

    fun recordMedia(title: String, artist: String, packageName: String, atMs: Long) = edit { e, _ ->
        e.putString(KEY_LAST_MEDIA_TITLE, title.take(200))
        e.putString(KEY_LAST_MEDIA_ARTIST, artist.take(200))
        e.putString(KEY_LAST_MEDIA_PKG, packageName)
        e.putLong(KEY_LAST_MEDIA_AT, atMs)
    }

    fun recordGuardedResisted() = incrementDailyStat(KEY_RESISTED_TODAY)
    fun recordGuardedOpened() = incrementDailyStat(KEY_GUARDED_OPENED_TODAY)

    private fun incrementDailyStat(key: String) = edit { e, _ ->
        val today = LocalDate.now().toString()
        if (prefs.getString(KEY_STATS_DATE, "") != today) {
            e.putString(KEY_STATS_DATE, today)
            e.putInt(KEY_RESISTED_TODAY, 0)
            e.putInt(KEY_GUARDED_OPENED_TODAY, 0)
            e.putInt(key, 1)
        } else {
            e.putInt(key, prefs.getInt(key, 0) + 1)
        }
    }

    private fun encodePins(items: List<String>): String = items.joinToString("\n")
    private fun decodePins(raw: String?): List<String> = PinSlots.normalize(
        raw?.split("\n")?.map { it.trim() }.orEmpty(),
        KrnlSettings.MAX_PINS
    )

    private fun encodeMap(map: Map<String, String>): String =
        map.entries.joinToString("\n") { "${it.key}=${it.value}" }

    private fun decodeMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return buildMap {
            for (line in raw.split("\n")) {
                val sep = line.indexOf('=')
                if (sep > 0 && sep < line.lastIndex) {
                    put(line.substring(0, sep), line.substring(sep + 1))
                }
            }
        }
    }

    private companion object {
        const val KEY_THEME_ID = "theme_id"
        const val KEY_PINNED_LIST = "pinned_list"
        const val KEY_HAS_INIT_DEFAULTS = "has_init_defaults_v3"
        const val KEY_HIDDEN_SET = "hidden_set"
        const val KEY_GUARDED_SET = "guarded_set"
        const val KEY_DAILY_BUDGET_MIN = "daily_budget_min"
        const val KEY_PLAYER_MODE = "player_mode"
        const val KEY_LAST_MEDIA_TITLE = "last_media_title"
        const val KEY_LAST_MEDIA_ARTIST = "last_media_artist"
        const val KEY_LAST_MEDIA_PKG = "last_media_pkg"
        const val KEY_LAST_MEDIA_AT = "last_media_at"
        const val KEY_ALIASES_RAW = "aliases_raw"
        const val KEY_HAPTICS = "haptics"
        const val KEY_AUTO_LAUNCH_SINGLE = "auto_launch_single"
        const val KEY_SHOW_NET_SPEED = "show_net_speed"
        const val KEY_GUARD_DELAY_SEC = "guard_delay_sec"
        const val KEY_SCRATCHPAD = "scratchpad"
        const val KEY_RESISTED_TODAY = "resisted_today"
        const val KEY_GUARDED_OPENED_TODAY = "guarded_opened_today"
        const val KEY_STATS_DATE = "stats_date"
    }
}
