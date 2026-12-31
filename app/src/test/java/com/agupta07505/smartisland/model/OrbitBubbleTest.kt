package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitBubbleTest {
    @Test
    fun newOrbitBubbleIsDisabledWithSafeCatalogEntries() {
        val element = FloatingElement.newOfPreset(ElementPreset.OrbitBubble)
        assertFalse(element.enabled)
        assertTrue(element.isOrbitBubble)
        assertEquals(6, element.menuEntries.size)
        assertTrue(element.menuEntries.all { it.choice.action.supported })
        assertEquals(GestureAction.PREVIOUS_APP, element.tap.action)
    }

    @Test
    fun orbitBubbleJsonRoundTripAndBounds() {
        val element = FloatingElement.newOfPreset(ElementPreset.OrbitBubble)
            .copy(enabled = true, orbitHoldMs = 360f, orbitMoveHoldMs = 1250f)
        val restored = FloatingElement.fromJson(element.toJson())
        assertEquals(ElementType.FloatingButton, restored?.type)
        assertEquals(ElementInteractionMode.Orbit, restored?.interactionMode)
        assertEquals(360f, restored?.orbitHoldMs)
        assertEquals(1250f, restored?.orbitMoveHoldMs)
        assertEquals(6, restored?.menuEntries?.size)

        val bounded = FloatingElement.fromJson(
            JSONObject("""{"type":"OrbitBubble","orbitHoldMs":5000,"orbitMoveHoldMs":9000}""")
        )
        assertEquals(800f, bounded?.orbitHoldMs)
        assertEquals(2200f, bounded?.orbitMoveHoldMs)
    }

    @Test
    fun memoOnlyListsTapAndDoubleTapForOrbitBubble() {
        val triggers = GestureMemoBuilder.elementTriggers(
            FloatingElement.newOfPreset(ElementPreset.OrbitBubble)
        )
        assertEquals(
            listOf(GestureTrigger.TAP, GestureTrigger.DOUBLE_TAP),
            triggers.map { it.first }
        )
    }
}
