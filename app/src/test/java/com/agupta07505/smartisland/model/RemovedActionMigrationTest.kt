package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Retrait de la traduction (moteur abandonné) : les anciens
 * réglages qui référencent l'action ou le panneau retirés ne
 * doivent jamais crasher ; repli sûr « Aucune », reste conservé.
 */
class RemovedActionMigrationTest {

    @Test
    fun ancienneActionTraductionDevientAucuneSansFantome() {
        val choice = GestureActionChoice.fromJson(
            JSONObject()
                .put("action", "TRANSLATE_SCREEN_TEXT")
                .put("target", "quelque-chose")
                .put("label", "Traduire l'écran")
        )
        assertEquals(GestureAction.NONE, choice.action)
        assertEquals("", choice.target)
        assertEquals("", choice.label)
    }

    @Test
    fun actionConnueConservee() {
        val choice = GestureActionChoice.fromJson(
            JSONObject()
                .put("action", "COPY_SCREEN_TEXT")
                .put("label", "Copier")
        )
        assertEquals(GestureAction.COPY_SCREEN_TEXT, choice.action)
        assertEquals("Copier", choice.label)
    }

    @Test
    fun etapeMacroRetireeLeResteConserve() {
        val macro = OcelysMacro.fromJson(
            JSONObject()
                .put("id", "m1")
                .put("name", "Test")
                .put(
                    "steps",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "choice",
                                JSONObject().put(
                                    "action", "TRANSLATE_SCREEN_TEXT"
                                )
                            )
                        )
                        .put(
                            JSONObject().put(
                                "choice",
                                JSONObject().put(
                                    "action", "COPY_SCREEN_TEXT"
                                )
                            )
                        )
                )
        )
        assertEquals(1, macro?.steps?.size)
        assertEquals(
            GestureAction.COPY_SCREEN_TEXT,
            macro?.steps?.first()?.choice?.action
        )
    }

    @Test
    fun ancienJsonOutilsTolereEtReexportPropre() {
        val settings = ToolsSettings.fromJson(
            JSONObject()
                .put("translateScreenEnabled", true)
                .put("translateEnToFr", false)
                .put("copyScreenTextEnabled", true)
                .put("ocrEnabled", true)
                .put(
                    "panelOpacityPercent",
                    JSONObject()
                        .put("ScreenTranslate", 70.0)
                        .put("ScreenTextCopy", 80.0)
                )
                .put(
                    "hapticActionPatterns",
                    JSONObject().put("TRANSLATE_SCREEN_TEXT", "Classic")
                )
                .put(
                    "actionIconChoices",
                    JSONObject().put(
                        "TRANSLATE_SCREEN_TEXT", "vector:Translate"
                    )
                )
        )
        assertTrue(settings.copyScreenTextEnabled)
        assertTrue(settings.ocrEnabled)
        assertFalse("ScreenTranslate" in settings.panelOpacityPercent)
        assertEquals(80f, settings.panelOpacityPercent["ScreenTextCopy"])
        assertTrue(settings.hapticActionPatterns.isEmpty())
        assertTrue(settings.actionIconChoices.isEmpty())
        val exported = settings.toJson().toString()
        assertFalse("translateScreenEnabled" in exported)
        assertFalse("translateEnToFr" in exported)
        assertFalse("TRANSLATE_SCREEN_TEXT" in exported)
    }
}
