/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-022 (aperçu et exploration des gestes) : décision pure et
 * partagée des gestes de bord. La même fonction décide ce que la
 * bulle d'aperçu affiche pendant le geste et ce qui se déclenche
 * réellement (dès la détection quand l'aperçu est désactivé, au
 * relâchement quand il est activé) : l'aperçu ne peut donc pas
 * mentir dans les cas limites — directionnel contre vers-l'intérieur,
 * glissement long (distance), replis du maintien directionnel et
 * générique. Aucun état, aucun Android : testable unitairement.
 */

package com.agupta07505.smartisland.model

import kotlin.math.abs
import kotlin.math.hypot

object EdgeGestureDecision {

    /** Vrai si ce déclencheur doit être reconnu : action directe ou
     *  étape d'un geste composé (idée 33). */
    fun has(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>,
        trigger: GestureTrigger
    ): Boolean =
        zone.choiceFor(trigger).action != GestureAction.NONE ||
            trigger in compoundTriggers

    fun hasAnyHold(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>
    ): Boolean =
        has(zone, compoundTriggers, GestureTrigger.SWIPE_HOLD) ||
            has(zone, compoundTriggers, GestureTrigger.SWIPE_HOLD_LEFT) ||
            has(zone, compoundTriggers, GestureTrigger.SWIPE_HOLD_RIGHT) ||
            has(zone, compoundTriggers, GestureTrigger.SWIPE_HOLD_UP) ||
            has(zone, compoundTriggers, GestureTrigger.SWIPE_HOLD_DOWN)

    /**
     * Déclencheur de maintien (glissé + temps) pour ce déplacement :
     * la variante directionnelle si elle est configurée, sinon le
     * maintien générique (repli historique).
     */
    fun holdTrigger(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>,
        dx: Float,
        dy: Float
    ): GestureTrigger {
        val directional = when {
            abs(dx) >= abs(dy) && dx >= 0 -> GestureTrigger.SWIPE_HOLD_RIGHT
            abs(dx) >= abs(dy) -> GestureTrigger.SWIPE_HOLD_LEFT
            dy >= 0 -> GestureTrigger.SWIPE_HOLD_DOWN
            else -> GestureTrigger.SWIPE_HOLD_UP
        }
        return if (has(zone, compoundTriggers, directional)) directional
        else GestureTrigger.SWIPE_HOLD
    }

    fun directionOf(dx: Float, dy: Float): GestureTrigger =
        if (abs(dx) >= abs(dy)) {
            if (dx >= 0) GestureTrigger.SWIPE_RIGHT else GestureTrigger.SWIPE_LEFT
        } else {
            if (dy >= 0) GestureTrigger.SWIPE_DOWN else GestureTrigger.SWIPE_UP
        }

    fun inwardTrigger(edge: GestureEdge): GestureTrigger = when (edge) {
        GestureEdge.LEFT -> GestureTrigger.SWIPE_RIGHT
        GestureEdge.RIGHT -> GestureTrigger.SWIPE_LEFT
        GestureEdge.BOTTOM -> GestureTrigger.SWIPE_UP
        GestureEdge.TOP -> GestureTrigger.SWIPE_DOWN
    }

    fun inwardDistance(edge: GestureEdge, dx: Float, dy: Float): Float =
        when (edge) {
            GestureEdge.LEFT -> dx
            GestureEdge.RIGHT -> -dx
            GestureEdge.BOTTOM -> -dy
            GestureEdge.TOP -> dy
        }

    fun alongDistance(edge: GestureEdge, dx: Float, dy: Float): Float =
        when (edge) {
            GestureEdge.LEFT, GestureEdge.RIGHT -> dy
            GestureEdge.BOTTOM, GestureEdge.TOP -> dx
        }

    /**
     * Décision historique des glissés, inchangée : [released] faux
     * pendant le déplacement (déclenchement dès la détection, aperçu
     * désactivé), vrai au relâchement — et, aperçu activé, c'est
     * aussi la décision qui dit si le candidat affiché est armé.
     * Priorités (acquis 0.9.0) : une direction précise non dirigée
     * vers l'intérieur gagne dès la distance normale ; vers
     * l'intérieur, si un glissement long (distance) est assigné, le
     * glisser normal attend le relâchement ; le maintien (temps)
     * attend le maintien ou le relâchement.
     */
    fun swipeTrigger(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>,
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        longThresholdPx: Float,
        released: Boolean
    ): GestureTrigger? {
        val distance = hypot(dx, dy)
        if (distance < thresholdPx) return null
        if (!released && hasAnyHold(zone, compoundTriggers)) return null
        val inward = inwardDistance(zone.edge, dx, dy)
        val along = alongDistance(zone.edge, dx, dy)
        val direction = directionOf(dx, dy)
        val hasLong = has(zone, compoundTriggers, GestureTrigger.SWIPE_LONG)
        val mostlyInward = inward >= thresholdPx && inward > abs(along) * 0.6f
        return when {
            hasLong && mostlyInward && inward >= longThresholdPx ->
                GestureTrigger.SWIPE_LONG
            direction != inwardTrigger(zone.edge) &&
                has(zone, compoundTriggers, direction) -> direction
            mostlyInward && (!hasLong || released) -> when {
                has(zone, compoundTriggers, direction) -> direction
                has(zone, compoundTriggers, GestureTrigger.SWIPE) ->
                    GestureTrigger.SWIPE
                else -> null
            }
            released && hasLong && distance >= longThresholdPx &&
                !has(zone, compoundTriggers, direction) ->
                GestureTrigger.SWIPE_LONG
            else -> null
        }
    }

