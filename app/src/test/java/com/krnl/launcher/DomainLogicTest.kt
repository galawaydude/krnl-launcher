package com.krnl.launcher

import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.data.model.WallpaperPreset
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.domain.CommandParser
import com.krnl.launcher.domain.FuzzyMatcher
import com.krnl.launcher.domain.MathEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLogicTest {

    @Test
    fun fuzzyMatcherPrioritizesExactAndPrefix() {
        val exact = FuzzyMatcher.score("signal", "Signal")
        val prefix = FuzzyMatcher.score("sig", "Signal")
        val subseq = FuzzyMatcher.score("sgnl", "Signal")
        val miss = FuzzyMatcher.score("xyz", "Signal")

        assertTrue(exact > prefix)
        assertTrue(prefix > subseq)
        assertTrue(subseq > 0)
        assertEquals(0, miss)
    }

    @Test
    fun mathEvaluatorHandlesPrecedenceAndParens() {
        assertEquals(168.0, MathEvaluator.evaluate("24 * 7")!!, 1e-6)
        assertEquals(14.0, MathEvaluator.evaluate("2 + 3 * 4")!!, 1e-6)
        assertEquals(20.0, MathEvaluator.evaluate("(2 + 3) * 4")!!, 1e-6)
        assertEquals(8.0, MathEvaluator.evaluate("2 ^ 3")!!, 1e-6)
        assertNull(MathEvaluator.evaluate("10 / 0"))
        assertEquals("42", MathEvaluator.formatResult(42.0))
        assertEquals("3.5", MathEvaluator.formatResult(3.5))
    }

    @Test
    fun commandParserRecognizesShellCommandsThemesAndWallpapers() {
        val calc = CommandParser.parse("= 15 * 4")
        assertTrue(calc is CliResult.CalcOutput)
        assertEquals("60", (calc as CliResult.CalcOutput).formattedResult)

        assertEquals(CliResult.StartFocus(45), CommandParser.parse("> focus 45"))
        assertEquals(CliResult.SwitchTheme(KrnlThemeId.TOKYO_NIGHT), CommandParser.parse("> theme tokyo"))
        assertEquals(CliResult.SwitchTheme(KrnlThemeId.TOKYO_NIGHT), CommandParser.parse("> theme tokyo night"))
        assertEquals(CliResult.SwitchTheme(KrnlThemeId.DRACULA), CommandParser.parse("> theme dracula"))
        assertEquals(CliResult.SwitchTheme(KrnlThemeId.CATPPUCCIN), CommandParser.parse("> theme catppuccin"))
        assertEquals(CliResult.SwitchWallpaper(WallpaperPreset.TOKYO_RAIN), CommandParser.parse("> wp tokyo_rain"))
        assertEquals(CliResult.ToggleHiddenVault, CommandParser.parse("> hidden"))
        assertEquals(CliResult.None, CommandParser.parse("spotify"))
    }
}
