/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import android.graphics.Rect
import android.os.Trace
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.CollapseMotion
import com.agupta07505.smartisland.model.EdgePillMotion
import com.agupta07505.smartisland.model.EdgePillRules
import com.agupta07505.smartisland.model.MergeStyle
import com.agupta07505.smartisland.model.ShellLayerQuantize
import com.agupta07505.smartisland.model.SwipeDownPull
import com.agupta07505.smartisland.model.SwipeSideways
import com.agupta07505.smartisland.model.TwoShellSwap
import com.agupta07505.smartisland.ui.expanded.IslandPalette
import com.agupta07505.smartisland.ui.expanded.expandedGradientBrush

/**
 * BUG-020 (consommation batterie élevée), coupure 14 : enveloppe
 * (fond, ombre, clip) et couche graphique de la coque coupées,
 * l'île tombe d'environ 59,5 à 4,4 dessins/s et le CPU écran
 * allumé de 72-76 % à 5,6 % d'un cœur, alors qu'aucune coupure
 * 1-8 seule ne faisait chuter et que l'intérieur (13) tenait à
 * 58,9/s. La couche lisait des états bruts (origine des ressorts,
 * fusion/décalage/largeur de la bulle secondaire, échelles,
 * alphas, gestes) : un micro-reste sous le seuil visible
 * réinvalidait couche, ombre, clip et fond à chaque vsync.
 *
 * Correctif à la racine, visible intact : toutes les entrées de
 * l'enveloppe passent par des états dérivés quantifiés sous le
 * seuil visible, exactement au repos (voir [ShellLayerQuantize]),
 * les lectures sont bornées (décalage/largeur de la bulle lus
 * seulement pendant une fusion réelle), et l'ombre/le clip
 * gardent la même instance de forme à géométrie inchangée. En
 * plein mouvement, le pas par frame dépasse largement le
 * quantum : position, fusion secondaire, ombre, clip, fond et
 * contours sont inchangés.
 */
