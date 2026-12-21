/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Pense-bête par geste (BUG-034) : notification locale épinglée
 * (ongoing, importance basse, sans son) jusqu'à l'action explicite
 * « Terminer » de l'utilisateur, dans la notification ou dans un
 * panneau. Aucune expiration, aucun effacement silencieux : si la
 * permission notifications manque, le pense-bête reste enregistré
 * et visible dans les panneaux, et l'écran le dit. Permission
 * POST_NOTIFICATIONS déjà existante, aucune nouvelle, aucun réseau.
 */

package com.agupta07505.smartisland.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.agupta07505.smartisland.MainActivity
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.ReminderItem
import com.agupta07505.smartisland.receiver.ReminderActionReceiver

object ReminderNotifications {
    // BUG-073 : canal reconnu par l'écouteur pour admettre les
    // pense-bêtes Ocelys dans l'île malgré l'exclusion du propre
    // paquet (les autres notifications Ocelys restent exclues).
    internal const val CHANNEL_ID = "ocelys_reminders"
    private const val NOTIFICATION_ID = 7201

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    /**
     * Épingle [reminder]. Faux si la permission manque : l'appelant
     * garde le pense-bête enregistré et explique, rien n'est perdu.
     */
    fun post(context: Context, reminder: ReminderItem): Boolean {
        if (!canPost(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java)
            ?: return false
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.tools_reminder_channel),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    context.getString(R.string.tools_reminder_channel_desc)
                setShowBadge(false)
            }
        )
        val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_DONE
            putExtra(ReminderActionReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val donePending = PendingIntent.getBroadcast(
            context,
            reminder.id.hashCode(),
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPending = PendingIntent.getActivity(
            context,
            reminder.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_smart_island)
            .setContentTitle(
                context.getString(R.string.tools_reminder_notification_title)
            )
            .setContentText(reminder.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.text))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            // Épinglée : pas de balayage accidentel, seul « Terminer »
            // (ou le panneau) la retire, avec le pense-bête.
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(
                if (reminder.createdAtMs > 0L) reminder.createdAtMs
                else System.currentTimeMillis()
            )
            // Contenu masqué sur l'écran de verrouillage si
            // l'utilisateur a choisi de masquer les contenus sensibles.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openPending)
            .addAction(
                R.drawable.ic_task_check,
                context.getString(R.string.tools_reminder_done),
                donePending
            )
            .build()
        // Tag = identifiant du pense-bête : une notification par
        // pense-bête, retirable individuellement, sans collision.
        manager.notify(reminder.id, NOTIFICATION_ID, notification)
        return true
    }

    fun cancel(context: Context, reminderId: String) {
        context.getSystemService(NotificationManager::class.java)
            ?.cancel(reminderId, NOTIFICATION_ID)
    }

    /**
     * Ré-épingle tous les pense-bêtes (activation, redémarrage,
     * connexion du service, ouverture de l'app). DEMANDE-018 :
     * idempotent — même tag (identifiant du pense-bête) et même id,
     * Android remplace la notification existante au lieu d'en créer
     * une deuxième, donc aucun doublon quel que soit le nombre de
     * restaurations. Importance basse, silencieux, présent dans
     * l'île à sa juste importance ; seul « Terminer » retire.
     * Limite honnête : seuls les pense-bêtes créés dans Ocelys sont
     * restaurés ; ceux d'une autre application (Notinotes) doivent
     * être repostés par cette application après un redémarrage.
     */
    fun postAll(context: Context) {
        val tools = ToolsStore.load(context)
        if (!tools.reminderEnabled) return
        tools.reminders.forEach { post(context, it) }
    }

    /**
     * Retire les notifications épinglées sans toucher aux
     * pense-bêtes enregistrés (désactivation de l'option) : ils
     * restent visibles dans les panneaux et reviendront si
     * l'option est réactivée. Jamais de perte silencieuse.
     */
    fun cancelAll(context: Context) {
        ToolsStore.load(context).reminders.forEach { cancel(context, it.id) }
    }

    /**
     * « Terminer » explicite : retire le pense-bête et sa
     * notification. Appelé seulement depuis le bouton de la
     * notification ou des panneaux.
     */
    fun finish(context: Context, reminderId: String) {
        val tools = ToolsStore.load(context)
        if (tools.reminders.any { it.id == reminderId }) {
            ToolsStore.save(
                context,
                tools.copy(
                    reminders = tools.reminders.filterNot { it.id == reminderId }
                )
            )
        }
        cancel(context, reminderId)
    }
}
