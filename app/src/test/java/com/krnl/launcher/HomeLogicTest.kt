package com.krnl.launcher

import com.krnl.launcher.domain.BudgetMath
import com.krnl.launcher.domain.HourlyBuckets
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.domain.StageResolver
import com.krnl.launcher.domain.StageState
import com.krnl.launcher.domain.UsualApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeLogicTest {

    private val hour = 3_600_000L
    private val now = 1_000L * hour

    @Test
    fun stageShowsRecordWhilePlayingInAutoAndAlways() {
        assertEquals(StageState.PLAYING, StageResolver.resolve(PlayerMode.AUTO, true, 0L, now))
        assertEquals(StageState.PLAYING, StageResolver.resolve(PlayerMode.ALWAYS, true, 0L, now))
    }

    @Test
    fun stageNeverModeAlwaysShowsApps() {
        assertEquals(StageState.APPS, StageResolver.resolve(PlayerMode.NEVER, true, now, now))
    }

    @Test
    fun stageAutoKeepsPausedRecordForTwelveHoursThenFallsBackToApps() {
        assertEquals(StageState.PAUSED, StageResolver.resolve(PlayerMode.AUTO, false, now - 2 * hour, now))
        assertEquals(StageState.PAUSED, StageResolver.resolve(PlayerMode.AUTO, false, now - 12 * hour, now))
        assertEquals(StageState.APPS, StageResolver.resolve(PlayerMode.AUTO, false, now - 13 * hour, now))
        assertEquals(StageState.APPS, StageResolver.resolve(PlayerMode.AUTO, false, 0L, now))
    }

    @Test
    fun stageAlwaysModeShowsIdleRecordWithoutHistory() {
        assertEquals(StageState.PAUSED, StageResolver.resolve(PlayerMode.ALWAYS, false, 0L, now))
    }

    @Test
    fun usualAppsRanksByCurrentHourWithNeighbours() {
        fun counts(vararg pairs: Pair<Int, Int>) = IntArray(24).also { a -> pairs.forEach { a[it.first] = it.second } }.toList()
        val histogram = mapOf(
            "yt" to counts(19 to 6),
            "mail" to counts(8 to 20),
            "ig" to counts(18 to 5, 20 to 5),
            "maps" to counts(19 to 1),
            "pinned" to counts(19 to 50)
        )
        val ranked = UsualApps.rank(histogram, hour = 19, exclude = setOf("pinned"))
        assertEquals(listOf("yt", "ig", "maps"), ranked)
    }

    @Test
    fun usualAppsWrapsAroundMidnight() {
        val late = IntArray(24).also { it[23] = 4 }.toList()
        assertEquals(listOf("late"), UsualApps.rank(mapOf("late" to late), hour = 0))
    }

    @Test
    fun hourlyBucketsSplitSessionsAcrossHourBoundaries() {
        val buckets = LongArray(24)
        val dayStart = 0L
        HourlyBuckets.add(buckets, dayStart, 9 * hour + 45 * 60_000L, 10 * hour + 30 * 60_000L)
        assertEquals(15 * 60_000L, buckets[9])
        assertEquals(30 * 60_000L, buckets[10])
        assertEquals(45 * 60_000L, buckets.sum())
    }

    @Test
    fun hourlyBucketsClipToTheDay() {
        val buckets = LongArray(24)
        HourlyBuckets.add(buckets, 24 * hour, 23 * hour, 24 * hour + 10 * 60_000L)
        assertEquals(10 * 60_000L, buckets[0])
        assertEquals(10 * 60_000L, buckets.sum())
    }

    @Test
    fun budgetMathFillsBlocksAndLabelsDelta() {
        val total = 134 * 60_000L
        assertEquals(8, BudgetMath.filledBlocks(total, 180))
        assertEquals(12, BudgetMath.filledBlocks(400 * 60_000L, 180))
        assertEquals("−12m vs avg", BudgetMath.deltaLabel(total, 146 * 60_000L))
        assertEquals("+1h 5m vs avg", BudgetMath.deltaLabel(total, 69 * 60_000L))
        assertNull(BudgetMath.deltaLabel(total, 0L))
    }
}
