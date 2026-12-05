package com.krnl.launcher.domain

import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.data.model.WallpaperPreset

sealed interface CliResult {
    data object None : CliResult
    data class CalcOutput(val expression: String, val formattedResult: String) : CliResult
    data class StartFocus(val minutes: Int) : CliResult
    data object StopFocus : CliResult
    data class SwitchTheme(val themeId: KrnlThemeId) : CliResult
    data class SwitchWallpaper(val preset: WallpaperPreset) : CliResult
    data object ToggleHiddenVault : CliResult
    data object OpenSystemDeck : CliResult
    data object OpenSettings : CliResult
    data object ToggleCrt : CliResult
    data class InfoMessage(val title: String, val lines: List<String>) : CliResult
}

object CommandParser {

    fun parse(rawInput: String): CliResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return CliResult.None

        if (trimmed.startsWith("=")) {
            val expr = trimmed.removePrefix("=").trim()
            val value = MathEvaluator.evaluate(expr)
            return if (value != null) {
                CliResult.CalcOutput(expr, MathEvaluator.formatResult(value))
            } else {
                CliResult.InfoMessage("CALC", listOf("Type an expression, e.g. = 24 * 7"))
            }
        }

        if (trimmed.startsWith("calc ", ignoreCase = true)) {
            val expr = trimmed.drop(5).trim()
            val value = MathEvaluator.evaluate(expr)
            return if (value != null) {
                CliResult.CalcOutput(expr, MathEvaluator.formatResult(value))
            } else {
                CliResult.InfoMessage("CALC", listOf("Invalid expression: $expr"))
            }
        }

        if (trimmed.any { it in "+-*/%^" } && trimmed.all { it.isDigit() || it in "+-*/%^(). " }) {
            val value = MathEvaluator.evaluate(trimmed)
            if (value != null) {
                return CliResult.CalcOutput(trimmed, MathEvaluator.formatResult(value))
            }
        }

        if (!trimmed.startsWith(">") && !trimmed.startsWith("/")) {
            return CliResult.None
        }

        val cmdLine = trimmed.drop(1).trim()
        if (cmdLine.isEmpty()) return helpMessage()

        val parts = cmdLine.split(Regex("\\s+"))
        val verb = parts[0].lowercase()
        val arg = parts.drop(1).joinToString(" ").lowercase().ifBlank { null }

        return when (verb) {
            "focus", "pomo" -> {
                val mins = arg?.toIntOrNull()?.coerceIn(1, 180) ?: 25
                CliResult.StartFocus(mins)
            }
            "stop", "unfocus" -> CliResult.StopFocus
            "theme", "t" -> {
                val matched = arg?.let { KrnlThemeId.fromCliName(it) }
                if (matched != null) {
                    CliResult.SwitchTheme(matched)
                } else {
                    CliResult.InfoMessage(
                        "THEMES",
                        listOf(
                            "Usage: > theme <name>",
                            "tokyo | mono | catppuccin | dracula | gruvbox",
                            "nord | phosphor | amber | cyber | paper"
                        )
                    )
                }
            }
            "wp", "wallpaper", "wall" -> {
                val matched = arg?.let { WallpaperPreset.fromCliName(it) }
                if (matched != null) {
                    CliResult.SwitchWallpaper(matched)
                } else {
                    CliResult.InfoMessage(
                        "WALLPAPERS",
                        listOf(
                            "Usage: > wp <preset>",
                            "none | tokyo_rain | rooftop_dusk | sakura_moon"
                        )
                    )
                }
            }
            "hidden", "vault" -> CliResult.ToggleHiddenVault
            "sys", "status", "htop" -> CliResult.OpenSystemDeck
            "settings", "config", "cfg" -> CliResult.OpenSettings
            "crt", "scanlines" -> CliResult.ToggleCrt
            "help", "?" -> helpMessage()
            else -> CliResult.InfoMessage(
                "UNKNOWN COMMAND: $verb",
                listOf("Type > help to see available KRNL commands.")
            )
        }
    }

    private fun helpMessage(): CliResult.InfoMessage = CliResult.InfoMessage(
        title = "KRNL SHELL COMMANDS",
        lines = listOf(
            "= 24 * 7         Inline calculator",
            "> focus [min]    Start deep focus timer",
            "> stop           Stop active focus timer",
            "> theme <name>   tokyo, dracula, gruvbox, nord, mono...",
            "> wp <preset>    none, tokyo_rain, rooftop_dusk, sakura_moon",
            "> hidden         Toggle hidden apps vault",
            "> crt            Toggle CRT scanline filter",
            "> sys            Jump to telemetry & focus deck",
            "> settings       Open KRNL configuration"
        )
    )
}
