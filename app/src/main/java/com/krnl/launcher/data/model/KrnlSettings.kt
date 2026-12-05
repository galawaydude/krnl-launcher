package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable
import com.krnl.launcher.domain.PlayerMode

enum class KrnlThemeId(val cliName: String, val displayName: String, val tagline: String) {
    TOKYO_NIGHT("tokyo", "TOKYO NIGHT", "Deep matte indigo & electric blue"),
    BRAUN_STONE("braun", "BRAUN STONE", "Warm Dieter Rams matte stone & orange"),
    OBSIDIAN("obsidian", "OBSIDIAN OLED", "Pure black hardware & signal orange"),
    GRUVBOX("gruvbox", "GRUVBOX DARK", "Warm charcoal & burnt amber"),
    DRACULA("dracula", "DRACULA", "Deep violet slate & neon pink"),
    CATPPUCCIN("catppuccin", "CATPPUCCIN MOCHA", "Velvet midnight & pastel mauve"),
    NORD("nord", "NORD SLATE", "Arctic matte slate & frost cyan"),
    SAGE("sage", "SAGE MATTE", "Calm olive pocket-LCD matte"),
    AMBER("amber", "AMBER NIGHT", "Deep warm black & amber glow"),
    PAPER("paper", "PAPER INK", "Crisp daylight white & cobalt");

    companion object {
        fun fromCliName(raw: String): KrnlThemeId? {
            val n = raw.trim().lowercase().replace(" ", "").replace("_", "").replace("-", "")
            return entries.firstOrNull {
                it.cliName == n ||
                    it.name.lowercase().replace("_", "") == n ||
                    (n == "tokyonight" && it == TOKYO_NIGHT) ||
                    (n == "mono" && it == OBSIDIAN) ||
                    (n == "stone" && it == BRAUN_STONE) ||
                    (n == "mocha" && it == CATPPUCCIN)
            }
        }
    }
}

@Immutable
data class KrnlSettings(
    val themeId: KrnlThemeId = KrnlThemeId.TOKYO_NIGHT,
    val pinnedKeys: List<String> = emptyList(),
    val hasInitializedDefaults: Boolean = false,
    val hiddenKeys: Set<String> = emptySet(),
    val guardedKeys: Set<String> = emptySet(),
    val suggestionBlocklist: Set<String> = emptySet(),
    val aliases: Map<String, String> = emptyMap(),
    val hapticsEnabled: Boolean = true,
    val autoLaunchSingleMatch: Boolean = true,
    val showNetworkSpeed: Boolean = true,
    val guardDelaySeconds: Int = 5,
    val dailyBudgetMinutes: Int = 180,
    val playerMode: PlayerMode = PlayerMode.AUTO,
    val lastMediaTitle: String = "",
    val lastMediaArtist: String = "",
    val lastMediaPackage: String = "",
    val lastMediaAtMs: Long = 0L,
    val scratchpad: String = "",
    val resistedToday: Int = 0,
    val guardedOpenedToday: Int = 0,
    val statsDate: String = ""
) {
    companion object {
        const val MAX_PINS = 10
        const val PRIMARY_PINS = 6
    }
}
