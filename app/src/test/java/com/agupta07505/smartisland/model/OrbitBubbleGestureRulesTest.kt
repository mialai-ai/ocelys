package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitBubbleGestureRulesTest {
    private val rules = OrbitBubbleGestureRules

    @Test
    fun simpleDragOpensMenuAndNeverArmsMove() {
        val (opened, action) = rules.onMove(
            OrbitBubbleGestureRules.State(), distanceDp = 30f, hasMenuEntries = true
        )
        assertEquals(OrbitBubbleGestureRules.Action.OpenMenu, action)
        assertTrue(opened.menuOpened)
        assertFalse(opened.dragging)

        // Revenir près de la bulle et attendre ne convertit pas ce
        // geste de menu en déplacement.
        val (back, backAction) = rules.onMove(
            opened, distanceDp = 2f, hasMenuEntries = true
        )
        assertEquals(OrbitBubbleGestureRules.Action.DragMenu, backAction)
        val (still, armAction) = rules.onMoveHoldElapsed(back, movable = true)
        assertEquals(OrbitBubbleGestureRules.Action.Wait, armAction)
        assertFalse(still.moveArmed)
        assertTrue(still.menuOpened)
    }

    @Test
    fun stillHoldOpensMenuThenLongerStillHoldArmsMove() {
        val (opened, openAction) =
            rules.onMenuHoldElapsed(OrbitBubbleGestureRules.State(), hasMenuEntries = true)
        assertEquals(OrbitBubbleGestureRules.Action.OpenMenu, openAction)
        assertTrue(opened.menuOpened)

        val (armed, armAction) =
            rules.onMoveHoldElapsed(opened, movable = true)
        assertEquals(OrbitBubbleGestureRules.Action.ArmMove, armAction)
        assertFalse(armed.menuOpened)
        assertTrue(armed.moveArmed)
        assertFalse(armed.dragging)

        val (waiting, waitAction) =
            rules.onMove(armed, distanceDp = 10f, hasMenuEntries = true)
        assertEquals(OrbitBubbleGestureRules.Action.Wait, waitAction)
        assertTrue(waiting.moveArmed)

        val (dragging, startAction) =
            rules.onMove(waiting, distanceDp = 30f, hasMenuEntries = true)
        assertEquals(OrbitBubbleGestureRules.Action.StartMove, startAction)
        assertTrue(dragging.dragging)
        assertFalse(dragging.menuOpened)

        val (_, moveAction) =
            rules.onMove(dragging, distanceDp = 80f, hasMenuEntries = true)
        assertEquals(OrbitBubbleGestureRules.Action.Move, moveAction)
    }

    @Test
    fun moveDoesNotArmWhenNotMovableOrFingerAlreadyMoved() {
        val (_, notMovable) = rules.onMoveHoldElapsed(
            OrbitBubbleGestureRules.State(menuOpened = true), movable = false
        )
        assertEquals(OrbitBubbleGestureRules.Action.Wait, notMovable)

        val (_, moved) = rules.onMoveHoldElapsed(
            OrbitBubbleGestureRules.State(menuOpened = true, maxDistanceDp = 19f),
            movable = true
        )
        assertEquals(OrbitBubbleGestureRules.Action.Wait, moved)
    }

    @Test
    fun moveDelayIsLongerThanMenuDelayAndBounded() {
        // Défauts : menu 280 ms, déplacement 1000 ms.
        assertEquals(280L, rules.menuHoldDelayMs(280f))
        assertEquals(1000L, rules.moveHoldDelayMs(280f, 1000f))
        // Réglage de déplacement trop court face à un menu lent :
        // au moins 350 ms après l'ouverture du menu.
        assertEquals(1150L, rules.moveHoldDelayMs(800f, 700f))
        // Bornes des deux réglages propres à la bulle.
        assertEquals(120L, rules.menuHoldDelayMs(10f))
        assertEquals(800L, rules.menuHoldDelayMs(5000f))
        assertEquals(2200L, rules.moveHoldDelayMs(280f, 9000f))
    }

    @Test
    fun emptyMenuDragWaitsForLongHold() {
        val (state, action) = rules.onMove(
            OrbitBubbleGestureRules.State(), distanceDp = 60f, hasMenuEntries = false
        )
        assertEquals(OrbitBubbleGestureRules.Action.Wait, action)
        assertFalse(state.menuOpened)
        assertFalse(state.dragging)
    }
}
