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

    /** Dernière décision, diagnostic borné sans donnée privée. */
    data class Decision(
        val atMs: Long,
        val allowed: Boolean,
        val ringerMode: Int,
        val internalRingerMode: Int,
        val zenMode: Int,
        val dndFilter: Int?,
        val zenRingerLevel: Int?,
        val silentActive: Boolean,
        val dndActive: Boolean,
        val noVibrationInSilentMode: Boolean,
        val noVibrationInDndMode: Boolean,
        val reason: String
    )

    @Volatile
    var lastDecision: Decision? = null
        private set

    /**
     * Vrai si Ocelys peut vibrer maintenant. BUG-089 : les deux
     * conditions sont indépendantes et cumulables. Si le
     * silencieux ET Ne pas déranger sont actifs, chaque coche
     * peut couper seule ; l'ancienne précédence « Ne pas
     * déranger décide seul » laissait vibrer en silencieux quand
     * seule la coche silencieux était cochée (logs 2026-12-31 :
     * ringerMode=0, zenMode=1, dndFilter=2).
     *
     * Distinction DND seul / silencieux sous-jacent : certains
     * appareils présentent Ne pas déranger comme un mode sonore
     * silencieux externe. Le mode interne (`mode_ringer`, sinon
     * `zen_mode_ringer_level`, valeur d'avant l'entrée en zen)
     * dit si le silencieux est réellement posé dessous : interne
     * vibration/normal = silencieux seulement présenté par le
     * DND, donc la coche silencieux ne coupe pas ; interne
     * silencieux ou inconnu = silencieux actif.
     */
    fun shouldVibrate(context: Context): Boolean {
        val tools = ToolsStore.load(context)
        val audio = context.getSystemService(AudioManager::class.java)
        val ringerMode = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val filter = quietly {
            context.getSystemService(NotificationManager::class.java)
                ?.currentInterruptionFilter
        }
        val zenMode = quietly {
            Settings.Global.getInt(context.contentResolver, "zen_mode", -1)
        } ?: -1
        val internalRingerMode = quietly {
            Settings.System.getInt(context.contentResolver, "mode_ringer", -1)
        } ?: -1
        val zenRingerLevel = quietly {
            Settings.Global.getString(
                context.contentResolver, "zen_mode_ringer_level"
            )?.toIntOrNull()
        }
        val dndActive = filter != null && DndModes.filterActive(filter) &&
            zenMode != 0
        val silentActive = VibrationPolicy.silentActive(
            ringerMode = ringerMode,
            internalRingerMode = internalRingerMode,
            zenRingerLevel = zenRingerLevel
        )
        val allowed = VibrationPolicy.shouldVibrate(
            noVibrationInSilentMode = tools.noVibrationInSilentMode,
            noVibrationInDndMode = tools.noVibrationInDndMode,
            silentActive = silentActive,
            dndActive = dndActive
        )
        val reason = when {
            allowed -> "autorisée"
            silentActive && tools.noVibrationInSilentMode &&
                dndActive && tools.noVibrationInDndMode ->
                "refusée : silencieux et Ne pas déranger cochés"
            silentActive && tools.noVibrationInSilentMode ->
                "refusée : silencieux coché"
            else -> "refusée : Ne pas déranger coché"
        }
        lastDecision = Decision(
            atMs = System.currentTimeMillis(),
            allowed = allowed,
            ringerMode = ringerMode,
            internalRingerMode = internalRingerMode,
            zenMode = zenMode,
            dndFilter = filter,
            zenRingerLevel = zenRingerLevel,
            silentActive = silentActive,
            dndActive = dndActive,
            noVibrationInSilentMode = tools.noVibrationInSilentMode,
            noVibrationInDndMode = tools.noVibrationInDndMode,
            reason = reason
        )
        return allowed
    }

    /**
     * Retour haptique d'une vue, coupé selon les deux coches.
     * [source] nomme l'origine dans l'historique diagnostic
     * (issue #44) ; regroupement des doubles vibrations inclus.
     */
    fun perform(view: View, constant: Int, source: String = "retour haptique") {
        if (!shouldVibrate(view.context)) {
            VibrationHistory.recordSuppressed(
                source, lastDecision?.reason ?: "refusée par la porte vibrations"
            )
            return
        }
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
        if (!shouldVibrate(context)) {
            VibrationHistory.recordSuppressed(
                source, lastDecision?.reason ?: "refusée par la porte vibrations"
            )
            return
        }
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
        if (!shouldVibrate(context)) {
            VibrationHistory.recordSuppressed(
                source, lastDecision?.reason ?: "refusée par la porte vibrations"
            )
            return
        }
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
    /**
     * Silencieux réellement actif, pas seulement présenté par
     * Ne pas déranger : mode externe silencieux et mode interne
     * silencieux ou inconnu. Interne vibration (1) / normal (2)
     * prouve que le silencieux externe vient du DND seul.
     */
    fun silentActive(
        ringerMode: Int,
        internalRingerMode: Int,
        zenRingerLevel: Int?
    ): Boolean {
        if (ringerMode != AudioManager.RINGER_MODE_SILENT) return false
        val internal = when {
            internalRingerMode in 0..2 -> internalRingerMode
            zenRingerLevel != null && zenRingerLevel in 0..2 -> zenRingerLevel
            else -> -1
        }
        return internal == AudioManager.RINGER_MODE_SILENT || internal == -1
    }

    /** Toute condition active dont la coche est cochée bloque. */
    fun shouldVibrate(
        noVibrationInSilentMode: Boolean,
        noVibrationInDndMode: Boolean,
        silentActive: Boolean,
        dndActive: Boolean
    ): Boolean {
        if (silentActive && noVibrationInSilentMode) return false
        if (dndActive && noVibrationInDndMode) return false
        return true
    }
}
