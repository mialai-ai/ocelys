package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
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
    fun allCombinationsFollowMatrix() {
        for (silentCheck in listOf(false, true)) {
            for (dndCheck in listOf(false, true)) {
                for (ringerSilent in listOf(false, true)) {
                    for (dndActive in listOf(false, true)) {
                        val expected = when {
                            dndActive -> !dndCheck
                            ringerSilent -> !silentCheck
                            else -> true
                        }
                        assertEquals(
                            "silentCheck=$silentCheck dndCheck=$dndCheck " +
                                "ringerSilent=$ringerSilent dnd=$dndActive",
                            expected,
                            VibrationPolicy.shouldVibrate(
                                noVibrationInSilentMode = silentCheck,
                                noVibrationInDndMode = dndCheck,
                                ringerSilent = ringerSilent,
                                dndActive = dndActive
                            )
                        )
                    }
                }
            }
        }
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
