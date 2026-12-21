/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.TapSwap
import com.agupta07505.smartisland.model.stackPastilleIndices

/** Marge gardée entre la dernière pastille empilée et le bord de l'écran. */
private const val STACK_EDGE_MARGIN_DP = 8f

/**
 * BUG-049 (pastilles rondes, rouvert le 2026-12-19 : « ça affiche
 * 3 notifs sur 5. Les 2 autres devraient être aussi empilées en
 * pastilles rondes avec la troisième ») : l'île déployée ne
 * dessinait que trois emplacements — carte ouverte, pastille ronde
 * secondaire, mini-pilule tertiaire — donc 3 notifications
 * représentées sur 5, les autres invisibles malgré le compteur
 * 5 / 5. Ici, chaque carte restante de la file a sa pastille ronde,
 * empilée à côté de la secondaire, vers l'extérieur (à l'opposé de
 * la mini-pilule) : la file entière est représentée, sans plafond
 * ni regroupement par application. Le diamètre rétrécit quand la
 * place manque (voir [stackPastilleGeometry]) pour rester lisible
 * et dans l'écran à 7 notifications et plus.
 *
 * Dessiné avant la bulle secondaire dans l'arbre : elle reste au
 * premier plan, et dans l'empilement la plus lointaine est dessinée
 * d'abord, donc chaque pastille dépasse de la précédente du côté
 * extérieur, là où son glyphe se lit. Un appui sélectionne la carte
 * de la pastille, par le même chemin que la secondaire et la
 * tertiaire (échange animé depuis les bornes de la pastille).
 *
 * Île déployée seulement : en réduit, la fenêtre visuelle n'est pas
 * tactile et le relais tactile est borné au groupe pilule
 * (BUG-021, volet) ; des pastilles hors groupe y seraient visibles
 * mais non tappables, et l'appui traverserait vers l'app dessous.
 * Même hauteur que la pastille secondaire : la bande du haut, le
 * compteur, la navigation carte par carte et le volet ne changent
 * pas. Aucune animation en boucle : un fondu à l'ouverture, puis
 * rien (fluidité, batterie).
 */
@Composable
internal fun StackPastilles(
    settings: SmartIslandSettings,
    layout: IslandLayout,
    secondary: IslandSecondary,
    notifications: List<IslandNotification>,
    activeIndex: Int,
    expanded: Boolean,
    cornerLockY: () -> Dp,
    screenWidth: Dp,
    screenCenter: Dp,
    onPageSelected: (Int) -> Unit,
    wiring: IslandWiring,
    ui: IslandInteractionState
) {
    val indices = stackPastilleIndices(
        cardCount = notifications.size,
        activeIndex = activeIndex,
        secondaryIndex = secondary.cards.secondaryIndex,
        // Sélecteur de cartes de la même application : la bulle ne
        // dessine pas la carte secondaire, elle va dans l'empilement.
        secondaryShownAsCard = !secondary.cards.sameAppCompanion &&
            secondary.cards.secondaryNotification != null,
        tertiaryIndex = secondary.cards.tertiaryIndex,
        tertiaryShown = secondary.cards.showTertiaryPill &&
            secondary.cards.tertiaryNotification != null
    )
    val shown = expanded && indices.isNotEmpty() && !layout.isHiding &&
        !wiring.view.siblingPickerOpen
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = settings.animationSpeed(false).durationMs(260),
            easing = FastOutSlowInEasing
        ),
        label = "stackPastillesAlpha"
    )
    if (indices.isEmpty() || alpha <= 0.01f) return

    // Centre déployé de la pastille secondaire : l'empilement part de
    // là, vers l'extérieur, et suit son déplacement animé.
    val direction = if (layout.isCircleLeft) -1f else 1f
    val settledCenterDp = (screenCenter + secondary.offsets.expanded).value
    val availableDp = if (direction > 0f) {
        screenWidth.value - STACK_EDGE_MARGIN_DP - settledCenterDp
    } else {
        settledCenterDp - STACK_EDGE_MARGIN_DP
    }
    val geometry = stackPastilleGeometry(
        count = indices.size,
        circleSizeDp = layout.circleSize.value,
        availableDp = availableDp
    )
    val diameter = geometry.diameterDp.dp
    val glyphScale = if (layout.circleSize.value > 0f) {
        geometry.diameterDp / layout.circleSize.value
    } else 1f

    // La plus lointaine d'abord : la plus proche de la secondaire
    // reste au premier plan de l'empilement.
    for (position in indices.indices.reversed()) {
        val index = indices[position]
        val card = notifications.getOrNull(index) ?: continue
        key(card.key) {
            val cutoutId = TapSwap.stackCutoutId(position)
            val bounds = remember(card.key) { arrayOfNulls<Rect>(1) }
            val description = stringResource(
                R.string.stack_pastille_desc, index + 1, notifications.size, card.appName
            )
            Box(
                modifier = Modifier
                    .absoluteOffset {
                        // Même repère que la bulle secondaire : décalé du
                        // centre de l'écran, aligné en haut au centre.
                        val centerOffset = secondary.offsets.state.value +
                            (direction * geometry.stepDp * (position + 1)).dp
                        IntOffset(
                            centerOffset.roundToPx(),
                            (cornerLockY() + (layout.circleSize - diameter) / 2f).roundToPx()
                        )
                    }
                    .size(diameter)
                    .graphicsLayer {
                        com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Pastilles)
                        this.alpha = alpha * ui.cutoutSwapAlpha(cutoutId)
                    }
                    .onGloballyPositioned { coords ->
                        if (!ui.tapSwapActive) bounds[0] = coords.boundsInWindow()
                    }
                    .clip(CircleShape)
                    .background(layout.pillBackgroundColor.copy(alpha = settings.opacity))
                    .border(1.5.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .semantics {
                        contentDescription = description
                        role = Role.Button
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        enabled = expanded && !ui.tapSwapActive
                    ) {
                        ui.userTouched()
                        if (turnAroundOnCutoutTap(ui, wiring, index, onPageSelected)) {
                            return@clickable
                        }
                        ui.markCutout(cutoutId) { bounds[0] }
                        onPageSelected(index)
                    },
                contentAlignment = Alignment.Center
            ) {
                // BUG-020 : pastilles empilées gatées comme les autres
                // copies — masquées, leurs boucles/finis s'arrêtent.
                AmbientGate(enabled = shown) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = glyphScale
                        scaleY = glyphScale
                    },
                    contentAlignment = Alignment.Center
                ) {
                    SecondaryBubbleContent(notification = card, settings = settings)
                }
                }
            }
        }
    }
}
