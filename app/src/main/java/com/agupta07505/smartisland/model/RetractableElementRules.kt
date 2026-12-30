/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-085 (élément rétractable au bord, bouton impossible à
 * cliquer) : géométrie pure de l'état rétracté. La fenêtre reste
 * entièrement à l'écran et bornée à une bande tactile de 28 dp ;
 * seuls 18 dp de l'élément sont dessinés. Avant, la fenêtre de
 * l'élément entier dépassait de l'écran avec 14 dp visibles et
 * était déplacée dès ACTION_DOWN, ce qui pouvait perdre le
 * toucher avant le relâchement.
 */

package com.agupta07505.smartisland.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object RetractableElementRules {
    const val VISIBLE_DP = 18f
    const val TOUCH_DP = 28f

    data class Geometry(
        val windowX: Int,
        val windowWidth: Int,
        val visibleWidth: Int,
        /** Décalage du dessin complet dans la fenêtre rétractée. */
        val drawOffsetX: Int,
        val onLeft: Boolean
    )

    fun geometry(
        screenWidth: Int,
        fullWidth: Int,
        homeX: Int,
        density: Float
    ): Geometry {
        val safeScreen = max(1, screenWidth)
        val safeFull = max(1, fullWidth)
        val visible = min(
            safeFull,
            max(1, (VISIBLE_DP * density).roundToInt())
        )
        val touch = min(
            safeFull,
            max(visible, (TOUCH_DP * density).roundToInt())
        )
        val onLeft = homeX + safeFull / 2 < safeScreen / 2
        return if (onLeft) {
            Geometry(
                windowX = 0,
                windowWidth = touch,
                visibleWidth = visible,
                drawOffsetX = -(safeFull - visible),
                onLeft = true
            )
        } else {
            Geometry(
                windowX = max(0, safeScreen - touch),
                windowWidth = touch,
                visibleWidth = visible,
                drawOffsetX = touch - visible,
                onLeft = false
            )
        }
    }
}
