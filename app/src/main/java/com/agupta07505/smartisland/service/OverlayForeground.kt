/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-048 (notification permanente héritée du clone) :
 * enquête — le fichier d'origine du clone Smart Island était
 * identique, mot pour mot, à celui-ci avant correction : le service
 * de premier plan existait donc depuis la base de la refonte, pas
 * depuis une version récente. Il est devenu visible quand son
 * démarrage a réussi depuis un contexte autorisé (reprises du cycle
 * de vie, dont la restauration après fermeture depuis les récents
 * de la 1.4.2) et que l'autorisation d'afficher des notifications
 * était accordée ; avant, l'échec silencieux ou l'autorisation
 * absente le cachaient.
 *
 * Suppression, pas simple renommage : l'île et les gestes vivent
 * dans le service d'accessibilité, lié par Android, et l'écoute des
 * notifications dans le service d'écoute, lui aussi lié par le
 * système. Aucun des deux n'a besoin d'un service de premier plan
 * pour survivre — la quiescence écran éteint (BUG-020, 1.3.2)
 * arrêtait déjà le premier plan à chaque extinction et tout
 * repartait à l'allumage, ce qui le prouve sur l'appareil même.
 * Le premier plan ne faisait qu'ajouter une notification
 * permanente inutile. Il ne reste ici que le nettoyage de l'ancien
 * canal, une fois, pour que la notification disparaisse aussi des
 * réglages système. Les appels historiques du service deviennent
 * des no-op documentés plutôt qu'un grand nettoyage risqué du
 * cycle de vie.
 */

package com.agupta07505.smartisland.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import com.agupta07505.smartisland.util.runCatchingLogged

internal class OverlayForeground(
    private val service: Service,
    @Suppress("UNUSED_PARAMETER") isDestroyed: () -> Boolean
) {
    private var legacyChannelCleaned = false

    /** Ancien nom gardé pour les appels existants : nettoie le canal hérité. */
    fun createChannel() {
        if (legacyChannelCleaned) return
        legacyChannelCleaned = true
        runCatchingLogged(TAG, "legacy foreground channel cleanup failed") {
            val nm = service.getSystemService(Context.NOTIFICATION_SERVICE)
                as? NotificationManager
            // Supprimer le canal retire aussi toute notification
            // permanente encore affichée depuis l'ancienne version.
            nm?.deleteNotificationChannel(LEGACY_CHANNEL_ID)
            nm?.cancel(LEGACY_NOTIFICATION_ID)
        }
    }

    /** Plus de premier plan : le service d'accessibilité lié suffit. */
    fun ensureStarted() = Unit

    /** Plus rien à arrêter ; la quiescence écran éteint est inchangée. */
    fun stopSafely() = Unit

    private companion object {
        const val TAG = "SmartIslandOverlayService"
        const val LEGACY_NOTIFICATION_ID = 8105
        const val LEGACY_CHANNEL_ID = "smart_island_overlay"
    }
}
