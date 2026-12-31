/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Motifs haptiques distincts (idée 37, 1.6.0) : opt-in, désactivés
 * par défaut. Quand ils sont actifs, un motif global s'applique,
 * avec exceptions par événement et par action, et une intensité
 * réglable. Les deux coches vibrations (Ne pas déranger et
 * silencieux, DEMANDE-008) passent par VibrationGate, point de
 * passage unique : aperçu compris, rien ne vibre dans le mode
 * dont la coche est active. Motifs courts (≤ 320 ms au
 * total) : coût batterie négligeable, aucun minuteur, aucun réveil.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.HapticEvent
import com.agupta07505.smartisland.model.HapticPattern

object HapticPatterns {

    fun enabled(context: Context): Boolean =
        ToolsStore.load(context).hapticPatternsEnabled

    /**
     * Joue le motif effectif d'un événement (exception d'action,
     * sinon d'événement, sinon global). Ne fait rien si la
     * fonctionnalité est désactivée : l'appelant garde alors son
     * retour habituel.
     */
    fun play(context: Context, event: HapticEvent, action: GestureAction? = null) {
        val tools = ToolsStore.load(context)
        if (!tools.hapticPatternsEnabled) return
        playPattern(
            context,
            tools.hapticPatternFor(event, action),
            tools.hapticIntensityPercent,
            source = "motif " + event.name +
                (action?.let { " (" + it.name + ")" } ?: "")
        )
    }

    /** Aperçu depuis les réglages : mêmes deux coches vibrations. */
    fun preview(context: Context, pattern: HapticPattern, intensityPercent: Float) {
        playPattern(context, pattern, intensityPercent, source = "aperçu de motif")
    }

    private fun playPattern(
        context: Context,
        pattern: HapticPattern,
        intensityPercent: Float,
        source: String
    ) {
        if (!VibrationGate.shouldVibrate(context)) {
            VibrationHistory.recordSuppressed(
                source,
                VibrationGate.lastDecision?.reason
                    ?: "refusée par la porte vibrations"
            )
            return
        }
        // Issue #44 : historique + regroupement des doubles.
        if (!VibrationHistory.claim(source)) return
        val (timings, amplitudes) = waveform(pattern, intensityPercent)
        runCatching {
            val vibrator = vibratorOf(context) ?: return
            if (!vibrator.hasVibrator()) return
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                // Sans contrôle d'amplitude : mêmes rythmes, force par défaut.
                VibrationEffect.createWaveform(timings, -1)
            }
            VibrationGate.vibrateTouch(context, effect)
        }
    }

    /**
     * Rythmes (ms, en commençant par une pause de 0) et amplitudes
     * 0..255, mises à l'échelle par l'intensité choisie.
     */
    private fun waveform(
        pattern: HapticPattern,
        intensityPercent: Float
    ): Pair<LongArray, IntArray> {
        val scale = (intensityPercent / 100f).coerceIn(0.2f, 1.5f)
        fun amp(value: Int): Int = (value * scale).toInt().coerceIn(1, 255)
        return when (pattern) {
            HapticPattern.Classic ->
                longArrayOf(0, 18) to intArrayOf(0, amp(150))
            HapticPattern.Tick ->
                longArrayOf(0, 10) to intArrayOf(0, amp(120))
            HapticPattern.DoubleTick ->
                longArrayOf(0, 12, 70, 12) to
                    intArrayOf(0, amp(150), 0, amp(150))
            HapticPattern.TripleTick ->
                longArrayOf(0, 10, 60, 10, 60, 10) to
                    intArrayOf(0, amp(140), 0, amp(140), 0, amp(180))
            HapticPattern.LongPulse ->
                longArrayOf(0, 90) to intArrayOf(0, amp(190))
            HapticPattern.Rising ->
                longArrayOf(0, 12, 60, 45) to
                    intArrayOf(0, amp(90), 0, amp(210))
            HapticPattern.Falling ->
                longArrayOf(0, 45, 60, 12) to
                    intArrayOf(0, amp(210), 0, amp(90))
        }
    }

    private fun vibratorOf(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE)
                as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
}
