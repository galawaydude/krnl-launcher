package com.krnl.launcher

import com.krnl.launcher.domain.LiveFace
import com.krnl.launcher.domain.LiveTiles
import com.krnl.launcher.domain.StartLayout
import com.krnl.launcher.domain.StartTile
import com.krnl.launcher.domain.TileSize
import com.krnl.launcher.domain.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetsTest {

    @Test
    fun widgetKeysRoundTrip() {
        WidgetKind.offered.forEach { assertEquals(it, WidgetKind.of(it.key)) }
        assertNull(WidgetKind.of("w:unknown"))
        assertNull(WidgetKind.of("com.whatsapp/.Main"))
        assertTrue(WidgetKind.isWidget("w:notes"))
        assertFalse(WidgetKind.isWidget("com.whatsapp/.Main"))
    }

    @Test
    fun widgetTilesSurviveEncodeAndPrune() {
        val tiles = listOf(StartTile("w:notes", TileSize.MEDIUM), StartTile("a/b", TileSize.SMALL), StartTile("w:torch", TileSize.SMALL))
        val decoded = StartLayout.decode(StartLayout.encode(tiles))
        assertEquals(tiles, decoded)
        val pruned = StartLayout.prune(decoded) { k -> WidgetKind.of(k) != null }
        assertEquals(listOf("w:notes", "w:torch"), pruned.map { it.key })
    }

    @Test
    fun liveFacesMatchClockAndCalendarApps() {
        assertEquals(LiveFace.CLOCK, LiveTiles.faceFor("com.google.android.deskclock"))
        assertEquals(LiveFace.CLOCK, LiveTiles.faceFor("org.lineageos.deskclock"))
        assertEquals(LiveFace.CALENDAR, LiveTiles.faceFor("com.google.android.calendar"))
        assertNull(LiveTiles.faceFor("com.whatsapp"))
        assertNull(LiveTiles.faceFor("com.example.clockwork"))
    }
}
