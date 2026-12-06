package com.krnl.launcher

import com.krnl.launcher.domain.AppGroups
import com.krnl.launcher.domain.StartLayout
import com.krnl.launcher.domain.StartTile
import com.krnl.launcher.domain.TileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartLayoutTest {

    private fun m(k: String) = StartTile(k, TileSize.MEDIUM)
    private fun s(k: String) = StartTile(k, TileSize.SMALL)
    private fun w(k: String) = StartTile(k, TileSize.WIDE)

    private fun pos(tiles: List<StartTile>, cols: Int) =
        StartLayout.place(tiles, cols).placed.associate { it.tile.key to (it.col to it.row) }

    @Test
    fun mediumTilesFillRowsTwoThenThreeAcross() {
        val tiles = listOf(m("a"), m("b"), m("c"))
        assertEquals(mapOf("a" to (0 to 0), "b" to (2 to 0), "c" to (0 to 2)), pos(tiles, 4))
        assertEquals(mapOf("a" to (0 to 0), "b" to (2 to 0), "c" to (4 to 0)), pos(tiles, 6))
    }

    @Test
    fun fourSmallTilesShareOneMediumCell() {
        val p = pos(listOf(s("a"), s("b"), s("c"), s("d"), m("e")), 4)
        assertEquals(0 to 0, p["a"])
        assertEquals(1 to 0, p["b"])
        assertEquals(0 to 1, p["c"])
        assertEquals(1 to 1, p["d"])
        assertEquals(2 to 0, p["e"])
    }

    @Test
    fun mediumAndWideTilesStayOnTheTwoByTwoGrid() {
        val grid = StartLayout.place(listOf(s("a"), m("b"), s("c"), m("d"), w("e"), s("f"), m("g")), 6)
        grid.placed.filter { it.tile.size != TileSize.SMALL }.forEach {
            assertEquals(0, it.col % 2)
            assertEquals(0, it.row % 2)
        }
    }

    @Test
    fun smallTilesBackfillTheHoleLeftBeforeAWideTile() {
        val p = pos(listOf(m("a"), w("b"), s("c")), 4)
        assertEquals(0 to 0, p["a"])
        assertEquals(0 to 2, p["b"])
        assertEquals(2 to 0, p["c"])
    }

    @Test
    fun tilesNeverOverlapOrOverflow() {
        val tiles = (0 until 40).map { i -> StartTile("k$i", TileSize.entries[(i * 7) % 3]) }
        for (cols in listOf(4, 6)) {
            val cells = HashSet<Pair<Int, Int>>()
            val grid = StartLayout.place(tiles, cols)
            assertEquals(tiles.size, grid.placed.size)
            grid.placed.forEach { p ->
                for (x in p.col until p.col + p.tile.size.w) for (y in p.row until p.row + p.tile.size.h) {
                    assertTrue(x < cols)
                    assertTrue(cells.add(x to y))
                }
            }
        }
    }

    @Test
    fun resizeCyclesMediumSmallWide() {
        var t = listOf(m("a"))
        t = StartLayout.resize(t, "a")
        assertEquals(TileSize.SMALL, t[0].size)
        t = StartLayout.resize(t, "a")
        assertEquals(TileSize.WIDE, t[0].size)
        t = StartLayout.resize(t, "a")
        assertEquals(TileSize.MEDIUM, t[0].size)
    }

    @Test
    fun moveReordersAndClamps() {
        val t = listOf(m("a"), m("b"), m("c"))
        assertEquals(listOf("b", "c", "a"), StartLayout.move(t, "a", 99).map { it.key })
        assertEquals(listOf("c", "a", "b"), StartLayout.move(t, "c", 0).map { it.key })
        assertEquals(t, StartLayout.move(t, "zz", 0))
    }

    @Test
    fun pinIgnoresDuplicatesAndUnpinRemoves() {
        val t = StartLayout.pin(listOf(m("a")), "a")
        assertEquals(1, t.size)
        assertEquals(listOf("a", "b"), StartLayout.pin(t, "b").map { it.key })
        assertEquals(emptyList<StartTile>(), StartLayout.unpin(t, "a"))
    }

    @Test
    fun encodeDecodeRoundTripsAndDropsGarbage() {
        val t = listOf(m("com.a/.Main"), s("com.b/.X@12"), w("com.c/.Y"))
        assertEquals(t, StartLayout.decode(StartLayout.encode(t)))
        assertEquals(listOf(m("x")), StartLayout.decode("mx\nmx\nq\n\nzbad"))
    }

    @Test
    fun indexAtFindsTileUnderCellOrNearest() {
        val grid = StartLayout.place(listOf(m("a"), m("b")), 4)
        assertEquals(0, StartLayout.indexAt(grid, 1, 1))
        assertEquals(1, StartLayout.indexAt(grid, 3, 0))
        assertEquals(1, StartLayout.indexAt(grid, 3, 9))
    }

    @Test
    fun appGroupsFoldAccentsDigitsAndOtherScripts() {
        assertEquals("e", AppGroups.keyFor("Éclair"))
        assertEquals("#", AppGroups.keyFor("9gag"))
        assertEquals(AppGroups.OTHER, AppGroups.keyFor("हिंदी"))
        val groups = AppGroups.group(listOf("beta", "Alpha", "1x", "apple")) { it }
        assertEquals(listOf("#", "a", "b"), groups.map { it.first })
        assertEquals(listOf("Alpha", "apple"), groups[1].second)
    }
}
