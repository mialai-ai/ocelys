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
    fun stateWriteTraceAggregatesInstancesAndCountsCallers() {
        val trace = StateWriteTrace(maxKeys = 2)
        assertTrue(trace.onWrite("état « phase visualiseur audio »", 1))
        trace.recordCaller(
            "état « phase visualiseur audio »",
            "AudioVisualizer.invoke"
        )
        // Même type, instances distinctes : agrégées, instances
        // comptées, pas de débordement « autres instances ».
        repeat(32) { trace.onWrite("générique<Float>", 100 + it) }
        trace.recordCaller("générique<Float>", "Writer.a")
        trace.recordCaller("générique<Float>", "Writer.a")
        trace.recordCaller("générique<Float>", "Writer.b")
        val (total, entries) = trace.snapshot()
        assertEquals(33L, total)
        val generic = entries.first { it.first == "générique<Float>" }.second
        assertEquals(32L, generic.writes)
        assertEquals(32, generic.instances.size)
        assertEquals(2L, generic.callers["Writer.a"])
        assertEquals(1L, generic.callers["Writer.b"])
        assertEquals(
            1L,
            entries.first { it.first == "état « phase visualiseur audio »" }
                .second.callers["AudioVisualizer.invoke"]
        )
    }
}
