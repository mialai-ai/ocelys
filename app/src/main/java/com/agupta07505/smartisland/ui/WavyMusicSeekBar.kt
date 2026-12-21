/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.util.AmbientAnimationName
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WavyMusicSeekBar(
    /** Read while drawing, a changing position redraws the bar without recomposing the card around it. */
    progress: () -> Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    waveColor: Color = Color.White,
    trackColor: Color = Color(0xFF667085),
    thumbColor: Color = Color.White,
    waveHeight: Dp = 8.dp,
    trackThickness: Dp = 4.dp,
    thumbRadius: Dp = 8.dp,
    /** Shade's thumb: a short vertical rounded bar instead of a dot. */
    pillThumb: Boolean = false,
    pillThumbWidth: Dp = 5.dp,
    pillThumbHeight: Dp = 18.dp
) {
    // Wave settles into a straight line when playback is paused, like the shade's bar
    val waveAmount by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = finiteSpec(tween(durationMillis = 350)),
        label = "waveAmount"
    )

    // Phase only ticks while the wave is visible (playing, or still settling flat), a paused flat bar runs no animation
    // so it asks for no frames
    val waveVisible = (isPlaying || waveAmount > 0f) && LocalCardShown.current
    // Onde lisse gardée telle quelle (petite animation simple,
    // négligeable) ; phase lue en dessin, aucune recomposition.
    // BUG-020 : phase en escalier de 50 ms, gatée par la carte
    // montrée et le gate central ; période d'origine conservée.
    val phaseState: State<Float> = rememberSteppedPhase(
        name = AmbientAnimationName.MusicWave,
        active = waveVisible,
        requestedActive = isPlaying || waveAmount > 0f,
        periodMs = 667L,
        from = 0f,
        to = 6.2831855f,
        restingValue = 0f
    )

    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            // BUG-080 : la barre revendique le toucher dès l'appui, avant
            // le seuil de glissement du pager parent. Sans cela, le swipe
            // horizontal partait vers la notification suivante et la
            // lecture ne bougeait jamais. Hors de cette zone bornée, le
            // swipe de carte reste inchangé.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    dragProgress = (down.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    var released = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            change.consume()
                            dragProgress =
                                (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            if (!change.pressed) {
                                released = true
                                break
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                    if (released) onSeek(dragProgress)
                }
            }
    ) {
        val phase = phaseState.value
        val width = size.width
        val height = size.height
        val progressX = (if (isDragging) dragProgress else progress()) * width

        val baselineY = height / 2f
        val baseThicknessPx = trackThickness.toPx()
        val maxWaveHeightPx = waveHeight.toPx() * waveAmount
        val thumbRadiusPx = thumbRadius.toPx()

        val remainingWidth = width - progressX
        if (remainingWidth > 0) {
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(progressX, baselineY - baseThicknessPx / 2f),
                size = Size(remainingWidth, baseThicknessPx),
                cornerRadius = CornerRadius(baseThicknessPx / 2f, baseThicknessPx / 2f)
            )
        }

        if (progressX > 0) {
            drawWave(progressX, baselineY, baseThicknessPx, maxWaveHeightPx, phase, waveColor)
        }

        if (pillThumb) {
            val pillW = pillThumbWidth.toPx()
            val pillH = pillThumbHeight.toPx()
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(progressX - pillW / 2f, baselineY - pillH / 2f),
                size = Size(pillW, pillH),
                cornerRadius = CornerRadius(pillW / 2f, pillW / 2f)
            )
        } else {
            drawCircle(
                color = thumbColor,
                radius = thumbRadiusPx,
                center = Offset(progressX, baselineY)
            )
        }
    }
}

private fun DrawScope.drawWave(
    progressX: Float,
    baselineY: Float,
    baseThicknessPx: Float,
    maxWaveHeightPx: Float,
    phase: Float,
    waveColor: Color
) {
    val path = Path()
    val startX = 0f
    val endX = progressX

    path.arcTo(
        rect = Rect(
            left = startX,
            top = baselineY - baseThicknessPx / 2f,
            right = startX + baseThicknessPx,
            bottom = baselineY + baseThicknessPx / 2f
        ),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 180f,
        forceMoveTo = true
    )

    val transitionWidthPx = WAVE_FADE_WIDTH.toPx()

    val pathStartX = startX + baseThicknessPx / 2f
    if (endX > pathStartX) {
        for (xInt in pathStartX.toInt()..endX.toInt()) {
            val x = xInt.toFloat()

            val dampLeft = ((x - pathStartX) / transitionWidthPx).coerceIn(0f, 1f)
            val dampRight = ((endX - x) / transitionWidthPx).coerceIn(0f, 1f)
            val damp = dampLeft * dampRight

            // 2 sine frequencies for an organic wave
            val waveVal = sin(x * WAVE_FREQ_1 - phase) * 0.6f + cos(x * WAVE_FREQ_2 + phase * 1.3f) * 0.4f
            val normalizedWave = (waveVal + 1f) / 2f

            val y = baselineY - (baseThicknessPx / 2f) - (maxWaveHeightPx * damp * normalizedWave)
            path.lineTo(x, y)
        }
    }

    path.lineTo(progressX, baselineY + baseThicknessPx / 2f)

    path.lineTo(pathStartX, baselineY + baseThicknessPx / 2f)

    path.close()

    drawPath(
        path = path,
        color = waveColor,
        style = Fill
    )
}

private val WAVE_FADE_WIDTH = 24.dp
private const val WAVE_FREQ_1 = 0.04f
private const val WAVE_FREQ_2 = 0.02f
