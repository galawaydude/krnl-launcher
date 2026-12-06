package com.krnl.launcher.domain

import com.krnl.launcher.data.model.KrnlThemeId

sealed interface AgentIntent {
    data class Answer(val title: String, val body: String) : AgentIntent
    data class LaunchAppQuery(val query: String) : AgentIntent
    data class SaveNote(val content: String) : AgentIntent
    data class SwitchTheme(val themeId: KrnlThemeId) : AgentIntent
    data object LaunchUpiScan : AgentIntent
    data object OpenScreenTime : AgentIntent
    data object EnterTileMode : AgentIntent
    data object OpenSettings : AgentIntent
    data class ToggleGuardApp(val query: String) : AgentIntent
    data class ToggleHideApp(val query: String) : AgentIntent
    data class ForwardToAi(val prompt: String) : AgentIntent
}

object LocalAgent {

    fun interpret(raw: String): AgentIntent {
        val text = raw.trim()
        if (text.isEmpty()) return AgentIntent.Answer("KRNL AGENT", "Ask an AI app or run a local device action.")
        val lower = text.lowercase()

        UnitConverter.convert(text)?.let { (expr, formatted) ->
            return AgentIntent.Answer("CONVERT", "$expr = $formatted")
        }

        if (text.startsWith("=")) {
            val expr = text.removePrefix("=").trim()
            MathEvaluator.evaluate(expr)?.let {
                return AgentIntent.Answer("CALC", "$expr = ${MathEvaluator.formatResult(it)}")
            }
        }
        if (text.any { it in "+-*/%^" } && text.all { it.isDigit() || it in "+-*/%^(). " }) {
            MathEvaluator.evaluate(text)?.let {
                return AgentIntent.Answer("CALC", "$text = ${MathEvaluator.formatResult(it)}")
            }
        }

        if (lower in setOf("pay", "scan", "upi", "scan qr", "pay upi", "upi scan")) {
            return AgentIntent.LaunchUpiScan
        }

        if (lower in setOf("tile", "tiling", "layout", "edit layout", "wayland", "split")) {
            return AgentIntent.EnterTileMode
        }

        if (lower in setOf("settings", "config", "cfg", "open settings")) {
            return AgentIntent.OpenSettings
        }

        if ("screen time" in lower || lower in setOf("usage", "wellbeing", "breaks", "my usage")) {
            return AgentIntent.OpenScreenTime
        }

        for (prefix in listOf("note ", "write ", "remember ", "jot ")) {
            if (lower.startsWith(prefix)) {
                val body = text.drop(prefix.length).trim()
                if (body.isNotEmpty()) return AgentIntent.SaveNote(body)
            }
        }

        for (prefix in listOf("theme ", "switch theme to ", "set theme ", "switch to ")) {
            if (lower.startsWith(prefix)) {
                val arg = text.drop(prefix.length).trim()
                KrnlThemeId.fromCliName(arg)?.let { return AgentIntent.SwitchTheme(it) }
            }
        }

        for (prefix in listOf("open ", "launch ", "start ")) {
            if (lower.startsWith(prefix)) {
                val q = text.drop(prefix.length).trim()
                if (q.isNotEmpty() && !q.contains(' ')) return AgentIntent.LaunchAppQuery(q)
                if (q.isNotEmpty() && q.length <= 24) return AgentIntent.LaunchAppQuery(q)
            }
        }

        for (prefix in listOf("guard ", "pause ", "shield ")) {
            if (lower.startsWith(prefix)) {
                val q = text.drop(prefix.length).trim()
                if (q.isNotEmpty()) return AgentIntent.ToggleGuardApp(q)
            }
        }

        for (prefix in listOf("hide ")) {
            if (lower.startsWith(prefix)) {
                val q = text.drop(prefix.length).trim()
                if (q.isNotEmpty()) return AgentIntent.ToggleHideApp(q)
            }
        }

        return AgentIntent.ForwardToAi(text)
    }
}
