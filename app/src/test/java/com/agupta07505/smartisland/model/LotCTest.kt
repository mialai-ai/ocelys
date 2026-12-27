package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lot C : #53 site web (validation, import), #19 décisions
 * d'aperçu éléments/deux doigts, #20 mémo, #32 OCR tableaux.
 * Logique pure seulement, aucun Android.
 */
class LotCTest {

    // ---------- #53 WebsiteUrl ----------

    @Test
    fun websiteNormalizesBareHostToHttps() {
        assertEquals(
            "https://exemple.fr/page?x=1#haut",
            WebsiteUrl.normalize("exemple.fr/page?x=1#haut")
        )
        assertEquals(
            "https://exemple.fr",
            WebsiteUrl.normalize("  HTTPS://Exemple.FR  ")
        )
        assertEquals(
            "http://exemple.fr:8080/a",
            WebsiteUrl.normalize("http://exemple.fr:8080/a")
        )
        assertEquals(
            "https://exemple.fr:8443",
            WebsiteUrl.normalize("exemple.fr:8443")
        )
        assertEquals("exemple.fr", WebsiteUrl.hostOf("exemple.fr/page"))
    }

    @Test
    fun websiteRejectsForeignSchemesAndCredentials() {
        assertNull(WebsiteUrl.normalize("javascript:alert(1)"))
        assertNull(WebsiteUrl.normalize("intent://exemple.fr#Intent;end"))
        assertNull(WebsiteUrl.normalize("file:///etc/passwd"))
        assertNull(WebsiteUrl.normalize("data:text/html,bonjour"))
        assertNull(WebsiteUrl.normalize("https://banque.fr@piege.fr/"))
        assertNull(WebsiteUrl.normalize("https://user:secret@exemple.fr/"))
        assertNull(WebsiteUrl.normalize("exemple .fr"))
        assertNull(WebsiteUrl.normalize(""))
        assertNull(WebsiteUrl.normalize("https://"))
        assertNull(WebsiteUrl.normalize("intranet"))
        assertNull(WebsiteUrl.normalize("https://exemple"))
        assertNull(WebsiteUrl.normalize("https://exemple.fr:99999"))
        assertNull(WebsiteUrl.normalize("https://-exemple.fr"))
    }

    @Test
    fun websiteAcceptsLocalhostAndIp() {
        assertEquals(
            "http://localhost:8080",
            WebsiteUrl.normalize("http://localhost:8080")
        )
        assertEquals(
            "http://192.168.1.1/admin",
            WebsiteUrl.normalize("192.168.1.1/admin")
                ?.replace("https://", "http://")
        )
        assertNull(WebsiteUrl.normalize("999.168.1.1"))
    }

    @Test
    fun websiteChoiceImportRevalidates() {
        val good = GestureActionChoice.fromJson(
            JSONObject(
                """{"action":"OPEN_WEBSITE","target":"exemple.fr"}"""
            )
        )
        assertEquals(GestureAction.OPEN_WEBSITE, good.action)
        assertEquals("https://exemple.fr", good.target)
        assertEquals("exemple.fr", good.label)
        val bad = GestureActionChoice.fromJson(
            JSONObject(
                """{"action":"OPEN_WEBSITE","target":"javascript:x"}"""
            )
        )
        assertEquals(GestureAction.NONE, bad.action)
        assertEquals("", bad.target)
    }

    @Test
    fun websiteAndMemoInCatalog() {
        assertTrue(
            ActionCatalog.entries.any {
                it.gestureAction == GestureAction.OPEN_WEBSITE &&
                    it.category == ActionCategory.Open
            }
        )
        assertTrue(
            ActionCatalog.entries.any {
                it.gestureAction == GestureAction.GESTURE_MEMO_PANEL
            }
        )
        // Jamais depuis une règle automatique.
        assertFalse(
            VisualAutomationPolicy.isAllowed(GestureAction.OPEN_WEBSITE)
        )
        assertFalse(
            VisualAutomationPolicy.isAllowed(
                GestureAction.GESTURE_MEMO_PANEL
            )
        )
    }

    // ---------- #19 décisions d'aperçu ----------