@Composable
internal fun Modifier.islandPillSurface(
    settings: SmartIslandSettings,
    layout: IslandLayout,
    secondary: IslandSecondary,
    pillExit: PillExitState,
    switchScaleAnim: Animatable<Float, AnimationVector1D>,
    wiring: IslandWiring,
    ui: IslandInteractionState,
    topRoundness: () -> Float,
    pickerSideBySide: Boolean,
    twoIslandsDrawn: Boolean = pickerSideBySide,
    shellOpacity: () -> Float = { settings.opacity },
    reportBounds: Boolean = true,
    shellHidden: () -> Boolean = { false },
    palette: IslandPalette = IslandPalette.Dark,
    edgeSide: ShellSide? = null,
    edgeCentreDp: ((Float) -> Float)? = null,
    /** Edge layout, the shell is the island's 1 surface. */
    edgeMotion: (() -> EdgePillMotion)? = null,
    /** Screen width, to keep a swipe's lean on screen (0 = unknown). */
    screenWidthDp: Float = 0f,
    /** Shell's corner radius, the edge pill's swap runs it down to the pill's own corner. */
    shellRadius: () -> Dp = { layout.safeRadius },
    /** BUG-020 bissection : coupures diagnostic effectives (0 = normal). */
    bisectCuts: Int = 0,
    /**
     * BUG-020 (1.11.56) : contexte éligible au coupe-circuit de
     * coque, lu en phase couche (carte fermée, alpha externe 1,
     * aucun swap, île-widget fermée, pas de pilule de bord).
     */
    governorEligible: () -> Boolean = { false }
): Modifier {
    // BUG-020 (1.11.56) : gel du coupe-circuit. La boucle prouvée
    // ~60/s à entrées constantes devient inoffensive : taille fixe
    // (pas de nœud layout permanent), aucun graphicsLayer (ni
    // coque, ni ombre, ni clip), fond dessiné à valeurs figées,
    // contenu et gestes de l'appelant inchangés. C'est la
    // configuration proche du « squelette » mesuré en chute
    // (1,3/s) en 1.11.55. Jamais pendant une carte développée,
    // un bord ou un côte-à-côte : garde immédiate, le dégel suit
    // par l'événement réel.
    val frozen = com.agupta07505.smartisland.util.ShellGovernor.frozen
    val frozenBranch = frozen != null && !wiring.view.expanded &&
        edgeMotion == null && !pickerSideBySide && bisectCuts == 0
    // BUG-020 (1.11.64) : sondes A/B/G/I/J, diagnostic seulement
    // (voir BatteryDiagnostics.FrozenProbe). Aucune lecture
    // d'état ajoutée : valeurs déjà en main.
    com.agupta07505.smartisland.util.BatteryDiagnostics
        .onPillSurfaceComposition(
            frozenBranch = frozenBranch,
            offsetXDp = frozen?.offsetXDp ?: Float.NaN,
            offsetYDp = frozen?.offsetYDp ?: Float.NaN,
            widthDp = frozen?.widthDp ?: Float.NaN,
            heightDp = frozen?.heightDp ?: Float.NaN,
            colorBits = layout.pillBackgroundColor.value.toLong(),
            sideNonNull = edgeSide != null
        )
    if (frozenBranch && frozen != null) {
        // BUG-020 (1.11.62) : mesure 1.11.61, pendant un gel le
        // drawBehind racine de la fenêtre est à ~0/s mais la
        // surface de coque (drawBehind enfant) reste à 56,5/s :
        // l'invalidation est locale à la branche coque, pas un
        // redessin de fenêtre. La couche constante 1.11.60
        // (alpha = 1, aucune autre propriété) ne garantissait
        // aucun RenderNode : à propriétés par défaut, Compose
        // peut élider la couche, et le drawBehind enfant suit
        // alors chaque invalidation de la branche. Un vrai
        // graphicsLayer
        // isole bien son dessin enregistré (le fond n'a pas de
        // propriété de couche, il reste dessiné par
        // islandShellSurface, mais enregistré une fois dans la
        // couche) ; il faut donc forcer la couche :
        // compositingStrategy Offscreen la crée à coup sûr, et
        // le clip à la forme figée de la coque (celui d'hors
        // gel, absent depuis 1.11.56) la rend aussi nécessaire.
        // Forme créée en composition à valeurs figées, instance
        // stable pendant tout le gel (une forme neuve par
        // exécution de couche réinvaliderait, voir
        // ShellShapeCache) ; aucune lecture d'état dans la
        // couche, contenu statique et gestes inchangés, ombre
        // toujours absente pendant le gel. Ne pas composer la
        // surface rendrait la pilule transparente : écarté,
        // visible dégradé. La couche reste comptée
        // (FrozenShell) : couche et surface à ~0 pendant le gel
        // = isolation prouvée ; surface encore à ~60/s =
        // invalidation née dans la couche (contenu), nommée
        // par la trace de dégel.
        // BUG-020 (1.11.64) : forme réellement stable pendant
        // tout le gel. Avant, une instance neuve était créée à
        // chaque recomposition malgré le commentaire : égalité
        // de valeur, mais instance différente assignée au clip
        // si le bloc de couche réexécutait. remember sur les
        // primitifs figés, visible identique.
        val frozenDensity = LocalDensity.current.density
        val frozenShape = remember(
            frozen.radiusDp, frozen.topRoundness, frozenDensity,
            edgeSide == null
        ) {
            if (edgeSide == null) {
                islandShellShape(
                    frozen.radiusDp * frozenDensity,
                    frozen.topRoundness
                )
            } else null
        }
        return this
            .offset(x = frozen.offsetXDp.dp, y = frozen.offsetYDp.dp)
            .size(frozen.widthDp.dp, frozen.heightDp.dp)
            .graphicsLayer {
                // Phase 2 : section atrace C, diagnostic seulement.
                val traceSection =
                    com.agupta07505.smartisland.util
                        .BatteryDiagnostics.enabled
                if (traceSection) {
                    Trace.beginSection("Ocelys couche gelée")
                }
                try {
                    com.agupta07505.smartisland.util.BatteryDiagnostics
                        .onLayerFrame(
                            com.agupta07505.smartisland.util
                                .IslandLayer.FrozenShell
                        )
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = 1f
                    if (frozenShape != null) {
                        shape = frozenShape
                        clip = true
                    }
                } finally {
                    if (traceSection) Trace.endSection()
                }
            }
            .islandShellSurface(
                radius = { frozen.radiusDp.dp },
                topRoundness = { frozen.topRoundness },
                brush = null,
                color = layout.pillBackgroundColor,
                alpha = { frozen.surfaceAlpha },
                side = edgeSide,
                frozenProbe = true
            )
    }
    val inputs = rememberShellInputs(
        settings, layout, secondary, pillExit, switchScaleAnim, wiring, ui,
        topRoundness, pickerSideBySide, shellOpacity, shellHidden, shellRadius,
        edgeMotion
    )
    val shadowShapeCache = remember { ShellShapeCache() }
    val clipShapeCache = remember { ShellShapeCache() }
    val cutShadow = bisectCuts and com.agupta07505.smartisland.util.BisectCut.Shadow.bit != 0
    val cutClip = bisectCuts and com.agupta07505.smartisland.util.BisectCut.Clip.bit != 0
    val cutSurface = bisectCuts and com.agupta07505.smartisland.util.BisectCut.ShellSurface.bit != 0
    val governorEligibleNow by rememberUpdatedState(governorEligible)
    val layer = ShellLayer(
        inputs, edgeCentreDp, edgeMotion != null, screenWidthDp,
        governorEligible = { governorEligibleNow() }
    )
    // BUG-020 bissection coupure 9 : coque vide à la même taille
    // animée, sans couche/fond/ombre/clip/contours ; les gestes
    // (ajoutés après par l'appelant) restent actifs.
    val cutShellEmpty = bisectCuts and
        com.agupta07505.smartisland.util.BisectCut.ShellEmpty.bit != 0
    // BUG-020 (1.11.54) : subdivision D, diagnostic seulement.
    // Taille constante : valeurs capturées en composition, la
    // lambda de layout ne lit aucun état. Couche constante /
    // groupes d'entrées : voir applyShellLayerDiag.
    val bisectCuts2 =
        com.agupta07505.smartisland.util.BatteryDiagnostics.bisectCuts2()
    val diag2 = com.agupta07505.smartisland.util.BatteryDiagnostics
    val sizeConstant = bisectCuts2 and diag2.BIT2_SIZE_CONSTANT != 0
    val constWidth = if (sizeConstant) layout.safeWidth else 0.dp
    val constHeight = if (sizeConstant) layout.safeHeight else 0.dp
    val sized = if (sizeConstant) {
        this.islandAnimatedSize({ constWidth }, { constHeight })
    } else this
        .islandAnimatedSize({
            val splitW = inputs.splitWidthDp.value
            if (splitW >= 0f) splitW.dp else inputs.safeWidth.value
        }, {
            val own = inputs.safeHeight.value
            ui.stepDrag.shellHeightDp = own.value
            val dragged = inputs.stepDragHeightDp.value
            if (dragged >= 0f) {
                dragged.dp
            } else {
                val splitH = inputs.splitHeightDp.value
                if (splitH >= 0f) splitH.dp else own
            }
        })
    // BUG-020 coupures cumulatives 11/14 : sans la couche
    // graphique de la coque, il ne reste que la taille animée et
    // les gestes ajoutés par l'appelant ; fond/ombre/clip/contours
    // sont déjà coupés par l'expansion 2+3+4. Coupures gardées :
    // coût nul diagnostic coupé (un masque entier lu en
    // composition), elles prouvent la re-mesure sans coupure.
    val cutShellLayer = bisectCuts and
        com.agupta07505.smartisland.util.BatteryDiagnostics.BIT_SHELL_LAYER != 0
    if (cutShellEmpty || cutShellLayer) return sized
    // BUG-020 (1.11.55) : dessin vide à la place de la couche,
    // diagnostic seulement (présence de nœud sans graphicsLayer).
    val layerDrawBehind =
        bisectCuts2 and diag2.BIT2_LAYER_DRAWBEHIND != 0
    return sized
        .then(
            if (layerDrawBehind) Modifier.drawBehind {
                com.agupta07505.smartisland.util.BatteryDiagnostics
                    .onLayerFrame(
                        com.agupta07505.smartisland.util.IslandLayer.Shell
                    )
            } else Modifier.graphicsLayer {
                applyShellLayerDiag(layer, bisectCuts2)
            }
        )
        .then(
            if (!cutShadow && settings.enableShadow && settings.shadowElevation > 0f && !layout.isHiding && !twoIslandsDrawn) {
                Modifier.shellShadow(
                    settings, inputs, palette, edgeSide, edgeMotion != null,
                    shadowShapeCache
                )
            } else Modifier
        )
        // 2 separate islands draw (and shadow) themselves
        .then(if (twoIslandsDrawn || cutClip) Modifier else Modifier.islandShellClip(
            { inputs.shellRadius.value }, { inputs.topRoundness.value }, edgeSide,
            { inputs.squeeze.value }, clipShapeCache
        ))
        .then(
            if (!pickerSideBySide && reportBounds) {
                Modifier.reportShellBounds(wiring, ui)
            } else Modifier
        )
        .then(if (cutSurface) Modifier else Modifier.islandShellSurface(
            radius = { inputs.shellRadius.value },
            topRoundness = { inputs.topRoundness.value },
            brush = expandedGradientBrush(settings, palette)?.takeIf { wiring.view.expanded },
            color = layout.pillBackgroundColor,
            expandedColor = if (palette.isLight) palette.surface else null,
            expandedFraction = { inputs.expandProgress.value },
            alpha = { inputs.surfaceAlpha.value },
            side = edgeSide,
            squeeze = { inputs.squeeze.value }
        ))
        .then(if (cutSurface) Modifier else Modifier.holdGlowOutline(
            shape = {
                if (edgeSide != null) islandShellSideShape(inputs.shellRadius.value.toPx(), edgeSide.onLeft, edgeSide.flat())
                else islandShellShape(inputs.shellRadius.value.toPx(), inputs.topRoundness.value)
            },
            glow = { inputs.holdGlow.value },
            color = if (palette.isLight) Color.Black else Color.White
        ))
        .then(if (cutSurface) Modifier else Modifier.lockCueOutline(
            shape = {
                if (edgeSide != null) islandShellSideShape(inputs.shellRadius.value.toPx(), edgeSide.onLeft, edgeSide.flat())
                else islandShellShape(inputs.shellRadius.value.toPx(), inputs.topRoundness.value)
            },
            cue = { inputs.lockCue.value },
            // a white outline would vanish on the light island
            color = if (palette.isLight) Color.Black else Color.White
        ))
}

