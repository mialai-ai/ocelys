package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InstanceLifecycleRegistryTest {

    @Test fun startStopAgeAndAliveByName() {
        val registry = InstanceLifecycleRegistry()
        val a = registry.start("Animation", "Soleil", "Glyph.sun", 1_000L)
        val b = registry.start("Animation", "Soleil", "Glyph.sun", 2_000L)
        assertTrue(a > 0L && b > a)
        assertEquals(listOf("Soleil" to 2), registry.aliveByName())
        registry.stop(a, 4_000L)
        assertEquals(listOf("Soleil" to 1), registry.aliveByName())
        val stopped = registry.recentEntries().single()
        assertEquals(3_000L, stopped.ageMs(99_000L))
        assertEquals(8_000L, registry.aliveEntries().single().ageMs(10_000L))
        registry.stop(a, 5_000L) // déjà arrêtée : sans effet
        assertEquals(1, registry.recentEntries().size)
    }

    @Test fun boundedAliveAndRecentWithOverflowCounted() {
        val registry = InstanceLifecycleRegistry(maxAlive = 2, maxRecent = 2)
        val ids = (1..4).map { registry.start("Ticker", "T$it", "f", it * 1_000L) }
        assertEquals(2, registry.aliveEntries().size)
        assertEquals(2L, registry.overflow)
        assertEquals(0L, ids[3])
        registry.stop(ids[0], 9_000L)
        registry.recordEvent("Finie", "Pulse", "g", 9_500L)
        registry.recordEvent("Finie", "Pulse", "g", 9_600L)
        assertEquals(2, registry.recentEntries().size)
    }

    @Test fun serializeRestoreStopsAliveAtSaveTime() {
        val registry = InstanceLifecycleRegistry()
        val alive = registry.start("Composition", "Île", "OverlayIsland", 1_000L)
        val done = registry.start("Animation", "Pluie", "Glyph.rain", 1_500L)
        registry.stop(done, 2_500L)
        val restored = InstanceLifecycleRegistry()
        restored.restore(registry.serialize(), savedAtMs = 5_000L)
        assertTrue(restored.aliveEntries().isEmpty())
        val entries = restored.recentEntries().associateBy { it.id }
        assertEquals(5_000L, entries.getValue(alive).stoppedAtMs)
        assertEquals(2_500L, entries.getValue(done).stoppedAtMs)
        val next = restored.start("Composition", "Île", "OverlayIsland", 6_000L)
        assertTrue(next > done)
    }
}
