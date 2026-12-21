/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.app.Notification
import android.app.NotificationManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.agupta07505.smartisland.model.IslandMode

/** Decisions the notification listener makes from a mode, a removal reason or an importance alone. */
internal object NotificationModeRules {
    /** Whether the island replaces the system notification for this mode; [isRinging] is read for a call only. */
    fun isIslandOnly(mode: IslandMode, isRinging: () -> Boolean): Boolean {
        if (mode == IslandMode.IncomingCall) {
            if (!isRinging()) return false
        }
        if (mode == IslandMode.Music || mode == IslandMode.Navigation || mode == IslandMode.Timer
            || mode == IslandMode.Stopwatch ||
            mode == IslandMode.ScreenRecording || mode == IslandMode.AudioRecording
        ) {
            return false
        }
        return true
    }

    /** A group summary, apart from a call: apps like WhatsApp post 1 per conversation beside the message. */
    fun isGroupSummary(flags: Int, isCall: Boolean): Boolean =
        (flags and Notification.FLAG_GROUP_SUMMARY) != 0 && !isCall

    fun isPersistent(mode: IslandMode): Boolean =
        mode == IslandMode.Music ||
            mode == IslandMode.IncomingCall ||
            mode == IslandMode.Timer ||
            mode == IslandMode.Stopwatch ||
            mode == IslandMode.Navigation ||
            mode == IslandMode.LiveActivity ||
            mode == IslandMode.DownloadUpload ||
            mode == IslandMode.Hotspot ||
            mode == IslandMode.ScreenRecording ||
            mode == IslandMode.AudioRecording

    /** Wait before a removed card leaves the island, [cardMode] null when the island holds no such card. */
    fun removalDelayMs(cardMode: IslandMode?): Long =
        if (cardMode == IslandMode.ScreenRecording || cardMode == IslandMode.AudioRecording) 0L else 350L

    fun removalReasonName(reason: Int): String = when (reason) {
        NotificationListenerService.REASON_CLICK -> "click"
        NotificationListenerService.REASON_CANCEL -> "cancel"
        NotificationListenerService.REASON_CANCEL_ALL -> "cancel-all"
        NotificationListenerService.REASON_LISTENER_CANCEL -> "listener-cancel"
        NotificationListenerService.REASON_APP_CANCEL -> "app-cancel"
        NotificationListenerService.REASON_TIMEOUT -> "timeout"
        else -> "other"
    }

    /** Below the default importance, an unspecified one is not silent. */
    fun isSilentImportance(importance: Int): Boolean =
        importance != NotificationManager.IMPORTANCE_UNSPECIFIED &&
            importance < NotificationManager.IMPORTANCE_DEFAULT

    /**
     * BUG-071 : un pense-bête persistant est fait pour rester sous les
     * yeux. Son application le poste en importance basse (silencieux),
     * donc l'île le gardait dans la pile sans jamais le promouvoir
     * (absent de la synchronisation initiale). Nuance de Miai :
     * présent dans l'île, mais à sa juste importance, pas promu
     * comme notification importante (pas d'ouverture automatique).
     * Catégorie rappel et applications de notes épinglées connues
     * sont admises et synchronisées, en restant silencieuses.
     */
    fun isStickyNote(packageName: String, category: String?): Boolean =
        category == Notification.CATEGORY_REMINDER ||
            packageName in STICKY_NOTE_PACKAGES

    /**
     * BUG-073 : un pense-bête créé dans Ocelys lui-même. L'écouteur
     * exclut le propre paquet en bloc, donc il n'entrait jamais dans
     * l'île. Seul le canal pense-bête, en catégorie rappel, est
     * admis ; toute autre notification Ocelys reste exclue. Admis
     * comme pense-bête : présent à sa juste importance, silencieux,
     * jamais promu ni ouvert automatiquement, jamais annulé du volet.
     */
    fun isOwnReminder(
        packageName: String,
        ownPackage: String,
        category: String?,
        channelId: String?
    ): Boolean = packageName == ownPackage &&
        category == Notification.CATEGORY_REMINDER &&
        channelId == ReminderNotifications.CHANNEL_ID

    fun isOwnReminder(sbn: StatusBarNotification, ownPackage: String): Boolean =
        isOwnReminder(
            sbn.packageName, ownPackage,
            sbn.notification.category, sbn.notification.channelId
        )

    private val STICKY_NOTE_PACKAGES = setOf(
        "pl.revanmj.notinotes",
        "de.dlyt.yanndroid.notinotes"
    )
}
