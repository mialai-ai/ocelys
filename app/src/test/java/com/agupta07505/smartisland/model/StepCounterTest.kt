package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepCounterTest {

    @Test
    fun disabledByDefault() {
        val settings = StepCounterSettings.Default
        assertFalse(settings.enabled)
        assertFalse(settings.surfaceEnabled(StepSurface.Panel))
        assertFalse(settings.surfaceEnabled(StepSurface.StatsStrip))
        assertFalse(settings.surfaceEnabled(StepSurface.Island))
    }

    @Test
    fun surfacesAndContentAreSeparate() {
        val settings = StepCounterSettings(enabled = true)
            .withSurface(StepSurface.StatsStrip, false)
            .withContent(StepSurface.Island, StepContent.Goal, true)
        assertTrue(settings.surfaceEnabled(StepSurface.Panel))
        assertFalse(settings.surfaceEnabled(StepSurface.StatsStrip))
        assertTrue(settings.surfaceEnabled(StepSurface.Island))
        assertTrue(settings.contentEnabled(StepSurface.Island, StepContent.Today))
        assertTrue(settings.contentEnabled(StepSurface.Island, StepContent.Goal))
        assertTrue(settings.contentEnabled(StepSurface.Island, StepContent.History))
    }

    @Test
    fun jsonRoundTripAndBounds() {
        val settings = StepCounterSettings(
            enabled = true, dailyGoal = 12_000, statsGoal = true
        )
        val restored = StepCounterSettings.fromJson(
            JSONObject(settings.toJson().toString())
        )
        assertEquals(settings, restored)
        val wild = StepCounterSettings.fromJson(
            JSONObject("""{"dailyGoal":999999}""")
        )
        assertEquals(StepCounterSettings.MAX_GOAL, wild.effectiveGoal)
        assertFalse(wild.enabled)
    }

    @Test
    fun firstReadingCountsFromActivation() {
        val result = StepDayMath.onReading(
            StepDayMath.Snapshot(), "2026-12-27", 50_000L
        )
        assertEquals(0, result.todaySteps)
        val later = StepDayMath.onReading(
            result.snapshot, "2026-12-27", 50_321L
        )
        assertEquals(321, later.todaySteps)
    }

    @Test
    fun rebootKeepsKnownTodaySteps() {
        val before = StepDayMath.Snapshot(
            date = "2026-12-27",
            baselineTotal = 40_000L,
            lastTotal = 43_000L,
            todaySteps = 3_000
        )
        val after = StepDayMath.onReading(before, "2026-12-27", 120L)
        assertEquals(3_120, after.todaySteps)
    }

    @Test
    fun staleSlightRegressionDoesNotDoubleCount() {
        val before = StepDayMath.Snapshot(
            date = "2026-12-28",
            baselineTotal = 40_000L,
            lastTotal = 40_100L,
            todaySteps = 100
        )
        val stale = StepDayMath.onReading(before, "2026-12-28", 40_092L)
        assertEquals(100, stale.todaySteps)
        assertEquals(before, stale.snapshot)
        val duplicate = StepDayMath.onReading(before, "2026-12-28", 40_100L)
        assertEquals(100, duplicate.todaySteps)
        val later = StepDayMath.onReading(before, "2026-12-28", 40_112L)
        assertEquals(112, later.todaySteps)
    }

    @Test
    fun dayChangeClosesYesterday() {
        val before = StepDayMath.Snapshot(
            date = "2026-12-27",
            baselineTotal = 40_000L,
            lastTotal = 48_000L,
            todaySteps = 8_000
        )
        val after = StepDayMath.onReading(before, "2026-12-28", 48_050L)
        assertEquals(StepDay("2026-12-27", 8_000), after.closedDay)
        assertEquals(50, after.todaySteps)
    }
}
