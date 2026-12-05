package com.krnl.launcher.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.krnl.launcher.data.model.AppEntry
import com.krnl.launcher.data.model.KrnlSettings
import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.domain.PlayerMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalDate

private val Context.krnlDataStore: DataStore<Preferences> by preferencesDataStore(name = "krnl_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val PINNED_LIST = stringPreferencesKey("pinned_list")
        val HAS_INIT_DEFAULTS = booleanPreferencesKey("has_init_defaults_v2")
        val HIDDEN_SET = stringSetPreferencesKey("hidden_set")
        val GUARDED_SET = stringSetPreferencesKey("guarded_set")
        val SUGGEST_BLOCK_SET = stringSetPreferencesKey("suggest_block_set")
        val DAILY_BUDGET_MIN = intPreferencesKey("daily_budget_min")
        val PLAYER_MODE = stringPreferencesKey("player_mode")
        val LAST_MEDIA_TITLE = stringPreferencesKey("last_media_title")
        val LAST_MEDIA_ARTIST = stringPreferencesKey("last_media_artist")
        val LAST_MEDIA_PKG = stringPreferencesKey("last_media_pkg")
        val LAST_MEDIA_AT = longPreferencesKey("last_media_at")
        val ALIASES_RAW = stringPreferencesKey("aliases_raw")
        val HAPTICS = booleanPreferencesKey("haptics")
        val AUTO_LAUNCH_SINGLE = booleanPreferencesKey("auto_launch_single")
        val SHOW_NET_SPEED = booleanPreferencesKey("show_net_speed")
        val GUARD_DELAY_SEC = intPreferencesKey("guard_delay_sec")
        val SCRATCHPAD = stringPreferencesKey("scratchpad")
        val RESISTED_TODAY = intPreferencesKey("resisted_today")
        val GUARDED_OPENED_TODAY = intPreferencesKey("guarded_opened_today")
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
                pinnedKeys = decodeList(prefs[Keys.PINNED_LIST]),
                hasInitializedDefaults = prefs[Keys.HAS_INIT_DEFAULTS] ?: false,
                hiddenKeys = prefs[Keys.HIDDEN_SET] ?: emptySet(),
                guardedKeys = prefs[Keys.GUARDED_SET] ?: emptySet(),
                suggestionBlocklist = prefs[Keys.SUGGEST_BLOCK_SET] ?: emptySet(),
                aliases = decodeMap(prefs[Keys.ALIASES_RAW]),
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                autoLaunchSingleMatch = prefs[Keys.AUTO_LAUNCH_SINGLE] ?: true,
                showNetworkSpeed = prefs[Keys.SHOW_NET_SPEED] ?: true,
                guardDelaySeconds = (prefs[Keys.GUARD_DELAY_SEC] ?: 5).coerceIn(3, 15),
                dailyBudgetMinutes = (prefs[Keys.DAILY_BUDGET_MIN] ?: 180).coerceIn(30, 720),
                playerMode = PlayerMode.from(prefs[Keys.PLAYER_MODE]),
                lastMediaTitle = prefs[Keys.LAST_MEDIA_TITLE] ?: "",
                lastMediaArtist = prefs[Keys.LAST_MEDIA_ARTIST] ?: "",
                lastMediaPackage = prefs[Keys.LAST_MEDIA_PKG] ?: "",
                lastMediaAtMs = prefs[Keys.LAST_MEDIA_AT] ?: 0L,
                scratchpad = prefs[Keys.SCRATCHPAD] ?: "",
                resistedToday = if (sameDay) (prefs[Keys.RESISTED_TODAY] ?: 0) else 0,
                guardedOpenedToday = if (sameDay) (prefs[Keys.GUARDED_OPENED_TODAY] ?: 0) else 0,
                statsDate = today
            )
        }

    suspend fun initializeDefaultPinsIfNeeded(apps: List<AppEntry>) {
        if (apps.isEmpty()) return
        context.krnlDataStore.edit { prefs ->
            if (prefs[Keys.HAS_INIT_DEFAULTS] == true) return@edit
            val preferredKeywords = listOf(
                listOf("dialer", "phone", "telecom"),
                listOf("messaging", "messages", "mms", "sms", "signal", "whatsapp", "telegram"),
                listOf("camera"),
                listOf("browser", "chrome", "firefox", "brave", "duckduckgo", "vivaldi"),
                listOf("notes", "keep", "obsidian", "notion"),
                listOf("photos", "gallery"),
                listOf("maps", "osmand", "waze"),
                listOf("deskclock", "clock"),
                listOf("contacts"),
                listOf("documentsui", "files", "filemanager")
            )
            val chosen = mutableListOf<String>()
            for (group in preferredKeywords) {
                val match = group.firstNotNullOfOrNull { kw ->
                    apps.firstOrNull { app ->
                        !chosen.contains(app.key) && !app.isWorkProfile &&
                            (app.label.lowercase().contains(kw) || app.packageName.lowercase().contains(kw))
                    }
                }
                if (match != null) chosen += match.key
            }
            if (chosen.size < KrnlSettings.MAX_PINS) {
                apps.filterNot { chosen.contains(it.key) || it.isWorkProfile }
                    .take(KrnlSettings.MAX_PINS - chosen.size)
                    .forEach { chosen += it.key }
            }
            prefs[Keys.PINNED_LIST] = encodeList(chosen.take(KrnlSettings.MAX_PINS))
            prefs[Keys.HAS_INIT_DEFAULTS] = true
        }
    }

    suspend fun setTheme(themeId: KrnlThemeId) {
        context.krnlDataStore.edit { it[Keys.THEME_ID] = themeId.cliName }
    }

    suspend fun togglePin(appKey: String) {
        context.krnlDataStore.edit { prefs ->
            val current = decodeList(prefs[Keys.PINNED_LIST]).toMutableList()
            if (current.contains(appKey)) {
                current.remove(appKey)
            } else if (current.size < KrnlSettings.MAX_PINS) {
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
            if (clean.isEmpty()) current.remove(appKey) else current[appKey] = clean
            prefs[Keys.ALIASES_RAW] = encodeMap(current)
        }
    }

    suspend fun toggleSuggestionBlocked(packageName: String) {
        context.krnlDataStore.edit { prefs ->
            val current = (prefs[Keys.SUGGEST_BLOCK_SET] ?: emptySet()).toMutableSet()
            if (!current.add(packageName)) current.remove(packageName)
            prefs[Keys.SUGGEST_BLOCK_SET] = current
        }
    }

    suspend fun setDailyBudgetMinutes(minutes: Int) {
        context.krnlDataStore.edit { it[Keys.DAILY_BUDGET_MIN] = minutes.coerceIn(30, 720) }
    }

    suspend fun setPlayerMode(mode: PlayerMode) {
        context.krnlDataStore.edit { it[Keys.PLAYER_MODE] = mode.name }
    }

    suspend fun recordMedia(title: String, artist: String, packageName: String, atMs: Long) {
        context.krnlDataStore.edit { prefs ->
            prefs[Keys.LAST_MEDIA_TITLE] = title.take(200)
            prefs[Keys.LAST_MEDIA_ARTIST] = artist.take(200)
            prefs[Keys.LAST_MEDIA_PKG] = packageName
            prefs[Keys.LAST_MEDIA_AT] = atMs
        }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setAutoLaunchSingleMatch(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.AUTO_LAUNCH_SINGLE] = enabled }
    }

    suspend fun setShowNetworkSpeed(enabled: Boolean) {
        context.krnlDataStore.edit { it[Keys.SHOW_NET_SPEED] = enabled }
    }

    suspend fun setGuardDelaySeconds(seconds: Int) {
        context.krnlDataStore.edit { it[Keys.GUARD_DELAY_SEC] = seconds.coerceIn(3, 15) }
    }

    suspend fun updateScratchpad(text: String) {
        context.krnlDataStore.edit { it[Keys.SCRATCHPAD] = text.take(4000) }
    }

    suspend fun recordGuardedResisted() = incrementDailyStat(Keys.RESISTED_TODAY)
    suspend fun recordGuardedOpened() = incrementDailyStat(Keys.GUARDED_OPENED_TODAY)

    private suspend fun incrementDailyStat(key: Preferences.Key<Int>) {
        val today = LocalDate.now().toString()
        context.krnlDataStore.edit { prefs ->
            if (prefs[Keys.STATS_DATE] != today) {
                prefs[Keys.STATS_DATE] = today
                prefs[Keys.RESISTED_TODAY] = 0
                prefs[Keys.GUARDED_OPENED_TODAY] = 0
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
