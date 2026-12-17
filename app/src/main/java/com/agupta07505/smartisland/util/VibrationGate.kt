/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Pas de vibration en mode silencieux (1.3.0, demande de Miai) :
 * point de passage unique de toutes les vibrations d'Ocelys — île
 * (IslandHaptics), gestes de bord, éléments, panneaux et lanceur
 * (retours haptiques Compose), mode une main, automatisation (via
 * les actions qu'elle déclenche), confirmation d'urgence et
 * minuteur. Le mode sonore est relu à chaque vibration, jamais mis
 * en cache : passer en silencieux ou en sortir vaut immédiatement,
 * sans redémarrage. Seul le mode silencieux coupe ; le mode
 * vibration, lui, vibre évidemment. Réglage explicite dans Gestes,
 * carte Retour par vibration, activé par défaut, exporté/importé
 * avec les réglages Outils.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import com.agupta07505.smartisland.data.ToolsStore

object VibrationGate {

    /** Vrai si Ocelys peut vibrer maintenant, réglage et mode sonore lus à l'instant. */
    fun shouldVibrate(context: Context): Boolean {
        if (!ToolsStore.load(context).noVibrationInSilentMode) return true
        val audio = context.getSystemService(AudioManager::class.java)
            ?: return true
        return audio.ringerMode != AudioManager.RINGER_MODE_SILENT
    }

    /** Retour haptique d'une vue, coupé en mode silencieux si le réglage est actif. */
    fun perform(view: View, constant: Int) {
        if (shouldVibrate(view.context)) {
            view.performHapticFeedback(constant)
        }
    }

    /** Vibration directe (urgence, minuteur), même garde-fou. */
    fun vibrate(context: Context, effect: VibrationEffect) {
        if (!shouldVibrate(context)) return
        runCatching {
            val vibrator = vibratorOf(context) ?: return
            if (vibrator.hasVibrator()) vibrator.vibrate(effect)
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
