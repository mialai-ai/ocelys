package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #13 : filtre d'écran (« encore moins lumineux »). Verrouille les
 * garde-fous : désactivé par défaut, voile jamais affiché sans
 * opt-in, intensité plafonnée (jamais d'écran noir illisible),
 * lecture JSON tolérante et bornée.
 */
class ScreenFilterTest {

    @Test
    fun disabledByDefault() {
        val filter = ScreenFilterSettings.Default
        assertFalse(filter.enabled)
        assertFalse(filter.active)
        assertFalse(filter.showing)
        assertEquals(ScreenFilterTint.Black, filter.tint)
    }

    @Test
    fun veilNeedsOptInAndActive() {
        assertFalse(ScreenFilterSettings(enabled = false, active = true).showing)
        assertFalse(ScreenFilterSettings(enabled = true, active = false).showing)
        assertTrue(ScreenFilterSettings(enabled = true, active = true).showing)
    }

    @Test
    fun intensityIsCapped() {
        // Même une valeur aberrante importée ne peut pas noircir
        // l'écran au-delà du plafond lisible.
        val over = ScreenFilterSettings(intensityPercent = 500f)
        assertEquals(
            (ScreenFilterSettings.MAX_INTENSITY_PERCENT * 255f / 100f).toInt(),
            over.alpha()
        )
        val under = ScreenFilterSettings(intensityPercent = -50f)
        assertEquals(
            (ScreenFilterSettings.MIN_INTENSITY_PERCENT * 255f / 100f).toInt(),
            under.alpha()
        )
        val nan = ScreenFilterSettings(intensityPercent = Float.NaN)
        assertEquals(
            (ScreenFilterSettings.DEFAULT_INTENSITY_PERCENT * 255f / 100f).toInt(),
            nan.alpha()
        )
    }

    @Test
    fun argbCarriesTintAndAlpha() {
        val amber = ScreenFilterSettings(
            intensityPercent = 40f, tint = ScreenFilterTint.Amber
        )
        val argb = amber.argb()
        assertEquals(amber.alpha(), argb ushr 24)
        assertEquals(255, (argb shr 16) and 0xFF)
        assertEquals(140, (argb shr 8) and 0xFF)
        assertEquals(0, argb and 0xFF)
    }

    @Test
    fun jsonRoundTripAndTolerantRead() {
        val original = ScreenFilterSettings(
            enabled = true, active = true,
            intensityPercent = 55f, tint = ScreenFilterTint.NightRed
        )
        assertEquals(original, ScreenFilterSettings.fromJson(original.toJson()))
        // Ancienne sauvegarde sans la clé, JSON vide, teinte inconnue,
        // intensité hors bornes : repli sûr, jamais d'activation.
        assertEquals(
            ScreenFilterSettings.Default,
            ScreenFilterSettings.fromJson(null)
        )
        val weird = ScreenFilterSettings.fromJson(
            JSONObject(
                """{"enabled":"oui","active":1,"intensityPercent":999,"tint":"Rose"}"""
            )
        )
        assertFalse(weird.enabled)
        assertFalse(weird.active)
        assertFalse(weird.showing)
        assertEquals(
            ScreenFilterSettings.MAX_INTENSITY_PERCENT, weird.intensityPercent
        )
        assertEquals(ScreenFilterTint.Black, weird.tint)
    }

    @Test
    fun toolsJsonKeepsFilterAndDefaultsOff() {
        val tools = ToolsSettings(
            screenFilter = ScreenFilterSettings(enabled = true, active = true)
        )
        assertEquals(
            tools.screenFilter,
            ToolsSettings.fromJson(tools.toJson()).screenFilter
        )
        // Sauvegarde d'avant #13 : filtre absent = désactivé.
        assertFalse(
            ToolsSettings.fromJson(JSONObject("{}")).screenFilter.enabled
        )
    }
}