/** Entrées quantifiées de l'enveloppe, lues en couche/dessin/layout. */
private class ShellInputs(
    val expanded: State<Boolean>,
    val safeWidth: State<Dp>,
    val safeHeight: State<Dp>,
    val shellRadius: State<Dp>,
    val topRoundness: State<Float>,
    val expandProgress: State<Float>,
    val originX: State<Dp>,
    val originY: State<Dp>,
    val splitWidthDp: State<Float>,
    val splitHeightDp: State<Float>,
    val stepDragHeightDp: State<Float>,
    val merge: State<Float>,
    val idleCloseMerge: State<Boolean>,
    val bubbleMergeStyle: State<Boolean>,
    val secondaryOffset: State<Dp>,
    val bubbleWidth: State<Dp>,
    val switchScale: State<Float>,
    val pillArm: State<Float>,
    val deadZone: State<Float>,
    val swipePull: State<Float>,
    val dragOffsetPx: State<Float>,
    val pillDragXPx: State<Float>,
    val handlePull: State<Float>,
    val cardPop: State<Float>,
    val cardDragXPx: State<Float>,
    val cardLeanFromPx: State<Float>,
    val cardSlideMaxPx: State<Float>,
    val collapsedMainLeft: State<Dp>,
    val settingsWidth: State<Float>,
    val shellHidden: State<Boolean>,
    val layerAlpha: State<Float>,
    val slideXDp: State<Float>,
    val slideYDp: State<Float>,
    val surfaceAlpha: State<Float>,
    val shadowAlpha: State<Float>,
    val holdGlow: State<Float>,
    val lockCue: State<Float>,
    val squeeze: State<Offset>,
    val swap: State<SwapFactors?>,
    val edgeMotion: State<QuantizedEdgeMotion?>
)