    /**
     * Candidat à afficher dans la bulle pendant le déplacement, ou
     * null pour « Aucune ». Au-delà du seuil, c'est exactement la
     * décision au relâchement ([swipeTrigger] released) ; si elle ne
     * donne rien parce qu'il faut continuer (glissement long) ou
     * attendre (maintien), le candidat est cette action-là, en état
     * « en approche » non armé. En dessous du seuil, le candidat est
     * celui qu'on obtiendrait en continuant tout droit : mêmes
     * priorités que la décision réelle.
     */
    fun previewCandidate(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>,
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        longThresholdPx: Float
    ): GestureTrigger? {
        val distance = hypot(dx, dy)
        if (distance >= thresholdPx) {
            swipeTrigger(
                zone, compoundTriggers, dx, dy,
                thresholdPx, longThresholdPx, released = true
            )?.let { return it }
            val inward = inwardDistance(zone.edge, dx, dy)
            val along = alongDistance(zone.edge, dx, dy)
            val direction = directionOf(dx, dy)
            val hasLong = has(zone, compoundTriggers, GestureTrigger.SWIPE_LONG)
            val mostlyInward =
                inward >= thresholdPx && inward > abs(along) * 0.6f
            return when {
                // Continuer vers l'intérieur arme le glissement long.
                hasLong && mostlyInward && inward < longThresholdPx ->
                    GestureTrigger.SWIPE_LONG
                // Continuer dans cette direction arme le long
                // (dernière branche de la décision au relâchement).
                hasLong && distance < longThresholdPx &&
                    !has(zone, compoundTriggers, direction) ->
                    GestureTrigger.SWIPE_LONG
                // Diagonal surtout vers l'intérieur sans directionnel
                // configuré : le glisser est le candidat en approche
                // (non armé tant que l'intérieur n'a pas franchi le
                // seuil), comme en dessous du seuil.
                inward > 0f && inward > abs(along) * 0.6f &&
                    has(zone, compoundTriggers, GestureTrigger.SWIPE) ->
                    GestureTrigger.SWIPE
                // S'arrêter arme le maintien.
                hasAnyHold(zone, compoundTriggers) ->
                    holdTrigger(zone, compoundTriggers, dx, dy)
                else -> null
            }
        }
        val inward = inwardDistance(zone.edge, dx, dy)
        val along = alongDistance(zone.edge, dx, dy)
        val direction = directionOf(dx, dy)
        val mostlyInwardDirection = inward > 0f && inward > abs(along) * 0.6f
        return when {
            direction != inwardTrigger(zone.edge) &&
                has(zone, compoundTriggers, direction) -> direction
            mostlyInwardDirection -> when {
                has(zone, compoundTriggers, direction) -> direction
                has(zone, compoundTriggers, GestureTrigger.SWIPE) ->
                    GestureTrigger.SWIPE
                has(zone, compoundTriggers, GestureTrigger.SWIPE_LONG) ->
                    GestureTrigger.SWIPE_LONG
                hasAnyHold(zone, compoundTriggers) ->
                    holdTrigger(zone, compoundTriggers, dx, dy)
                else -> null
            }
            has(zone, compoundTriggers, GestureTrigger.SWIPE_LONG) ->
                GestureTrigger.SWIPE_LONG
            hasAnyHold(zone, compoundTriggers) ->
                holdTrigger(zone, compoundTriggers, dx, dy)
            else -> null
        }
    }

    /**
     * Vrai si le candidat affiché partirait en relâchant maintenant
     * à cette position : c'est l'état « armé » de la bulle. Un
     * candidat de maintien n'est jamais armé par cette voie (il
     * s'arme à la fin de sa durée, géré par la vue).
     */
    fun isArmed(
        zone: GestureZone,
        compoundTriggers: Set<GestureTrigger>,
        candidate: GestureTrigger?,
        dx: Float,
        dy: Float,
        thresholdPx: Float,
        longThresholdPx: Float
    ): Boolean = candidate != null && candidate == swipeTrigger(
        zone, compoundTriggers, dx, dy,
        thresholdPx, longThresholdPx, released = true
    )

    /** Le point de relâchement est-il dans les limites de la zone ? */
    fun releaseInsideZone(
        x: Float,
        y: Float,
        width: Int,
        height: Int
    ): Boolean = x >= 0f && x <= width && y >= 0f && y <= height

    /**
     * Annulation demandée par Miai : relâcher exactement sur la zone
     * du geste ne déclenche rien. Elle ne vaut que si le doigt a
     * réellement glissé (excursion au-delà du jeu tactile) : un tap
     * ou un double tap sans glissé, relâchés sur la zone comme
     * toujours, restent inchangés. Le retour sur la zone après un
     * vrai glissé supprime aussi le tap/double tap au passage.
     */
    fun cancelOnReleaseInsideZone(
        insideZone: Boolean,
        maxDistancePx: Float,
        touchSlopPx: Float
    ): Boolean = insideZone && maxDistancePx > touchSlopPx
}
