package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticSegmentsTest {

    @Test fun coalescedGridQuantizesStepsTo55Multiples() {
        // Mapping BUG-020 : pas quantifiés en multiples de 55 ms.
        assertEquals(55L, CoalescedTickerMath.effectiveStepMs(50L))
        assertEquals(55L, CoalescedTickerMath.effectiveStepMs(55L))
        assertEquals(55L, CoalescedTickerMath.effectiveStepMs(60L))
        assertEquals(110L, CoalescedTickerMath.effectiveStepMs(80L))
        assertEquals(110L, CoalescedTickerMath.effectiveStepMs(100L))
        assertEquals(110L, CoalescedTickerMath.effectiveStepMs(125L))
        assertEquals(220L, CoalescedTickerMath.effectiveStepMs(200L))
        assertEquals(990L, CoalescedTickerMath.effectiveStepMs(1_000L))
        assertEquals(3_025L, CoalescedTickerMath.effectiveStepMs(3_000L))
        // Démarrages déphasés : toutes les échéances sur des multiples
        // d'époque de 55 ms, donc coïncidentes avec le visualiseur.
        listOf(50L, 60L, 80L, 100L, 125L, 200L).forEachIndexed { i, step ->
            val due = CoalescedTickerMath.firstDueMs(nowMs = 1_003L + i * 17L, stepMs = step)
            assertEquals("step=$step due=$due", 0L, due % 55L)
        }
        // ~18 img/s du visualiseur : 55 ms de pas moyen, inchangé.
        assertTrue(1000.0 / 55.0 in 18.0..18.3)
    }

    @Test fun coalescedCatchUpIsOneWrite() {
        // Pas 50 quantifié 55 : échéances sur la grille.
        assertEquals(0L, CoalescedTickerMath.stepsDue(nowMs = 99L, dueMs = 110L, stepMs = 50L))
        assertEquals(1L, CoalescedTickerMath.stepsDue(nowMs = 110L, dueMs = 110L, stepMs = 50L))
        // Réveil en retard : pas manqués avancés en une seule écriture.
        assertEquals(4L, CoalescedTickerMath.stepsDue(nowMs = 275L, dueMs = 110L, stepMs = 50L))
        assertEquals(330L, CoalescedTickerMath.advanceDueMs(110L, 50L, 4L))
    }

    @Test fun windowTrackerScreenTransitionDenominator() {
        // Régression mesure 1.11.35 : éteint→allumé doit ouvrir le
        // segment allumé, allumé→éteint le fermer (taux fictif 145,2/s).
        val tracker = WindowInstanceTracker()
        tracker.setScreenState(nowMs = 0L, on = false)
        val id = tracker.born("Île principale", nowMs = 0L)
        tracker.onScreenTransition(nowMs = 10_000L, on = true)
        repeat(478) { tracker.recordDraw(id, screenOff = false) }
        tracker.onScreenTransition(nowMs = 20_000L, on = false)
        tracker.retire(id, nowMs = 30_000L)
        val role = tracker.snapshot(nowMs = 30_000L).roles.single()
        assertEquals(30_000L, role.wallUnionMs)
        assertEquals(10_000L, role.screenOnUnionMs)
        assertEquals(47.8, role.drawsPerSecondScreenOnUnion!!, 0.01)
        assertEquals(0L, role.screenOnOverlapMs)
        assertEquals(1, role.maxSimultaneous)
    }

    @Test fun windowTrackerOverlapProvesDuplicates() {
        val tracker = WindowInstanceTracker()
        tracker.setScreenState(nowMs = 0L, on = true)
        val a = tracker.born("Île principale", nowMs = 0L)
        val b = tracker.born("Île principale", nowMs = 5_000L)
        tracker.retire(a, nowMs = 10_000L)
        tracker.retire(b, nowMs = 15_000L)
        val role = tracker.snapshot(nowMs = 15_000L).roles.single()
        assertEquals(2, role.instances)
        assertEquals(2, role.maxSimultaneous)
        assertEquals(20_000L, role.wallSumMs)
        assertEquals(15_000L, role.wallUnionMs)
        assertEquals(5_000L, role.wallOverlapMs)
        assertEquals(5_000L, role.screenOnOverlapMs)
    }

    @Test fun windowTrackerFreezeAnomaliesAndCheckpoint() {
        val tracker = WindowInstanceTracker(maxRetired = 2)
        tracker.setScreenState(nowMs = 0L, on = true)
        val id = tracker.born("Île relais tactile", nowMs = 0L)
        repeat(10) { tracker.recordDraw(id, screenOff = false) }
        tracker.freeze(nowMs = 5_000L)
        // Arrêt figé : le snapshot plus tard ne gonfle pas l'allumé.
        var role = tracker.snapshot(nowMs = 60_000L).roles.single()
        assertEquals(5_000L, role.screenOnUnionMs)
        tracker.recordDraw(999L, screenOff = false)
        tracker.retire(999L, nowMs = 60_000L)
        assertEquals(2L, tracker.snapshot(nowMs = 60_000L).anomalyCount)
        // Checkpoint/reprise par offsets : vivante fermée à la reprise.
        val saved = tracker.checkpoint(nowMs = 60_000L)
        val restored = WindowInstanceTracker(maxRetired = 2)
        restored.restore(saved, nowMs = 1_000_000L)
        role = restored.snapshot(nowMs = 1_000_000L).roles.single()
        assertEquals(10L, role.draws)
        assertEquals(5_000L, role.screenOnUnionMs)
        assertEquals(0, role.liveInstances)
        // Anneau borné des retirées.
        repeat(4) { i ->
            val extra = restored.born("Île principale", nowMs = 1_000_000L + i)
            restored.retire(extra, nowMs = 1_000_100L + i)
        }
        assertTrue(restored.snapshot(nowMs = 1_001_000L).retiredDropped > 0L)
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

    @Test fun finiteRegistryTokensAreBounded() {
        val registry = FiniteAnimationRegistry()
        repeat(FiniteAnimationRegistry.MAX_TOKENS + 50) {
            registry.recordStart(Any(), FiniteAnimationName.AnimatedContent)
        }
        val row = registry.snapshot().single()
        assertEquals((FiniteAnimationRegistry.MAX_TOKENS + 50).toLong(), row.starts)
        assertEquals(0L, row.restarts)
    }
}
