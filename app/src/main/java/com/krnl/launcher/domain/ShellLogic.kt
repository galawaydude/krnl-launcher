package com.krnl.launcher.domain

import com.krnl.launcher.data.model.KrnlThemeId
import kotlin.math.abs
import kotlin.math.pow

object FuzzyMatcher {

    fun score(query: String, target: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 1
        val t = target.lowercase()
        if (t.isEmpty()) return 0

        if (t == q) return 1000
        if (t.startsWith(q)) return 850 - (t.length - q.length).coerceAtMost(100)

        val boundaryIndex = findWordBoundaryMatch(t, q)
        if (boundaryIndex >= 0) return 700 - boundaryIndex.coerceAtMost(100)

        val subIndex = t.indexOf(q)
        if (subIndex >= 0) return 550 - subIndex.coerceAtMost(100)

        var qi = 0
        var consecutive = 0
        var maxConsecutive = 0
        var firstMatch = -1
        for (ti in t.indices) {
            if (t[ti] == q[qi]) {
                if (firstMatch == -1) firstMatch = ti
                qi++
                consecutive++
                if (consecutive > maxConsecutive) maxConsecutive = consecutive
                if (qi == q.length) {
                    val span = (ti - firstMatch + 1).coerceAtLeast(1)
                    val densityBonus = (q.length * 40) / span
                    return 200 + maxConsecutive.coerceAtMost(8) * 20 + densityBonus.coerceAtMost(40)
                }
            } else {
                consecutive = 0
            }
        }
        return 0
    }

    private fun findWordBoundaryMatch(text: String, query: String): Int {
        var idx = text.indexOf(query)
        while (idx >= 0) {
            if (idx == 0 || !text[idx - 1].isLetterOrDigit()) return idx
            idx = text.indexOf(query, idx + 1)
        }
        return -1
    }
}

object MathEvaluator {

    private const val MAX_LEN = 128
    private const val MAX_DEPTH = 32

