package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class EdgeStripStyleTest {
    @Test
    fun defaultsKeepCurrentStyle() {
        val settings = EdgeGestureSettings.Default
        assertEquals(EdgeStripStyle.Current, settings.stripStyle)
        assertEquals(EdgeStripAccent.Default, settings.stripAccent)
        assertEquals(27f, settings.stripOpacityPercent)
    }

    @Test
    fun jsonRoundTrip() {
        val settings = EdgeGestureSettings.Default.copy(
            stripStyle = EdgeStripStyle.Chevrons,
            stripOpacityPercent = 55f,
            stripAccent = EdgeStripAccent.Cyan
        )
        val restored = EdgeGestureSettings.fromJson(
            JSONObject(settings.toJson().toString())
        )
        assertEquals(settings.stripStyle, restored.stripStyle)
        assertEquals(settings.stripOpacityPercent, restored.stripOpacityPercent)
        assertEquals(settings.stripAccent, restored.stripAccent)
    }
}
