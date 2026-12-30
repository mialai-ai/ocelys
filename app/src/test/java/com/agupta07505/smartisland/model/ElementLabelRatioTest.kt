package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ElementLabelRatioTest {
    @Test
    fun iconOnlyEntryKeepsTextAndPackIconAcrossJson() {
        val entry = ElementMenuEntry(
            label = "Torche du soir",
            iconOnlyLabel = true,
            labelIcon = ElementIcon.Flashlight,
            labelIconPackPackage = "com.example.icons",
            labelIconDrawableName = "torch_evening",
            children = listOf(
                ElementMenuEntry(
                    label = "Volume",
                    iconOnlyLabel = true,
                    labelIcon = ElementIcon.Volume
                )
            )
        )
        val restored = ElementMenuEntry.fromJson(
            JSONObject(entry.toJson().toString())
        )
        assertEquals("Torche du soir", restored?.label)
        assertTrue(restored?.iconOnlyLabel == true)
        assertEquals(ElementIcon.Flashlight, restored?.labelIcon)
        assertEquals("com.example.icons", restored?.labelIconPackPackage)
        assertEquals("torch_evening", restored?.labelIconDrawableName)
        assertTrue(restored?.children?.single()?.iconOnlyLabel == true)
        assertEquals(
            ElementIcon.Volume,
            restored?.children?.single()?.labelIcon
        )
    }

    @Test
    fun legacyEntryStaysTextLabel() {
        val restored = ElementMenuEntry.fromJson(
            JSONObject("""{"label":"Ancienne entrée"}""")
        )
        assertEquals("Ancienne entrée", restored?.label)
        assertFalse(restored?.iconOnlyLabel ?: true)
        assertEquals(ElementIcon.Bolt, restored?.labelIcon)
    }

    @Test
    fun linkedDimensionsKeepRatioFromEitherSlider() {
        val linked = FloatingElement(widthDp = 132f, heightDp = 88f)
            .withAspectRatioLocked(true)
        assertEquals(1.5f, linked.effectiveAspectRatio, 0.0001f)

        val wider = linked.withWidthDp(180f)
        assertEquals(180f, wider.widthDp, 0.0001f)
        assertEquals(120f, wider.heightDp, 0.0001f)

        val shorter = linked.withHeightDp(60f)
        assertEquals(90f, shorter.widthDp, 0.0001f)
        assertEquals(60f, shorter.heightDp, 0.0001f)
    }

    @Test
    fun linkedDimensionsStayBoundedWithoutBreakingRatio() {
        val linked = FloatingElement(widthDp = 160f, heightDp = 40f)
            .withAspectRatioLocked(true)
        val huge = linked.withWidthDp(320f)
        assertEquals(320f, huge.widthDp, 0.0001f)
        assertEquals(80f, huge.heightDp, 0.0001f)

        val tiny = linked.withHeightDp(20f)
        assertEquals(80f, tiny.widthDp, 0.0001f)
        assertEquals(20f, tiny.heightDp, 0.0001f)

        val tall = FloatingElement(widthDp = 40f, heightDp = 160f)
            .withAspectRatioLocked(true)
            .withHeightDp(320f)
        assertEquals(80f, tall.widthDp, 0.0001f)
        assertEquals(320f, tall.heightDp, 0.0001f)
    }

    @Test
    fun uncheckingMakesDimensionsIndependentAndJsonKeepsLock() {
        val linked = FloatingElement(widthDp = 132f, heightDp = 88f)
            .withAspectRatioLocked(true)
        val restored = FloatingElement.fromJson(
            JSONObject(linked.toJson().toString())
        )
        assertTrue(restored?.lockAspectRatio == true)
        assertEquals(1.5f, restored?.effectiveAspectRatio ?: 0f, 0.0001f)

        val independent = linked.withAspectRatioLocked(false)
            .withWidthDp(200f)
        assertFalse(independent.lockAspectRatio)
        assertEquals(200f, independent.widthDp, 0.0001f)
        assertEquals(88f, independent.heightDp, 0.0001f)
    }

    @Test
    fun legacyElementHasIndependentDimensions() {
        val restored = FloatingElement.fromJson(
            JSONObject("""{"widthDp":132,"heightDp":88}""")
        )
        assertFalse(restored?.lockAspectRatio ?: true)
        assertEquals(132f, restored?.widthDp)
        assertEquals(88f, restored?.heightDp)
    }
}
