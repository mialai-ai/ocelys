package com.agupta07505.smartisland.service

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
    fun realOutsideTapStillCloses() {
        assertTrue(
            ScrollPanelOutsideTouchPolicy.shouldClose(
                dragging = false, injectInFlight = false,
                hasPending = false, msSinceInjectActivity = 5_000L
            )
        )
    }
}