    @Test
    fun elementPreviewCandidateAndArming() {
        val density = 2f
        // Sous le jeu tactile : aucun candidat.
        assertNull(
            GesturePreviewDecision.elementCandidate(
                10f, 0f, density, GestureTrigger.SWIPE_RIGHT,
                hasDirection = true, hasLongSwipe = false
            )
        )
        // Directionnel affiché avant le seuil, armé après.
        assertEquals(
            GestureTrigger.SWIPE_RIGHT,
            GesturePreviewDecision.elementCandidate(
                60f, 0f, density, GestureTrigger.SWIPE_RIGHT,
                hasDirection = true, hasLongSwipe = false
            )
        )
        assertFalse(
            GesturePreviewDecision.elementArmed(
                GestureTrigger.SWIPE_RIGHT, 60f, 0f, density,
                hasLongSwipe = false
            )
        )
        assertTrue(
            GesturePreviewDecision.elementArmed(
                GestureTrigger.SWIPE_RIGHT, 120f, 0f, density,
                hasLongSwipe = false
            )
        )
        // Avec un long configuré, le directionnel se désarme
        // au-delà du seuil long et le long prend le relais.
        assertFalse(
            GesturePreviewDecision.elementArmed(
                GestureTrigger.SWIPE_RIGHT, 300f, 0f, density,
                hasLongSwipe = true
            )
        )
        assertEquals(
            GestureTrigger.SWIPE_LONG,
            GesturePreviewDecision.elementCandidate(
                300f, 0f, density, GestureTrigger.SWIPE_RIGHT,
                hasDirection = true, hasLongSwipe = true
            )
        )
        // Aucune action dans cette direction : « Aucune ».
        assertNull(
            GesturePreviewDecision.elementCandidate(
                120f, 0f, density, GestureTrigger.SWIPE_RIGHT,
                hasDirection = false, hasLongSwipe = false
            )
        )
    }

    @Test
    fun elementPreviewCancelOnReleaseInside() {
        assertTrue(
            GesturePreviewDecision.elementCancelOnRelease(
                insideElement = true, maxDistancePx = 100f, density = 2f
            )
        )
        // Tap sans glissé relâché sur l'élément : pas d'annulation.
        assertFalse(
            GesturePreviewDecision.elementCancelOnRelease(
                insideElement = true, maxDistancePx = 10f, density = 2f
            )
        )
        assertFalse(
            GesturePreviewDecision.elementCancelOnRelease(
                insideElement = false, maxDistancePx = 100f, density = 2f
            )
        )
    }

    @Test
    fun twoFingerPreviewCandidateArmingAndCancel() {
        val density = 2f
        // Centre immobile : appui bref candidat.
        assertEquals(
            TwoFingerGesture.Tap,
            GesturePreviewDecision.twoFingerCandidate(
                4f, 4f, maxDistancePx = 6f, density = density
            )
        )
        // Direction affichée avant le seuil, armée après.
        assertEquals(
            TwoFingerGesture.SwipeRight,
            GesturePreviewDecision.twoFingerCandidate(
                70f, 0f, maxDistancePx = 70f, density = density
            )
        )
        assertFalse(
            GesturePreviewDecision.twoFingerArmed(
                TwoFingerGesture.SwipeRight, 70f, 0f, density,
                tapStillPossible = false
            )
        )
        assertTrue(
            GesturePreviewDecision.twoFingerArmed(
                TwoFingerGesture.SwipeRight, 120f, 0f, density,
                tapStillPossible = false
            )
        )
        // Retour au départ après un vrai glissé : annulation.
        assertNull(
            GesturePreviewDecision.twoFingerCandidate(
                6f, 0f, maxDistancePx = 140f, density = density
            )
        )
    }

    @Test
    fun previewAndMemoDefaultsOffAndRoundTrip() {
        assertFalse(ElementsSettings.Default.previewEnabled)
        assertFalse(ToolsSettings.Default.twoFingerPreviewEnabled)
        assertFalse(ToolsSettings.Default.gestureMemoPanelEnabled)
        val elements = ElementsSettings.fromJson(
            ElementsSettings(previewEnabled = true).toJson()
        )
        assertTrue(elements.previewEnabled)
        val tools = ToolsSettings.fromJson(
            ToolsSettings(
                twoFingerPreviewEnabled = true,
                gestureMemoPanelEnabled = true
            ).toBackupJson()
        )
        assertTrue(tools.twoFingerPreviewEnabled)
        assertTrue(tools.gestureMemoPanelEnabled)
        // Ancienne sauvegarde sans les clés : désactivés.
        val old = ToolsSettings.fromJson(JSONObject("{}"))
        assertFalse(old.twoFingerPreviewEnabled)
        assertFalse(old.gestureMemoPanelEnabled)
        assertFalse(
            ElementsSettings.fromJson(JSONObject("{}")).previewEnabled
        )
    }

    // ---------- #20 mémo ----------

