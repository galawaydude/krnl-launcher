package com.krnl.launcher.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.krnl.launcher.domain.StartLayout
import com.krnl.launcher.domain.StartTile
import com.krnl.launcher.domain.TileSize
import com.krnl.launcher.util.StateHolder

data class StartPrefs(
    val tiles: List<StartTile> = emptyList(),
    val initialized: Boolean = false,
    val accent: String = "cobalt",
    val light: Boolean = false,
    val moreTiles: Boolean = false,
    val haptics: Boolean = true,
    val appColors: Boolean = true,
    val upiApp: String = "",
    val rounded: Boolean = false
)

class StartRepository(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("krnl_start", Context.MODE_PRIVATE)
    val state = StateHolder(read())

    private fun read() = StartPrefs(
        tiles = StartLayout.decode(prefs.getString(K_TILES, null)),
        initialized = prefs.getBoolean(K_INIT, false),
        accent = prefs.getString(K_ACCENT, null) ?: "cobalt",
        light = prefs.getBoolean(K_LIGHT, false),
        moreTiles = prefs.getBoolean(K_MORE, false),
        haptics = prefs.getBoolean(K_HAPTICS, true),
        appColors = prefs.getBoolean(K_APPCOL, true),
        upiApp = prefs.getString(K_UPI, null) ?: "",
        rounded = prefs.getBoolean(K_ROUND, false)
    )

    @Synchronized
    private fun write(block: SharedPreferences.Editor.() -> Unit) {
        prefs.edit().apply(block).apply()
        state.value = read()
    }

    @Synchronized
    fun updateTiles(transform: (List<StartTile>) -> List<StartTile>) {
        val current = state.value.tiles
        val next = transform(current)
        if (next == current && state.value.initialized) return
        write {
            putString(K_TILES, StartLayout.encode(next))
            putBoolean(K_INIT, true)
        }
    }

    fun seedIfNeeded(defaults: List<Pair<String, TileSize>>) {
        if (state.value.initialized) return
        updateTiles { defaults.distinctBy { it.first }.map { StartTile(it.first, it.second) } }
    }

    @Synchronized
    fun migrateOnce(flag: String, transform: (List<StartTile>) -> List<StartTile>) {
        if (!state.value.initialized || prefs.getBoolean("m_$flag", false)) return
        val next = transform(state.value.tiles)
        write {
            putString(K_TILES, StartLayout.encode(next))
            putBoolean("m_$flag", true)
        }
    }

    fun setAccent(name: String) = write { putString(K_ACCENT, name) }
    fun setLight(light: Boolean) = write { putBoolean(K_LIGHT, light) }
    fun setMoreTiles(more: Boolean) = write { putBoolean(K_MORE, more) }
    fun setHaptics(on: Boolean) = write { putBoolean(K_HAPTICS, on) }
    fun setAppColors(on: Boolean) = write { putBoolean(K_APPCOL, on) }
    fun setUpiApp(pkg: String) = write { putString(K_UPI, pkg) }
    fun setRounded(on: Boolean) = write { putBoolean(K_ROUND, on) }

    fun lastWallpaperArgb(): Int = prefs.getInt(K_WALL, 0)
    fun setLastWallpaperArgb(argb: Int) = prefs.edit().putInt(K_WALL, argb).apply()

    private companion object {
        const val K_TILES = "tiles_v5"
        const val K_INIT = "init_v5"
        const val K_ACCENT = "accent"
        const val K_LIGHT = "light"
        const val K_MORE = "more_tiles_v2"
        const val K_HAPTICS = "haptics"
        const val K_WALL = "wall_argb"
        const val K_APPCOL = "app_colors"
        const val K_UPI = "upi_app"
        const val K_ROUND = "rounded"
    }
}
