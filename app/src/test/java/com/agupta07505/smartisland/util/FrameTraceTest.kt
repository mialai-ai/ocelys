package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameTraceTest {

    @Test
    fun bucketsRollOverPerSecondAndStayBounded() {
        val trace = FrameTrace(maxBuckets = 3)
        trace.onIslandDraw(0L)
        trace.onIslandDraw(500L)
        trace.onIslandDraw(1_000L)
        trace.onIslandDraw(2_000L)
        trace.onIslandDraw(3_000L)
        val buckets = trace.snapshot()
        assertEquals(3, buckets.size)
        assertEquals(1_000L, buckets.first().startElapsedMs)
        assertEquals(1L, buckets.first().islandDraws)
    }

    @Test
    fun firstSustainedLoopNeedsConsecutiveSeconds() {
        val trace = FrameTrace()
        // 2 s calmes, 4 s de boucle, trou, 5 s de boucle.
        repeat(2) { trace.onIslandDraw(it * 1_000L) }
        for (s in 2..5) repeat(40) { trace.onIslandDraw(s * 1_000L) }
        for (s in 10..14) repeat(40) { trace.onIslandDraw(s * 1_000L) }
        assertEquals(
            10_000L,
            FrameTrace.firstSustainedLoopSecond(trace.snapshot())
        )
    }

    @Test
    fun noLoopReturnsMinusOne() {
        val trace = FrameTrace()
        for (s in 0..9) repeat(10) { trace.onIslandDraw(s * 1_000L) }
        assertEquals(-1L, FrameTrace.firstSustainedLoopSecond(trace.snapshot()))
    }

    @Test
    fun stateWriteTraceSamplesCallerAndBoundsKeys() {
        val trace = StateWriteTrace(maxKeys = 2)
        assertTrue(trace.onWrite("état « phase visualiseur audio »"))
        trace.recordCaller(
            "état « phase visualiseur audio »",
            "AudioVisualizer.invoke"
        )
        trace.onWrite("Float #a1")
        trace.onWrite("Float #b2")
        trace.onWrite("Float #b2")
        val (total, entries) = trace.snapshot()
        assertEquals(4L, total)
        assertTrue(entries.size <= 3)
        assertEquals(
            "AudioVisualizer.invoke",
            entries.first { it.first == "état « phase visualiseur audio »" }
                .second.sampledCaller
        )
        // Par instance : deux instances du même type ne fusionnent
        // pas, le débordement part dans « autres instances ».
        assertEquals(
            2L,
            entries.first { it.first == "autres instances" }.second.writes
        )
    }
}
