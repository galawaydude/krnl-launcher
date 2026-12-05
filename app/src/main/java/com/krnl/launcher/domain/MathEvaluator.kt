package com.krnl.launcher.domain

import kotlin.math.pow

/**
 * Pure, safe recursive-descent arithmetic evaluator supporting +, -, *, /, %, ^, and parentheses.
 * Zero external dependencies, zero reflection, zero crash risk.
 */
object MathEvaluator {

    fun evaluate(raw: String): Double? {
        val input = raw.replace(" ", "").replace("×", "*").replace("÷", "/")
        if (input.isEmpty()) return null
        return try {
            val parser = Parser(input)
            val result = parser.parseExpression()
            if (parser.hasMore() || result.isNaN() || result.isInfinite()) null else result
        } catch (_: Exception) {
            null
        }
    }

    fun formatResult(value: Double): String {
        val longVal = value.toLong()
        return if (value == longVal.toDouble()) {
            longVal.toString()
        } else {
            String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
        }
    }

    private class Parser(private val s: String) {
        private var pos = 0

        fun hasMore(): Boolean = pos < s.length

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("Division by zero")
                        x /= d
                    }
                    '%' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("Modulo by zero")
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
                pos++
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseUnary(): Double {
            if (pos < s.length && s[pos] == '+') {
                pos++
                return parseUnary()
            }
            if (pos < s.length && s[pos] == '-') {
                pos++
                return -parseUnary()
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (pos >= s.length) throw IllegalArgumentException("Unexpected end")
            if (s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos >= s.length || s[pos] != ')') throw IllegalArgumentException("Missing ')'")
                pos++
                return x
            }
            val start = pos
            var hasDot = false
            while (pos < s.length && (s[pos].isDigit() || (s[pos] == '.' && !hasDot))) {
                if (s[pos] == '.') hasDot = true
                pos++
            }
            if (start == pos) throw IllegalArgumentException("Expected number")
            return s.substring(start, pos).toDouble()
        }
    }
}
