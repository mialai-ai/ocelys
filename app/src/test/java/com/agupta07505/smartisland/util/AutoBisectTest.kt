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
        // Référence + subdivision pulse/couche (1.11.55) + 2 contrôles.
        assertEquals(25, segments.size)
        assertEquals(null, segments.first().cut)
        val crossed = segments.filter { it.crossed }
        assertEquals(22, crossed.size)
        assertTrue(crossed.all { it.mask != 0 })
        // Chaque segment est unique par (masque, masque fin).
        assertEquals(
            crossed.size,
            crossed.map { it.mask to it.mask2 }.distinct().size
        )
        // Ancres D/J et squelette présents.
        assertTrue(segments.any { it.label.startsWith("D : couche") })
        assertTrue(segments.any { it.label.startsWith("J : pulse") })
        assertTrue(segments.any { it.label.startsWith("D minimal") })
        assertTrue(segments.any { it.label.startsWith("J pulse SideEffect") })
        assertTrue(segments.any { it.label.startsWith("J boîte sœur") })
        assertTrue(segments.any { it.label.startsWith("Squelette") })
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
        // Verdict croisé corrigé (1.11.54) : un morceau seul qui
        // tient entretient la boucle, une chute l'innocente.
        assertTrue(
            AutoBisectReport.verdict(
                result("D : couche seule", 57.0), baseline
            ).contains("entretient la boucle")
        )
        assertTrue(
            AutoBisectReport.verdict(
                result("J pulse seul", 1.0), baseline
            ).contains("innocent seul")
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
                result("D : couche seule", 58.0),
                result("Squelette seul", 1.2)
            ), null, null
        )
        assertTrue(lines.any { it.contains("CHUTE franche") })
        assertTrue(lines.any { it.contains("top écrivains") })
        assertTrue(lines.any { it.contains("morceaux seuls qui tiennent") })
        assertTrue(lines.any { it.contains("hypothèse squelette") })
        assertTrue(lines.any { it.contains("hypothèse pulse SideEffect") })
        assertTrue(lines.any { it.contains("non testée") })
        assertTrue(lines.any { it.startsWith("segment;surface_par_s") })
    }
}
