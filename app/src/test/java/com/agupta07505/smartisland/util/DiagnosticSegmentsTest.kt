package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticSegmentsTest {

    @Test fun coalescedGridAlignsSteppedAndVisualizer() {
        // Démarrages déphasés : toutes les échéances sur la grille 5 ms.
        val due50 = CoalescedTickerMath.firstDueMs(nowMs = 1_003L, stepMs = 50L)
        val due55 = CoalescedTickerMath.firstDueMs(nowMs = 1_017L, stepMs = 55L)
        assertEquals(0L, due50 % 5L)
        assertEquals(0L, due55 % 5L)
        // Période moyenne inchangée : échéances suivantes par pas exacts,
        // coïncidence au PPCM 550 ms.
        var a = CoalescedTickerMath.firstDueMs(0L, 50L)
        var b = CoalescedTickerMath.firstDueMs(0L, 55L)
        repeat(10) { a = CoalescedTickerMath.advanceDueMs(a, 50L, 1L) }
        repeat(9) { b = CoalescedTickerMath.advanceDueMs(b, 55L, 1L) }
        assertEquals(550L, a)
        assertEquals(550L, b)
        // ~18 img/s du visualiseur : 55 ms de pas moyen.
        assertTrue(1000.0 / 55.0 in 18.0..18.3)
    }

    @Test fun coalescedCatchUpIsOneWrite() {
        assertEquals(0L, CoalescedTickerMath.stepsDue(nowMs = 99L, dueMs = 100L, stepMs = 50L))
        assertEquals(1L, CoalescedTickerMath.stepsDue(nowMs = 100L, dueMs = 100L, stepMs = 50L))
        // Réveil 170 ms en retard : 4 pas dus, une seule écriture.
        assertEquals(4L, CoalescedTickerMath.stepsDue(nowMs = 270L, dueMs = 100L, stepMs = 50L))
        assertEquals(300L, CoalescedTickerMath.advanceDueMs(100L, 50L, 4L))
    }

    @Test fun screenSegmentsVentilateCpuAndUnknown() {
        val acc = ScreenSegmentAccumulator()
        acc.start(nowElapsedMs = 0L, cpuMs = 0L, on = true)
        // 10 min allumé, 60 s CPU = 10 % d'un cœur écran allumé.
        acc.transition(nowElapsedMs = 600_000L, cpuMs = 60_000L, on = false)
        // 50 min éteint, 3 s CPU.
        acc.transition(nowElapsedMs = 3_600_000L, cpuMs = 63_000L, on = true)
        acc.addUnknown(120_000L)
        val snap = acc.snapshot(nowElapsedMs = 3_600_000L, cpuMs = 63_000L)
        assertEquals(600_000L, snap.screenOnMs)
        assertEquals(3_000_000L, snap.screenOffMs)
        assertEquals(120_000L, snap.screenUnknownMs)
        assertEquals(60_000L, snap.cpuOnMs)
        assertEquals(3_000L, snap.cpuOffMs)
        assertEquals(10.0, snap.cpuPercentCoreScreenOn!!, 0.001)
    }

    @Test fun checkpointClosesAndReopensSameSegment() {
        val acc = ScreenSegmentAccumulator()
        acc.start(nowElapsedMs = 0L, cpuMs = 100L, on = false)
        acc.checkpoint(nowElapsedMs = 120_000L, cpuMs = 400L)
        val snap = acc.snapshot(nowElapsedMs = 180_000L, cpuMs = 500L)
        assertEquals(180_000L, snap.screenOffMs)
        assertEquals(400L, snap.cpuOffMs)
        assertEquals(false, snap.currentOn)
    }

    @Test fun reconciliationResidualIsExplicit() {
        // Cas 1.11.30 : agrégat repris de sauvegarde, registre vide.
        val rec = DrawReconciliation(
            aggregate = 91_164L, live = 36_413L, retired = 0L,
            restored = 54_751L, overflow = 0L
        )
        assertEquals(0L, rec.residual)
        val unexplained = rec.copy(restored = 0L)
        assertEquals(54_751L, unexplained.residual)
    }

    @Test fun finiteRegistryCountsRestartsPerInstance() {
        val registry = FiniteAnimationRegistry()
        val token = Any()
        registry.recordStart(token, FiniteAnimationName.Pulse)
        registry.recordStart(token, FiniteAnimationName.Pulse)
        registry.recordStart(Any(), FiniteAnimationName.Pulse)
        val row = registry.snapshot().single()
        assertEquals(3L, row.starts)
        assertEquals(1L, row.restarts)
        registry.reset()
        assertTrue(registry.snapshot().isEmpty())
    }
}
