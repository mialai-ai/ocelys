/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Détection deux doigts (idée 34) partagée par les zones de bord
 * et les éléments flottants. Règles de sécurité tactile :
 * - sans action deux doigts configurée sur la surface, ou si le
 *   geste un doigt a déjà déclenché/déplacé, le second doigt est
 *   ignoré exactement comme avant (aucun comportement nouveau) ;
 * - une fois engagé, le geste un doigt est annulé proprement
 *   (minuteurs coupés par l'appelant via [onEngage]) et ne repart
 *   jamais en cours de route : après déclenchement, annulation ou
 *   départ d'un doigt, tout est avalé jusqu'au relâchement complet ;
 * - ambigu = annulé : troisième doigt, pincement/écartement
 *   (distance entre doigts qui change trop), un doigt immobile
 *   pendant que l'autre glisse, direction sans action configurée ;
 * - aucune fenêtre nouvelle : la détection vit dans la fenêtre
 *   bornée existante de la surface, aucun coût au repos.
 */

package com.agupta07505.smartisland.service

import android.view.MotionEvent
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.TwoFingerGesture
import kotlin.math.abs
import kotlin.math.hypot

class TwoFingerTracker(
    private val density: Float,
    /** Actions armées sur cette surface ; vide = jamais engagé. */
    private val actions: () -> Map<TwoFingerGesture, GestureActionChoice>,
    /** Le geste deux doigts prend la main : annuler l'un doigt. */
    private val onEngage: () -> Unit,
    private val onRecognized: (TwoFingerGesture, GestureActionChoice) -> Unit
) {
    private enum class State { Idle, Engaged, Swallowing }

    private var state = State.Idle
    private var firstDownTime = 0L
    private var engageTime = 0L
    private var idA = -1
    private var idB = -1
    private var startAx = 0f
    private var startAy = 0f
    private var startBx = 0f
    private var startBy = 0f
    private var startDistance = 0f
    private var lastCentroidDx = 0f
    private var lastCentroidDy = 0f

    /**
     * À appeler en tête du onTouchEvent de la surface.
     * [canEngage] dit si le geste un doigt est encore neutre
     * (rien déclenché, pas de déplacement en cours).
     * Retourne vrai si l'événement est consommé par le deux doigts
     * et ne doit pas atteindre la logique un doigt.
     */
    fun onTouch(event: MotionEvent, canEngage: Boolean): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                state = State.Idle
                firstDownTime = event.eventTime
                return false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (state == State.Engaged) {
                    // Troisième doigt : ambigu, on annule.
                    state = State.Swallowing
                    return true
                }
                if (state != State.Idle || event.pointerCount != 2) {
                    return state == State.Swallowing
                }
                if (!canEngage || actions().isEmpty() ||
                    event.eventTime - firstDownTime > ENGAGE_WINDOW_MS
                ) {
                    return false
                }
                val indexA = 0
                val indexB = event.actionIndex
                if (indexB == indexA) return false
                idA = event.getPointerId(indexA)
                idB = event.getPointerId(indexB)
                startAx = event.getX(indexA)
                startAy = event.getY(indexA)
                startBx = event.getX(indexB)
                startBy = event.getY(indexB)
                startDistance = hypot(startBx - startAx, startBy - startAy)
                lastCentroidDx = 0f
                lastCentroidDy = 0f
                engageTime = event.eventTime
                state = State.Engaged
                onEngage()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (state == State.Idle) return false
                if (state == State.Swallowing) return true
                if (event.pointerCount != 2) {
                    state = State.Swallowing
                    return true
                }
                val indexA = event.findPointerIndex(idA)
                val indexB = event.findPointerIndex(idB)
                if (indexA < 0 || indexB < 0) {
                    state = State.Swallowing
                    return true
                }
                val ax = event.getX(indexA)
                val ay = event.getY(indexA)
                val bx = event.getX(indexB)
                val by = event.getY(indexB)
                // Pincement / écartement : ce n'est pas un glissé.
                if (abs(hypot(bx - ax, by - ay) - startDistance) >
                    PINCH_TOLERANCE_DP * density
                ) {
                    state = State.Swallowing
                    return true
                }
                val dAx = ax - startAx
                val dAy = ay - startAy
                val dBx = bx - startBx
                val dBy = by - startBy
                lastCentroidDx = (dAx + dBx) / 2f
                lastCentroidDy = (dAy + dBy) / 2f
                if (hypot(lastCentroidDx, lastCentroidDy) >=
                    SWIPE_THRESHOLD_DP * density
                ) {
                    val bothMoved = hypot(dAx, dAy) >= MIN_FINGER_MOVE_DP * density &&
                        hypot(dBx, dBy) >= MIN_FINGER_MOVE_DP * density
                    val sameDirection = dAx * dBx + dAy * dBy > 0f
                    state = State.Swallowing
                    if (bothMoved && sameDirection) {
                        val gesture = directionOf(lastCentroidDx, lastCentroidDy)
                        actions()[gesture]?.let { choice ->
                            onRecognized(gesture, choice)
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (state == State.Idle) return false
                if (state == State.Engaged) {
                    // Appui bref deux doigts : relâchement rapide,
                    // presque sans déplacement du centre.
                    val quick = event.eventTime - engageTime <= TAP_MAX_MS &&
                        event.eventTime - firstDownTime <= TAP_MAX_MS + ENGAGE_WINDOW_MS
                    val still = hypot(lastCentroidDx, lastCentroidDy) <
                        TAP_SLOP_DP * density
                    state = State.Swallowing
                    if (quick && still) {
                        actions()[TwoFingerGesture.Tap]?.let { choice ->
                            onRecognized(TwoFingerGesture.Tap, choice)
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val consumed = state != State.Idle
                state = State.Idle
                return consumed
            }
        }
        return state != State.Idle
    }

    private fun directionOf(dx: Float, dy: Float): TwoFingerGesture =
        if (abs(dx) >= abs(dy)) {
            if (dx >= 0) TwoFingerGesture.SwipeRight else TwoFingerGesture.SwipeLeft
        } else {
            if (dy >= 0) TwoFingerGesture.SwipeDown else TwoFingerGesture.SwipeUp
        }

    companion object {
        /** Le second doigt doit arriver peu après le premier. */
        private const val ENGAGE_WINDOW_MS = 800L
        private const val TAP_MAX_MS = 400L
        private const val SWIPE_THRESHOLD_DP = 48f
        private const val MIN_FINGER_MOVE_DP = 24f
        private const val PINCH_TOLERANCE_DP = 56f
        private const val TAP_SLOP_DP = 28f
    }
}
