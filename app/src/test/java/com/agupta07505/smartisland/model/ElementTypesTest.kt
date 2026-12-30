package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementTypesTest {
    @Test
    fun legacyBarMigratesToFreeElementBarModeWithoutLosingSettings() {
        val restored = FloatingElement.fromJson(
            JSONObject(
                """{"id":"bar-1","type":"FloatingBar","name":"Musique",
                "enabled":true,"widthDp":180,"heightDp":60,
                "xPercent":25,"yPercent":75,"autoHideEdge":true}"""
            )
        )
        assertEquals(ElementType.FloatingButton, restored?.type)
        assertEquals(ElementDisplayMode.Bar, restored?.displayMode)
        assertEquals("Musique", restored?.name)
        assertEquals(180f, restored?.widthDp)
        assertEquals(25f, restored?.xPercent)
        assertTrue(restored?.autoHideEdge == true)
    }

    @Test
    fun legacyArcAndDockMigrateToEdgeHandleModes() {
        val arc = FloatingElement.fromJson(
            JSONObject("""{"type":"ArcMenu","edge":"Left"}""")
        )
        val dock = FloatingElement.fromJson(
            JSONObject("""{"type":"Dock","edge":"Right","heightDp":144}""")
        )
        assertEquals(ElementType.EdgeHandle, arc?.type)
        assertEquals(ElementHandleMode.Arc, arc?.handleMode)
        assertEquals(ElementEdge.Left, arc?.edge)
        assertEquals(ElementType.EdgeHandle, dock?.type)
        assertEquals(ElementHandleMode.Dock, dock?.handleMode)
        assertEquals(144f, dock?.heightDp)
    }

    @Test
    fun presetsUseMergedFamilies() {
        assertEquals(
            ElementType.FloatingButton,
            FloatingElement.newOfPreset(ElementPreset.Button).type
        )
        assertTrue(FloatingElement.newOfPreset(ElementPreset.Bar).isBar)
        assertTrue(
            FloatingElement.newOfPreset(ElementPreset.EdgeHandle).isHandle
        )
        assertTrue(
            FloatingElement.newOfPreset(ElementPreset.OrbitBubble)
                .isOrbitBubble
        )
    }
}