/** Mouvement de pilule de bord quantifié, égalité structurelle. */
private data class QuantizedEdgeMotion(
    val translationX: Float,
    val translationY: Float,
    val scaleX: Float,
    val scaleY: Float,
    val originX: Float
)

/** Facteurs d'échange de carte appliqués à la couche, quantifiés. */
private data class SwapFactors(
    val scaleX: Float,
    val scaleY: Float,
    val shiftX: Float,
    val shiftY: Float
)

@Composable
private fun rememberShellInputs(
    settings: SmartIslandSettings,
    layout: IslandLayout,
    secondary: IslandSecondary,
    pillExit: PillExitState,
    switchScaleAnim: Animatable<Float, AnimationVector1D>,
    wiring: IslandWiring,
    ui: IslandInteractionState,
    topRoundness: () -> Float,
    pickerSideBySide: Boolean,
    shellOpacity: () -> Float,
    shellHidden: () -> Boolean,
    shellRadius: () -> Dp,
    edgeMotion: (() -> EdgePillMotion)?
): ShellInputs {
    // Objets recréés à chaque recomposition : les états dérivés
    // relisent la dernière instance, mais ne notifient la couche
    // que si la valeur quantifiée change vraiment.
    val settingsNow by rememberUpdatedState(settings)
    val layoutNow by rememberUpdatedState(layout)
    val secondaryNow by rememberUpdatedState(secondary)
    val wiringNow by rememberUpdatedState(wiring)
    val topRoundnessNow by rememberUpdatedState(topRoundness)
    val pickerNow by rememberUpdatedState(pickerSideBySide)
    val shellOpacityNow by rememberUpdatedState(shellOpacity)
    val shellHiddenNow by rememberUpdatedState(shellHidden)
    val shellRadiusNow by rememberUpdatedState(shellRadius)
    val edgeMotionNow by rememberUpdatedState(edgeMotion)
    val edgeLayoutNow by rememberUpdatedState(edgeMotion != null)
    return remember {
        fun <T> derived(calc: () -> T): State<T> = derivedStateOf(calc)
        ShellInputs(
            expanded = derived { wiringNow.view.expanded },
            safeWidth = derived { ShellLayerQuantize.dp(layoutNow.safeWidth.value).dp },
            safeHeight = derived { ShellLayerQuantize.dp(layoutNow.safeHeight.value).dp },
            shellRadius = derived { ShellLayerQuantize.dp(shellRadiusNow().value).dp },
            topRoundness = derived { ShellLayerQuantize.fraction(topRoundnessNow()) },
            expandProgress = derived { ShellLayerQuantize.fraction(layoutNow.expandProgress) },
            originX = derived { ShellLayerQuantize.dp(layoutNow.animatedXOffset.value).dp },
            originY = derived { ShellLayerQuantize.dp(layoutNow.yOffset.value).dp },
            splitWidthDp = derived {
                val v = ui.stepDrag.splitShellWidthDp(
                    splitNow = pickerNow,
                    expanded = wiringNow.view.expanded,
                    single = layoutNow.singleExpandedWidth.value,
                    total = layoutNow.expandedWidth.value,
                    own = layoutNow.safeWidth.value
                )
                if (v < 0f) -1f else ShellLayerQuantize.dp(v)
            },
            splitHeightDp = derived {
                val v = ui.stepDrag.splitShellHeightDp(
                    splitNow = pickerNow,
                    expanded = wiringNow.view.expanded,
                    own = layoutNow.safeHeight.value
                )
                if (v < 0f) -1f else ShellLayerQuantize.dp(v)
            },
            stepDragHeightDp = derived {
                val v = ui.stepDrag.heightDp
                if (v < 0f) -1f else ShellLayerQuantize.dp(v)
            },
            merge = derived { ShellLayerQuantize.fraction(secondaryNow.merge.progress.value) },
            idleCloseMerge = derived { secondaryNow.merge.idleCloseMerge },
            bubbleMergeStyle = derived {
                settingsNow.mergeStyleKind() == MergeStyle.BUBBLE
            },
            secondaryOffset = derived {
                ShellLayerQuantize.dp(secondaryNow.offsets.state.value.value).dp
            },
            bubbleWidth = derived {
                ShellLayerQuantize.dp(secondaryNow.anims.bubbleWidth.value.value).dp
            },
            switchScale = derived { ShellLayerQuantize.scale(switchScaleAnim.value) },
            pillArm = derived { ShellLayerQuantize.fraction(ui.pillArm.value) },
            deadZone = derived { ShellLayerQuantize.fraction(ui.deadZone.value) },
            swipePull = derived { ShellLayerQuantize.fraction(ui.swipeDownPull) },
            dragOffsetPx = derived { ShellLayerQuantize.px(ui.dragOffset) },
            pillDragXPx = derived { ShellLayerQuantize.px(ui.pillDragOffsetX) },
            handlePull = derived { ShellLayerQuantize.fraction(ui.handlePull) },
            cardPop = derived { ShellLayerQuantize.fraction(ui.cardPop.value) },
            cardDragXPx = derived { ShellLayerQuantize.px(ui.cardDragX) },
            cardLeanFromPx = derived { ShellLayerQuantize.px(ui.cardLeanFromPx) },
            cardSlideMaxPx = derived { ShellLayerQuantize.px(ui.cardSlideMaxPx) },
            collapsedMainLeft = derived {
                ShellLayerQuantize.dp(layoutNow.collapsedMainLeft.value).dp
            },
            settingsWidth = derived { ShellLayerQuantize.dp(settingsNow.width) },
            shellHidden = derived { shellHiddenNow() },
            layerAlpha = derived {
                ShellLayerQuantize.fraction(pillExit.shellAlpha() * layoutNow.hidingFade)
            },
            slideXDp = derived { ShellLayerQuantize.dp(pillExit.slideXDp()) },
            slideYDp = derived { ShellLayerQuantize.dp(pillExit.slideYDp()) },
            surfaceAlpha = derived {
                ShellLayerQuantize.fraction(shellOpacityNow() * layoutNow.singleSurfaceAlpha)
            },
            shadowAlpha = derived { ShellLayerQuantize.fraction(layoutNow.singleShadowAlpha) },
            holdGlow = derived { ShellLayerQuantize.fraction(ui.holdGlow.value) },
            lockCue = derived { ShellLayerQuantize.fraction(ui.lockCue.value) },
            squeeze = derived {
                if (ui.tapSwapActive && wiringNow.view.expanded) {
                    val open = TwoShellSwap.realOpen(
                        ui.tapSwapOutgoingLayer != null, ui.tapSwapBack, ui.tapSwapP()
                    )
                    val openW = TwoShellSwap.widthOpen(
                        ui.tapSwapBack, open, swapWidthDamping(edgeLayoutNow)
                    )
                    Offset(
                        ShellLayerQuantize.scale(TwoShellSwap.scaleAt(ui.tapSwapScaleX, openW)),
                        ShellLayerQuantize.scale(TwoShellSwap.scaleAt(ui.tapSwapScaleY, open))
                    )
                } else Offset(1f, 1f)
            },
            swap = derived {
                if (ui.tapSwapActive && wiringNow.view.expanded) {
                    val open = TwoShellSwap.realOpen(
                        ui.tapSwapOutgoingLayer != null, ui.tapSwapBack, ui.tapSwapP()
                    )
                    val openW = TwoShellSwap.widthOpen(
                        ui.tapSwapBack, open, swapWidthDamping(edgeLayoutNow)
                    )
                    SwapFactors(
                        ShellLayerQuantize.scale(TwoShellSwap.scaleAt(ui.tapSwapScaleX, openW)),
                        ShellLayerQuantize.scale(TwoShellSwap.scaleAt(ui.tapSwapScaleY, open)),
                        ShellLayerQuantize.px(TwoShellSwap.shiftAt(ui.tapSwapDx, openW)),
                        ShellLayerQuantize.px(TwoShellSwap.shiftAt(ui.tapSwapDy, open))
                    )
                } else null
            },
            edgeMotion = derived {
                edgeMotionNow?.invoke()?.let { m ->
                    QuantizedEdgeMotion(
                        ShellLayerQuantize.px(m.translationX),
                        ShellLayerQuantize.px(m.translationY),
                        ShellLayerQuantize.scale(m.scaleX),
                        ShellLayerQuantize.scale(m.scaleY),
                        ShellLayerQuantize.fraction(m.originX)
                    )
                }
            }
        )
    }
}

