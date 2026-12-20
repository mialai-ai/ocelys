/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Pulsation économe (batterie, 1.11.5) : au lieu d'une transition
 * infinie qui demande une image à chaque vsync (60 à 90 par seconde)
 * pour un simple fondu, la phase avance par pas de 200 ms. Le rendu
 * reste une pulsation lisible, pour environ 5 images par seconde.
 * À lire en phase de dessin (graphicsLayer/Canvas) pour ne pas
 * recomposer la surface à chaque pas.
 */

package com.agupta07505.smartisland.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay

/**
 * Phase triangulaire 0 → 1 → 0 par pas discrets.
 * [periodMs] = durée d'un aller simple, [stepMs] = pas de mise à jour.
 */
@Composable
internal fun rememberSteppedPulse(
    active: Boolean,
    periodMs: Long = 800L,
    stepMs: Long = 200L
): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active, periodMs, stepMs) {
        if (!active) {
            phase.floatValue = 0f
            return@LaunchedEffect
        }
        val steps = (periodMs / stepMs).coerceAtLeast(1L).toInt()
        var tick = 0
        while (true) {
            delay(stepMs)
            tick = (tick + 1) % (steps * 2)
            phase.floatValue = if (tick <= steps) {
                tick.toFloat() / steps
            } else {
                (steps * 2 - tick).toFloat() / steps
            }
        }
    }
    return phase
}
