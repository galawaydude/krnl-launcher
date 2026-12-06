package com.krnl.launcher.domain

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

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
        val age = nowMs - lastPlayedAtMs
        val recent = lastPlayedAtMs > 0L && age >= -60_000L && age <= windowMs
        return if (recent) StageState.PAUSED else StageState.APPS
    }
}

object PinSlots {

    const val EMPTY = "-"

    fun normalize(slots: List<String>, max: Int): List<String> {
        if (max <= 0) return emptyList()
        val seen = HashSet<String>()
        val cleaned = slots.take(max).map { key ->
            if (key == EMPTY || key.isBlank() || !seen.add(key)) EMPTY else key
        }
        return cleaned.dropLastWhile { it == EMPTY }
    }

    fun add(slots: List<String>, key: String, isInstalled: (String) -> Boolean, max: Int): List<String>? {
        val current = normalize(slots, max)
        if (max <= 0 || key == EMPTY || key.isBlank()) return current
        if (key in current) return current
        val free = current.indexOfFirst { it == EMPTY || !isInstalled(it) }
        return when {
            free >= 0 -> normalize(current.toMutableList().also { it[free] = key }, max)
            current.size < max -> normalize(current + key, max)
            else -> null
        }
    }

    fun set(slots: List<String>, index: Int, key: String, max: Int): List<String> {
        if (max <= 0 || index !in 0 until max || key == EMPTY || key.isBlank()) return normalize(slots, max)
        val current = normalize(slots, max).toMutableList()
        while (current.size <= index) current += EMPTY
        val previous = current[index]
        val existing = current.indexOf(key)
        if (existing >= 0 && existing != index) current[existing] = previous
        current[index] = key
        return normalize(current, max)
    }

    fun remove(slots: List<String>, key: String, max: Int): List<String> =
        normalize(slots.map { if (it == key) EMPTY else it }, max)

    fun move(slots: List<String>, key: String, delta: Int, max: Int): List<String> {
        if (max <= 0) return emptyList()
        val current = normalize(slots, max).toMutableList()
        val idx = current.indexOf(key)
        if (idx < 0) return current
        val target = (idx + delta).coerceIn(0, max - 1)
        if (target == idx) return current
        while (current.size <= target) current += EMPTY
        val other = current[target]
        current[target] = key
        current[idx] = other
        return normalize(current, max)
    }
}

object HourlyBuckets {

    fun add(buckets: LongArray, zone: ZoneId, dayStartMs: Long, dayEndMs: Long, startMs: Long, endMs: Long) {
        if (buckets.size != 24) return
        var cursor = maxOf(startMs, dayStartMs)
        val end = minOf(endMs, dayEndMs)
        while (cursor < end) {
            val zdt = Instant.ofEpochMilli(cursor).atZone(zone)
            val nextBoundary = zdt.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
            val sliceEnd = minOf(end, nextBoundary)
            buckets[zdt.hour] += sliceEnd - cursor
            cursor = sliceEnd
        }
    }
}

object Intervals {

    fun merge(intervals: List<Pair<Long, Long>>): List<Pair<Long, Long>> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.filter { it.second > it.first }.sortedBy { it.first }
        if (sorted.isEmpty()) return emptyList()
        val out = ArrayList<Pair<Long, Long>>(sorted.size)
        var curStart = sorted[0].first
        var curEnd = sorted[0].second
        for (i in 1 until sorted.size) {
            val (s, e) = sorted[i]
            if (s > curEnd) {
                out.add(curStart to curEnd)
                curStart = s
                curEnd = e
            } else if (e > curEnd) {
                curEnd = e
            }
        }
        out.add(curStart to curEnd)
        return out
    }

    fun unionLength(intervals: List<Pair<Long, Long>>): Long =
        merge(intervals).sumOf { it.second - it.first }
}

object BudgetMath {

    const val MIN_HISTORY_DAYS = 3

    fun ratio(totalMs: Long, budgetMinutes: Int): Float {
        if (budgetMinutes <= 0) return 0f
        return (totalMs.toFloat() / (budgetMinutes * 60_000f)).coerceAtLeast(0f)
    }

    fun deltaLabel(totalMs: Long, avgMs: Long, historyDays: Int): String? {
        if (historyDays < MIN_HISTORY_DAYS || avgMs <= 0L) return null
        val diffMin = ((totalMs - avgMs) / 60_000L).toInt()
        return when {
            diffMin == 0 -> "same as usual"
            diffMin > 0 -> "+${formatMinutes(diffMin)} vs usual"
            else -> "−${formatMinutes(-diffMin)} vs usual"
        }
    }

    fun formatMinutes(m: Int): String = if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}

object BreakStats {

    fun longestBreakMs(mergedSessions: List<Pair<Long, Long>>, nowMs: Long): Long {
        if (mergedSessions.isEmpty()) return 0L
        var best = 0L
        for (i in 1 until mergedSessions.size) {
            val gap = mergedSessions[i].first - mergedSessions[i - 1].second
            if (gap > best) best = gap
        }
        val tail = nowMs - mergedSessions.last().second
        if (tail > best) best = tail
        return best.coerceAtLeast(0L)
    }
}
