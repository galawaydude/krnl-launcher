package com.krnl.launcher.domain

import androidx.compose.runtime.Immutable

enum class SplitAxis(val code: Char) {
    HORIZONTAL('H'),
    VERTICAL('V');

    companion object {
        fun fromCode(c: Char): SplitAxis? = entries.firstOrNull { it.code == c }
    }
}

enum class TileModule(val code: String, val label: String) {
    APP("APP", "App"),
    VINYL("VINYL", "Player"),
    SCREEN_TIME("ST", "Screen Time"),
    AI_AGENT("AI", "AI Agent"),
    UPI_SCAN("UPI", "UPI Scan"),
    NOTES_PEEK("NOTE", "Notes");

    companion object {
        fun fromCode(raw: String): TileModule? = entries.firstOrNull { it.code == raw || it.name == raw }
    }
}

@Immutable
sealed interface TileNode {
    val id: String

    @Immutable
    data class Leaf(
        override val id: String,
        val module: TileModule,
        val slotIndex: Int = 0
    ) : TileNode

    @Immutable
    data class Split(
        override val id: String,
        val axis: SplitAxis,
        val ratio: Float,
        val first: TileNode,
        val second: TileNode
    ) : TileNode
}

object TileTree {

    const val MAX_LEAVES = 16
    const val MAX_DEPTH = 6
    const val MIN_RATIO = 0.16f
    const val MAX_RATIO = 0.84f

    fun defaultLayout(): TileNode {
        val rightCol = TileNode.Split(
            id = "s_rt",
            axis = SplitAxis.VERTICAL,
            ratio = 0.5f,
            first = TileNode.Leaf("l_p0", TileModule.APP, 0),
            second = TileNode.Leaf("l_p1", TileModule.APP, 1)
        )
        val stageRow = TileNode.Split(
            id = "s_top",
            axis = SplitAxis.HORIZONTAL,
            ratio = 0.66f,
            first = TileNode.Leaf("l_vinyl", TileModule.VINYL, 0),
            second = rightCol
        )
        val appRow1 = TileNode.Split(
            id = "s_r1",
            axis = SplitAxis.HORIZONTAL,
            ratio = 0.333f,
            first = TileNode.Leaf("l_p2", TileModule.APP, 2),
            second = TileNode.Split(
                id = "s_r1b",
                axis = SplitAxis.HORIZONTAL,
                ratio = 0.5f,
                first = TileNode.Leaf("l_p3", TileModule.APP, 3),
                second = TileNode.Leaf("l_p4", TileModule.APP, 4)
            )
        )
        val appRow2 = TileNode.Split(
            id = "s_r2",
            axis = SplitAxis.HORIZONTAL,
            ratio = 0.333f,
            first = TileNode.Leaf("l_p5", TileModule.APP, 5),
            second = TileNode.Split(
                id = "s_r2b",
                axis = SplitAxis.HORIZONTAL,
                ratio = 0.5f,
                first = TileNode.Leaf("l_p6", TileModule.APP, 6),
                second = TileNode.Leaf("l_p7", TileModule.APP, 7)
            )
        )
        val appsBlock = TileNode.Split(
            id = "s_apps",
            axis = SplitAxis.VERTICAL,
            ratio = 0.5f,
            first = appRow1,
            second = appRow2
        )
        val lower = TileNode.Split(
            id = "s_low",
            axis = SplitAxis.VERTICAL,
            ratio = 0.21f,
            first = TileNode.Leaf("l_ai", TileModule.AI_AGENT, 0),
            second = appsBlock
        )
        val midAndLow = TileNode.Split(
            id = "s_mid",
            axis = SplitAxis.VERTICAL,
            ratio = 0.44f,
            first = TileNode.Leaf("l_st", TileModule.SCREEN_TIME, 0),
            second = lower
        )
        return TileNode.Split(
            id = "s_root",
            axis = SplitAxis.VERTICAL,
            ratio = 0.31f,
            first = stageRow,
            second = midAndLow
        )
    }

