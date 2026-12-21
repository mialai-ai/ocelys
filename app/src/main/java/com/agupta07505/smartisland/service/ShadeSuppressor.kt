/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** The timing rules for telling a listener cancel from a real removal, and for a reply that is still being sent. */
internal object NotificationRemovalRules {
    /** A removal this soon after the listener hid the notification is its own cancel, not the user's. */
    const val INITIAL_SUPPRESSION_WINDOW_MS = 1500L

    /** A second hide this soon after the first does not cancel again at once. */
    const val RECENT_SUPPRESSION_WINDOW_MS = 300L

    fun isInReplyGrace(now: Long, graceUntilMs: Long?): Boolean = now < (graceUntilMs ?: 0L)

    /** A key with no hold has no timestamp here, i.e. [lastMarkedMs] is 0. */
    fun isRecentlyMarked(now: Long, lastMarkedMs: Long, windowMs: Long): Boolean = (now - lastMarkedMs) < windowMs

    /**
     * Whether a removal leaves the island card alone because the listener cancelled the notification itself a
     * moment ago. [reason] is null for the callback that carries none, which cannot be told from our own cancel
     */
    fun isOwnRecentCancel(reason: Int?, recentInitialSuppression: Boolean): Boolean =
        recentInitialSuppression &&
            (reason == null || reason == NotificationListenerService.REASON_LISTENER_CANCEL)
}

/**
 * Hides a notification from the system shade by cancelling it, and remembers which keys the listener cancelled
 * itself so a later removal is not taken for the user's. It retries a cancel that did not take, and gives up when
 * the island or the hiding is switched off. Starting it and cancelling its jobs are the service's to decide:
 * [scope] is the service's main scope and [clearAll] ends everything.
 */
