/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.NotificationListenerService.Ranking
import android.service.notification.NotificationListenerService.RankingMap
import android.service.notification.StatusBarNotification
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandEvent
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.TransferKind
import com.agupta07505.smartisland.util.CallStyleExtras
import com.agupta07505.smartisland.util.NotificationFilter
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.toIslandMode
import com.agupta07505.smartisland.util.transferKind

/**
 * Whether a notification may reach the island and whether it leaves the system shade: the disabled-event and
 * package rules, the silent check, the island-only rule. Decides and changes nothing, cancelling,
 * tracing and scheduling stay with the listener service, which hands in the live [settings]
 */
internal class NotificationAdmission(
    private val service: NotificationListenerService,
    private val settings: () -> SmartIslandSettings
) {
    fun isBlockedByDoNotDisturb(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
        filterOverride: Int? = null,
        capturedRanking: CapturedNotificationRanking? = null
    ): Boolean = NotificationDndPolicy.isBlocked(service, settings(), sbn, rankingMap, filterOverride, capturedRanking)

    fun isSilent(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
        capturedRanking: CapturedNotificationRanking? = null
    ): Boolean {
        // BUG-071 : pense-bête présent dans l'île mais à sa juste importance : silencieux, pas promu comme notification importante.
        if (NotificationModeRules.isStickyNote(sbn.packageName, sbn.notification.category)) {
            return true
        }
        if (capturedRanking != null) return NotificationModeRules.isSilentImportance(capturedRanking.importance)
        val rMap = rankingMap ?: runCatchingLogged(TAG, "Failed to get current ranking") { service.currentRanking }
            ?: return false
        val ranking = Ranking()
        if (!rMap.getRanking(sbn.key, ranking)) return false
        return NotificationModeRules.isSilentImportance(ranking.importance)
    }

    fun shouldSuppress(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
        filterOverride: Int? = null
    ): Boolean = suppressionReason(sbn, rankingMap, filterOverride) != null

    /**
     * Batterie : verdict d'un post classé une seule fois (raison +
     * mode), partagé entre trace, masquage synchrone du volet et
     * construction de la carte. [settingsRef] est l'identité des
     * réglages utilisés : si les réglages ont changé depuis, le
     * verdict ne doit pas être réutilisé, il est recalculé une fois.
     */
    class Verdict(
        val settingsRef: SmartIslandSettings,
        val reason: String?,
        val mode: IslandMode
    )

    fun verdict(sbn: StatusBarNotification, settings: SmartIslandSettings): Verdict {
        val mode = sbn.notification.toIslandMode(
            sbn,
            settings.liveActivitiesEnabled,
            settings.navigationEnabled,
            settings.deviceType
        )
        if (settings.disabledEvents.isNotEmpty()) {
            val event = listenerEventFor(sbn.notification, mode, sbn.packageName)
            if (event != null && settings.isEventDisabledEverywhere(event.id)) {
                return Verdict(settings, "event-disabled-everywhere(${event.id})", mode)
            }
        }
        val reason = NotificationFilter.suppressionReason(
            sbn,
            service.packageManager,
            settings.liveActivitiesEnabled,
            settings.navigationEnabled,
            settings.disabledNotificationPackages,
            settings.deviceType,
            knownMode = mode,
            isSystemLevel = ::isSystemLevelPackage
        )
        return Verdict(settings, reason, mode)
    }

    // Batterie : le test « paquet système » faisait un IPC
    // PackageManager à chaque classification. Cache LRU borné,
    // échecs de lecture jamais cachés.
    private val systemLevelCache = object : LinkedHashMap<String, Boolean>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Boolean>?): Boolean =
            size > MAX_SYSTEM_LEVEL_CACHE
    }

    fun isSystemLevelPackage(packageName: String): Boolean {
        synchronized(systemLevelCache) { systemLevelCache[packageName]?.let { return it } }
        val result = NotificationFilter.systemLevelPackageOrNull(packageName, service.packageManager)
            ?: return false
        synchronized(systemLevelCache) { systemLevelCache[packageName] = result }
        return result
    }

    fun isThirdPartyApp(packageName: String): Boolean = !isSystemLevelPackage(packageName)

    /** Rule that keeps [sbn] off the island, or null when it may be shown. */
    fun suppressionReason(
        sbn: StatusBarNotification,
        rankingMap: RankingMap? = null,
        filterOverride: Int? = null
    ): String? = verdict(sbn, settings()).reason

    fun listenerEventFor(notification: Notification, mode: IslandMode, packageName: String): IslandEvent? =
        IslandEvent.forListenerMode(
            mode,
            transferKind = if (mode == IslandMode.DownloadUpload) {
                notification.transferKind(packageName)
            } else {
                TransferKind.DOWNLOAD
            }
        )

    fun shouldBeIslandOnly(notification: Notification, mode: IslandMode): Boolean =
        NotificationModeRules.isIslandOnly(mode) { CallStyleExtras.isRinging(notification) }

    fun shouldHideFromShade(notification: Notification, mode: IslandMode, packageName: String): Boolean {
        // BUG-020/071 : un pense-bête admis (catégorie rappel,
        // Notinotes) reste dans le volet à sa juste importance.
        // L'annuler faisait reposter l'application en boucle
        // (post -> carte -> annulation -> repost), CPU à la clé.
        if (NotificationModeRules.isStickyNote(packageName, notification.category)) return false
        if (!shouldBeIslandOnly(notification, mode)) return false
        val event = listenerEventFor(notification, mode, packageName) ?: return true
        return !settings().isEventDisabledSomewhere(event.id)
    }

    private companion object {
        const val TAG = "SmartIslandNotificationListener"
        const val MAX_SYSTEM_LEVEL_CACHE = 128
    }
}
