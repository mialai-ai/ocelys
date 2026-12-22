/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.ui.expanded.toneColor
import com.agupta07505.smartisland.util.AmbientAnimationName
import com.agupta07505.smartisland.util.ArtworkPalette
import com.agupta07505.smartisland.util.MediaArt
import com.agupta07505.smartisland.ui.IslandText as Text

@Composable
internal fun NotificationGlyph(notification: IslandNotification?,
        settings: SmartIslandSettings = SmartIslandSettings.Default) {
    val largeIcon = notification?.largeIcon
    val icon = notification?.icon
    val mainIcon = largeIcon ?: icon
    val sizeDp = settings.pillGlyphDp(22f)
    if (mainIcon != null) {
        Box(modifier = Modifier.size(sizeDp.dp)) {
            Image(
                bitmap = mainIcon.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
            if (largeIcon != null && icon != null) {
                Box(
                    modifier = Modifier
                        .size((sizeDp * (10f / 22f)).dp)
                        .align(Alignment.BottomEnd)
                        .background(Color.Black, CircleShape)
                        .padding(1.dp)
                ) {
                    Image(
                        bitmap = icon.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                    )
                }
            }
        }
    } else {
        val fallbackColor = if (notification?.mode == IslandMode.DownloadUpload) {
            settings.transferColor
        } else {
            settings.notificationDotColor
        }
        Box(
            modifier = Modifier
                .size(settings.pillGlyphDp(22f).dp)
                .clip(CircleShape)
                .background(Color(fallbackColor)),
            contentAlignment = Alignment.Center
        ) {
            val integration = integrationIcon(notification?.packageName)
            if (integration != null) {
                Icon(
                    integration, contentDescription = notification?.appName,
                    tint = Color.White, modifier = Modifier.size(14.dp)
                )
            } else {
                Text(
                    text = notification?.appName?.firstOrNull()?.uppercase() ?: "S",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private const val VISUALIZER_TONE = 78.0

private const val VISUALIZER_MIN_CHROMA = 28.0
private const val VISUALIZER_MAX_CHROMA = 62.0

@Composable
internal fun rememberArtworkVisualizerColor(notification: IslandNotification?, fallback: Color): Color {
    val artwork = notification?.let { MediaArt.glyphBitmap(it) }
    val tint = remember(artwork) { artwork?.let { ArtworkPalette.fromBitmap(it) } }
    val target = remember(tint, fallback) {
        if (tint == null) {
            fallback
        } else {
            toneColor(
                VISUALIZER_TONE,
                tint.chroma.toDouble().coerceIn(VISUALIZER_MIN_CHROMA, VISUALIZER_MAX_CHROMA),
                tint.labHue
            )
        }
    }
    val color by animateColorAsState(target, finiteSpec(tween(350)), label = "visualizer_tint")
    return color
}

@Composable
internal fun AudioVisualizer(
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val heights = listOf(0.3f to 0.9f, 0.5f to 1.0f, 0.2f to 0.7f)
        // BUG-020 (batterie) : en pause, aucune transition infinie —
        // avant, elle demandait une frame à chaque vsync même musique
        // arrêtée. Barres statiques, même rendu.
        if (!isPlaying) {
            heights.forEach { (min, _) ->
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 14.dp)
                        .graphicsLayer {
                            scaleY = min
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                        .clip(RoundedCornerShape(1.dp))
                        .background(color)
                )
            }
            return@Row
        }
        // Visualiseur à sa cadence d'origine ~18 img/s (pas de
        // 55 ms) : retour Miai 2026-12-21, ~9 img/s était saccadé
        // et moche ; le visible ne se dégrade pas, les économies
        // se cherchent dans l'invisible. Phase lue seulement en
        // phase de dessin (Canvas). BUG-020 :
        // gaté par la
        // visibilité — surface masquée ou carte fermée, barres
        // statiques et aucune boucle, reprise à la réapparition.
        val visualizerRequested = isPlaying &&
            !com.agupta07505.smartisland.util.SystemAnimScale.animationsOff()
        val visualizerRunning = visualizerRequested &&
            LocalAmbientAnimationsEnabled.current && LocalCardShown.current
        ReportAmbientAnimation(
            name = AmbientAnimationName.AudioVisualizer,
            requestedActive = visualizerRequested,
            running = visualizerRunning
        )
        if (!visualizerRunning) {
            heights.forEach { (min, _) ->
                Box(
                    modifier = Modifier
                        .size(width = 3.dp, height = 14.dp)
                        .graphicsLayer {
                            scaleY = min
                            transformOrigin = TransformOrigin(0.5f, 0.5f)
                        }
                        .clip(RoundedCornerShape(1.dp))
                        .background(color)
                )
            }
            return@Row
        }
        val phase = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        // BUG-020 (1.11.50) : nom lisible dans la trace d'écritures.
        com.agupta07505.smartisland.util.BatteryDiagnostics
            .labelState("phase visualiseur audio", phase)
        androidx.compose.runtime.LaunchedEffect(Unit) {
            // BUG-020 : grille commune de 55 ms — les tickers stepped
            // sont quantifiés en multiples de 55, leurs écritures
            // tombent sur les mêmes instants que le visualiseur,
            // cadence ~18 img/s inchangée.
            var t = 0f
            var dueMs = com.agupta07505.smartisland.util.CoalescedTickerMath
                .firstDueMs(android.os.SystemClock.elapsedRealtime(), 55L)
            while (true) {
                kotlinx.coroutines.delay(
                    (dueMs - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                )
                val steps = com.agupta07505.smartisland.util.CoalescedTickerMath.stepsDue(
                    android.os.SystemClock.elapsedRealtime(), dueMs, 55L
                ).coerceAtLeast(1L)
                dueMs = com.agupta07505.smartisland.util.CoalescedTickerMath
                    .advanceDueMs(dueMs, 55L, steps)
                t += 0.110f * steps
                phase.floatValue = t
            }
        }
        androidx.compose.foundation.Canvas(
            modifier = Modifier.size(width = 13.dp, height = 14.dp)
        ) {
            val t = phase.floatValue
            val barWidth = 3.dp.toPx()
            val gap = 2.dp.toPx()
            heights.forEachIndexed { index, (min, max) ->
                val period = (350 + index * 80) / 1000f
                val wave = kotlin.math.abs(((t / period) % 2f) - 1f)
                val fraction = min + (max - min) * (1f - wave)
                val barHeight = size.height * fraction
                drawRoundRect(
                    color = color,
                    topLeft = androidx.compose.ui.geometry.Offset(
                        index * (barWidth + gap), (size.height - barHeight) / 2f
                    ),
                    size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.dp.toPx())
                )
            }
        }
    }
}
