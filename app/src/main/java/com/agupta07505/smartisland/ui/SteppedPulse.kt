/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

/**
 * Pulsation lisse d'un petit glyphe visible (enregistrement, minuteur,
 * flèche de transfert). Directive de Miai (2026-12-20) : une petite
 * animation simple n'est pas un problème de batterie et ne doit pas être
 * dégradée pour un gain négligeable. On garde donc le rendu d'origine ;
 * l'optimisation gratuite est seulement de lire la valeur en phase de
 * dessin (graphicsLayer/Canvas) pour ne pas recomposer la pilule.
 * Inactif (pause, animations système coupées, carte terminée) : aucune
 * transition, valeur figée.
 */
@Composable
internal fun rememberSmoothPulse(
    active: Boolean,
    periodMs: Long,
    reverse: Boolean = true
): State<Float> {
    if (!active) return remember { mutableFloatStateOf(1f) }
    val transition = rememberInfiniteTransition(label = "smoothPulse")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (if (reverse) periodMs / 2 else periodMs).toInt(),
                easing = LinearEasing
            ),
            repeatMode = if (reverse) RepeatMode.Reverse else RepeatMode.Restart
        ),
        label = "smoothPulseValue"
    )
}
