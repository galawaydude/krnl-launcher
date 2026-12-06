package com.krnl.launcher.domain

import androidx.compose.runtime.Immutable
import java.text.Normalizer
import java.util.Locale

enum class TileSize(val code: Char, val w: Int, val h: Int) {
    SMALL('s', 1, 1),
    MEDIUM('m', 2, 2),
    WIDE('w', 4, 2);

    fun next(): TileSize = when (this) {
        MEDIUM -> SMALL
        SMALL -> WIDE
        WIDE -> MEDIUM
    }

    companion object {
        fun fromCode(c: Char): TileSize? = entries.firstOrNull { it.code == c }
    }
}

@Immutable
data class StartTile(val key: String, val size: TileSize)

@Immutable
data class PlacedTile(val tile: StartTile, val col: Int, val row: Int)

@Immutable
data class StartGrid(val placed: List<PlacedTile>, val columns: Int, val rows: Int)

object StartLayout {

    const val MAX_TILES = 64

    fun place(tiles: List<StartTile>, columns: Int): StartGrid {
        val cols = columns.coerceAtLeast(4)
        val occupied = ArrayList<BooleanArray>()
        fun rowAt(r: Int): BooleanArray {
            while (occupied.size <= r) occupied += BooleanArray(cols)
            return occupied[r]
        }
        fun fits(c: Int, r: Int, w: Int, h: Int): Boolean {
            if (c + w > cols) return false
            for (y in r until r + h) {
                val line = rowAt(y)
                for (x in c until c + w) if (line[x]) return false
            }
            return true
        }
        val out = ArrayList<PlacedTile>(tiles.size)
        var floor = 0
        for (tile in tiles) {
            val w = tile.size.w.coerceAtMost(cols)
            val h = tile.size.h
            var r = floor - floor % 2
            var placed = false
            while (!placed) {
                var c = 0
                while (c <= cols - w && !placed) {
                    val spots = if (w == 1) listOf(c to r, c + 1 to r, c to r + 1, c + 1 to r + 1) else listOf(c to r)
                    for ((x0, y0) in spots) {
                        if (fits(x0, y0, w, h)) {
                            for (y in y0 until y0 + h) {
                                val line = rowAt(y)
                                for (x in x0 until x0 + w) line[x] = true
                            }
                            out += PlacedTile(tile.copy(size = sizeFor(w, h, tile.size)), x0, y0)
                            placed = true
                            break
                        }
                    }
                    c += 2
                }
                if (!placed) r += 2
            }
            while (floor < occupied.size && occupied[floor].all { it }) floor++
        }
        val rows = out.maxOfOrNull { it.row + it.tile.size.h } ?: 0
        return StartGrid(out, cols, rows)
    }

    private fun sizeFor(w: Int, h: Int, original: TileSize): TileSize =
        if (original == TileSize.WIDE && w < 4) TileSize.MEDIUM else original

    fun pin(tiles: List<StartTile>, key: String, size: TileSize = TileSize.MEDIUM): List<StartTile> {
        if (tiles.any { it.key == key } || tiles.size >= MAX_TILES) return tiles
        return tiles + StartTile(key, size)
    }

    fun unpin(tiles: List<StartTile>, key: String): List<StartTile> = tiles.filterNot { it.key == key }

    fun resize(tiles: List<StartTile>, key: String): List<StartTile> =
        tiles.map { if (it.key == key) it.copy(size = it.size.next()) else it }

    fun move(tiles: List<StartTile>, key: String, toIndex: Int): List<StartTile> {
        val from = tiles.indexOfFirst { it.key == key }
        if (from < 0) return tiles
        val target = toIndex.coerceIn(0, tiles.lastIndex)
        if (target == from) return tiles
        val list = tiles.toMutableList()
        val item = list.removeAt(from)
        list.add(target, item)
        return list
    }

    fun indexAt(grid: StartGrid, col: Int, row: Int): Int? {
        val hit = grid.placed.indexOfFirst {
            col >= it.col && col < it.col + it.tile.size.w && row >= it.row && row < it.row + it.tile.size.h
        }
        if (hit >= 0) return hit
        if (grid.placed.isEmpty()) return null
        return grid.placed.indices.minByOrNull { i ->
            val p = grid.placed[i]
            val cx = p.col * 2 + p.tile.size.w
            val cy = p.row * 2 + p.tile.size.h
            val dx = cx - (col * 2 + 1)
            val dy = cy - (row * 2 + 1)
            dx * dx + dy * dy
        }
    }

    fun prune(tiles: List<StartTile>, isInstalled: (String) -> Boolean): List<StartTile> {
        val seen = HashSet<String>()
        return tiles.filter { isInstalled(it.key) && seen.add(it.key) }
    }

    fun encode(tiles: List<StartTile>): String = tiles.joinToString("\n") { "${it.size.code}${it.key}" }

    fun decode(raw: String?): List<StartTile> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = HashSet<String>()
        return raw.split("\n").mapNotNull { line ->
            if (line.length < 2) return@mapNotNull null
            val size = TileSize.fromCode(line[0]) ?: return@mapNotNull null
            val key = line.substring(1).trim()
            if (key.isEmpty() || !seen.add(key)) null else StartTile(key, size)
        }.take(MAX_TILES)
    }
}

object AppGroups {

    const val DIGITS = "#"
    const val OTHER = "\u0001"

    val JUMP_KEYS: List<String> = listOf(DIGITS) + ('a'..'z').map { it.toString() } + OTHER

    fun keyFor(label: String): String {
        val first = label.trimStart().firstOrNull() ?: return OTHER
        if (first.isDigit()) return DIGITS
        val folded = Normalizer.normalize(first.toString(), Normalizer.Form.NFD)
            .firstOrNull()?.lowercaseChar() ?: return OTHER
        return if (folded in 'a'..'z') folded.toString() else if (first.isLetter()) OTHER else DIGITS
    }

    fun <T> group(items: List<T>, label: (T) -> String): List<Pair<String, List<T>>> {
        val buckets = LinkedHashMap<String, MutableList<T>>()
        for (k in JUMP_KEYS) buckets[k] = ArrayList()
        for (item in items) buckets.getValue(keyFor(label(item))) += item
        return buckets.entries
            .filter { it.value.isNotEmpty() }
            .map { (k, v) -> k to v.sortedBy { label(it).lowercase(Locale.ROOT) } }
    }
}