    fun leaves(node: TileNode): List<TileNode.Leaf> {
        val out = ArrayList<TileNode.Leaf>(12)
        fun walk(n: TileNode) {
            when (n) {
                is TileNode.Leaf -> out.add(n)
                is TileNode.Split -> {
                    walk(n.first)
                    walk(n.second)
                }
            }
        }
        walk(node)
        return out
    }

    fun depthOf(root: TileNode, targetId: String, current: Int = 0): Int? = when (root) {
        is TileNode.Leaf -> if (root.id == targetId) current else null
        is TileNode.Split -> depthOf(root.first, targetId, current + 1) ?: depthOf(root.second, targetId, current + 1)
    }

    fun nextFreeSlot(root: TileNode, maxSlots: Int = 12): Int {
        val used = leaves(root).filter { it.module == TileModule.APP }.mapTo(HashSet()) { it.slotIndex }
        for (i in 0 until maxSlots) {
            if (i !in used) return i
        }
        return (leaves(root).size) % maxSlots.coerceAtLeast(1)
    }

    fun split(
        root: TileNode,
        leafId: String,
        axis: SplitAxis,
        newLeaf: TileNode.Leaf,
        splitId: String
    ): TileNode {
        if (leaves(root).size >= MAX_LEAVES) return root
        val d = depthOf(root, leafId) ?: return root
        if (d >= MAX_DEPTH) return root
        fun replace(n: TileNode): TileNode = when (n) {
            is TileNode.Leaf -> if (n.id == leafId) {
                TileNode.Split(splitId, axis, 0.5f, n, newLeaf)
            } else {
                n
            }
            is TileNode.Split -> n.copy(first = replace(n.first), second = replace(n.second))
        }
        return replace(root)
    }

    fun close(root: TileNode, leafId: String): TileNode {
        if (leaves(root).size <= 1) return root
        fun prune(n: TileNode): TileNode? = when (n) {
            is TileNode.Leaf -> if (n.id == leafId) null else n
            is TileNode.Split -> {
                val f = prune(n.first)
                val s = prune(n.second)
                when {
                    f == null -> s
                    s == null -> f
                    else -> n.copy(first = f, second = s)
                }
            }
        }
        return prune(root) ?: root
    }

    fun resize(root: TileNode, leafId: String, delta: Float): TileNode {
        fun contains(n: TileNode): Boolean = when (n) {
            is TileNode.Leaf -> n.id == leafId
            is TileNode.Split -> contains(n.first) || contains(n.second)
        }
        fun walk(n: TileNode): Pair<TileNode, Boolean> {
            return when (n) {
                is TileNode.Leaf -> n to false
                is TileNode.Split -> {
                    val inFirst = contains(n.first)
                    val inSecond = !inFirst && contains(n.second)
                    if (!inFirst && !inSecond) return n to false
                    val directFirst = n.first is TileNode.Leaf && n.first.id == leafId
                    val directSecond = n.second is TileNode.Leaf && n.second.id == leafId
                    if (directFirst || directSecond) {
                        val sign = if (directFirst) 1f else -1f
                        val nextRatio = (n.ratio + delta * sign).coerceIn(MIN_RATIO, MAX_RATIO)
                        n.copy(ratio = nextRatio) to true
                    } else if (inFirst) {
                        val (updated, handled) = walk(n.first)
                        if (handled) n.copy(first = updated) to true else {
                            n.copy(ratio = (n.ratio + delta).coerceIn(MIN_RATIO, MAX_RATIO)) to true
                        }
                    } else {
                        val (updated, handled) = walk(n.second)
                        if (handled) n.copy(second = updated) to true else {
                            n.copy(ratio = (n.ratio - delta).coerceIn(MIN_RATIO, MAX_RATIO)) to true
                        }
                    }
                }
            }
        }
        return walk(root).first
    }

