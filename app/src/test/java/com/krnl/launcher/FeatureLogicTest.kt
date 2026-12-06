package com.krnl.launcher

import com.krnl.launcher.data.model.KrnlThemeId
import com.krnl.launcher.domain.AgentIntent
import com.krnl.launcher.domain.BreakStats
import com.krnl.launcher.domain.CliResult
import com.krnl.launcher.domain.CommandParser
import com.krnl.launcher.domain.LocalAgent
import com.krnl.launcher.domain.NotesLogic
import com.krnl.launcher.domain.SplitAxis
import com.krnl.launcher.domain.TileModule
import com.krnl.launcher.domain.TileNode
import com.krnl.launcher.domain.TileTree
import com.krnl.launcher.domain.UnitConverter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureLogicTest {

    @Test
    fun tileTreeDefaultContainsCoreModulesAndRoundTrips() {
        val root = TileTree.defaultLayout()
        val leaves = TileTree.leaves(root)
        assertTrue(leaves.any { it.module == TileModule.AI_AGENT })
        assertTrue(leaves.any { it.module == TileModule.VINYL })
        assertTrue(leaves.any { it.module == TileModule.SCREEN_TIME })
        assertEquals(8, leaves.count { it.module == TileModule.APP })

        val encoded = TileTree.encode(root)
        assertEquals(root, TileTree.decode(encoded))
        assertEquals(root, TileTree.decode("corrupt((("))
    }

    @Test
    fun tileTreeSplitResizeSwapSetAndClosePreserveInvariants() {
        val single = TileNode.Leaf("a", TileModule.APP, 0)
        assertEquals(single, TileTree.close(single, "a"))

        val split = TileTree.split(single, "a", SplitAxis.HORIZONTAL, TileNode.Leaf("b", TileModule.AI_AGENT, 0), "s1")
        assertEquals(2, TileTree.leaves(split).size)

        val resized = TileTree.resize(split, "a", 0.9f) as TileNode.Split
        assertEquals(TileTree.MAX_RATIO, resized.ratio, 0.001f)

        val swapped = TileTree.swap(split, "a", "b")
        val swLeaves = TileTree.leaves(swapped)
        assertEquals(TileModule.AI_AGENT, swLeaves.first { it.id == "a" }.module)
        assertEquals(TileModule.APP, swLeaves.first { it.id == "b" }.module)

        val updated = TileTree.setModule(swapped, "b", TileModule.NOTES_PEEK, 0)
        assertEquals(TileModule.NOTES_PEEK, TileTree.leaves(updated).first { it.id == "b" }.module)

        val closed = TileTree.close(updated, "a")
        assertTrue(closed is TileNode.Leaf)
        assertEquals("b", closed.id)
    }

    @Test
    fun notesLogicCrudMarkdownCheckboxesAndMigration() {
        val migrated = NotesLogic.decode(null, "# Legacy\nHello world")
        assertEquals(1, migrated.size)
        assertEquals("Legacy", migrated.first().title)
        assertEquals(3, migrated.first().wordCount)

        val created = NotesLogic.create(migrated, "n2", 100L, "# Study\n- [ ] Chapter 1\n- [x] Chapter 2")
        assertEquals(2, created.size)
        assertEquals("Study", created.first().title)

        val toggled = NotesLogic.toggleMarkdownCheckbox(created.first().content, 1)
        assertTrue("- [x] Chapter 1" in toggled)
        val untoggled = NotesLogic.toggleMarkdownCheckbox(toggled, 1)
        assertTrue("- [ ] Chapter 1" in untoggled)

        val encoded = NotesLogic.encode(created)
        assertEquals(created, NotesLogic.decode(encoded))

        val deleted = NotesLogic.delete(created, "n2")
        assertEquals(1, deleted.size)
    }

    @Test
    fun localAgentRoutesDeviceIntentsAndForwardsPrompts() {
        assertEquals(AgentIntent.LaunchUpiScan, LocalAgent.interpret("pay"))
        assertEquals(AgentIntent.EnterTileMode, LocalAgent.interpret("tile"))
        assertEquals(AgentIntent.OpenSettings, LocalAgent.interpret("settings"))
        assertEquals(AgentIntent.OpenScreenTime, LocalAgent.interpret("my screen time"))
        assertEquals(AgentIntent.SaveNote("buy coffee"), LocalAgent.interpret("note buy coffee"))
        assertEquals(AgentIntent.SwitchTheme(KrnlThemeId.BRAUN_STONE), LocalAgent.interpret("theme braun"))
        assertEquals(AgentIntent.LaunchAppQuery("firefox"), LocalAgent.interpret("open firefox"))
        assertEquals(AgentIntent.ToggleGuardApp("youtube"), LocalAgent.interpret("guard youtube"))
        assertEquals(AgentIntent.ToggleHideApp("chess"), LocalAgent.interpret("hide chess"))
        assertTrue(LocalAgent.interpret("10 km to mi") is AgentIntent.Answer)
        assertTrue(LocalAgent.interpret("= 6 * 7") is AgentIntent.Answer)
        assertEquals(
            AgentIntent.ForwardToAi("Explain transformers simply"),
            LocalAgent.interpret("Explain transformers simply")
        )
    }

    @Test
    fun unitConverterBreakStatsAndCliCommandsWork() {
        val km = UnitConverter.convert("10 km to mi")
        assertNotNull(km)
        assertTrue(km!!.second.startsWith("6.2137"))
        assertNull(UnitConverter.convert("10 km to kg"))

        assertEquals(0L, BreakStats.longestBreakMs(emptyList(), 10_000L))
        assertEquals(4_000L, BreakStats.longestBreakMs(listOf(1_000L to 2_000L, 5_000L to 6_000L), 10_000L))

        assertEquals(CliResult.OpenUpiScan, CommandParser.parse("> pay"))
        assertEquals(CliResult.EnterTileMode, CommandParser.parse("> tile"))
        assertEquals(CliResult.OpenAi, CommandParser.parse("> ai"))
        assertEquals(CliResult.OpenWidgets, CommandParser.parse("> notes"))
    }
}