private class ShellLayer(
    val inputs: ShellInputs,
    val edgeCentreDp: ((Float) -> Float)?,
    val edgeLayout: Boolean,
    val screenWidthDp: Float,
    val governorEligible: () -> Boolean = { false }
)

/**
 * BUG-020 (1.11.54) : variantes diagnostic de la couche coque.
 * Constante : aucune lecture d'état, valeurs de repos. Groupes :
 * un seul groupe d'entrées lu, les autres figés au repos. Hors
 * diagnostic (masque 0), chemin normal inchangé.
 */
private fun GraphicsLayerScope.applyShellLayerDiag(l: ShellLayer, cuts2: Int) {
    val diag = com.agupta07505.smartisland.util.BatteryDiagnostics
    val inputs = l.inputs
    when {
        // BUG-020 (1.11.55) : type de couche, valeurs constantes,
        // aucune lecture d'état (voir BatteryDiagnostics).
        cuts2 and diag.BIT2_LAYER_EMPTY != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
        }
        cuts2 and diag.BIT2_LAYER_ALPHA99 != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            alpha = 0.99f
        }
        cuts2 and diag.BIT2_LAYER_CLIP != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            shape = diagClipShape
            clip = true
        }
        cuts2 and diag.BIT2_LAYER_SHADOW != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            shadowElevation = 8.dp.toPx()
            shape = diagClipShape
        }
        cuts2 and diag.BIT2_LAYER_TRANSLATION != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            translationX = 1f
        }
        cuts2 and diag.BIT2_LAYER_SCALE != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            scaleX = 1.01f
            scaleY = 1.01f
        }
        cuts2 and diag.BIT2_LAYER_CONSTANT != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            alpha = 1f
        }
        cuts2 and diag.BIT2_LAYER_ORIGIN_ONLY != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            translationX = inputs.originX.value.toPx()
            translationY = inputs.originY.value.toPx()
            alpha = if (inputs.shellHidden.value) 0f else inputs.layerAlpha.value
        }
        cuts2 and diag.BIT2_LAYER_SECONDARY_ONLY != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            // Mêmes lectures que swellForSecondary, sans le reste.
            val mergeNow = inputs.merge.value
            if (!inputs.idleCloseMerge.value &&
                !ShellLayerQuantize.mergeAtRest(mergeNow)
            ) {
                val contactNow = mergeContactFraction(
                    (inputs.originX.value - inputs.secondaryOffset.value).value,
                    inputs.safeWidth.value.value,
                    inputs.bubbleWidth.value.value
                )
                val swell = 1f + 0.07f * mergeSwell(mergeNow, contactNow)
                scaleX = swell
                scaleY = inputs.switchScale.value * swell
            } else {
                scaleY = inputs.switchScale.value
            }
            alpha = 1f
        }
        cuts2 and diag.BIT2_LAYER_GESTURE_ONLY != 0 -> {
            diag.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
            val pull = inputs.swipePull.value
            val armSwell = 1f + 0.04f * inputs.pillArm.value -
                PILL_DEAD_SHRINK * inputs.deadZone.value *
                SwipeDownPull.deadShrinkWeight(pull)
            scaleX = armSwell * SwipeDownPull.pillScaleX(pull)
            scaleY = armSwell * SwipeDownPull.pillScaleY(pull)
            translationX = inputs.pillDragXPx.value
            translationY = inputs.dragOffsetPx.value +
                inputs.handlePull.value + inputs.cardPop.value +
                inputs.cardDragXPx.value + inputs.cardLeanFromPx.value +
                inputs.cardSlideMaxPx.value * 0f
            inputs.swap.value?.let { swap ->
                scaleX *= swap.scaleX
                scaleY *= swap.scaleY
            }
            alpha = 1f
        }
        else -> applyShellLayer(l)
    }
}

