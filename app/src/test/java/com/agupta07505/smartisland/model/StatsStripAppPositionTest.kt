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

    // BUG-088 : chaîne complète réglage -> fenêtre. La sonde
    // plein écran affichait la bonne application mais la bande
    // ne prenait pas l'emplacement défini pour elle.
    @Test
    fun layoutForAppliesPerAppThenGlobalThenEdge() {
        val settings = StatsStripSettings(
            freeXPercent = 10f, freeYPercent = 20f,
            edge = StatsStripEdge.Bottom,
            alignment = StatsStripAlignment.End,
            appPositions = mapOf(
                "com.example.pleinecran" to StatsStripPosition(80f, 5f)
            )
        )
        fun layout(pkg: String?) = settings.layoutFor(
            packageName = pkg,
            screenWidthPx = 1000, screenHeightPx = 2000,
            bandWidthPx = 200, bandHeightPx = 50,
            edgeOffsetPx = 24, sideOffsetPx = 16
        )
        // Application avec position propre : ancrage haut/gauche
        // en pourcentage d'écran, borné à la bande visible.
        assertEquals(
            StatsStripLayout(StatsStripAnchor.TopStart, 800, 100),
            layout("com.example.pleinecran")
        )
        // Autre application : position globale.
        assertEquals(
            StatsStripLayout(StatsStripAnchor.TopStart, 100, 400),
            layout("com.example.autre")
        )
        // Null / « null » / SystemUI : jamais une position
        // d'application, repli global.
        assertEquals(layout("com.example.autre"), layout(null))
        assertEquals(layout("com.example.autre"), layout("null"))
        assertEquals(
            layout("com.example.autre"), layout("com.android.systemui")
        )
        // Sans position libre : bord + alignement + écarts.
        val edgeOnly = settings.copy(
            freeXPercent = -1f, freeYPercent = -1f, appPositions = emptyMap()
        )
        assertEquals(
            StatsStripLayout(StatsStripAnchor.BottomEnd, 16, 24),
            edgeOnly.layoutFor(
                packageName = "com.example.pleinecran",
                screenWidthPx = 1000, screenHeightPx = 2000,
                bandWidthPx = 200, bandHeightPx = 50,
                edgeOffsetPx = 24, sideOffsetPx = 16
            )
        )
        // Mode par application coupé : la position propre est
        // ignorée, la globale s'applique partout.
        assertEquals(
            layout("com.example.autre"),
            settings.copy(perAppPosition = false).layoutFor(
                packageName = "com.example.pleinecran",
                screenWidthPx = 1000, screenHeightPx = 2000,
                bandWidthPx = 200, bandHeightPx = 50,
                edgeOffsetPx = 24, sideOffsetPx = 16
            )
        )
    }
}
