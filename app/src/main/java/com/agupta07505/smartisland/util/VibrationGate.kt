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
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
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
        // Toujours lire les deux états : certains constructeurs
        // présentent Ne pas déranger comme un mode sonore
        // silencieux. Sans cette distinction, la seule coche
        // « silencieux » coupait aussi en Ne pas déranger, contre
        // le choix explicite de l'utilisateur (retour 2026-12-27).
        val audio = context.getSystemService(AudioManager::class.java)
        val ringerSilent = audio?.ringerMode ==
            AudioManager.RINGER_MODE_SILENT
        val filter = quietly {
            context.getSystemService(NotificationManager::class.java)
                ?.currentInterruptionFilter
        }
        val zenMode = quietly {
            Settings.Global.getInt(context.contentResolver, "zen_mode", -1)
        } ?: -1
        // Sur certains appareils, le silencieux seul présente aussi
        // un filtre d'interruption prioritaire. zen_mode distingue
        // le vrai Ne pas déranger (1/2/3) du silencieux (0) quand
        // il est lisible ; sinon repli sur le filtre.
        val dndActive = filter != null && DndModes.filterActive(filter) &&
            zenMode != 0
        return VibrationPolicy.shouldVibrate(
            noVibrationInSilentMode = tools.noVibrationInSilentMode,
            noVibrationInDndMode = tools.noVibrationInDndMode,
            ringerSilent = ringerSilent,
            dndActive = dndActive
        )
    }

    /**
     * Retour haptique d'une vue, coupé selon les deux coches.
     * [source] nomme l'origine dans l'historique diagnostic
     * (issue #44) ; regroupement des doubles vibrations inclus.
     */
    fun perform(view: View, constant: Int, source: String = "retour haptique") {
        if (!shouldVibrate(view.context)) return
        if (!VibrationHistory.claim(source)) return
        // Ne pas passer par View.performHapticFeedback : Android
        // peut l'ignorer en Ne pas déranger même quand
        // l'utilisateur a seulement coupé le silencieux. Un effet
        // tactile explicite respecte les deux coches ci-dessus.
        val effect = when (constant) {
            android.view.HapticFeedbackConstants.LONG_PRESS ->
                VibrationEffect.createOneShot(45L, 190)
            android.view.HapticFeedbackConstants.KEYBOARD_TAP,
            android.view.HapticFeedbackConstants.CLOCK_TICK ->
                VibrationEffect.createOneShot(10L, 120)
            else -> VibrationEffect.createOneShot(18L, 150)
        }
        vibrateTouch(view.context, effect)
    }

    /** Retour Compose, même règle que [perform]. */
    fun performCompose(context: Context, longPress: Boolean, source: String) {
        if (!shouldVibrate(context)) return
        if (!VibrationHistory.claim(source)) return
        vibrateTouch(
            context,
            if (longPress) VibrationEffect.createOneShot(45L, 190)
            else VibrationEffect.createOneShot(10L, 120)
        )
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
            vibrateTouch(context, effect)
        }
    }

    /**
     * Vibration tactile explicite, déjà autorisée par
     * [shouldVibrate]. L'usage tactile évite que Ne pas déranger
     * la traite comme une notification ou une sonnerie.
     */
    fun vibrateTouch(context: Context, effect: VibrationEffect) {
        // Défense en profondeur : même un appelant qui aurait
        // vérifié trop tôt ou contourné la garde ne peut pas
        // vibrer contre la coche silencieux/Ne pas déranger.
        if (!shouldVibrate(context)) return
        runCatching {
            val vibrator = vibratorOf(context) ?: return
            if (!vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                vibrator.vibrate(
                    effect,
                    VibrationAttributes.createForUsage(
                        VibrationAttributes.USAGE_TOUCH
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect)
            }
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

/** Décision pure des deux coches, testable sans Android. */
internal object VibrationPolicy {
    fun shouldVibrate(
        noVibrationInSilentMode: Boolean,
        noVibrationInDndMode: Boolean,
        ringerSilent: Boolean,
        dndActive: Boolean
    ): Boolean {
        if (dndActive) return !noVibrationInDndMode
        if (ringerSilent) return !noVibrationInSilentMode
        return true
    }
}
