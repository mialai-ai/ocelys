/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Bouton « Terminer » de la notification pense-bête (BUG-034) :
 * récepteur non exporté, atteint seulement par le PendingIntent
 * explicite de notre propre notification. C'est la seule voie,
 * avec les panneaux, qui retire un pense-bête.
 */

package com.agupta07505.smartisland.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.agupta07505.smartisland.service.ReminderNotifications
import com.agupta07505.smartisland.util.runCatchingLogged

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        runCatchingLogged("ReminderActionReceiver", "Reminder action failed") {
            if (intent.action != ACTION_DONE) return@runCatchingLogged
            val id = intent.getStringExtra(EXTRA_REMINDER_ID)
                ?.takeIf { it.isNotBlank() } ?: return@runCatchingLogged
            ReminderNotifications.finish(context, id)
        }
    }

    companion object {
        const val ACTION_DONE = "com.agupta07505.smartisland.action.REMINDER_DONE"
        const val EXTRA_REMINDER_ID = "reminder_id"
    }
}
