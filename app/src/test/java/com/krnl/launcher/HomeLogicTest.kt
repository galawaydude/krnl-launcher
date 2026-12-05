package com.krnl.launcher

import androidx.compose.ui.unit.dp
import com.krnl.launcher.domain.BudgetMath
import com.krnl.launcher.domain.HourlyBuckets
import com.krnl.launcher.domain.Intervals
import com.krnl.launcher.domain.PinSlots
import com.krnl.launcher.domain.PlayerMode
import com.krnl.launcher.domain.StageResolver
import com.krnl.launcher.domain.StageState
import com.krnl.launcher.ui.screens.HomeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class HomeLogicTest {

    private val hour = 3_600_000L
    private val now = 1_000L * hour
    private val utc: ZoneId = ZoneOffset.UTC

    @Test
    fun stageShowsRecordWhilePlayingUnlessNever() {
        assertEquals(StageState.PLAYING, StageResolver.resolve(PlayerMode.AUTO, true, 0L, now))
        assertEquals(StageState.PLAYING, StageResolver.resolve(PlayerMode.ALWAYS, true, 0L, now))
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
    fun stageIgnoresTimestampsFromTheFutureAfterClockChange() {
        assertEquals(StageState.APPS, StageResolver.resolve(PlayerMode.AUTO, false, now + 5 * hour, now))
        assertEquals(StageState.PAUSED, StageResolver.resolve(PlayerMode.AUTO, false, now + 30_000L, now))
    }

    @Test
    fun stageAlwaysModeShowsIdleRecordWithoutHistory() {
        assertEquals(StageState.PAUSED, StageResolver.resolve(PlayerMode.ALWAYS, false, 0L, now))
    }

    @Test
    fun unpinningLeavesAGapInsteadOfShiftingTiles() {
        val slots = listOf("phone", "msgs", "cam")
        assertEquals(listOf("-", "msgs", "cam"), PinSlots.remove(slots, "phone", 12))
        assertEquals(listOf("phone", "msgs"), PinSlots.remove(slots, "cam", 12))
    }

    @Test
    fun pinningFillsFirstGapOrUninstalledSlot() {
        val installed = setOf("phone", "cam", "new")
        assertEquals(listOf("new", "msgs", "cam"), PinSlots.add(listOf("-", "msgs", "cam"), "new", { it in installed }, 12))
        assertEquals(listOf("phone", "new", "cam"), PinSlots.add(listOf("phone", "gone", "cam"), "new", { it in installed }, 12))
        assertEquals(listOf("phone", "cam", "new"), PinSlots.add(listOf("phone", "cam"), "new", { it in installed }, 12))
    }

    @Test
    fun pinningWhenFullFails() {
        val full = List(3) { "a$it" }
        assertNull(PinSlots.add(full, "x", { true }, 3))
    }

    @Test
    fun pinningAlreadyPinnedAppIsNoOp() {
        assertEquals(listOf("a", "b"), PinSlots.add(listOf("a", "b"), "a", { true }, 12))
    }

    @Test
    fun moveSwapsWithNeighbourIncludingGaps() {
        assertEquals(listOf("b", "a", "c"), PinSlots.move(listOf("a", "b", "c"), "a", 1, 12))
        assertEquals(listOf("-", "a"), PinSlots.move(listOf("a"), "a", 1, 12))
        assertEquals(listOf("a", "b"), PinSlots.move(listOf("a", "b"), "a", -1, 12))
    }

    @Test
    fun replacingATilePutsTheAppInThatExactSlot() {
        assertEquals(listOf("phone", "msgs", "whatsapp"), PinSlots.set(listOf("phone", "msgs", "photos"), 2, "whatsapp", 12))
        assertEquals(listOf("phone", "-", "-", "-", "-", "whatsapp"), PinSlots.set(listOf("phone"), 5, "whatsapp", 12))
    }

    @Test
    fun replacingWithAnAlreadyPinnedAppSwapsTheTwo() {
        assertEquals(listOf("photos", "msgs", "phone"), PinSlots.set(listOf("phone", "msgs", "photos"), 2, "phone", 12))
        assertEquals(listOf("msgs"), PinSlots.set(listOf("-", "msgs"), 0, "msgs", 12))
    }

    @Test
    fun replacingOutOfRangeIsIgnored() {
        assertEquals(listOf("a"), PinSlots.set(listOf("a"), 12, "b", 12))
    }

    @Test
    fun normalizeDropsDuplicatesBlanksAndTrailingGaps() {
        assertEquals(listOf("a", "-", "b"), PinSlots.normalize(listOf("a", "a", "b", "", "-"), 12))
        assertEquals(listOf("a"), PinSlots.normalize(listOf("a", "b", "c"), 1))
    }

    @Test
    fun hourlyBucketsSplitSessionsAcrossHourBoundaries() {
        val buckets = LongArray(24)
        HourlyBuckets.add(buckets, utc, 0L, 24 * hour, 9 * hour + 45 * 60_000L, 10 * hour + 30 * 60_000L)
        assertEquals(15 * 60_000L, buckets[9])
        assertEquals(30 * 60_000L, buckets[10])
        assertEquals(45 * 60_000L, buckets.sum())
    }

    @Test
    fun hourlyBucketsClipSessionsThatCrossMidnight() {
        val buckets = LongArray(24)
        HourlyBuckets.add(buckets, utc, 24 * hour, 48 * hour, 23 * hour, 24 * hour + 10 * 60_000L)
        assertEquals(10 * 60_000L, buckets[0])
        assertEquals(10 * 60_000L, buckets.sum())
    }

    @Test
    fun hourlyBucketsUseWallClockHoursOnDstDays() {
        val zone = ZoneId.of("Europe/Berlin")
        val day = LocalDate.of(2026, 3, 29)
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val tenAm = day.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val buckets = LongArray(24)
        HourlyBuckets.add(buckets, zone, start, end, tenAm, tenAm + 20 * 60_000L)
        assertEquals(20 * 60_000L, buckets[10])
        assertEquals(23 * hour, end - start)
    }

    @Test
    fun overlappingSessionsAreCountedOnce() {
        val pip = listOf(0L to 10L, 5L to 15L, 20L to 25L, 21L to 22L)
        assertEquals(20L, Intervals.unionLength(pip))
        assertEquals(0L, Intervals.unionLength(emptyList()))
    }

    @Test
    fun deltaNeedsThreeDaysOfHistory() {
        val total = 134 * 60_000L
        assertNull(BudgetMath.deltaLabel(total, 146 * 60_000L, historyDays = 2))
        assertEquals("−12m vs usual", BudgetMath.deltaLabel(total, 146 * 60_000L, historyDays = 3))
        assertEquals("+1h 5m vs usual", BudgetMath.deltaLabel(total, 69 * 60_000L, historyDays = 7))
        assertNull(BudgetMath.deltaLabel(total, 0L, historyDays = 7))
    }

    @Test
    fun budgetRatio() {
        assertEquals(0.5f, BudgetMath.ratio(90 * 60_000L, 180), 1e-4f)
        assertEquals(0f, BudgetMath.ratio(90 * 60_000L, 0), 1e-4f)
    }

    @Test
    fun layoutFitsTypicalPhoneWithoutScrolling() {
        val l = HomeLayout.solve(width = 396.dp, height = 812.dp)
        assertFalse(l.scrolls)
        assertTrue(l.appRowH >= 76.dp)
        assertTrue(l.wellH >= 132.dp)
        val used = 44.dp + 52.dp + 8.dp * 5 + l.stageH + l.wellH + l.appRowH * 2
        assertTrue(used <= 812.dp + 0.5.dp)
    }

    @Test
    fun layoutShrinksOnSmallPhonesKeepingTapTargets() {
        val l = HomeLayout.solve(width = 344.dp, height = 590.dp)
        assertFalse(l.scrolls)
        assertTrue(l.appRowH >= 76.dp)
        assertTrue(l.stageH >= 168.dp)
    }

    @Test
    fun layoutScrollsWhenTooShortLikeLandscape() {
        assertTrue(HomeLayout.solve(width = 504.dp, height = 340.dp).scrolls)
    }

    @Test
    fun layoutDegenerateWidthPreservesPositiveColumns() {
        val l = HomeLayout.solve(width = 10.dp, height = 800.dp)
        assertTrue(l.colW > 0.dp)
        assertTrue(l.stageH >= 168.dp)
        assertTrue(l.wellH >= 132.dp)
        assertTrue(l.appRowH >= 76.dp)
    }

    @Test
    fun pinSlotsRejectEmptyBlankAndZeroMax() {
        assertEquals(listOf("a"), PinSlots.add(listOf("a"), "-", { true }, 12))
        assertEquals(listOf("a"), PinSlots.add(listOf("a"), "  ", { true }, 12))
        assertEquals(listOf("a"), PinSlots.set(listOf("a"), 0, "-", 12))
        assertEquals(emptyList<String>(), PinSlots.move(listOf("a"), "a", 1, 0))
    }

    @Test
    fun mergedOverlappingSessionsConserveHourlySumAndCapAtOneHour() {
        val raw = listOf(
            10 * hour to 10 * hour + 40 * 60_000L,
            10 * hour + 10 * 60_000L to 10 * hour + 50 * 60_000L,
            10 * hour + 45 * 60_000L to 11 * hour + 15 * 60_000L
        )
        val merged = Intervals.merge(raw)
        val buckets = LongArray(24)
        merged.forEach { (s, e) -> HourlyBuckets.add(buckets, utc, 0L, 24 * hour, s, e) }
        assertEquals(Intervals.unionLength(raw), buckets.sum())
        assertTrue(buckets.all { it in 0L..hour })
    }
}
