package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuCostReportTest {

    @Test fun residualIsBounded() {
        // CPU écran allumé 28 min, postes mesurés ~10 s : résidu borné.
        assertEquals(1_670_000.0, CpuCostReport.renderResidualMs(1_680_000L, 10_000.0), 0.001)
        // Mesurés supérieurs au CPU : jamais négatif.
        assertEquals(0.0, CpuCostReport.renderResidualMs(1_000L, 5_000.0), 0.001)
        // Aucun temps écran allumé : aucun résidu inventé.
        assertEquals(0.0, CpuCostReport.renderResidualMs(0L, 0.0), 0.001)
    }

    @Test fun coreShareUsesScreenOnTime() {
        assertEquals(50.0, CpuCostReport.coreSharePercent(30_000.0, 60_000L)!!, 0.001)
        assertEquals(null, CpuCostReport.coreSharePercent(30_000.0, 0L))
    }

    @Test fun sortedByShareThenUnknownByCounter() {
        val rows = listOf(
            CpuCostReport.Row("petit mesuré", CpuCostReport.Kind.Measured, 10.0, executions = 5L, attribution = "fil principal"),
            CpuCostReport.Row("inconnu fréquent", CpuCostReport.Kind.Unattributed, null, executions = 152_000L, attribution = "île"),
            CpuCostReport.Row("gros estimé", CpuCostReport.Kind.Estimated, 900_000.0, executions = 153_021L, attribution = "rendu"),
            CpuCostReport.Row("inconnu rare", CpuCostReport.Kind.Unattributed, null, executions = 3L, attribution = "île")
        )
        assertEquals(
            listOf("gros estimé", "petit mesuré", "inconnu fréquent", "inconnu rare"),
            CpuCostReport.sorted(rows).map { it.label }
        )
    }

    @Test fun rowLabelsKindMaxAndAttribution() {
        val measured = CpuCostReport.formatRow(
            CpuCostReport.Row(
                "Ticks bande de statistiques", CpuCostReport.Kind.Measured,
                totalMs = 3_882.8, maxMs = 127.6, executions = 1_659L,
                attribution = "fil principal"
            ),
            screenOnMs = 3_381_000L
        )
        assertTrue(measured.contains("mesuré"))
        assertTrue(measured.contains("max 127,6 ms/exécution"))
        assertTrue(measured.contains("d'un cœur écran allumé"))
        assertTrue(measured.contains("attribution : fil principal"))

        val estimated = CpuCostReport.formatRow(
            CpuCostReport.Row(
                "Rendu île", CpuCostReport.Kind.Estimated,
                totalMs = 1_670_000.0, executions = 153_021L,
                attribution = "fil principal + RenderThread"
            ),
            screenOnMs = 3_381_000L
        )
        assertTrue(estimated.contains(": estimé,"))
        assertTrue(estimated.contains("max/exécution non mesuré"))
        assertFalse(estimated.contains(": mesuré,"))
    }

    @Test fun inputChangedIgnoresInvisibleMicroMoves() {
        assertFalse(CpuCostReport.inputChanged(1f, 1.00005f, 0.0001f))
        assertTrue(CpuCostReport.inputChanged(1f, 0.99f, 0.0001f))
        assertTrue(CpuCostReport.inputChanged(Float.NaN, 0f, 0.0001f))
    }
}
