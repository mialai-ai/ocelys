package com.agupta07505.smartisland.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrollPanelOutsideTouchPolicyTest {

    @Test
    fun ownInjectedGestureNeverClosesPanel() {
        // Clic sur la piste : glissement en cours, injection partie.
        assertFalse(
            ScrollPanelOutsideTouchPolicy.shouldClose(
                dragging = true, injectInFlight = true,
                hasPending = false, msSinceInjectActivity = 0L
            )
        )
        // Relâché mais geste encore en vol / cible en attente.
        assertFalse(
            ScrollPanelOutsideTouchPolicy.shouldClose(
                dragging = false, injectInFlight = true,
                hasPending = true, msSinceInjectActivity = 50L
            )
        )
        // Grâce juste après la fin de l'injection.
        assertFalse(
            ScrollPanelOutsideTouchPolicy.shouldClose(
                dragging = false, injectInFlight = false,
                hasPending = false, msSinceInjectActivity = 300L
            )
        )
    }

    @Test
    fun haloRailOnlyWhilePanelDrags() {
        assertTrue(
            ScrollPanelHaloRailGeometry.shouldShow(
                enabled = true, panelOpen = true, dragging = true
            )
        )
        assertFalse(
            ScrollPanelHaloRailGeometry.shouldShow(
                enabled = false, panelOpen = true, dragging = true
            )
        )
        assertFalse(
            ScrollPanelHaloRailGeometry.shouldShow(
                enabled = true, panelOpen = false, dragging = true
            )
        )
        assertFalse(
            ScrollPanelHaloRailGeometry.shouldShow(
                enabled = true, panelOpen = true, dragging = false
            )
        )
    }

    @Test
    fun haloRailGeometryStaysOnScreen() {
        assertEquals(
            80f,
            ScrollPanelHaloRailGeometry.thumbY(0f, 1000f),
            0.001f
        )
        assertEquals(
            500f,
            ScrollPanelHaloRailGeometry.thumbY(0.5f, 1000f),
            0.001f
        )
        assertEquals(
            920f,
            ScrollPanelHaloRailGeometry.thumbY(1f, 1000f),
            0.001f
        )
        assertEquals(
            48f,
            ScrollPanelHaloRailGeometry.bubbleCenterY(-100f, 1000f, 2f),
            0.001f
        )
        assertEquals(
            952f,
            ScrollPanelHaloRailGeometry.bubbleCenterY(1200f, 1000f, 2f),
            0.001f
        )
    }

    @Test
    fun realOutsideTapStillCloses() {
        assertTrue(
            ScrollPanelOutsideTouchPolicy.shouldClose(
                dragging = false, injectInFlight = false,
                hasPending = false, msSinceInjectActivity = 5_000L
            )
        )
    }
}
