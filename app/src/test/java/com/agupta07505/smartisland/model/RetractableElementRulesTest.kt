package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RetractableElementRulesTest {
    @Test
    fun rightRetractedWindowStaysOnScreenWithBoundedTouchStrip() {
        val geometry = RetractableElementRules.geometry(
            screenWidth = 1080,
            fullWidth = 168,
            homeX = 900,
            density = 3f
        )
        assertEquals(84, geometry.windowWidth)
        assertEquals(1080 - 84, geometry.windowX)
        assertEquals(54, geometry.visibleWidth)
        assertEquals(30, geometry.drawOffsetX)
        assertTrue(geometry.windowX + geometry.windowWidth <= 1080)
    }

    @Test
    fun leftRetractedWindowStaysOnScreenWithBoundedTouchStrip() {
        val geometry = RetractableElementRules.geometry(
            screenWidth = 1080,
            fullWidth = 168,
            homeX = 12,
            density = 3f
        )
        assertEquals(0, geometry.windowX)
        assertEquals(84, geometry.windowWidth)
        assertEquals(-114, geometry.drawOffsetX)
        assertTrue(geometry.onLeft)
    }

    @Test
    fun smallElementNeverGetsTouchStripWiderThanItself() {
        val geometry = RetractableElementRules.geometry(
            screenWidth = 1080,
            fullWidth = 60,
            homeX = 1000,
            density = 3f
        )
        assertEquals(60, geometry.windowWidth)
        assertEquals(54, geometry.visibleWidth)
        assertEquals(1020, geometry.windowX)
    }
}