private fun GraphicsLayerScope.applyShellLayer(l: ShellLayer) {
    val inputs = l.inputs
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.Shell)
    // BUG-020 bissection : entrées quantifiées déjà lues plus bas,
    // comptées seulement si elles changent vraiment. Le diagnostic
    // ne relit aucun état brut, sinon il réabonnerait la couche.
    if (com.agupta07505.smartisland.util.BatteryDiagnostics.enabled) {
        val diag = com.agupta07505.smartisland.util.BatteryDiagnostics
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ShellWidth, inputs.safeWidth.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ShellHeight, inputs.safeHeight.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.HidingAlpha, inputs.layerAlpha.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ShellOriginX, inputs.originX.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ShellOriginY, inputs.originY.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.MergeAnim, inputs.merge.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.SecondaryOffset, inputs.secondaryOffset.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.BubbleWidth, inputs.bubbleWidth.value.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.SwitchScale, inputs.switchScale.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.PillArm, inputs.pillArm.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.DeadZone, inputs.deadZone.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.SwipePull, inputs.swipePull.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.DragOffset, inputs.dragOffsetPx.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.PillDragX, inputs.pillDragXPx.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.HandlePull, inputs.handlePull.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.CardPop, inputs.cardPop.value)
        diag.onLayerInput(com.agupta07505.smartisland.util.LayerInput.PillExitAlpha, inputs.layerAlpha.value)
    }
    val splitW = inputs.splitWidthDp.value
    val baseX = if (splitW >= 0f) (l.edgeCentreDp?.invoke(splitW) ?: 0f).dp.toPx() else inputs.originX.value.toPx()
    val edgeCollapsed = l.edgeLayout && !inputs.expanded.value
    val edgeNow = if (edgeCollapsed && inputs.expandProgress.value <= 0.001f) inputs.edgeMotion.value else null
    transformOrigin = if (edgeNow != null) TransformOrigin(edgeNow.originX, 0.5f) else TransformOrigin.Center
    placeShell(l, baseX, edgeCollapsed, edgeNow)
    swellForSecondary(l)
    // a swipe that would fire if the finger lifted now
    val pullScaleY = scaleForPull(l, edgeCollapsed, edgeNow)
    // a cutout tap: 2 shells trade places (the incoming one grows out of the cutout)
    if (!edgeCollapsed) {
        inputs.swap.value?.let { swap ->
            scaleX *= swap.scaleX
            scaleY *= swap.scaleY
            translationX += swap.shiftX
            translationY += swap.shiftY
        }
    }
    // Keep the top edge in place: the stretch reaches down only
    translationY += SwipeDownPull.topAnchorShiftPx(pullScaleY, size.height)
    // Only the pill exit fades the layer
    alpha = if (inputs.shellHidden.value) 0f else inputs.layerAlpha.value
    // BUG-020 (1.11.56) : coupe-circuit. Compté seulement au repos
    // strict et hors bissection diagnostic (les segments doivent
    // mesurer la boucle, pas la geler). Toute animation légitime
    // change la signature ou sort du repos et réinitialise la
    // fenêtre ; visualiseur et textes défilants restent sous le
    // seuil. Voir ShellFrameGovernorRules.
    val diag = com.agupta07505.smartisland.util.BatteryDiagnostics
    val bisecting = diag.enabled &&
        (diag.bisectCuts() != 0 || diag.bisectCuts2() != 0)
    val atRest = !bisecting && l.governorEligible() &&
        com.agupta07505.smartisland.model.ShellFrameGovernorRules.atRest(
            expanded = inputs.expanded.value,
            swapActive = inputs.swap.value != null,
            edgeLayout = l.edgeLayout,
            alpha = alpha,
            scaleX = scaleX,
            scaleY = scaleY,
            pull = inputs.swipePull.value,
            mergeAtRest = inputs.idleCloseMerge.value ||
                ShellLayerQuantize.mergeAtRest(inputs.merge.value),
            holdGlow = inputs.holdGlow.value,
            lockCue = inputs.lockCue.value,
            dragXPx = inputs.pillDragXPx.value,
            dragYPx = inputs.dragOffsetPx.value,
            slideXDp = inputs.slideXDp.value,
            slideYDp = inputs.slideYDp.value
        )
    com.agupta07505.smartisland.util.ShellGovernor.onShellFrame(
        eligible = atRest,
        signature = com.agupta07505.smartisland.model.ShellRestSignature.of(
            size.width, size.height, translationX, translationY,
            alpha, scaleX, scaleY
        ),
        contextLabel = "carte fermée, repos strict",
        widthDp = size.width / density,
        heightDp = size.height / density,
        offsetXDp = translationX / density,
        offsetYDp = translationY / density,
        radiusDp = inputs.shellRadius.value.value,
        topRoundness = inputs.topRoundness.value,
        surfaceAlpha = inputs.surfaceAlpha.value
    )
}

