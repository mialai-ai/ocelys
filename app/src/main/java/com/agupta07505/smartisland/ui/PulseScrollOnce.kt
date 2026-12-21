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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import com.agupta07505.smartisland.model.PulseScroll
import com.agupta07505.smartisland.util.AmbientAnimationName
import com.agupta07505.smartisland.util.SystemAnimScale
import kotlinx.coroutines.delay

/** The pulse's text reports here how long it needs to scroll through once (ms from now), see [PulseScroll]. */
internal val LocalPulseScrollNeed = staticCompositionLocalOf<(Long) -> Unit> { {} }

private class ScrollOnce {
    var overflowPx by mutableIntStateOf(0)
    val offset = Animatable(0f)
    var finished by mutableStateOf(false)
}

/**
 * A single-line text wider than its room scrolls to its end once and rests there (rules and speed:
 * model/PulseWidth.kt). Where [basicMarquee] loops forever, this tells the pulse how long the pass takes
 */
@Composable
internal fun Modifier.pulseScrollOnce(text: String): Modifier {
    val need = LocalPulseScrollNeed.current
    val density = LocalDensity.current.density
    // BUG-078 : pas de relance du défilement à chaque nouveau
    // libellé d'une même carte (progression qui ticke).
    val scroll = remember { ScrollOnce() }
    val overflowPx = scroll.overflowPx
    // DEMANDE-019 : défilement fluide continu au vsync quand la
    // pilule est visible (retour de Miai le 2026-12-21 : ne pas
    // dégrader le visible, la cible batterie est l'invisible).
    // Surface visible et animations système activées seulement.
    val animationsOff = SystemAnimScale.animationsOff()
    val gateOpen = LocalAmbientAnimationsEnabled.current && LocalCardShown.current && !animationsOff
    ReportAmbientAnimation(
        name = AmbientAnimationName.PulseTextScroll,
        requestedActive = overflowPx > 0 && !animationsOff,
        running = gateOpen && overflowPx > 0 && !scroll.finished
    )
    // BUG-020 : clé stable — texte + débordement quantifié (pas de
    // 8 px). Avant, overflowPx brut changeait d'1 px à chaque repost
    // ou micro-relayout et relançait tout le défilement au vsync.
    // Défilement visible fluide inchangé : même vitesse, même tween,
    // cible = débordement réel au lancement.
    val overflowBucket = if (overflowPx <= 0) 0 else (overflowPx + 7) / 8
    LaunchedEffect(text, overflowBucket, gateOpen) {
        scroll.finished = false
        scroll.offset.snapTo(0f)
        if (!gateOpen || overflowPx <= 0) return@LaunchedEffect
        val overflowDp = overflowPx / density
        delay(PulseScroll.START_DELAY_MS)
        // The pulse could close mid-scroll. Request time for the rest of the scroll and the pause at the end.
        need(PulseScroll.remainingMs(overflowDp))
        val scrollMs = PulseScroll.scrollMs(overflowDp).coerceAtLeast(1L)
        scroll.offset.animateTo(
            targetValue = overflowPx.toFloat(),
            animationSpec = tween(
                durationMillis = scrollMs.toInt(),
                easing = LinearEasing
            )
        )
        scroll.finished = true
    }
    return clipToBounds().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
        val width = placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
        val overflow = (placeable.width - width).coerceAtLeast(0)
        // N'écrit l'état que si le seau quantifié change (ou passage
        // à/zéro) : un micro-écart d'1 px ne recompose ni ne relance.
        val bucketChanged = ((overflow + 7) / 8) != ((scroll.overflowPx + 7) / 8) ||
            (overflow == 0) != (scroll.overflowPx == 0)
        if (bucketChanged) scroll.overflowPx = overflow
        val rtl = layoutDirection == LayoutDirection.Rtl
        layout(width, placeable.height) {
            placeable.placeWithLayer(if (rtl) width - placeable.width else 0, 0) {
                translationX = if (rtl) scroll.offset.value else -scroll.offset.value
            }
        }
    }
}
