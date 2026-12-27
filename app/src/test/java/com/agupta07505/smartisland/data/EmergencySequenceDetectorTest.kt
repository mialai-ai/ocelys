package com.agupta07505.smartisland.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencySequenceDetectorTest {

    @Test
    fun alternatingNeedsThreeIterations() {
        val detector = EmergencySequenceDetector()
        assertEquals(6, detector.target(EmergencySequence.Alternating))
        var now = 0L
        repeat(2) {
            assertFalse(detector.onKeyDown(EmergencySequence.Alternating, true, now)); now += 500
            assertFalse(detector.onKeyDown(EmergencySequence.Alternating, false, now)); now += 500
        }
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, true, now)); now += 500
        assertTrue(detector.onKeyDown(EmergencySequence.Alternating, false, now))
    }

    @Test
    fun alternatingWindowIsGenerousButBounded() {
        val detector = EmergencySequenceDetector()
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, true, 0L))
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, false, 20_000L))
        assertEquals(0, detector.currentProgress)
    }

    @Test
    fun wrongDirectionRestartsCleanly() {
        val detector = EmergencySequenceDetector()
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, false, 0L))
        assertEquals(0, detector.currentProgress)
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, true, 100L))
        assertFalse(detector.onKeyDown(EmergencySequence.Alternating, true, 200L))
        assertEquals(1, detector.currentProgress)
    }
}
