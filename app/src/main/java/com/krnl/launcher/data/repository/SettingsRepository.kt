package com.krnl.launcher.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.data.model.WallpaperPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.krnlDataStore: DataStore<Preferences> by preferencesDataStore(name = "krnl_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val WALLPAPER_PRESET = stringPreferencesKey("wallpaper_preset")
        val CUSTOM_WALLPAPER_URI = stringPreferencesKey("custom_wallpaper_uri")
        val WALLPAPER_SCRIM_ALPHA = floatPreferencesKey("wallpaper_scrim_alpha")
        val PINNED_LIST = stringPreferencesKey("pinned_list")
        val HAS_INIT_DEFAULTS = booleanPreferencesKey("has_init_defaults")
        val HIDDEN_SET = stringSetPreferencesKey("hidden_set")
        val GUARDED_SET = stringSetPreferencesKey("guarded_set")
        val ALIASES_RAW = stringPreferencesKey("aliases_raw")
        val CRT_SCANLINES = booleanPreferencesKey("crt_scanlines")
        val GRID_OVERLAY = booleanPreferencesKey("grid_overlay")
        val HAPTICS = booleanPreferencesKey("haptics")
        val AUTO_LAUNCH_SINGLE = booleanPreferencesKey("auto_launch_single")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val SHOW_INDEX_NUMBERS = booleanPreferencesKey("show_index_numbers")
        val GUARD_DELAY_SEC = intPreferencesKey("guard_delay_sec")
        val SCRATCHPAD = stringPreferencesKey("scratchpad")
        val RESISTED_TODAY = intPreferencesKey("resisted_today")
        val GUARDED_OPENED_TODAY = intPreferencesKey("guarded_opened_today")
        val FOCUS_SESSIONS_TODAY = intPreferencesKey("focus_sessions_today")
        val STATS_DATE = stringPreferencesKey("stats_date")
    }

    val settings: Flow<KrnlSettings> = context.krnlDataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            val today = LocalDate.now().toString()
            val savedDate = prefs[Keys.STATS_DATE] ?: ""
            val sameDay = savedDate == today

            KrnlSettings(
                themeId = prefs[Keys.THEME_ID]?.let { KrnlThemeId.fromCliName(it) } ?: KrnlThemeId.TOKYO_NIGHT,
                wallpaperPreset = prefs[Keys.WALLPAPER_PRESET]?.let { WallpaperPreset.fromCliName(it) }
                    ?: WallpaperPreset.TOKYO_RAIN,
                customWallpaperUri = prefs[Keys.CUSTOM_WALLPAPER_URI] ?: "",
                wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM_ALPHA] ?: 0.62f).coerceIn(0.20f, 0.92f),
                pinnedKeys = decodeList(prefs[Keys.PINNED_LIST]),
                hasInitializedDefaults = prefs[Keys.HAS_INIT_DEFAULTS] ?: false,
                hiddenKeys = prefs[Keys.HIDDEN_SET] ?: emptySet(),
                guardedKeys = prefs[Keys.GUARDED_SET] ?: emptySet(),
                aliases = decodeMap(prefs[Keys.ALIASES_RAW]),
                crtScanlines = prefs[Keys.CRT_SCANLINES] ?: true,
                showGridOverlay = prefs[Keys.GRID_OVERLAY] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                autoLaunchSingleMatch = prefs[Keys.AUTO_LAUNCH_SINGLE] ?: true,
                showSeconds = prefs[Keys.SHOW_SECONDS] ?: false,
                use24Hour = prefs[Keys.USE_24_HOUR] ?: true,
                showIndexNumbers = prefs[Keys.SHOW_INDEX_NUMBERS] ?: true,
                guardDelaySeconds = (prefs[Keys.GUARD_DELAY_SEC] ?: 5).coerceIn(3, 15),
                scratchpad = prefs[Keys.SCRATCHPAD] ?: "",
                resistedToday = if (sameDay) (prefs[Keys.RESISTED_TODAY] ?: 0) else 0,
                guardedOpenedToday = if (sameDay) (prefs[Keys.GUARDED_OPENED_TODAY] ?: 0) else 0,
                focusSessionsToday = if (sameDay) (prefs[Keys.FOCUS_SESSIONS_TODAY] ?: 0) else 0,
                statsDate = today
            )
        }

    suspend fun initializeDefaultPinsIfNeeded(apps: List<AppEntry>) {
        if (apps.isEmpty()) return
        context.krnlDataStore.edit { prefs ->
            if (prefs[Keys.HAS_INIT_DEFAULTS] == true) return@edit
            val preferredKeywords = listOf(
                listOf("phone", "dialer", "contacts"),
                listOf("messages", "messaging", "whatsapp", "signal", "telegram"),
                listOf("browser", "chrome", "firefox", "brave", "duckduckgo"),
                listOf("camera"),
                listOf("music", "spotify", "youtube music"),
                listOf("settings")
            )
            val chosen = mutableListOf<String>()
            for (group in preferredKeywords) {
                val match = apps.firstOrNull { app ->
                    !chosen.contains(app.key) &&
                        group.any { kw ->
                            app.label.lowercase().contains(kw) || app.packageName.lowercase().contains(kw)
                        }
                }
                if (match != null) chosen += match.key
            }
            if (chosen.size < 5) {
                apps.filterNot { chosen.contains(it.key) }
                    .take(5 - chosen.size)
                    .forEach { chosen += it.key }
            }
            prefs[Keys.PINNED_LIST] = encodeList(chosen)
            prefs[Keys.HAS_INIT_DEFAULTS] = true
        }
    }

    suspend fun setTheme(themeId: KrnlThemeId) {
        context.krnlDataStore.edit { it[Keys.THEME_ID] = themeId.cliName }
    }

    suspend fun setWallpaperPreset(preset: WallpaperPreset) {
        context.krnlDataStore.edit { it[Keys.WALLPAPER_PRESET] = preset.cliName }
    }

    suspend fun setCustomWallpaperUri(uri: String) {
        context.krnlDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_WALLPAPER_URI] = uri
            if (uri.isNotBlank()) {
                prefs[Keys.WALLPAPER_PRESET] = WallpaperPreset.CUSTOM.cliName
            }
        }
    }

    suspend fun setWallpaperScrimAlpha(alpha: Float) {
        context.krnlDataStore.edit { it[Keys.WALLPAPER_SCRIM_ALPHA] = alpha.coerceIn(0.20f, 0.92f) }
    }

    suspend fun togglePin(appKey: String) {
        context.krnlDataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.PINNED_LIST]).toMutableList()
            if (current.contains(appKey)) {
                current.remove(appKey)
            } else if (current.size < 6) {
                current.add(appKey)
            }
            prefs[Keys.PINNED_LIST] = encodeList(current)
            prefs[Keys.HAS_INIT_DEFAULTS] = true
        }
    }

    suspend fun movePin(appKey: String, delta: Int) {
        context.krnlDataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.PINNED_LIST]).toMutableList()
            val idx = current.indexOf(appKey)
            val target = idx + delta
            if (idx >= 0 && target in current.indices) {
                val item = current.removeAt(idx)
                current.add(target, item)
                prefs[Keys.PINNED_LIST] = encodeList(current)
            }
        }
    }

    suspend fun toggleHidden(appKey: String) {
        context.krnlDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_SET] ?: emptySet()).toMutableSet()
            if (!current.add(appKey)) {
                current.remove(appKey)
            } else {
                val pinned = decodeList(prefs[Keys.PINNED_LIST]).filterNot { it == appKey }
                prefs[Keys.PINNED_LIST] = encodeList(pinned)
            }
            prefs[Keys.HIDDEN_SET] = current
        }
    }

    suspend fun toggleGuarded(appKey: String) {
        context.krnlDataStore.edit { prefs ->
            val current = (prefs[Keys.GUARDED_SET] ?: emptySet()).toMutableSet()
            if (!current.add(appKey)) current.remove(appKey)
            prefs[Keys.GUARDED_SET] = current
        }
    }

    suspend fun setAlias(appKey: String, alias: String) {
        context.krnlDataStore.edit { prefs ->
            val current = decodeMap(prefs[Keys.ALIASES_RAW]).toMutableMap()
            val clean = alias.trim().replace("\n", " ").replace("|", "").replace("=", "")
            if (clean.isEmpty()) {
                current.remove(appKey)
            } else {
                current[appKey] = clean
            }
            prefs[Keys.ALIASES_RAW] = encodeMap(current)
        }
    }

    suspend fun setCrtScanlines(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.CRT_SCANLINES] = enabled }
    }

    suspend fun setGridOverlay(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.GRID_OVERLAY] = enabled }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setAutoLaunchSingleMatch(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.AUTO_LAUNCH_SINGLE] = enabled }
    }

    suspend fun setShowSeconds(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.SHOW_SECONDS] = enabled }
    }

    suspend fun setUse24Hour(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.USE_24_HOUR] = enabled }
    }

    suspend fun setShowIndexNumbers(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.SHOW_INDEX_NUMBERS] = enabled }
    }

    suspend fun setGuardDelaySeconds(seconds: Int) {
        context.krnlDataStore.edit { it[Keys.GUARD_DELAY_SEC] = seconds.coerceIn(3, 15) }
    }

    suspend fun updateScratchpad(text: String) {
        context.krnlDataStore.edit { it[Keys.SCRATCHPAD] = text.take(4000) }
    }

    suspend fun recordGuardedResisted() = incrementDailyStat(Keys.RESISTED_TODAY)
    suspend fun recordGuardedOpened() = incrementDailyStat(Keys.GUARDED_OPENED_TODAY)
    suspend fun recordFocusCompleted() = incrementDailyStat(Keys.FOCUS_SESSIONS_TODAY)

    private suspend fun incrementDailyStat(key: Preferences.Key<Int>) {
        val today = LocalDate.now().toString()
        context.krnlDataStore.edit { prefs ->
            if (prefs[Keys.STATS_DATE] != today) {
                prefs[Keys.STATS_DATE] = today
                prefs[Keys.RESISTED_TODAY] = 0
                prefs[Keys.GUARDED_OPENED_TODAY] = 0
                prefs[Keys.FOCUS_SESSIONS_TODAY] = 0
            }
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    private fun encodeList(items: List<String>): String = items.joinToString("\n")
    private fun decodeList(raw: String?): List<String> =
        raw?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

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
}
