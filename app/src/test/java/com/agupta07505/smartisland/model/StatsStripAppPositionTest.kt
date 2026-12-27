package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatsStripAppPositionTest {

    @Test
    fun resetOneAppKeepsOthersAndGlobal() {
        val settings = StatsStripSettings(
            freeXPercent = 10f, freeYPercent = 20f,
            appPositions = mapOf(
                "com.example.a" to StatsStripPosition(30f, 40f),
                "com.example.b" to StatsStripPosition(50f, 60f)
            )
        )
        val reset = settings.withoutAppPosition("com.example.a")
        // A repasse à la globale, B intacte, globale intacte.
        assertEquals(
            StatsStripPosition(10f, 20f), reset.positionFor("com.example.a")
        )
        assertEquals(
            StatsStripPosition(50f, 60f), reset.positionFor("com.example.b")
        )
        assertEquals(10f, reset.freeXPercent)
        // Export/import cohérent après reset.
        val roundTrip = StatsStripSettings.fromJson(reset.toJson())
        assertEquals(reset.appPositions, roundTrip.appPositions)
    }

    @Test
    fun appWithoutOwnPositionFallsBack() {
        val noGlobal = StatsStripSettings(
            appPositions = mapOf(
                "com.example.a" to StatsStripPosition(30f, 40f)
            )
        )
        assertNull(noGlobal.positionFor("com.example.launcher"))
        assertNull(noGlobal.positionFor(null))
        assertEquals(
            StatsStripPosition(30f, 40f),
            noGlobal.positionFor("com.example.a")
        )
    }
}