    fun evaluate(raw: String): Double? {
        val input = raw.replace(" ", "").replace("×", "*").replace("÷", "/")
        if (input.isEmpty() || input.length > MAX_LEN) return null
        return try {
            val parser = Parser(input)
            val result = parser.parseExpression()
            if (parser.hasMore() || result.isNaN() || result.isInfinite()) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun formatResult(value: Double): String {
        if (abs(value) >= 1e15) return String.format(java.util.Locale.US, "%.6g", value)
        val longVal = value.toLong()
        return if (value == longVal.toDouble()) {
            longVal.toString()
        } else {
            String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val s: String) {
        private var pos = 0
        private var depth = 0

        fun hasMore(): Boolean = pos < s.length

        private fun enter() {
            if (++depth > MAX_DEPTH) throw IllegalArgumentException()
        }

        private fun exit() {
            depth--
        }

        fun parseExpression(): Double {
            enter()
            try {
                var x = parseTerm()
                while (pos < s.length) {
                    when (s[pos]) {
                        '+' -> { pos++; x += parseTerm() }
                        '-' -> { pos++; x -= parseTerm() }
                        else -> return x
                    }
                }
                return x
            } finally {
                exit()
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException()
                        x /= d
                    }
                    '%' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException()
                        x %= d
                    }
                    else -> return x
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseUnary()
            if (pos < s.length && s[pos] == '^') {
                enter()
                try {
                    pos++
                    x = x.pow(parsePower())
                } finally {
                    exit()
                }
            }
            return x
        }

        private fun parseUnary(): Double {
            var sign = 1.0
            while (pos < s.length && (s[pos] == '+' || s[pos] == '-')) {
                if (s[pos] == '-') sign = -sign
                pos++
            }
            return sign * parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (pos >= s.length) throw IllegalArgumentException()
            if (s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException()
                pos++
                return x
            }
            val start = pos
            var hasDot = false
            while (pos < s.length && (s[pos].isDigit() || (s[pos] == '.' && !hasDot))) {
                if (s[pos] == '.') hasDot = true
                pos++
            }
            if (start == pos) throw IllegalArgumentException()
            return s.substring(start, pos).toDouble()
        }
    }
}

sealed interface CliResult {
    data object None : CliResult
    data class CalcOutput(val expression: String, val formattedResult: String) : CliResult
    data class SwitchTheme(val themeId: KrnlThemeId) : CliResult
    data object ToggleHiddenVault : CliResult
    data object OpenSystemDeck : CliResult
    data object OpenSettings : CliResult
    data object OpenUpiScan : CliResult
    data object OpenWidgets : CliResult
    data object EnterTileMode : CliResult
    data object OpenAi : CliResult
    data class InfoMessage(val title: String, val lines: List<String>) : CliResult
}

object UnitConverter {

    private val pattern = Regex("""^(-?\d+(?:\.\d+)?)\s*([a-zA-Z°]+)\s+(?:to|in)\s+([a-zA-Z°]+)$""", RegexOption.IGNORE_CASE)

    private val lengthToMeters = mapOf(
        "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
        "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344
    )

    private val weightToGrams = mapOf(
        "mg" to 0.001, "g" to 1.0, "kg" to 1000.0, "oz" to 28.349523125, "lb" to 453.59237, "lbs" to 453.59237
    )

    private val volumeToMl = mapOf(
        "ml" to 1.0, "l" to 1000.0, "floz" to 29.5735296, "cup" to 236.5882365, "gal" to 3785.411784
    )

    private val dataToKb = mapOf(
        "kb" to 1.0, "mb" to 1024.0, "gb" to 1048576.0, "tb" to 1073741824.0
    )

    private val speedToMs = mapOf(
        "ms" to 1.0, "kmh" to (1000.0 / 3600.0), "kph" to (1000.0 / 3600.0), "mph" to (1609.344 / 3600.0)
    )

    fun convert(raw: String): Pair<String, String>? {
        val m = pattern.matchEntire(raw.trim()) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        val from = normalizeUnit(m.groupValues[2])
        val to = normalizeUnit(m.groupValues[3])
        if (from == to) return null

        val temp = convertTemp(v, from, to)
        if (temp != null) {
            return "${MathEvaluator.formatResult(v)} ${displayUnit(from)}" to "${MathEvaluator.formatResult(temp)} ${displayUnit(to)}"
        }

        val tables = listOf(lengthToMeters, weightToGrams, volumeToMl, dataToKb, speedToMs)
        for (table in tables) {
            val f = table[from]
            val t = table[to]
            if (f != null && t != null) {
                val res = v * f / t
                return "${MathEvaluator.formatResult(v)} $from" to "${MathEvaluator.formatResult(res)} $to"
            }
        }
        return null
    }

    private fun normalizeUnit(u: String): String = when (u.lowercase().removePrefix("°")) {
        "meter", "meters", "metre", "metres" -> "m"
        "kilometer", "kilometers", "kilometre", "kilometres", "kms" -> "km"
        "centimeter", "centimeters" -> "cm"
        "millimeter", "millimeters" -> "mm"
        "inch", "inches" -> "in"
        "foot", "feet" -> "ft"
        "yard", "yards" -> "yd"
        "mile", "miles" -> "mi"
        "gram", "grams" -> "g"
        "kilogram", "kilograms", "kgs" -> "kg"
        "pound", "pounds" -> "lb"
        "ounce", "ounces" -> "oz"
        "liter", "liters", "litre", "litres" -> "l"
        "celsius" -> "c"
        "fahrenheit" -> "f"
        "kelvin" -> "k"
        else -> u.lowercase().removePrefix("°")
    }

    private fun displayUnit(u: String): String = when (u) {
        "c" -> "°C"
        "f" -> "°F"
        "k" -> "K"
        else -> u
    }

    private fun convertTemp(v: Double, from: String, to: String): Double? {
        val c = when (from) {
            "c" -> v
            "f" -> (v - 32.0) * 5.0 / 9.0
            "k" -> v - 273.15
            else -> return null
        }
        return when (to) {
            "c" -> c
            "f" -> c * 9.0 / 5.0 + 32.0
            "k" -> c + 273.15
            else -> null
        }
    }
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
            if (value != null) return CliResult.CalcOutput(trimmed, MathEvaluator.formatResult(value))
        }

        UnitConverter.convert(trimmed)?.let { (expr, formatted) ->
            return CliResult.CalcOutput(expr, formatted)
        }

        if (!trimmed.startsWith(">") && !trimmed.startsWith("/")) return CliResult.None

        val cmdLine = trimmed.drop(1).trim()
        if (cmdLine.isEmpty()) return helpMessage()

        val parts = cmdLine.split(Regex("\\s+"))
        val verb = parts[0].lowercase()
        val arg = parts.drop(1).joinToString(" ").lowercase().ifBlank { null }

        return when (verb) {
            "theme", "t" -> {
                val matched = arg?.let { KrnlThemeId.fromCliName(it) }
                if (matched != null) {
                    CliResult.SwitchTheme(matched)
                } else {
                    CliResult.InfoMessage(
                        "THEMES",
                        listOf(
                            "Usage: > theme <name>",
                            "tokyo | braun | obsidian | gruvbox | dracula",
                            "catppuccin | nord | sage | amber | paper"
                        )
                    )
                }
            }
            "hidden", "vault" -> CliResult.ToggleHiddenVault
            "sys", "wellbeing", "status" -> CliResult.OpenSystemDeck
            "settings", "config", "cfg" -> CliResult.OpenSettings
            "pay", "upi", "scan" -> CliResult.OpenUpiScan
            "widgets", "notes", "write" -> CliResult.OpenWidgets
            "tile", "layout", "wayland" -> CliResult.EnterTileMode
            "ai", "ask", "agent" -> CliResult.OpenAi
            "help", "?" -> helpMessage()
            else -> CliResult.InfoMessage(
                "UNKNOWN COMMAND: $verb",
                listOf("Type > help to see available commands.")
            )
        }
    }

    private fun helpMessage(): CliResult.InfoMessage = CliResult.InfoMessage(
        title = "KRNL COMMANDS",
        lines = listOf(
            "= 24 * 7         Inline calculator",
            "10 km to mi      Offline unit converter",
            "> ai             Open native AI agent",
            "> tile           Wayland tiling layout editor",
            "> pay            Launch UPI QR scanner",
            "> notes          Open Write & UPI page",
            "> theme <name>   tokyo, braun, obsidian, gruvbox...",
            "> hidden         Toggle hidden apps vault",
            "> wellbeing      Open Screen Time details",
            "> settings       Open configuration"
        )
    )
}
