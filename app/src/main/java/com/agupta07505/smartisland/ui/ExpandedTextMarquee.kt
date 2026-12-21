/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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

private class MarqueeState {
    var overflowPx by mutableIntStateOf(0)
    val offset = Animatable(0f)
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
 * Fluidité visible (retour de Miai le 2026-12-21, même combat
 * que l'animation musique) : défilement continu au vsync
 * (Animatable/tween linéaire), comme à l'origine, quand le texte
 * est réellement visible. Le pas discret de 42 ms (~24 pas/s)
 * était saccadé ; la cible batterie est les boucles invisibles,
 * pas les fps d'une petite animation visible. Borné par les
 * gates ci-dessus : carte fermée, surface masquée, volet,
 * plein écran ou écran éteint = aucune frame. Mêmes pauses
 * (900/1 200 ms), même vitesse, même durée minimale. Boucle
 * enregistrée au registre ambient (ExpandedMarquee, vsync
 * justifié visible seulement).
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
    // BUG-020 : clé débordement quantifié (seau 8 px), comme le
    // défilement pulse — un micro-écart ne relance pas le marquee.
    val overflowBucket = if (overflowPx <= 0) 0 else (overflowPx + 7) / 8
    LaunchedEffect(text, overflowBucket, gateOpen) {
        state.offset.snapTo(0f)
        if (!gateOpen || overflowPx <= 0) return@LaunchedEffect
        val overflowDp = overflowPx / density
        val scrollMs = (overflowDp / MARQUEE_DP_PER_SECOND * 1000f)
            .coerceAtLeast(MARQUEE_MIN_SCROLL_MS.toFloat())
        while (true) {
            delay(MARQUEE_START_PAUSE_MS)
            state.offset.animateTo(
                targetValue = overflowPx.toFloat(),
                animationSpec = tween(
                    durationMillis = scrollMs.toInt(),
                    easing = LinearEasing
                )
            )
            delay(MARQUEE_END_PAUSE_MS)
            // Retour au début d'un coup, comme à l'origine.
            state.offset.snapTo(0f)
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
        val bucketChanged = ((overflow + 7) / 8) != ((state.overflowPx + 7) / 8) ||
            (overflow == 0) != (state.overflowPx == 0)
        if (bucketChanged) {
            state.overflowPx = overflow
            onOverflowChange?.invoke(overflow > 0)
        }
        val rtl = layoutDirection == LayoutDirection.Rtl
        layout(width, placeable.height) {
            placeable.placeWithLayer(if (rtl) width - placeable.width else 0, 0) {
                translationX = if (rtl) state.offset.value else -state.offset.value
            }
        }
    }
}

private const val MARQUEE_DP_PER_SECOND = 40f
private const val MARQUEE_MIN_SCROLL_MS = 600
private const val MARQUEE_START_PAUSE_MS = 900L
private const val MARQUEE_END_PAUSE_MS = 1_200L
