package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Issue #44 (vibrations orphelines) : historique borné avec
 * source, regroupement des doubles vibrations d'un même geste,
 * urgentes jamais avalées.
 */
class VibrationHistoryTest {

    @Before
    fun setUp() {
        VibrationHistory.clear()
    }

    @Test
    fun `premiere vibration emise et notee avec sa source`() {
        assertTrue(VibrationHistory.claim("geste de bord", nowMs = 1_000L))
        val entries = VibrationHistory.snapshot()
        assertEquals(1, entries.size)
        assertEquals("geste de bord", entries[0].source)
        assertTrue(entries[0].emitted)
    }

    @Test
    fun `double vibration du meme geste regroupee`() {
        assertTrue(VibrationHistory.claim("île Swipe", nowMs = 1_000L))
        // Ouverture racontée 30 ms après le geste : avalée, notée.
        assertFalse(VibrationHistory.claim("île Expand", nowMs = 1_030L))
        val entries = VibrationHistory.snapshot()
        assertEquals(2, entries.size)
        assertEquals("île Expand", entries[0].source)
        assertFalse(entries[0].emitted)
        assertEquals("regroupée", entries[0].note)
    }

    @Test
    fun `vibrations espacees toutes emises`() {
        assertTrue(VibrationHistory.claim("île Hold", nowMs = 1_000L))
        assertTrue(
            VibrationHistory.claim(
                "île Expand", nowMs = 1_000L + VibrationHistory.COALESCE_MS
            )
        )
    }

    @Test
    fun `urgente jamais avalee et coupe le regroupement`() {
        assertTrue(VibrationHistory.claim("geste de bord", nowMs = 1_000L))
        VibrationHistory.recordUrgent("urgence volume", nowMs = 1_010L)
        val entries = VibrationHistory.snapshot()
        assertEquals("urgence volume", entries[0].source)
        assertTrue(entries[0].emitted)
        // Juste après l'urgente, une non urgente est regroupée.
        assertFalse(VibrationHistory.claim("île Collapse", nowMs = 1_020L))
    }

    @Test
    fun `historique borne et plus recente en premier`() {
        repeat(VibrationHistory.MAX_ENTRIES + 10) { index ->
            VibrationHistory.claim(
                "source $index", nowMs = index * 1_000L
            )
        }
        val entries = VibrationHistory.snapshot()
        assertEquals(VibrationHistory.MAX_ENTRIES, entries.size)
        assertEquals(
            "source ${VibrationHistory.MAX_ENTRIES + 9}",
            entries.first().source
        )
    }

    @Test
    fun `suppression notee sans bloquer la suivante`() {
        VibrationHistory.recordSuppressed(
            "île Collapse", "automatique sans toucher", nowMs = 1_000L
        )
        assertTrue(VibrationHistory.claim("geste de bord", nowMs = 1_010L))
        val entries = VibrationHistory.snapshot()
        assertFalse(entries[1].emitted)
        assertEquals("automatique sans toucher", entries[1].note)
    }
}
