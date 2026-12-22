package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoBisectTest {
    private fun result(
        label: String, draws: Double, cpu: Double = 60.0
    ) = AutoBisectResult(
        label = label, measureSeconds = 60.0,
        // Racine île ~0/s comme en 1.11.52 : le verdict doit
        // parler surface + CPU, pas ce compteur.
        islandDrawsPerSecond = 0.0, surfaceDrawsPerSecond = draws,
        cpuPercentOfCore = cpu, secondaryExecPerSecond = 120.0,
        shellExecPerSecond = 58.0, widthChangesPerSecond = 0.0,
        stateWritesPerSecond = 80.0, rootInvalidatesPerSecond = 1.0,
        rootRequestLayoutsPerSecond = 0.0,
        accessibilityEventsPerSecond = 2.0, insetsPerSecond = 0.0,
        touchRelayPerSecond = 58.0, topWriters = "générique<Dp> 100"
    )

    @Test
    fun planCoversBaselineAllCutsAndControls() {
        val segments = AutoBisectPlan.segments()
        // Référence + coupures 9-14 + croisés A-K + 2 contrôles.
        assertEquals(1 + 6 + 11 + 2, segments.size)
        assertEquals(null, segments.first().cut)
        assertEquals(
            BisectCut.entries.drop(8),
            segments.mapNotNull { it.cut }
        )
        val crossed = segments.filter { it.label.startsWith("Croisé") }
        assertEquals(11, crossed.size)
        // Chaque croisé coupe au moins un côté coque/hors-coque.
        assertTrue(crossed.all { it.mask != 0 })
        assertEquals(crossed.size, crossed.map { it.mask }.distinct().size)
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
            AutoBisectReport.verdict(result("14", 35.0), baseline)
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
        // Sans écouteur : surface 0 par construction, CPU seul.
        assertTrue(
            AutoBisectReport.verdict(
                result(
                    "Référence sans écouteur de dessin du diagnostic",
                    0.0, cpu = 57.0
                ),
                baseline
            ).contains("boucle réelle")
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
                result("Croisé C : contenu replié seul", 58.0),
                result("9. Couper la coque entière", 1.2)
            ), null, null
        )
        assertTrue(lines.any { it.contains("CHUTE franche") })
        assertTrue(lines.any { it.contains("top écrivains") })
        assertTrue(lines.any { it.contains("morceaux seuls qui tiennent") })
        assertTrue(lines.any { it.startsWith("segment;surface_par_s") })
    }
}
