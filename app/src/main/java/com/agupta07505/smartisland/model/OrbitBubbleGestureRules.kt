package com.agupta07505.smartisland.model

import kotlin.math.max

/**
 * BUG-086 (bulle orbitale déplaçable : glissé simple au lieu
 * d'appui long puis glisser, menu empêché).
 *
 * États d'un seul toucher sur la bulle orbitale :
 * - glisser franchement avant l'armement du déplacement ouvre le
 *   menu radial et ne déplace jamais la bulle ;
 * - maintenir immobile ouvre le menu au délai du menu ;
 * - continuer à maintenir immobile jusqu'au délai, plus long, du
 *   déplacement ferme le menu et arme le déplacement ;
 * - glisser seulement après cet armement déplace la bulle.
 *
 * Un geste déjà parti vers le menu (distance maximale au-delà du
 * seuil) ne peut plus se convertir en déplacement en revenant près
 * de la bulle : il faut relâcher puis refaire un appui long immobile.
 */
object OrbitBubbleGestureRules {
    const val MENU_SLOP_DP = 18f
    const val MIN_MENU_HOLD_MS = 120L
    const val MAX_MENU_HOLD_MS = 800L
    const val MIN_MOVE_HOLD_MS = 700L
    const val MAX_MOVE_HOLD_MS = 2_200L

    /**
     * Écart minimal après l'ouverture du menu avant de pouvoir armer
     * le déplacement, même si le réglage choisi est plus court que le
     * délai du menu. Évite qu'un maintien destiné au menu bascule
     * presque aussitôt en déplacement.
     */
    const val MIN_MOVE_AFTER_MENU_MS = 350L

    enum class Action {
        Wait,
        OpenMenu,
        DragMenu,
        ArmMove,
        StartMove,
        Move
    }

    data class State(
        val menuOpened: Boolean = false,
        val moveArmed: Boolean = false,
        val dragging: Boolean = false,
        val maxDistanceDp: Float = 0f
    )

    fun menuHoldDelayMs(orbitHoldMs: Float): Long =
        orbitHoldMs.toLong().coerceIn(MIN_MENU_HOLD_MS, MAX_MENU_HOLD_MS)

    fun moveHoldDelayMs(orbitHoldMs: Float, orbitMoveHoldMs: Float): Long =
        max(
            orbitMoveHoldMs.toLong()
                .coerceIn(MIN_MOVE_HOLD_MS, MAX_MOVE_HOLD_MS),
            menuHoldDelayMs(orbitHoldMs) + MIN_MOVE_AFTER_MENU_MS
        )

    /** Le délai du menu est écoulé, doigt encore quasi immobile. */
    fun onMenuHoldElapsed(state: State, hasMenuEntries: Boolean): Pair<State, Action> =
        if (hasMenuEntries && !state.dragging && !state.moveArmed &&
            state.maxDistanceDp <= MENU_SLOP_DP
        ) {
            state.copy(menuOpened = true) to Action.OpenMenu
        } else {
            state to Action.Wait
        }

    /**
     * Le délai long du déplacement est écoulé. Il n'arme que si le
     * doigt est resté immobile depuis le début du toucher.
     */
    fun onMoveHoldElapsed(state: State, movable: Boolean): Pair<State, Action> =
        if (movable && !state.dragging && !state.moveArmed &&
            state.maxDistanceDp <= MENU_SLOP_DP
        ) {
            state.copy(menuOpened = false, moveArmed = true) to Action.ArmMove
        } else {
            state to Action.Wait
        }

    fun onMove(
        state: State,
        distanceDp: Float,
        hasMenuEntries: Boolean
    ): Pair<State, Action> {
        val tracked = state.copy(
            maxDistanceDp = max(state.maxDistanceDp, distanceDp)
        )
        return when {
            tracked.dragging -> tracked to Action.Move
            tracked.moveArmed && distanceDp > MENU_SLOP_DP ->
                tracked.copy(moveArmed = false, dragging = true) to
                    Action.StartMove
            tracked.moveArmed -> tracked to Action.Wait
            tracked.menuOpened -> tracked to Action.DragMenu
            hasMenuEntries && distanceDp > MENU_SLOP_DP ->
                tracked.copy(menuOpened = true) to Action.OpenMenu
            else -> tracked to Action.Wait
        }
    }
}
