/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.agupta07505.smartisland.util.AmbientAnimationName
import com.agupta07505.smartisland.util.SystemAnimScale
import kotlinx.coroutines.delay
import kotlin.math.min

private class MarqueeState {
    var overflowPx by mutableIntStateOf(0)
    var offsetPx by mutableFloatStateOf(0f)
}

/**
 * DEMANDE-019 : texte long d'une carte développée (titre de musique
 * au changement de piste, etc.) défilant comme dans Smart Island
 * d'origine, au lieu d'être tronqué par une ellipse.
 *
 * Batterie : le défilement ne tourne que carte réellement montrée
 * ([LocalCardShown]), surface visible ([LocalAmbientAnimationsEnabled],
 * faux plein écran, volet ouvert, pilule masquée, verrouillé masqué)
 * et animations du système activées. Écran éteint, la composition de
 * l'île est disposée et l'effet meurt avec elle. Texte qui tient :
 * aucune boucle. Sinon pause au début, défilement lent, pause à la
 * fin, retour au début.
 *
 * BUG-020 : plus d'Animatable/tween, qui demandait une frame à
 * chaque vsync pendant tout le défilement (source vsync non
 * enregistrée dans la mesure du 2026-12-21). Un ticker `delay`
 * avance par pas discrets de 42 ms, soit ~1,7 dp/pas à 40 dp/s :
 * mêmes pauses (900/1 200 ms), même vitesse, même durée minimale,
 * seul le pas de redessin est quantifié (~24 pas/s au lieu du
 * vsync) — le texte avance par petits sauts de ~1,7 dp, visibles de
 * près, au lieu d'un glissement continu. Boucle enregistrée au
 * registre ambient (ExpandedMarquee).
 */
@Composable
internal fun Modifier.expandedTextMarquee(
    text: String,
    onOverflowChange: ((Boolean) -> Unit)? = null
): Modifier {
    val animationsOff = SystemAnimScale.animationsOff()
    val gateOpen = LocalCardShown.current &&
        LocalAmbientAnimationsEnabled.current &&
        !animationsOff
    val density = LocalDensity.current.density
    val state = remember(text) { MarqueeState() }
    val overflowPx = state.overflowPx
    ReportAmbientAnimation(
        name = AmbientAnimationName.ExpandedMarquee,
        requestedActive = overflowPx > 0 && !animationsOff,
        running = gateOpen && overflowPx > 0
    )
    LaunchedEffect(text, overflowPx, gateOpen) {
        state.offsetPx = 0f
        if (!gateOpen || overflowPx <= 0) return@LaunchedEffect
        val overflowDp = overflowPx / density
        val scrollMs = (overflowDp / MARQUEE_DP_PER_SECOND * 1000f)
            .coerceAtLeast(MARQUEE_MIN_SCROLL_MS.toFloat())
        // Pas de ~1,7 dp (40 dp/s) ; débordement court : pas réduit
        // pour garder la durée minimale d'avant, pas plus vite.
        val stepPx = min(
            MARQUEE_STEP_DP * density,
            overflowPx * MARQUEE_STEP_MS / scrollMs
        ).coerceAtLeast(1f)
        while (true) {
            delay(MARQUEE_START_PAUSE_MS)
            while (state.offsetPx < overflowPx) {
                delay(MARQUEE_STEP_MS)
                state.offsetPx = min(overflowPx.toFloat(), state.offsetPx + stepPx)
            }
            delay(MARQUEE_END_PAUSE_MS)
            // Retour au début d'un coup, comme le snapTo d'avant.
            state.offsetPx = 0f
        }
    }
    return clipToBounds().layout { measurable, constraints ->
        val placeable = measurable.measure(
            constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
        )
        val width = if (constraints.hasBoundedWidth) {
            placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
        } else {
            placeable.width
        }
        val overflow = (placeable.width - width).coerceAtLeast(0)
        if (state.overflowPx != overflow) {
            state.overflowPx = overflow
            onOverflowChange?.invoke(overflow > 0)
        }
        val rtl = layoutDirection == LayoutDirection.Rtl
        layout(width, placeable.height) {
            placeable.placeWithLayer(if (rtl) width - placeable.width else 0, 0) {
                translationX = if (rtl) state.offsetPx else -state.offsetPx
            }
        }
    }
}

private const val MARQUEE_DP_PER_SECOND = 40f
private const val MARQUEE_STEP_MS = 42L
private const val MARQUEE_STEP_DP = 1.68f
private const val MARQUEE_MIN_SCROLL_MS = 600
private const val MARQUEE_START_PAUSE_MS = 900L
private const val MARQUEE_END_PAUSE_MS = 1_200L
