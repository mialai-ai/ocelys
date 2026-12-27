/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Deux coches distinctes et combinables (DEMANDE-008, après le
 * silencieux seul de la 1.3.0) : désactiver les vibrations en
 * Ne pas déranger, et désactiver les vibrations en silencieux.
 * Chacune coupe de son côté ; si les deux sont cochées, l'un ou
 * l'autre mode suffit à couper. Point de passage unique de
 * toutes les vibrations d'Ocelys — île (IslandHaptics), motifs
 * haptiques (aperçu compris), gestes de bord, éléments,
 * panneaux et lanceur (retours haptiques Compose), mode une
 * main, automatisation (via les actions qu'elle déclenche),
 * confirmation d'urgence et minuteur.
 *
 * Fluidité/batterie : aucun écouteur, aucun minuteur, aucun
 * sondage. L'état du téléphone n'est lu qu'au moment même de
 * vibrer, et seulement pour la ou les coches actives : passer
 * en Ne pas déranger ou en silencieux (ou en sortir) vaut donc
 * immédiatement, sans redémarrage. Le mode vibration, lui,
 * vibre évidemment. Réglages explicites dans Gestes, carte
 * Retour par vibration, exportés/importés avec les réglages
 * Outils. En cas de lecture impossible, on laisse vibrer
 * (même repli qu'avant pour le mode sonore).
 */

package com.agupta07505.smartisland.util

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.View
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.DndModes

object VibrationGate {

    /**
     * Vrai si Ocelys peut vibrer maintenant. Les deux coches sont
     * indépendantes : chacune ne lit l'état du téléphone que si
     * elle est cochée, et chacune peut couper seule.
     */
    fun shouldVibrate(context: Context): Boolean {
        val tools = ToolsStore.load(context)
        if (tools.noVibrationInSilentMode) {
            val audio = context.getSystemService(AudioManager::class.java)
            if (audio != null &&
                audio.ringerMode == AudioManager.RINGER_MODE_SILENT
            ) {
                return false
            }
        }
        if (tools.noVibrationInDndMode) {
            val filter = quietly {
                context.getSystemService(NotificationManager::class.java)
                    ?.currentInterruptionFilter
            }
            // Même définition du Ne pas déranger que le reste
            // d'Ocelys (widget au repos, carte d'état) : filtre
            // prioritaire, silence total ou alarmes seulement.
            if (filter != null && DndModes.filterActive(filter)) {
                return false
            }
        }
        return true
    }

    /**
     * Retour haptique d'une vue, coupé selon les deux coches.
     * [source] nomme l'origine dans l'historique diagnostic
     * (issue #44) ; regroupement des doubles vibrations inclus.
     */
    fun perform(view: View, constant: Int, source: String = "retour haptique") {
        if (!shouldVibrate(view.context)) return
        if (!VibrationHistory.claim(source)) return
        view.performHapticFeedback(constant)
    }

    /**
     * Vibration directe (urgence, minuteur), même garde-fou.
     * Jamais avalée par le regroupement : ce sont les deux
     * vibrations qui doivent toujours partir.
     */
    fun vibrate(context: Context, effect: VibrationEffect, source: String = "vibration directe") {
        if (!shouldVibrate(context)) return
        VibrationHistory.recordUrgent(source)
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
