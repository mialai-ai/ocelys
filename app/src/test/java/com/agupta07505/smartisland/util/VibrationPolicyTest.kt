package com.agupta07505.smartisland.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationPolicyTest {
    @Test
    fun dndIsNotSilent() {
        assertTrue(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = true,
                noVibrationInDndMode = false,
                ringerSilent = true,
                dndActive = true
            )
        )
    }

    @Test
    fun dndCheckboxCutsInDnd() {
        assertFalse(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = false,
                noVibrationInDndMode = true,
                ringerSilent = false,
                dndActive = true
            )
        )
    }

    @Test
    fun silentCheckboxCutsInSilent() {
        assertFalse(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = true,
                noVibrationInDndMode = false,
                ringerSilent = true,
                dndActive = false
            )
        )
    }
}
