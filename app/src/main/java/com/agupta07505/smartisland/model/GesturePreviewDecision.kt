/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Aperçu des gestes d'éléments flottants et deux doigts (#19), même
 * principe que l'aperçu des gestes de bord (DEMANDE-022), désactivé
 * par défaut : la bulle montre le candidat, l'action part au
 * relâchement, revenir sur la surface de départ (ou ramener les deux
 * doigts près de leur point de départ) annule proprement. Décisions
 * pures partagées entre l'affichage de la bulle et le déclenchement
 * réel : l'aperçu ne peut pas mentir. Aucun état, aucun Android.
 */

package com.agupta07505.smartisland.model

import kotlin.math.abs
import kotlin.math.hypot

object GesturePreviewDecision {

    /** Seuils des éléments, en dp (mêmes valeurs que la vue). */
    const val ELEMENT_SWIPE_DP = 48f
    const val ELEMENT_LONG_SWIPE_DP = 120f
    const val ELEMENT_SLOP_DP = 14f

    /** Seuils deux doigts, en dp (mêmes valeurs que le détecteur). */
    const val TWO_FINGER_SWIPE_DP = 48f
    const val TWO_FINGER_CANCEL_DP = 28f

    /**
     * Candidat d'un glissé d'élément pendant le déplacement, ou null
     * pour « Aucune ». [direction] est le déclencheur directionnel
     * du déplacement ; [hasLongSwipe] dit si un glissement long
     * (distance), un maintien ou un menu long est configuré : dans
     * ce cas le candidat directionnel reste affiché entre le seuil
     * normal et le seuil long, et le long prend le relais au-delà.
     * Sans long configuré, le directionnel est le candidat dès le
     * seuil, sans limite de distance.
     */
    fun elementCandidate(
        dx: Float,
        dy: Float,
        density: Float,
        direction: GestureTrigger,
        hasDirection: Boolean,
        hasLongSwipe: Boolean
    ): GestureTrigger? {
        val distance = hypot(dx, dy)
        if (distance <= ELEMENT_SLOP_DP * density) return null
        if (hasLongSwipe && distance > ELEMENT_LONG_SWIPE_DP * density) {
            return GestureTrigger.SWIPE_LONG
        }
        return if (hasDirection) direction else null
    }

    /**
     * Vrai si relâcher maintenant déclencherait le candidat : seuil
     * normal franchi pour un directionnel (et, si un long est
     * configuré, pas encore au-delà du seuil long où c'est le long
     * qui partirait), seuil long franchi pour le long.
     */
    fun elementArmed(
        candidate: GestureTrigger?,
        dx: Float,
        dy: Float,
        density: Float,
        hasLongSwipe: Boolean
    ): Boolean {
        if (candidate == null) return false
        val distance = hypot(dx, dy)
        return if (candidate == GestureTrigger.SWIPE_LONG) {
            distance > ELEMENT_LONG_SWIPE_DP * density
        } else {
            distance > ELEMENT_SWIPE_DP * density &&
                (!hasLongSwipe ||
                    distance <= ELEMENT_LONG_SWIPE_DP * density)
        }
    }

    /**
     * Annulation d'un glissé d'élément : relâcher sur l'élément
     * après un vrai glissé annule tout (comme relâcher sur la zone
     * pour les gestes de bord). Un appui sans glissé relâché sur
     * l'élément reste un tap normal.
     */
    fun elementCancelOnRelease(
        insideElement: Boolean,
        maxDistancePx: Float,
        density: Float
    ): Boolean =
        insideElement && maxDistancePx > ELEMENT_SLOP_DP * density

    /** Direction deux doigts d'un déplacement du centre des doigts. */
    fun twoFingerDirection(dx: Float, dy: Float): TwoFingerGesture =
        if (abs(dx) >= abs(dy)) {
            if (dx >= 0) TwoFingerGesture.SwipeRight
            else TwoFingerGesture.SwipeLeft
        } else {
            if (dy >= 0) TwoFingerGesture.SwipeDown
            else TwoFingerGesture.SwipeUp
        }

    /**
     * Candidat deux doigts pendant le déplacement : l'appui bref
     * tant que le centre n'a presque pas bougé, sinon la direction
     * du déplacement. Null seulement si le centre est revenu dans la
     * zone d'annulation après un vrai déplacement ([maxDistancePx]
     * au-delà du seuil) : relâcher là n'annule pas un appui bref,
     * il annule le glissé commencé.
     */
    fun twoFingerCandidate(
        dx: Float,
        dy: Float,
        maxDistancePx: Float,
        density: Float
    ): TwoFingerGesture? {
        val distance = hypot(dx, dy)
        if (distance < TWO_FINGER_CANCEL_DP * density) {
            return if (maxDistancePx > TWO_FINGER_SWIPE_DP * density) {
                null
            } else {
                TwoFingerGesture.Tap
            }
        }
        return twoFingerDirection(dx, dy)
    }

    /** Vrai si relâcher maintenant déclencherait ce candidat. */
    fun twoFingerArmed(
        candidate: TwoFingerGesture?,
        dx: Float,
        dy: Float,
        density: Float,
        tapStillPossible: Boolean
    ): Boolean = when (candidate) {
        null -> false
        TwoFingerGesture.Tap -> tapStillPossible
        else -> hypot(dx, dy) >= TWO_FINGER_SWIPE_DP * density
    }
}
