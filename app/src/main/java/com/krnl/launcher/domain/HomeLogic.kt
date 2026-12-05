package com.krnl.launcher.domain

enum class PlayerMode(val label: String) {
    AUTO("AUTO"),
    ALWAYS("ALWAYS"),
    NEVER("NEVER");

    companion object {
        fun from(raw: String?): PlayerMode = entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class StageState { PLAYING, PAUSED, APPS }

object StageResolver {

    const val RECENT_WINDOW_MS: Long = 12L * 60L * 60L * 1000L

    fun resolve(
        mode: PlayerMode,
        isPlaying: Boolean,
        lastPlayedAtMs: Long,
        nowMs: Long,
        windowMs: Long = RECENT_WINDOW_MS
    ): StageState {
        if (mode == PlayerMode.NEVER) return StageState.APPS
        if (isPlaying) return StageState.PLAYING
        if (mode == PlayerMode.ALWAYS) return StageState.PAUSED
        val recent = lastPlayedAtMs > 0L && nowMs - lastPlayedAtMs in 0..windowMs
        return if (recent) StageState.PAUSED else StageState.APPS
    }
}

object UsualApps {

    fun rank(
        histogram: Map<String, List<Int>>,
        hour: Int,
        exclude: Set<String> = emptySet(),
        limit: Int = 4
    ): List<String> {
        val h = ((hour % 24) + 24) % 24
        val prev = (h + 23) % 24
        val next = (h + 1) % 24
        return histogram.entries
            .asSequence()
            .filter { it.key !in exclude && it.value.size == 24 }
            .map { (pkg, counts) ->
                val score = counts[h] * 2 + counts[prev] + counts[next]
                Triple(pkg, score, counts.sum())
            }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenByDescending { it.third }.thenBy { it.first })
            .map { it.first }
            .take(limit)
            .toList()
    }
}

object HourlyBuckets {

    private const val HOUR_MS = 3_600_000L

    fun add(buckets: LongArray, dayStartMs: Long, startMs: Long, endMs: Long) {
        if (buckets.size != 24 || endMs <= startMs) return
        val dayEnd = dayStartMs + 24 * HOUR_MS
        var cursor = maxOf(startMs, dayStartMs)
        val end = minOf(endMs, dayEnd)
        while (cursor < end) {
            val idx = ((cursor - dayStartMs) / HOUR_MS).toInt().coerceIn(0, 23)
            val bucketEnd = dayStartMs + (idx + 1) * HOUR_MS
            val sliceEnd = minOf(end, bucketEnd)
            buckets[idx] += sliceEnd - cursor
            cursor = sliceEnd
        }
    }
}

object BudgetMath {

    fun ratio(totalMs: Long, budgetMinutes: Int): Float {
        if (budgetMinutes <= 0) return 0f
        return (totalMs.toFloat() / (budgetMinutes * 60_000f)).coerceAtLeast(0f)
    }

    fun filledBlocks(totalMs: Long, budgetMinutes: Int, blocks: Int = 12): Int {
        val r = ratio(totalMs, budgetMinutes)
        return (r * blocks).toInt().coerceIn(0, blocks)
    }

    fun deltaLabel(totalMs: Long, avgMs: Long): String? {
        if (avgMs <= 0L) return null
        val diffMin = ((totalMs - avgMs) / 60_000L).toInt()
        return when {
            diffMin == 0 -> "on avg"
            diffMin > 0 -> "+${formatMinutes(diffMin)} vs avg"
            else -> "−${formatMinutes(-diffMin)} vs avg"
        }
    }

    private fun formatMinutes(m: Int): String = if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}
