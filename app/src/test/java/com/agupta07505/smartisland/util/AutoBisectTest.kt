package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBisectTest {
    private fun result(label: String, draws: Double) = AutoBisectResult(
        label = label, measureSeconds = 60.0,
        islandDrawsPerSecond = draws, surfaceDrawsPerSecond = draws,
        cpuPercentOfCore = 60.0, secondaryExecPerSecond = 120.0,
        shellExecPerSecond = 58.0, widthChangesPerSecond = 0.0,
        stateWritesPerSecond = 80.0, rootInvalidatesPerSecond = 1.0,
        rootRequestLayoutsPerSecond = 0.0,
        accessibilityEventsPerSecond = 2.0, insetsPerSecond = 0.0,
        touchRelayPerSecond = 58.0, topWriters = "générique<Dp> 100"
    )

    @Test
    fun planCoversBaselineAllCutsAndControls() {
        val segments = AutoBisectPlan.segments()
        assertEquals(BisectCut.entries.size + 3, segments.size)
        assertEquals(null, segments.first().cut)
        assertEquals(
            BisectCut.entries.toList(),
            segments.mapNotNull { it.cut }
        )
        assertTrue(segments.any { it.withoutDrawListener })
        assertEquals(null, segments.last().cut)
    }

    @Test
    fun verdictsDiscriminate() {
        val baseline = result("Référence", 58.0)
        assertTrue(
            AutoBisectReport.verdict(result("9", 1.2), baseline)
                .startsWith("CHUTE franche")
        )
        assertTrue(
            AutoBisectReport.verdict(result("14", 28.8), baseline)
                .startsWith("chute partielle")
        )
        assertTrue(
            AutoBisectReport.verdict(result("1", 57.0), baseline)
                .startsWith("tient")
        )
        assertTrue(
            AutoBisectReport.verdict(
                result("1", 1.0), result("Référence", 2.0)
            ).startsWith("non discriminant")
        )
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val original = result("11. Cumulatif", 12.5)
        assertEquals(original, AutoBisectResult.decode(original.encode()))
    }

    @Test
    fun reportLinesNameTheDrop() {
        val lines = AutoBisectReport.lines(
            listOf(
                result("Référence (aucune coupure)", 58.0),
                result("9. Couper la coque entière", 1.2)
            ), null, null
        )
        assertTrue(lines.any { it.contains("CHUTE franche") })
        assertTrue(lines.any { it.contains("top écrivains") })
    }
}
