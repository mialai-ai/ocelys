/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.provider.Settings
import android.service.notification.StatusBarNotification
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.NotificationFilter
import com.agupta07505.smartisland.util.StaleCardSweep
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which active notifications the island picks up from the shade, by mode. */
internal object ShadeSyncRules {
    /** Waits between the passes that catch up on what the first one missed after a connect. */
    val INITIAL_RESYNC_DELAYS_MS = longArrayOf(1_500L, 3_500L)

    /** First sync: persistent live cards, loud notifications, and sticky notes (present, not promoted). */
    fun isPersistentOrLoud(
        mode: IslandMode,
        isSilent: () -> Boolean,
        isStickyNote: () -> Boolean = { false }
    ): Boolean =
        NotificationModeRules.isPersistent(mode) ||
            (mode == IslandMode.Notification && (!isSilent() || isStickyNote()))

    /** Modes the "import what is in the shade" command brings in. */
    fun isShadeImportMode(mode: IslandMode): Boolean = mode == IslandMode.Notification

    /** Modes the command that brings in 1 app's notifications accepts. */
    fun isSameAppImportMode(mode: IslandMode): Boolean =
        mode == IslandMode.Notification || mode == IslandMode.DownloadUpload
}

/** What the sync needs from the listener service: the shade, the live settings and the three things it does to a card. */
internal interface ShadeSyncHost {
    fun readActive(): Array<StatusBarNotification>?

    /** The settings the listener works with; the sync refreshes them from the repository on a full pass. */
    var settings: SmartIslandSettings

    fun overlayReady(): Boolean
    fun accessibilityEnabled(): Boolean
    fun alreadyShown(sbn: StatusBarNotification): Boolean
    fun hideSystemCopies(sbns: List<StatusBarNotification>)
    fun dropCard(key: String)
    fun post(
        sbn: StatusBarNotification,
        settings: SmartIslandSettings,
        verdict: NotificationAdmission.Verdict? = null
    )
    fun screenInteractive(): Boolean
    fun isConnected(): Boolean
    fun markPendingResync()
}

/**
 * Brings the island in line with the notifications in the system shade: the sync after the listener connects or the
 * island turns on, its later passes, the 2 import commands and the sweep of cards whose notification is gone.
 * It reads the shade and decides what to post; posting, hiding the system copy and dropping a card go through the
 * [ShadeSyncHost] the listener service implements, so the service keeps the listener lifecycle and the jobs.
 *
 * Batterie : les demandes sont coalescées. Une seule passe tourne à la
 * fois ; une demande arrivée pendant ce temps est fusionnée dans la
 * demande pendante (onlyMissing = a && b, import = a || b, passes
 * différées = max) au lieu de relire tout le volet. Chaque passe lit
 * un seul snapshot et en tire deux phases : candidates persistantes /
 * bruyantes, puis import des ordinaires dédupliquées par clé. Un échec
 * de lecture n'est pas un volet vide : rien n'est balayé ni importé et
 * la resynchronisation reste pendante.
 */
