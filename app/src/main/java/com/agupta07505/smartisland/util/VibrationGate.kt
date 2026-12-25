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

    /** Historique des dernières vibrations pour diagnostic (#44). */
    data class VibrationEntry(
        val timestampMs: Long,
        val source: String,
        val allowed: Boolean,
        val vibrated: Boolean
    )

    private val history = java.util.Collections.synchronizedList(
        java.util.ArrayList<VibrationEntry>()
    )
    private const val MAX_HISTORY = 100

    fun history(): List<VibrationEntry> = synchronized(history) { history.toList() }
    fun clearHistory() = synchronized(history) { history.clear() }

    private fun log(source: String, allowed: Boolean, vibrated: Boolean) {
        synchronized(history) {
            history.add(VibrationEntry(System.currentTimeMillis(), source, allowed, vibrated))
            while (history.size > MAX_HISTORY) history.removeAt(0)
        }
    }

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

    /** Retour haptique d'une vue, coupé selon les deux coches. */
    fun perform(view: View, constant: Int) {
        val allowed = shouldVibrate(view.context)
        // #44 : journaliser le résultat réel, pas une supposition.
        val vibrated = allowed && view.performHapticFeedback(constant)
        log("perform($constant)", allowed, vibrated)
    }

    /** Vibration directe (urgence, minuteur), même garde-fou. */
    fun vibrate(context: Context, effect: VibrationEffect) {
        val allowed = shouldVibrate(context)
        if (!allowed) {
            log("vibrate", false, false)
            return
        }
        val vibrator = vibratorOf(context)
        if (vibrator == null) {
            log("vibrate", true, false)
            return
        }
        runCatching {
            if (vibrator.hasVibrator()) {
                vibrator.vibrate(effect)
                log("vibrate", true, true)
            } else {
                log("vibrate", true, false)
            }
        }.onFailure {
            log("vibrate", true, false)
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