private fun GraphicsLayerScope.placeShell(
    l: ShellLayer,
    baseX: Float,
    edgeCollapsed: Boolean,
    edgeNow: QuantizedEdgeMotion?
) {
    val inputs = l.inputs
    val pillLeanPx = if (!inputs.expanded.value && !edgeCollapsed && inputs.pillDragXPx.value != 0f) {
        // Keep the lean on screen and the same both ways (a side camera pins the pill near the edge)
        pillLeanWithinScreenDp(
            inputs.pillDragXPx.value / density, inputs.collapsedMainLeft.value.value,
            inputs.settingsWidth.value, l.screenWidthDp
        ) * density
    } else 0f
    translationX = baseX + pillLeanPx +
        (edgeNow?.translationX ?: 0f) + inputs.slideXDp.value.dp.toPx()
    translationY = inputs.originY.value.toPx() + (if (edgeCollapsed) (edgeNow?.translationY ?: 0f) else inputs.dragOffsetPx.value) +
        inputs.slideYDp.value.dp.toPx()
}

private fun GraphicsLayerScope.swellForSecondary(l: ShellLayer) {
    val inputs = l.inputs
    val mergeNow = inputs.merge.value
    // Lecture bornée : au repos de fusion (ou fusion forcée fermée),
    // le gonflement vaut exactement 1 dans les deux styles ; le
    // décalage et la largeur de la bulle ne sont lus que pendant
    // une fusion réelle, jamais à chaque frame au repos.
    if (inputs.idleCloseMerge.value || ShellLayerQuantize.mergeAtRest(mergeNow)) {
        scaleX = 1f
        scaleY = inputs.switchScale.value
        return
    }
    val contactNow = mergeContactFraction(
        (inputs.originX.value - inputs.secondaryOffset.value).value,
        inputs.safeWidth.value.value,
        inputs.bubbleWidth.value.value
    )
    if (!inputs.expanded.value && inputs.bubbleMergeStyle.value) {
        // landscape: the pill fades while it slides out and in (pillAlpha)
        scaleX = mergePillScaleX(mergeNow, contactNow, inputs.safeWidth.value.value)
        scaleY = inputs.switchScale.value * mergePillScaleY(mergeNow, contactNow,
            inputs.safeHeight.value.value)
    } else {
        val swell = 1f + 0.07f * mergeSwell(mergeNow, contactNow)
        scaleX = swell
        scaleY = inputs.switchScale.value * swell
    }
}