internal class ShadeSuppressor(
    private val scope: CoroutineScope,
    private val settings: () -> SmartIslandSettings,
    private val readActive: () -> Array<StatusBarNotification>?,
    private val cancel: (String) -> Unit,
    private val clock: () -> Long
) {
    // Keys the listener cancelled itself to make them island-only
    private val keys = SuppressedKeys(clock, SUPPRESSED_KEY_TTL_MS, MAX_SUPPRESSED_KEYS)
    private val pendingJobs = ConcurrentHashMap<String, Job>()
    // BUG-020 : retraits vus par callback, pour ne relire le
    // volet que si aucun retrait n'arrive sous ~300 ms.
    private val removedAtMs = ConcurrentHashMap<String, Long>()

    fun noteRemoved(key: String) {
        if (removedAtMs.size > 256) removedAtMs.clear()
        removedAtMs[key] = clock()
    }

    private fun removedSince(key: String, sinceMs: Long): Boolean =
        (removedAtMs[key] ?: 0L) >= sinceMs
    private val groupJobs = mutableSetOf<Job>()

    fun mark(key: String) = keys.mark(key)

    /** 0 when the key is not held. */
    fun lastMarked(key: String): Long = keys.lastMarked(key)

    fun clear(key: String) {
        pendingJobs.remove(key)?.cancel()
        keys.remove(key)
    }

    /** Forgets every key and leaves the retries running, for the settings that stop the hiding. */
    fun forgetKeys() = keys.clear()

    /** Drops the keys that have outlived their time. */
    fun dropExpiredKeys() = keys.cleanup()

    fun clearAll() {
        pendingJobs.values.forEach { it.cancel() }
        pendingJobs.clear()
        synchronized(groupJobs) {
            groupJobs.forEach { it.cancel() }
            groupJobs.clear()
        }
        keys.clear()
    }

    /**
     * [knownPackage] : paquet déjà connu de l'appelant (le sbn du
     * post ou du snapshot) ; sans lui, le volet était relu en entier
     * juste pour retrouver le paquet de cette clé.
     */
    fun suppress(key: String, knownPackage: String? = null) {
        if (!settings().enabled || !settings().hideFromNotificationShade) return
        val packageName = knownPackage ?: runCatchingLogged(
            TAG, "Failed to get active notifications for key lookup"
        ) {
            BatteryDiagnostics.timed(BatteryDiagnostics.shadeIpcTime) { readActive() }
                ?.find { it.key == key }?.packageName
        }
        if (packageName != null && packageName in settings().disabledNotificationPackages) return

        val now = clock()
        val isRecentlySuppressed = NotificationRemovalRules.isRecentlyMarked(
            now, keys.lastMarked(key), NotificationRemovalRules.RECENT_SUPPRESSION_WINDOW_MS
        )

        mark(key)

        pendingJobs.remove(key)?.cancel()

        if (!isRecentlySuppressed) {
            runCatchingLogged(TAG, "sync cancel failed") {
                BatteryDiagnostics.onShadeCancel()
                cancel(key)
            }
        }

        val job = scope.launch {
            runSuspendCatchingLogged(TAG, "Notification suppression retries failed") {
                // BUG-020 : on attend d'abord le callback de
                // retrait (~300 ms) ; s'il arrive, aucune relecture
                // IPC du volet. Avant : relecture à 100/200/300 ms
                // à chaque annulation, même réussie.
                delay(300L)
                if (removedSince(key, now)) return@runSuspendCatchingLogged
                repeat(2) { attempt ->
                    if (!settings().enabled ||
                        !settings().hideFromNotificationShade
                    ) {
                        clear(key)
                        return@runSuspendCatchingLogged
                    }
                    BatteryDiagnostics.onShadeRead()
                    val stillActive = runCatchingLogged(TAG, "Failed checking stillActive") {
                        BatteryDiagnostics.timed(BatteryDiagnostics.shadeIpcTime) { readActive() }
                            ?.any { it.key == key }
                    } ?: false
                    if (!stillActive) {
                        return@runSuspendCatchingLogged
                    }
                    try {
                        BatteryDiagnostics.onShadeRetry()
                        BatteryDiagnostics.onShadeCancel()
                        cancel(key)
                    } catch (e: Exception) {
                        AppLogRecorder.e(TAG, "cancel retry $attempt failed", e)
                    }
                    delay(300L)
                    if (removedSince(key, now)) return@runSuspendCatchingLogged
                }
                AppLogRecorder.w(TAG, "could not suppress after retries: $key")
            }
            pendingJobs.remove(key)
        }
        pendingJobs[key] = job
    }

    /**
     * Batterie : masquage groupé (synchro du volet) — une seule
     * lecture du volet par tentative de retry pour tout le lot, au
     * lieu d'une par clé, mêmes délais 100/200/300 ms.
     */
    fun suppressAll(sbns: List<StatusBarNotification>) {
        val current = settings()
        if (!current.enabled || !current.hideFromNotificationShade) return
        val targets = sbns
            .filter { it.packageName !in current.disabledNotificationPackages }
            .distinctBy { it.key }
        if (targets.isEmpty()) return
        val now = clock()
        targets.forEach { sbn ->
            val recently = NotificationRemovalRules.isRecentlyMarked(
                now, keys.lastMarked(sbn.key), NotificationRemovalRules.RECENT_SUPPRESSION_WINDOW_MS
            )
            mark(sbn.key)
            pendingJobs.remove(sbn.key)?.cancel()
            if (!recently) {
                runCatchingLogged(TAG, "sync cancel failed") {
                    BatteryDiagnostics.onShadeCancel()
                    cancel(sbn.key)
                }
            }
        }
        val targetKeys = targets.map { it.key }
        val job = scope.launch {
            val self = coroutineContext[Job]
            runSuspendCatchingLogged(TAG, "Notification suppression retries failed") {
                // BUG-020 : même garde callback que suppress().
                delay(300L)
                repeat(2) { attempt ->
                    if (!settings().enabled || !settings().hideFromNotificationShade) {
                        targetKeys.forEach { clear(it) }
                        return@runSuspendCatchingLogged
                    }
                    BatteryDiagnostics.onShadeRead()
                    val activeKeys = runCatchingLogged(TAG, "Failed checking stillActive") {
                        BatteryDiagnostics.timed(BatteryDiagnostics.shadeIpcTime) { readActive() }
                            ?.mapTo(HashSet()) { it.key }
                    } ?: return@runSuspendCatchingLogged
                    // Une clé effacée ou retirée (callback) n'est plus à masquer.
                    val remaining = targetKeys.filter {
                        it in activeKeys && keys.lastMarked(it) != 0L && !removedSince(it, now)
                    }
                    if (remaining.isEmpty()) return@runSuspendCatchingLogged
                    remaining.forEach { key ->
                        try {
                            BatteryDiagnostics.onShadeRetry()
                            BatteryDiagnostics.onShadeCancel()
                            cancel(key)
                        } catch (e: Exception) {
                            AppLogRecorder.e(TAG, "cancel retry $attempt failed", e)
                        }
                    }
                    if (attempt == 1) {
                        AppLogRecorder.w(TAG, "could not suppress after retries: $remaining")
                    }
                    delay(300L)
                }
            }
            synchronized(groupJobs) { groupJobs.remove(self) }
        }
        synchronized(groupJobs) { groupJobs.add(job) }
    }

    private companion object {
        const val TAG = "SmartIslandNotificationListener"
        const val MAX_SUPPRESSED_KEYS = 100
        const val SUPPRESSED_KEY_TTL_MS = 10 * 60 * 1000L
    }
}
