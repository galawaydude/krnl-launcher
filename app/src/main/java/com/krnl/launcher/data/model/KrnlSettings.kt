package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable

enum class KrnlThemeId(val cliName: String, val displayName: String, val tagline: String) {
    TOKYO_NIGHT("tokyo", "TOKYO NIGHT", "Neon indigo skyline & electric blue"),
    MONO("mono", "MONO // OLED", "Pure black hardware minimalism"),
    CATPPUCCIN("catppuccin", "CATPPUCCIN MOCHA", "Velvet midnight & pastel mauve"),
    DRACULA("dracula", "DRACULA", "Deep purple terminal & neon pink"),
    GRUVBOX("gruvbox", "GRUVBOX DARK", "Retro warm groove & burnt amber"),
    NORD("nord", "NORD FROST", "Arctic slate & crisp glacier cyan"),
    PHOSPHOR("phosphor", "PHOSPHOR", "CRT mint terminal glow"),
    AMBER("amber", "AMBER", "Warm vintage workstation"),
    CYBER("cyber", "CYBER // 2077", "Midnight deck & electric cyan"),
    PAPER("paper", "E-INK // PAPER", "Matte daylight calm");

    companion object {
        fun fromCliName(raw: String): KrnlThemeId? {
            val normalized = raw.trim().lowercase().replace(" ", "").replace("_", "").replace("-", "")
            return entries.firstOrNull {
                val cli = it.cliName.lowercase()
                val enumNorm = it.name.lowercase().replace("_", "")
                cli == normalized || enumNorm == normalized ||
                    (normalized == "tokyonight" && it == TOKYO_NIGHT) ||
                    (normalized == "mocha" && it == CATPPUCCIN)
            }
        }
    }
}

enum class WallpaperPreset(val cliName: String, val displayName: String, val subtitle: String) {
    NONE("none", "SOLID // PURE", "Zero distraction pure theme canvas"),
    TOKYO_RAIN("tokyo_rain", "TOKYO RAIN", "Neon rainy alley anime backdrop"),
    ROOFTOP_DUSK("rooftop_dusk", "ROOFTOP DUSK", "90s lo-fi amber skyline anime"),
    SAKURA_MOON("sakura_moon", "SAKURA MOON", "Obsidian moonlit cherry blossoms"),
    CUSTOM("custom", "CUSTOM IMAGE", "Any Wallhaven or gallery image");

    companion object {
        fun fromCliName(raw: String): WallpaperPreset? {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.cliName == n || it.name.lowercase() == n }
        }
    }
}

@Immutable
data class KrnlSettings(
    val themeId: KrnlThemeId = KrnlThemeId.TOKYO_NIGHT,
    val wallpaperPreset: WallpaperPreset = WallpaperPreset.TOKYO_RAIN,
    val customWallpaperUri: String = "",
    val wallpaperScrimAlpha: Float = 0.62f,
    val pinnedKeys: List<String> = emptyList(),
    val hasInitializedDefaults: Boolean = false,
    val hiddenKeys: Set<String> = emptySet(),
    val guardedKeys: Set<String> = emptySet(),
    val aliases: Map<String, String> = emptyMap(),
    val crtScanlines: Boolean = true,
    val showGridOverlay: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoLaunchSingleMatch: Boolean = true,
    val showSeconds: Boolean = false,
    val use24Hour: Boolean = true,
    val showIndexNumbers: Boolean = true,
    val guardDelaySeconds: Int = 5,
    val scratchpad: String = "",
    val resistedToday: Int = 0,
    val guardedOpenedToday: Int = 0,
    val focusSessionsToday: Int = 0,
    val statsDate: String = ""
)