/** Scale of a swipe pull, dead zone, floating-window handle and card lean, returns the pull's vertical scale. */
private fun GraphicsLayerScope.scaleForPull(
    l: ShellLayer,
    edgeCollapsed: Boolean,
    edgeNow: QuantizedEdgeMotion?
): Float {
    val inputs = l.inputs
    val pull = inputs.swipePull.value
    val deadWeight = SwipeDownPull.deadShrinkWeight(pull)
    val pullScaleY: Float
    if (edgeCollapsed) {
        // the pill's own scale, about its middle along the edge: no top anchor
        scaleX = edgeNow?.scaleX ?: 1f
        scaleY = edgeNow?.scaleY ?: 1f
        pullScaleY = 1f
    } else if (!inputs.expanded.value) {
        val armSwell = 1f + 0.04f * inputs.pillArm.value - PILL_DEAD_SHRINK * inputs.deadZone.value * deadWeight
        scaleX *= armSwell * SwipeDownPull.pillScaleX(pull)
        pullScaleY = SwipeDownPull.pillScaleY(pull)
        scaleY *= armSwell * pullScaleY
    } else {
        val deadShrink = 1f - EXPANDED_DEAD_SHRINK * inputs.deadZone.value * deadWeight
        val handle = inputs.handlePull.value
        scaleX *= deadShrink * SwipeDownPull.expandedScaleX(pull) *
            SwipeDownPull.handleScaleX(handle)
        pullScaleY = SwipeDownPull.expandedScaleY(pull) *
            SwipeDownPull.handleScaleY(handle)
        scaleY *= deadShrink * pullScaleY
        val lean = SwipeSideways.totalLeanPx(
            inputs.cardDragXPx.value, inputs.cardLeanFromPx.value, inputs.cardPop.value
        )
        if (lean != 0f) {
            val leanProgress = SwipeSideways.progress(lean, inputs.cardSlideMaxPx.value)
            val stretchX = SwipeSideways.scaleX(leanProgress)
            scaleX *= stretchX
            scaleY *= SwipeSideways.scaleY(leanProgress)
            translationX += lean + SwipeSideways.edgeAnchorShiftPx(stretchX, size.width, lean)
        }
    }
    return pullScaleY
}

private fun Modifier.shellShadow(
    settings: SmartIslandSettings,
    inputs: ShellInputs,
    palette: IslandPalette,
    edgeSide: ShellSide?,
    isEdgeLayout: Boolean,
    cache: ShellShapeCache
): Modifier {
    val activeMainShadow = if (inputs.expanded.value) {
        (settings.shadowElevation * 1.5f * palette.shadowScale).dp
    } else {
        settings.shadowElevation.dp
    }
    // a translucent edge pill casts no shadow while collapsed
    val edgeTranslucent = isEdgeLayout && settings.opacity < 0.999f
    return islandShellShadow(
        { inputs.shellRadius.value }, { inputs.topRoundness.value }, activeMainShadow,
        {
            ShellLayerQuantize.fraction(
                inputs.shadowAlpha.value *
                    EdgePillRules.shellShadowShare(edgeTranslucent, inputs.expandProgress.value)
            )
        },
        edgeSide,
        { inputs.squeeze.value },
        cache
    )
}

private fun Modifier.reportShellBounds(wiring: IslandWiring, ui: IslandInteractionState): Modifier =
    onGloballyPositioned { coords ->
        val b = coords.boundsInWindow()
        val rect = Rect(
            b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt()
        )
        if (wiring.view.expanded) {
            // the shell at rest (a tap swap moves it)
            if (!ui.tapSwapActive) ui.shellBoundsWin = b
            wiring.actions.expand.reportSurfaceBounds(rect)
        } else {
            // Issue #58 : coquille repliée, pulse élargi compris,
            // pour que le relais tactile couvre le texte défilant.
            // Au repos les bornes ne changent pas : aucun appel.
            wiring.actions.expand.reportCollapsedSurfaceBounds(rect)
        }
    }

/** The swap's width spring: the plain collapse's, except on the edge pill whose width is its thickness. */
internal fun swapWidthDamping(edgeLayout: Boolean): Float =
    if (edgeLayout) CollapseMotion.SETTLE_DAMPING else CollapseMotion.WIDTH_DAMPING

/** Forme constante du segment clip/ombre diagnostic (1.11.55). */
private val diagClipShape = RoundedCornerShape(16.dp)
