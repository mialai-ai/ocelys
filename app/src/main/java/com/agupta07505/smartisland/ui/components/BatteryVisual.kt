/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.Color
import com.agupta07505.smartisland.ui.rememberSteppedPhase
import com.agupta07505.smartisland.util.AmbientAnimationName
import kotlin.math.abs

enum class BatteryVisual { PluggedIn, PluggedOut, Full, Low, Hot, Saver }

/** Category decides, title / percentage heuristics are only a fallback. */
fun resolveBatteryVisual(category: String?, title: String?, pct: Float): BatteryVisual = when (category) {
    "battery_plugged_in" -> BatteryVisual.PluggedIn
    "battery_plugged_out" -> BatteryVisual.PluggedOut
    "battery_full" -> BatteryVisual.Full
    "battery_saver" -> BatteryVisual.Saver
    "battery_low" -> BatteryVisual.Low
    "battery_hot" -> BatteryVisual.Hot
    else -> {
        val t = title?.lowercase().orEmpty()
        when {
            t.contains("saver") -> BatteryVisual.Saver
            t.contains("low") || pct <= 20f -> BatteryVisual.Low
            else -> BatteryVisual.PluggedIn
        }
    }
}

private val LowRed = Color(0xFFFF4D5A)
private val SaverAmber = Color(0xFFFFB81F)

/** User's colour pushed to near full brightness, hue kept. */
fun batteryVisualColor(visual: BatteryVisual, userColor: Color): Color = when (visual) {
    BatteryVisual.Saver -> SaverAmber
    BatteryVisual.Low, BatteryVisual.Hot, BatteryVisual.PluggedOut -> LowRed
    else -> vivid(userColor)
}

/** [batteryVisualColor], or the colour the user gave the event ([overrideColor]) when it has one of its own. */
fun batteryVisualColor(visual: BatteryVisual, userColor: Color, overrideColor: Long?): Color =
    overrideColor?.let { Color(it) } ?: batteryVisualColor(visual, userColor)

/** Hue kept, a touch more saturated, brightness raised to at least [minValue] (HSV), alpha kept. */
fun vivid(color: Color, minValue: Float = 0.96f): Color {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (max <= 0f) return color
    val saturation = if (max == 0f) 0f else delta / max
    val hue = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta).mod(6f)
        max == g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    }
    val s = if (saturation < 0.05f) saturation else (saturation * 1.05f).coerceAtMost(1f)
    val v = maxOf(max, minValue)
    val c = v * s
    val x = c * (1f - abs(hue.mod(2f) - 1f))
    val m = v - c
    val (r1, g1, b1) = when (hue.toInt()) {
        0 -> Triple(c, x, 0f)
        1 -> Triple(x, c, 0f)
        2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c)
        4 -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m, color.alpha)
}

/** Low fades softly, Full and PluggedIn glow slowly, the rest stay solid. */
@Composable
fun rememberBatteryPulse(visual: BatteryVisual, shown: Boolean = true): State<Float> {
    // 1.8.0 : pas de transition infinie pour les états solides ni en
    // animations réduites. Batterie (BUG-020) : carte pré-composée mais
    // non montrée (LocalCardShown faux, comme l'enregistreur et la
    // musique) = aucune transition non plus.
    val pulsing = visual == BatteryVisual.Low || visual == BatteryVisual.Hot ||
        visual == BatteryVisual.PluggedOut || visual == BatteryVisual.Full ||
        visual == BatteryVisual.PluggedIn
    // BUG-020 : pulsation lente en escalier de 125 ms, gatée par la
    // visibilité (carte montrée + gate central) ; période, bornes et
    // easing d'origine conservés.
    val low = visual == BatteryVisual.Low || visual == BatteryVisual.Hot ||
        visual == BatteryVisual.PluggedOut
    return rememberSteppedPhase(
        name = AmbientAnimationName.BatteryPulse,
        active = shown && pulsing &&
            !com.agupta07505.smartisland.util.SystemAnimScale.animationsOff(),
        requestedActive = pulsing &&
            !com.agupta07505.smartisland.util.SystemAnimScale.animationsOff(),
        periodMs = if (low) 4_000L else 5_600L,
        reverse = true,
        from = if (low) 1f else 0.8f,
        to = if (low) 0.55f else 1f,
        restingValue = 1f,
        easing = FastOutSlowInEasing
    )
}
