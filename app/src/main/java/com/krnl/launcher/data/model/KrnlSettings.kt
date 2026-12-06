package com.krnl.launcher.data.model

import androidx.compose.runtime.Immutable
import com.krnl.launcher.data.repository.IconPackRepository
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.domain.TileNode
import com.krnl.launcher.domain.TileTree
import com.krnl.launcher.domain.WriteNote

enum class KrnlThemeId(val cliName: String, val displayName: String, val tagline: String) {
    TOKYO_NIGHT("cyan", "LUMIA CYAN", "ClearBlack AMOLED & Nokia cyan"),
    OBSIDIAN("orange", "LUMIA ORANGE", "ClearBlack AMOLED & Lumia 930 orange"),
    NORD("cobalt", "LUMIA COBALT", "ClearBlack AMOLED & WP8 cobalt blue"),
    SAGE("emerald", "LUMIA EMERALD", "ClearBlack AMOLED & emerald green"),
    DRACULA("magenta", "LUMIA MAGENTA", "ClearBlack AMOLED & vivid magenta"),
    AMBER("amber", "LUMIA AMBER", "ClearBlack AMOLED & Lumia 1020 amber"),
    GRUVBOX("crimson", "LUMIA CRIMSON", "ClearBlack AMOLED & deep crimson"),
    CATPPUCCIN("indigo", "LUMIA INDIGO", "ClearBlack AMOLED & electric indigo"),
    BRAUN_STONE("teal", "LUMIA TEAL", "ClearBlack AMOLED & Metro teal"),
    PAPER("light", "LUMIA LIGHT", "Pure daylight white & WP8 cobalt");

    companion object {
        fun fromCliName(raw: String): KrnlThemeId? {
            val n = raw.trim().lowercase().replace(" ", "").replace("_", "").replace("-", "")
            return entries.firstOrNull {
                it.cliName == n ||
                    it.name.lowercase().replace("_", "") == n ||
                    (n in setOf("tokyo", "tokyonight", "lumia", "lumiacyan") && it == TOKYO_NIGHT) ||
                    (n in setOf("mono", "obsidian", "lumiaorange") && it == OBSIDIAN) ||
                    (n in setOf("nord", "lumiacobalt", "blue") && it == NORD) ||
                    (n in setOf("sage", "green", "lumiaemerald") && it == SAGE) ||
                    (n in setOf("dracula", "pink", "lumiamagenta") && it == DRACULA) ||
                    (n in setOf("amber", "yellow", "lumiaamber") && it == AMBER) ||
                    (n in setOf("gruvbox", "red", "lumiacrimson") && it == GRUVBOX) ||
                    (n in setOf("catppuccin", "mocha", "purple", "lumiaindigo") && it == CATPPUCCIN) ||
                    (n in setOf("braun", "stone", "braunstone", "lumiareal", "lumiasteal", "lumiareal") && it == BRAUN_STONE) ||
                    (n in setOf("paper", "white", "lumialight") && it == PAPER)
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
    val statsDate: String = "",
    val upiPackage: String = "",
    val showUpiInHeader: Boolean = true,
    val hideStatusBar: Boolean = false,
    val syncHomeWallpaper: Boolean = true,
    val aiPackage: String = "",
    val iconPackId: String = IconPackRepository.ID_SYSTEM,
    val tileTree: TileNode = TileTree.defaultLayout(),
    val notes: List<WriteNote> = emptyList(),
    val activeNoteId: String = ""
) {
    companion object {
        const val MAX_PINS = 16
        const val PRIMARY_PINS = 8
    }
}