    @Test
    fun memoListsConfiguredGesturesOnly() {
        val edge = EdgeGestureSettings.Default.copy(
            enabled = true,
            zones = EdgeGestureSettings.defaultZones().map { zone ->
                if (zone.edge == GestureEdge.LEFT && zone.segment == 1) {
                    zone.copy(
                        swipe = GestureActionChoice(
                            GestureAction.OPEN_WEBSITE,
                            "https://exemple.fr", "exemple.fr"
                        )
                    )
                } else {
                    zone.copy(swipe = GestureActionChoice())
                }
            }
        )
        val element = FloatingElement(
            name = "Bouton test", enabled = true,
            tap = GestureActionChoice(GestureAction.FLASHLIGHT),
            menuEntries = listOf(
                ElementMenuEntry(
                    label = "Site",
                    choice = GestureActionChoice(
                        GestureAction.OPEN_WEBSITE,
                        "https://exemple.fr", "exemple.fr"
                    )
                )
            )
        )
        val tools = ToolsSettings(
            twoFingerEnabled = false,
            twoFingerGlobalActions = mapOf(
                TwoFingerGesture.SwipeUp.name to
                    GestureActionChoice(GestureAction.NOTIFICATIONS)
            ),
            twoFingerSurfaceActions = mapOf(
                "edge:LEFT:1" to mapOf(
                    TwoFingerGesture.SwipeUp.name to
                        GestureActionChoice()
                )
            )
        )
        val memo = GestureMemoBuilder.build(
            edge,
            ElementsSettings(enabled = true, elements = listOf(element)),
            tools
        )
        val edgeEntries = memo.entriesOf(GestureMemoSection.EdgeZones)
        assertEquals(1, edgeEntries.size)
        assertEquals(
            GestureAction.OPEN_WEBSITE, edgeEntries[0].choice.action
        )
        assertTrue(edgeEntries[0].active)
        val elementEntries =
            memo.entriesOf(GestureMemoSection.Elements)
        assertEquals(2, elementEntries.size)
        assertEquals("Bouton test", elementEntries[0].source)
        val twoFinger = memo.entriesOf(GestureMemoSection.TwoFinger)
        assertEquals(2, twoFinger.size)
        // Famille désactivée : lignes présentes mais inactives,
        // exception « Aucune » visible comme telle.
        assertTrue(twoFinger.none { it.active })
        assertEquals(
            GestureAction.NONE, twoFinger[1].choice.action
        )
        assertFalse(memo.truncated)
    }

    @Test
    fun memoEmptyWhenNothingConfigured() {
        val memo = GestureMemoBuilder.build(
            EdgeGestureSettings.Default.copy(
                zones = EdgeGestureSettings.defaultZones().map {
                    it.copy(swipe = GestureActionChoice())
                }
            ),
            ElementsSettings.Default,
            ToolsSettings.Default
        )
        assertTrue(memo.entries.isEmpty())
    }

    // ---------- #32 OCR tableaux ----------

    private fun word(
        text: String, left: Int, top: Int, width: Int = 60
    ): OcrWord = OcrWord(text, left, top, left + width, top + 24, 90f)

    @Test
    fun ocrTableRebuildsRowsAndColumns() {
        val words = listOf(
            word("Nom", 0, 0), word("Prix", 300, 0),
            word("Pain", 0, 50), word("1,20", 300, 50),
            word("Lait", 0, 100), word("0,95", 300, 100)
        )
        val result = OcrTableText.reconstruct(
            words, "Nom Prix Pain 1,20 Lait 0,95"
        )
        assertEquals(
            "Nom | Prix\nPain | 1,20\nLait | 0,95",
            result
        )
    }

    @Test
    fun ocrNormalTextFallsBackUnchanged() {
        // Paragraphe : espaces normaux, aucun écart de colonne.
        val words = listOf(
            word("Bonjour", 0, 0, 90), word("le", 100, 0, 30),
            word("monde", 140, 0, 70),
            word("ceci", 0, 40, 50), word("est", 60, 40, 40),
            word("un", 110, 40, 30), word("texte", 150, 40, 60)
        )
        val raw = "Bonjour le monde\nceci est un texte"
        assertEquals(raw, OcrTableText.reconstruct(words, raw))
        // Trop peu de mots : repli.
        assertEquals(
            raw,
            OcrTableText.reconstruct(words.take(3), raw)
        )
        // Aucun mot : repli, jamais de texte inventé.
        assertEquals(raw, OcrTableText.reconstruct(emptyList(), raw))
        assertNull(OcrTableText.reconstruct(emptyList(), null))
    }

    @Test
    fun ocrTableKeepsMultiWordCellsTogether() {
        val words = listOf(
            word("Plat", 0, 0), word("du", 70, 0, 30),
            word("jour", 110, 0, 50), word("12", 400, 0, 30),
            word("Salade", 0, 50, 80), word("verte", 90, 50, 60),
            word("8", 400, 50, 20)
        )
        val result = OcrTableText.reconstruct(
            words, "Plat du jour 12 Salade verte 8"
        )
        assertEquals("Plat du jour | 12\nSalade verte | 8", result)
    }
}
