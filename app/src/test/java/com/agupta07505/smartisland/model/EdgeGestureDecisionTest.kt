package com.agupta07505.smartisland.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * DEMANDE-022 : la bulle d'aperçu et le déclenchement réel partagent
 * [EdgeGestureDecision] ; ces tests verrouillent les cas limites où
 * un aperçu approximatif mentirait (directionnel contre
 * vers-l'intérieur, glissement long, replis du maintien), plus
 * l'annulation sur la zone et le mode d'affichage.
 * Zone de référence : bord gauche, seuil 56, long 140 (unités px).
 */
class EdgeGestureDecisionTest {

    private val threshold = 56f
    private val longThreshold = 140f

    private fun zone(
        swipe: GestureAction = GestureAction.NONE,
        swipeLong: GestureAction = GestureAction.NONE,
        swipeHold: GestureAction = GestureAction.NONE,
        swipeHoldUp: GestureAction = GestureAction.NONE,
        swipeUp: GestureAction = GestureAction.NONE,
        swipeDown: GestureAction = GestureAction.NONE,
        swipeRight: GestureAction = GestureAction.NONE
    ): GestureZone = GestureZone(
        edge = GestureEdge.LEFT,
        segment = 1,
        swipe = GestureActionChoice(swipe),
        swipeLong = GestureActionChoice(swipeLong),
        swipeHold = GestureActionChoice(swipeHold),
        swipeHoldUp = GestureActionChoice(swipeHoldUp),
        swipeUp = GestureActionChoice(swipeUp),
        swipeDown = GestureActionChoice(swipeDown),
        swipeRight = GestureActionChoice(swipeRight)
    )

    private fun candidate(
        zone: GestureZone,
        dx: Float,
        dy: Float,
        compound: Set<GestureTrigger> = emptySet()
    ): GestureTrigger? = EdgeGestureDecision.previewCandidate(
        zone, compound, dx, dy, threshold, longThreshold
    )

    private fun armed(
        zone: GestureZone,
        candidate: GestureTrigger?,
        dx: Float,
        dy: Float,
        compound: Set<GestureTrigger> = emptySet()
    ): Boolean = EdgeGestureDecision.isArmed(
        zone, compound, candidate, dx, dy, threshold, longThreshold
    )

    private fun released(
        zone: GestureZone,
        dx: Float,
        dy: Float,
        compound: Set<GestureTrigger> = emptySet()
    ): GestureTrigger? = EdgeGestureDecision.swipeTrigger(
        zone, compound, dx, dy, threshold, longThreshold, released = true
    )

    @Test
    fun inwardSwipeApproachThenArmedThenLong() {
        val zone = zone(
            swipe = GestureAction.BACK,
            swipeLong = GestureAction.HOME
        )
        // En approche, avant le seuil : candidat glisser, non armé.
        assertEquals(GestureTrigger.SWIPE, candidate(zone, 30f, 0f))
        assertFalse(armed(zone, GestureTrigger.SWIPE, 30f, 0f))
        // Seuil franchi : armé, le relâchement déclenche le glisser.
        assertEquals(GestureTrigger.SWIPE, candidate(zone, 80f, 0f))
        assertTrue(armed(zone, GestureTrigger.SWIPE, 80f, 0f))
        assertEquals(GestureTrigger.SWIPE, released(zone, 80f, 0f))
        // Distance longue : le candidat devient le glissement long.
        assertEquals(GestureTrigger.SWIPE_LONG, candidate(zone, 160f, 0f))
        assertTrue(armed(zone, GestureTrigger.SWIPE_LONG, 160f, 0f))
        assertEquals(GestureTrigger.SWIPE_LONG, released(zone, 160f, 0f))
    }

    @Test
    fun onlyLongSwipeIsApproachUntilLongDistance() {
        val zone = zone(swipeLong = GestureAction.HOME)
        assertEquals(GestureTrigger.SWIPE_LONG, candidate(zone, 30f, 0f))
        // Entre seuil et distance longue : affiché mais non armé,
        // relâcher ne déclenche rien.
        assertEquals(GestureTrigger.SWIPE_LONG, candidate(zone, 90f, 0f))
        assertFalse(armed(zone, GestureTrigger.SWIPE_LONG, 90f, 0f))
        assertNull(released(zone, 90f, 0f))
        assertTrue(armed(zone, GestureTrigger.SWIPE_LONG, 150f, 0f))
    }

    @Test
    fun directionalAlongEdgeWinsOverSwipe() {
        val zone = zone(
            swipe = GestureAction.BACK,
            swipeUp = GestureAction.FLASHLIGHT
        )
        assertEquals(GestureTrigger.SWIPE_UP, candidate(zone, 10f, -40f))
        assertEquals(GestureTrigger.SWIPE_UP, candidate(zone, 10f, -80f))
        assertTrue(armed(zone, GestureTrigger.SWIPE_UP, 10f, -80f))
        assertEquals(GestureTrigger.SWIPE_UP, released(zone, 10f, -80f))
    }

    @Test
    fun diagonalMostlyInwardWithDirectionalAlongStillDirectional() {
        // dx=40, dy=50 : plutôt vers l'intérieur (40 > 50*0,6) mais
        // la direction dominante est le bas ; la décision historique
        // donne le directionnel bas dès le seuil, l'aperçu aussi.
        val zone = zone(
            swipe = GestureAction.BACK,
            swipeDown = GestureAction.FLASHLIGHT
        )
        assertEquals(GestureTrigger.SWIPE_DOWN, candidate(zone, 40f, 50f))
        assertEquals(GestureTrigger.SWIPE_DOWN, candidate(zone, 80f, 100f))
        assertEquals(GestureTrigger.SWIPE_DOWN, released(zone, 80f, 100f))
        // Sans directionnel bas, le même diagonal donne le glisser.
        val noDirectional = zone(swipe = GestureAction.BACK)
        assertEquals(GestureTrigger.SWIPE, candidate(noDirectional, 40f, 50f))
        assertEquals(GestureTrigger.SWIPE, released(noDirectional, 80f, 100f))
    }

    @Test
    fun inwardDirectionalWinsOverPlainSwipe() {
        val zone = zone(
            swipe = GestureAction.BACK,
            swipeRight = GestureAction.HOME
        )
        assertEquals(GestureTrigger.SWIPE_RIGHT, candidate(zone, 30f, 0f))
        assertEquals(GestureTrigger.SWIPE_RIGHT, released(zone, 80f, 0f))
    }

    @Test
    fun outwardSwipeIsNoneUnlessLong() {
        val zone = zone(swipe = GestureAction.BACK)
        assertNull(candidate(zone, -40f, 0f))
        assertNull(released(zone, -80f, 0f))
        // Avec un glissement long, continuer vers l'extérieur
        // l'arme au relâchement (dernière branche historique).
        val withLong = zone(
            swipe = GestureAction.BACK,
            swipeLong = GestureAction.HOME
        )
        assertEquals(GestureTrigger.SWIPE_LONG, candidate(withLong, -40f, 0f))
        assertEquals(GestureTrigger.SWIPE_LONG, candidate(withLong, -90f, 0f))
        assertFalse(armed(withLong, GestureTrigger.SWIPE_LONG, -90f, 0f))
        assertEquals(GestureTrigger.SWIPE_LONG, released(withLong, -160f, 0f))
    }

    @Test
    fun holdCandidateAndDirectionalFallback() {
        // Maintien générique seul : candidat maintien, jamais armé
        // par la position (il s'arme à la fin de sa durée).
        val generic = zone(swipeHold = GestureAction.SCREENSHOT)
        assertEquals(GestureTrigger.SWIPE_HOLD, candidate(generic, 30f, 0f))
        assertEquals(GestureTrigger.SWIPE_HOLD, candidate(generic, 90f, 0f))
        assertFalse(armed(generic, GestureTrigger.SWIPE_HOLD, 90f, 0f))
        assertNull(released(generic, 90f, 0f))
        // Maintien directionnel haut configuré : il gagne vers le
        // haut, repli générique dans les autres directions.
        val directional = zone(
            swipeHold = GestureAction.SCREENSHOT,
            swipeHoldUp = GestureAction.FLASHLIGHT
        )
        assertEquals(
            GestureTrigger.SWIPE_HOLD_UP,
            EdgeGestureDecision.holdTrigger(
                directional, emptySet(), 60f, -80f
            )
        )
        assertEquals(
            GestureTrigger.SWIPE_HOLD,
            EdgeGestureDecision.holdTrigger(
                directional, emptySet(), 60f, 80f
            )
        )
        // Glisser + maintien : en mouvement le candidat est le
        // glisser (relâcher le déclenche), le maintien prend le
        // relais à l'arrêt côté vue.
        val both = zone(
            swipe = GestureAction.BACK,
            swipeHold = GestureAction.SCREENSHOT
        )
        assertEquals(GestureTrigger.SWIPE, candidate(both, 90f, 0f))
        assertEquals(GestureTrigger.SWIPE, released(both, 90f, 0f))
    }

    @Test
    fun movingDecisionUnchangedWhenPreviewOff() {
        // Aperçu désactivé : déclenchement dès la détection, sauf
        // attente du glissement long ou du maintien.
        val zone = zone(
            swipe = GestureAction.BACK,
            swipeLong = GestureAction.HOME
        )
        assertNull(
            EdgeGestureDecision.swipeTrigger(
                zone, emptySet(), 80f, 0f, threshold, longThreshold,
                released = false
            )
        )
        assertEquals(
            GestureTrigger.SWIPE_LONG,
            EdgeGestureDecision.swipeTrigger(
                zone, emptySet(), 160f, 0f, threshold, longThreshold,
                released = false
            )
        )
        val withHold = zone(
            swipe = GestureAction.BACK,
            swipeHold = GestureAction.SCREENSHOT
        )
        assertNull(
            EdgeGestureDecision.swipeTrigger(
                withHold, emptySet(), 90f, 0f, threshold, longThreshold,
                released = false
            )
        )
        val plain = zone(swipe = GestureAction.BACK)
        assertEquals(
            GestureTrigger.SWIPE,
            EdgeGestureDecision.swipeTrigger(
                plain, emptySet(), 80f, 0f, threshold, longThreshold,
                released = false
            )
        )
    }

    @Test
    fun compoundOnlyTriggerIsCandidate() {
        val zone = zone()
        val compound = setOf(GestureTrigger.SWIPE)
        assertEquals(
            GestureTrigger.SWIPE, candidate(zone, 30f, 0f, compound)
        )
        assertEquals(
            GestureTrigger.SWIPE, released(zone, 80f, 0f, compound)
        )
        assertNull(candidate(zone, 30f, 0f))
    }

    @Test
    fun cancelOnReleaseInsideZoneOnlyAfterRealSwipe() {
        val slop = 14f
        // Retour sur la zone après un vrai glissé : annulation.
        assertTrue(
            EdgeGestureDecision.cancelOnReleaseInsideZone(
                insideZone = true, maxDistancePx = 90f, touchSlopPx = slop
            )
        )
        // Tap sans glissé relâché sur la zone : inchangé.
        assertFalse(
            EdgeGestureDecision.cancelOnReleaseInsideZone(
                insideZone = true, maxDistancePx = 6f, touchSlopPx = slop
            )
        )
        // Relâchement hors zone : jamais d'annulation par cette voie.
        assertFalse(
            EdgeGestureDecision.cancelOnReleaseInsideZone(
                insideZone = false, maxDistancePx = 90f, touchSlopPx = slop
            )
        )
        assertTrue(
            EdgeGestureDecision.releaseInsideZone(9f, 100f, 18, 300)
        )
        assertFalse(
            EdgeGestureDecision.releaseInsideZone(19f, 100f, 18, 300)
        )
        assertFalse(
            EdgeGestureDecision.releaseInsideZone(9f, 301f, 18, 300)
        )
    }

    @Test
    fun previewDisplayParsingAndSettingsRoundTrip() {
        assertEquals(
            GesturePreviewDisplay.ICON,
            GesturePreviewDisplay.fromName("ICON")
        )
        assertEquals(
            GesturePreviewDisplay.TEXT,
            GesturePreviewDisplay.fromName("TEXT")
        )
        assertEquals(
            GesturePreviewDisplay.ICON_TEXT,
            GesturePreviewDisplay.fromName("inconnu")
        )
        assertEquals(
            GesturePreviewDisplay.ICON_TEXT,
            GesturePreviewDisplay.fromName(null)
        )
        // Ancienne sauvegarde sans les champs : défauts, désactivé.
        val old = EdgeGestureSettings.fromJson(JSONObject("{}"))
        assertFalse(old.previewEnabled)
        assertEquals(GesturePreviewDisplay.ICON_TEXT, old.previewDisplay)
        // Aller-retour export/import.
        val settings = EdgeGestureSettings(
            previewEnabled = true,
            previewDisplay = GesturePreviewDisplay.TEXT
        )
        val restored = EdgeGestureSettings.fromJson(settings.toJson())
        assertTrue(restored.previewEnabled)
        assertEquals(GesturePreviewDisplay.TEXT, restored.previewDisplay)
    }
}