    fun swap(root: TileNode, idA: String, idB: String): TileNode {
        if (idA == idB) return root
        val all = leaves(root)
        val a = all.firstOrNull { it.id == idA } ?: return root
        val b = all.firstOrNull { it.id == idB } ?: return root
        fun walk(n: TileNode): TileNode = when (n) {
            is TileNode.Leaf -> when (n.id) {
                idA -> n.copy(module = b.module, slotIndex = b.slotIndex)
                idB -> n.copy(module = a.module, slotIndex = a.slotIndex)
                else -> n
            }
            is TileNode.Split -> n.copy(first = walk(n.first), second = walk(n.second))
        }
        return walk(root)
    }

    fun setModule(root: TileNode, leafId: String, module: TileModule, slotIndex: Int = 0): TileNode {
        fun walk(n: TileNode): TileNode = when (n) {
            is TileNode.Leaf -> if (n.id == leafId) n.copy(module = module, slotIndex = slotIndex.coerceAtLeast(0)) else n
            is TileNode.Split -> n.copy(first = walk(n.first), second = walk(n.second))
        }
        return walk(root)
    }

    fun encode(root: TileNode): String {
        val sb = StringBuilder(256)
        fun write(n: TileNode) {
            when (n) {
                is TileNode.Leaf -> {
                    sb.append("L(").append(cleanId(n.id)).append(',').append(n.module.code).append(',').append(n.slotIndex).append(')')
                }
                is TileNode.Split -> {
                    val pct = (n.ratio.coerceIn(MIN_RATIO, MAX_RATIO) * 1000f).toInt()
                    sb.append(n.axis.code).append('(').append(cleanId(n.id)).append(',').append(pct).append(',')
                    write(n.first)
                    sb.append(',')
                    write(n.second)
                    sb.append(')')
                }
            }
        }
        write(root)
        return sb.toString()
    }

    fun decode(raw: String?): TileNode {
        if (raw.isNullOrBlank()) return defaultLayout()
        return runCatching {
            val parser = TreeParser(raw.trim())
            val node = parser.parseNode(0)
            if (parser.hasMore() || leaves(node).isEmpty()) defaultLayout() else node
        }.getOrElse { defaultLayout() }
    }

    private fun cleanId(id: String): String =
        id.filter { it.isLetterOrDigit() || it == '_' }.ifEmpty { "n" }.take(16)

    private class TreeParser(private val s: String) {
        private var p = 0

        fun hasMore(): Boolean = p < s.length

        fun parseNode(depth: Int): TileNode {
            if (depth > MAX_DEPTH + 2 || p >= s.length) throw IllegalArgumentException()
            val tag = s[p++]
            expect('(')
            return when (tag) {
                'L' -> {
                    val id = readToken()
                    expect(',')
                    val mod = TileModule.fromCode(readToken()) ?: throw IllegalArgumentException()
                    expect(',')
                    val slot = readToken().toInt().coerceIn(0, 31)
                    expect(')')
                    TileNode.Leaf(id, mod, slot)
                }
                'H', 'V' -> {
                    val axis = SplitAxis.fromCode(tag) ?: throw IllegalArgumentException()
                    val id = readToken()
                    expect(',')
                    val pct = readToken().toInt()
                    val ratio = (pct / 1000f).coerceIn(MIN_RATIO, MAX_RATIO)
                    expect(',')
                    val first = parseNode(depth + 1)
                    expect(',')
                    val second = parseNode(depth + 1)
                    expect(')')
                    TileNode.Split(id, axis, ratio, first, second)
                }
                else -> throw IllegalArgumentException()
            }
        }

        private fun readToken(): String {
            val start = p
            while (p < s.length && s[p] != ',' && s[p] != ')' && s[p] != '(') p++
            if (p == start) throw IllegalArgumentException()
            return s.substring(start, p)
        }

        private fun expect(c: Char) {
            if (p >= s.length || s[p] != c) throw IllegalArgumentException()
            p++
        }
    }
}
