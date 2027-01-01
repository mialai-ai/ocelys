package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BUG-091 (île ne s'affiche plus après bascule widgets/notifications). */
class IslandVisibilityTest {

    @Test
    fun toggleFromWidgetsRevealsStoredCards() {
        assertEquals(
            PillToggleOutcome.RevealStoredCards,
            PillToggleRules.decide(pillHidden = false, visibleCards = 0, hasStoredCards = true)
        )
    }

    @Test
    fun toggleFromWidgetsWithoutStoredCardsStays() {
        assertEquals(
            PillToggleOutcome.StayOnWidgets,
            PillToggleRules.decide(pillHidden = false, visibleCards = 0, hasStoredCards = false)
        )
    }

    @Test
    fun toggleFromCardsHidesActivePillAndBack() {
        assertEquals(
            PillToggleOutcome.HideActivePill,
            PillToggleRules.decide(pillHidden = false, visibleCards = 2, hasStoredCards = false)
        )
        assertEquals(
            PillToggleOutcome.RestorePill,
            PillToggleRules.decide(pillHidden = true, visibleCards = 0, hasStoredCards = true)
        )
    }

    @Test
    fun activeContextsNamesFullscreenAndGame() {
        val extras = OcelysIslandExtras(
            contextHideEnabled = true,
            contextHideContexts = setOf(
                ContextHideContext.Fullscreen,
                ContextHideContext.Game
            ),
            contextHideSurfaces = setOf(ContextHideSurface.Island)
        )
        val active = ContextHideRules.activeContexts(
            extras = extras,
            foregroundPackage = "com.example.game",
            foregroundKind = ForegroundAppKind.Game,
            fullscreen = true,
            keyboardOpen = false,
            landscape = false,
            locked = false
        )
        assertEquals(
            setOf(ContextHideContext.Fullscreen, ContextHideContext.Game),
            active
        )
        // Sortie du jeu et du plein écran : plus aucune raison.
        assertTrue(
            ContextHideRules.activeContexts(
                extras = extras,
                foregroundPackage = "com.example.launcher",
                foregroundKind = ForegroundAppKind.Other,
                fullscreen = false,
                keyboardOpen = false,
                landscape = false,
                locked = false
            ).isEmpty()
        )
    }

    @Test
    fun fullscreenTrackerExitsWhenBarReturns() {
        val tracker = FullscreenTracker()
        assertFalse(tracker.update(barPresent = true, nowMs = 0L, appKey = 1))
        assertTrue(tracker.update(barPresent = false, nowMs = 100L, appKey = 1))
        // Sortie vers une autre application, barre revenue : sortie immédiate.
        assertFalse(tracker.update(barPresent = true, nowMs = 200L, appKey = 2))
        tracker.reset()
        assertFalse(tracker.fullscreen)
    }
}