internal class NotificationShadeSync(
    private val context: Context,
    private val repository: SmartIslandSettingsRepository,
    private val notificationRepository: INotificationRepository,
    private val admission: NotificationAdmission,
    private val host: ShadeSyncHost,
    private val scope: CoroutineScope
) {
    private val packageName: String get() = context.packageName

    private data class Request(
        val trigger: String,
        val candidates: Boolean,
        val onlyMissing: Boolean,
        val importOrdinary: Boolean,
        val latePasses: Int,
        val sameAppPackage: String? = null
    ) {
        /** Fusion de deux demandes pendantes compatibles. */
        fun mergedWith(other: Request): Request = Request(
            trigger = "$trigger+${other.trigger}",
            candidates = candidates || other.candidates,
            onlyMissing = onlyMissing && other.onlyMissing,
            importOrdinary = importOrdinary || other.importOrdinary,
            latePasses = maxOf(latePasses, other.latePasses),
            sameAppPackage = sameAppPackage ?: other.sameAppPackage
        )

        fun compatibleWith(other: Request): Boolean =
            (sameAppPackage == null && other.sameAppPackage == null) ||
                (sameAppPackage != null && sameAppPackage == other.sameAppPackage)
    }

    private val lock = Any()
    private var running = false
    private val pending = ArrayDeque<Request>()

    private fun enqueue(request: Request) {
        val startWorker: Boolean
        synchronized(lock) {
            val last = pending.lastOrNull()
            if (last != null && last.compatibleWith(request)) {
                pending[pending.lastIndex] = last.mergedWith(request)
            } else {
                pending.addLast(request)
            }
            startWorker = !running
            if (startWorker) running = true
        }
        if (startWorker) {
            scope.launch {
                runSuspendCatchingLogged(TAG, "Shade sync worker failed") { runWorker() }
            }
        }
    }

    private suspend fun runWorker() {
        while (true) {
            val request = synchronized(lock) {
                val next = pending.removeFirstOrNull()
                if (next == null) running = false
                next
            } ?: return
            runSuspendCatchingLogged(TAG, "Shade sync pass failed") { runPass(request) }
            // Passes différées : seulement après une connexion du
            // listener (latePasses > 0 posé par cet appelant), gardées
            // écran et connexion.
            for (waitMs in ShadeSyncRules.INITIAL_RESYNC_DELAYS_MS.take(request.latePasses)) {
                delay(waitMs)
                if (!host.screenInteractive() || !host.isConnected()) {
                    host.markPendingResync()
                    break
                }
                runCatchingLogged(TAG, "Startup re-sync failed") { resyncMissingPersistentCards() }
            }
        }
    }

    /**
     * Sync after connect / island enabled / overlay started / screen
     * on. [latePasses] only for the listener-connected trigger.
     * [importOrdinary] folds the ordinary-notification import into the
     * same snapshot (screen-on catch-up).
     */
    fun initialSync(
        trigger: String,
        onlyMissing: Boolean,
        importOrdinary: Boolean = false,
        latePasses: Int = 0
    ) {
        enqueue(
            Request(
                trigger = trigger,
                candidates = true,
                onlyMissing = onlyMissing,
                importOrdinary = importOrdinary,
                latePasses = latePasses
            )
        )
    }

    fun importShadeNotifications() {
        enqueue(
            Request(
                trigger = "shade import",
                candidates = false,
                onlyMissing = true,
                importOrdinary = true,
                latePasses = 0
            )
        )
    }

    fun importSameAppNotifications(pkg: String) {
        if (pkg == packageName) return
        enqueue(
            Request(
                trigger = "same-app import",
                candidates = false,
                onlyMissing = true,
                importOrdinary = true,
                latePasses = 0,
                sameAppPackage = pkg
            )
        )
    }

    private suspend fun runPass(request: Request) {
        if (!host.screenInteractive()) {
            host.markPendingResync()
            return
        }
        val settings = if (request.candidates) {
            repository.listenerSettingsNow().also { host.settings = it }
        } else {
            host.settings
        }
        if (!settings.enabled) {
            if (request.candidates) {
                AppLogRecorder.i(
                    "ListenerLifecycle",
                    "initial sync (${request.trigger}) skipped: the island is switched off"
                )
            }
            return
        }

        // Un seul snapshot pour les deux phases et le balayage.
        // Échec de lecture != volet vide : ne rien balayer/importer,
        // garder la resynchronisation pendante.
        val snapshot = runCatchingLogged(TAG, "Failed to get active notifications") {
            host.readActive()?.toList()
        } ?: run {
            host.markPendingResync()
            return
        }

        if (request.candidates && AppLogRecorder.isRecording) {
            AppLogRecorder.i(
                "ListenerLifecycle",
                "initial sync (${request.trigger}): overlayReady=${host.overlayReady()} " +
                    "(accessibilityService=${host.accessibilityEnabled()}, " +
                    "canDrawOverlays=${Settings.canDrawOverlays(context)}) shadeCount=${snapshot.size}"
            )
        }

        val stored = notificationRepository.notifications.value.mapTo(HashSet()) { it.key }
        val postedKeys = HashSet<String>()

        if (request.candidates) {
            // Filtre des déjà stockées avant classification si onlyMissing.
            val candidates = snapshot
                .filter { it.packageName != packageName || NotificationModeRules.isOwnReminder(it, packageName) }
                .filter { !request.onlyMissing || it.key !in stored }
                .map { it to admission.verdict(it, settings) }
                .filter { (_, verdict) -> verdict.reason == null }
                .filter { (sbn, verdict) ->
                    ShadeSyncRules.isPersistentOrLoud(verdict.mode, { admission.isSilent(sbn) }) {
                        NotificationModeRules.isStickyNote(sbn.packageName, sbn.notification.category)
                    }
                }
                .sortedBy { (sbn, _) -> sbn.postTime }
            if (settings.hideFromNotificationShade) {
                val toHide = candidates
                    .filter { (sbn, verdict) ->
                        admission.shouldHideFromShade(sbn.notification, verdict.mode, sbn.packageName)
                    }
                    .map { (sbn, _) -> sbn }
                if (toHide.isNotEmpty()) host.hideSystemCopies(toHide)
            }
            candidates.forEach { (sbn, verdict) ->
                postedKeys.add(sbn.key)
                host.post(sbn, settings, verdict)
            }
            sweepStaleCards(snapshot)
        }

        if (request.importOrdinary) {
            val sameApp = request.sameAppPackage
            snapshot
                .filter { it.packageName != packageName }
                .filter { sameApp == null || it.packageName == sameApp }
                .filter { it.key !in stored && it.key !in postedKeys && !host.alreadyShown(it) }
                .filterNot {
                    NotificationModeRules.isGroupSummary(
                        it.notification.flags, NotificationFilter.isCallNotification(it.notification)
                    )
                }
                .map { it to admission.verdict(it, settings) }
                .filter { (_, verdict) -> verdict.reason == null }
                .filter { (_, verdict) ->
                    if (sameApp == null) {
                        ShadeSyncRules.isShadeImportMode(verdict.mode)
                    } else {
                        ShadeSyncRules.isSameAppImportMode(verdict.mode)
                    }
                }
                .sortedBy { (sbn, _) -> sbn.postTime }
                .forEach { (sbn, verdict) -> host.post(sbn, settings, verdict) }
        }
    }

    private fun resyncMissingPersistentCards() {
        val settings = host.settings
        if (!settings.enabled) return
        val stored = notificationRepository.notifications.value.mapTo(HashSet()) { it.key }
        val snapshot = runCatchingLogged(
            TAG, "Failed to get active notifications for the startup re-sync"
        ) {
            host.readActive()?.toList()
        } ?: run {
            host.markPendingResync()
            return
        }
        val missing = snapshot
            .filter { (it.packageName != packageName || NotificationModeRules.isOwnReminder(it, packageName)) && it.key !in stored }
            .map { it to admission.verdict(it, settings) }
            .filter { (_, verdict) -> verdict.reason == null }
            .filter { (sbn, verdict) ->
                // The same rule as the first pass: persistent live cards and loud notifications
                ShadeSyncRules.isPersistentOrLoud(verdict.mode, { admission.isSilent(sbn) }) {
                        NotificationModeRules.isStickyNote(sbn.packageName, sbn.notification.category)
                    }
            }
            .sortedBy { (sbn, _) -> sbn.postTime }
        if (missing.isEmpty()) return
        AppLogRecorder.i(
            "ListenerLifecycle",
            "startup re-sync imported ${missing.size} card(s) the first pass missed: " +
                "${missing.map { (sbn, _) -> sbn.key }}"
        )
        missing.forEach { (sbn, verdict) -> host.post(sbn, settings, verdict) }
    }

    private fun sweepStaleCards(snapshot: List<StatusBarNotification>) {
        val activeKeys = snapshot.mapTo(HashSet()) { it.key }
        val stale = StaleCardSweep.keysToDrop(notificationRepository.notifications.value, activeKeys)
        stale.forEach { key ->
            host.dropCard(key)
            notificationRepository.removeNotification(key)
        }
        if (stale.isNotEmpty()) {
            AppLogRecorder.i("ListenerLifecycle", "stale card sweep dropped ${stale.size}: $stale")
        }
    }

    private companion object {
        const val TAG = "SmartIslandNotificationListener"
    }
}
