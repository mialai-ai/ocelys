package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VibrationPolicyTest {
    @Test
    fun silentAndDndTogetherSilentCheckboxCuts() {
        // BUG-089, logs 2026-12-31 : ringerMode=0, zenMode=1,
        // dndFilter=2, coche silencieux seule cochée.
        assertFalse(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = true,
                noVibrationInDndMode = false,
                silentActive = true,
                dndActive = true
            )
        )
    }

    @Test
    fun dndAloneSilentCheckboxStillVibrates() {
        assertTrue(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = true,
                noVibrationInDndMode = false,
                silentActive = false,
                dndActive = true
            )
        )
    }

    @Test
    fun silentAloneSilentCheckboxCuts() {
        assertFalse(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = true,
                noVibrationInDndMode = false,
                silentActive = true,
                dndActive = false
            )
        )
    }

    @Test
    fun dndCheckboxCutsInDnd() {
        assertFalse(
            VibrationPolicy.shouldVibrate(
                noVibrationInSilentMode = false,
                noVibrationInDndMode = true,
                silentActive = false,
                dndActive = true
            )
        )
    }

    @Test
    fun allCombinationsFollowIndependentMatrix() {
        for (silentCheck in listOf(false, true)) {
            for (dndCheck in listOf(false, true)) {
                for (silentActive in listOf(false, true)) {
                    for (dndActive in listOf(false, true)) {
                        val expected = !(silentActive && silentCheck) &&
                            !(dndActive && dndCheck)
                        assertEquals(
                            "silentCheck=$silentCheck dndCheck=$dndCheck " +
                                "silent=$silentActive dnd=$dndActive",
                            expected,
                            VibrationPolicy.shouldVibrate(
                                noVibrationInSilentMode = silentCheck,
                                noVibrationInDndMode = dndCheck,
                                silentActive = silentActive,
                                dndActive = dndActive
                            )
                        )
                    }
                }
            }
        }
    }

    @Test
    fun silentActiveDistinguishesDndPresentation() {
        // Silencieux seul ou sous-jacent : interne silencieux.
        assertTrue(VibrationPolicy.silentActive(0, 0, null))
        // DND seul présenté silencieux : interne normal/vibration.
        assertFalse(VibrationPolicy.silentActive(0, 2, null))
        assertFalse(VibrationPolicy.silentActive(0, 1, null))
        // Repli zen_mode_ringer_level si mode_ringer illisible.
        assertTrue(VibrationPolicy.silentActive(0, -1, 0))
        assertFalse(VibrationPolicy.silentActive(0, -1, 2))
        // Inconnu : le silencieux externe compte (BUG-089).
        assertTrue(VibrationPolicy.silentActive(0, -1, null))
        // Vibration/normal externes : jamais silencieux.
        assertFalse(VibrationPolicy.silentActive(1, 0, 0))
        assertFalse(VibrationPolicy.silentActive(2, 0, 0))
    }
}
