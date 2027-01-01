/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityWindowInfo
import com.agupta07505.smartisland.model.FullscreenRules
import com.agupta07505.smartisland.model.FullscreenTracker
import com.agupta07505.smartisland.model.SystemWindowBounds

/**
 * Is the app in front fullscreen (no status bar)? Answered from the accessibility service's window list, a fullscreen
 * app leaves no status bar window at the top (FullscreenRules has the rule and its timings).
 *
 * Polls while [wanted] is true, plus a [refresh] whenever the window list changes. Not [eligible] (a layout the hide
 * does not cover, a locked or dark screen) means it asks the list nothing and reports "not fullscreen". A reading
 * that fails reports nothing new, the island stays as it is
 */
class FullscreenDetector(
    private val service: AccessibilityService,
    private val windowManager: WindowManager,
    /** The hide is on in the settings. */
    private val wanted: () -> Boolean,
    /** The layout, lock and screen state allow the hide right now. */
    private val eligible: () -> Boolean,
    private val onChange: (Boolean) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val tracker = FullscreenTracker()
    private var running = false
    private var reported = false
    private var appKey: Int? = null
    private var panelPresent = false

    // BUG-091 : dernière lecture, pour le diagnostic de raison.
    private var lastBarPresent: Boolean? = null
    private var lastReadElapsedMs = 0L
    private var lastEligible = false
    private var lastWanted = false

    private val exitCheck = Runnable { refreshNow() }

    // BUG-020 (batterie, 2026-12-19) : refresh() est appelé à chaque
    // événement de fenêtres, sans borne avant : en rafale (navigation
    // dans les réglages, dialogues, redimensionnements de nos propres
    // fenêtres), chaque événement relisait toute la liste des
    // fenêtres par IPC. Lecture bornée à une toutes les 350 ms, avec
    // rattrapage différé pour ne jamais perdre le dernier état.
    private var lastReadMs = 0L
    private var trailingPending = false
    private val trailing = Runnable {
        trailingPending = false
        refreshNow()
    }

    // BUG-020 (batterie) : plus de boucle permanente. Le sondage ne
    // tourne que si le masquage plein écran est voulu ET éligible
    // (écran allumé, déverrouillé) ; sinon aucun réveil, refresh()
    // appelé par les événements de fenêtre relance le sondage quand
    // l'état redevient éligible.
    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            refresh()
        }
    }

    private fun scheduleTick() {
        handler.removeCallbacks(tick)
        if (running && wanted() && eligible()) {
            // 1.8.0 : plus de sondage 10 s. Le plein écran suit les
            // événements de fenêtres (lecture partagée du service) ;
            // ceci n'est qu'un filet lent si un événement se perd.
            handler.postDelayed(tick, SAFETY_NET_MS)
        }
    }

    fun start() {
        if (running) return
        running = true
        handler.post(tick)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(tick)
        handler.removeCallbacks(exitCheck)
        handler.removeCallbacks(trailing)
        trailingPending = false
        tracker.reset()
        report(false)
    }

    /** A turn of the screen: the window list is not read for a moment, the bar is gone from it while it settles. */
    fun holdForRotation() {
        tracker.hold(SystemClock.elapsedRealtime() + FullscreenRules.ROTATION_HOLD_MS)
    }

    /**
     * BUG-091 : relecture immédiate, hors coalescence, aux seuls
     * événements de reprise (sortie d'application, écran, rotation,
     * réglage, réactivation). Bornée par l'appelant, aucun sondage
     * ajouté : le filet lent existant reste le seul minuteur.
     */
    fun forceRefresh() {
        if (!running) return
        handler.removeCallbacks(trailing)
        trailingPending = false
        refreshNow()
    }

    /** Dernière lecture plein écran, pour le rapport diagnostic. */
    fun diagnostic(): String =
        "détecteurPleinÉcran=[voulu=$lastWanted éligible=$lastEligible " +
            "barrePrésente=$lastBarPresent panneauSystème=$panelPresent " +
            "fenêtreApp=$appKey signal=$reported " +
            "dernièreLectureElapsed=${lastReadElapsedMs}ms]"

    /** Called when the window list changed; coalesced, see [lastReadMs]. */
    fun refresh() {
        if (!running) return
        val since = SystemClock.elapsedRealtime() - lastReadMs
        if (since < MIN_READ_GAP_MS) {
            if (!trailingPending) {
                trailingPending = true
                handler.postDelayed(trailing, MIN_READ_GAP_MS - since)
            }
            return
        }
        refreshNow()
    }

    private fun refreshNow() {
        if (!running) return
        lastReadMs = SystemClock.elapsedRealtime()
        lastWanted = wanted()
        lastEligible = eligible()
        if (!lastWanted || !lastEligible) {
            handler.removeCallbacks(tick)
            tracker.reset()
            report(false)
            return
        }
        scheduleTick()
        appKey = null
        panelPresent = false
        // Diagnostic : lecture IPC de la liste et analyse chronométrées
        // séparément (l'analyse partagée ci-dessous n'a pas d'IPC).
        val windows = runCatchingLogged(TAG, "Window list could not be read") {
            BatteryDiagnostics.timed(BatteryDiagnostics.fullscreenIpcTime) {
                service.windows.orEmpty()
            }
        }
        val present = if (windows == null) null else runCatchingLogged(
            TAG, "Status bar could not be read"
        ) {
            BatteryDiagnostics.timed(BatteryDiagnostics.fullscreenAnalysisTime) {
                readStatusBarPresent(windows)
            }
        }
        applyReading(present)
    }

    /**
     * 1.8.0 : lecture PARTAGÉE. Le service lit la liste des fenêtres
     * une seule fois par rafale (premier plan + volet + plein écran) ;
     * avant, le plein écran relisait la liste par IPC en parallèle,
     * plus un sondage toutes les 10 s.
     */
    fun refreshFrom(windows: List<AccessibilityWindowInfo>) {
        if (!running) return
        lastReadMs = SystemClock.elapsedRealtime()
        handler.removeCallbacks(trailing)
        trailingPending = false
        lastWanted = wanted()
        lastEligible = eligible()
        if (!lastWanted || !lastEligible) {
            handler.removeCallbacks(tick)
            tracker.reset()
            report(false)
            return
        }
        scheduleTick()
        appKey = null
        panelPresent = false
        val present = runCatchingLogged(TAG, "Status bar could not be read") {
            BatteryDiagnostics.timed(BatteryDiagnostics.fullscreenAnalysisTime) {
                readStatusBarPresent(windows)
            }
        }
        applyReading(present)
    }

    private fun applyReading(present: Boolean?) {
        val now = SystemClock.elapsedRealtime()
        lastBarPresent = present
        lastReadElapsedMs = now
        report(tracker.update(present, now, appKey, panelPresent))
        // the exit wait ends at a known moment: check then, not at the next poll
        handler.removeCallbacks(exitCheck)
        tracker.exitRemainingMs(now)?.let { handler.postDelayed(exitCheck, it + 20L) }
    }

    private fun report(fullscreen: Boolean) {
        if (reported == fullscreen) return
        reported = fullscreen
        AppLogRecorder.i(TAG, if (fullscreen) "fullscreen app in front" else "status bar back")
        onChange(fullscreen)
    }

    /** True or false from the window list, null when the list is not there to read (the island stays as it is). */
    private fun readStatusBarPresent(windows: List<AccessibilityWindowInfo>): Boolean? {
        BatteryDiagnostics.onFullscreenRead()
        if (windows.isEmpty()) return null
        val screen = screenBoundsOf(service, windowManager)
        val bounds = Rect()
        val systemWindows = windows.filter { it.type == AccessibilityWindowInfo.TYPE_SYSTEM }.map {
            it.getBoundsInScreen(bounds)
            SystemWindowBounds(bounds.left, bounds.top, bounds.right, bounds.bottom, it.isActive || it.isFocused)
        }
        // the app window in front: the bar back over another one is a real exit, a swipe reveal keeps the same window
        appKey = windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && (it.isActive || it.isFocused) }?.id
        panelPresent = FullscreenRules.systemPanelPresent(systemWindows, screen.width(), screen.height())
        return FullscreenRules.systemUiPresent(systemWindows, screen.width(), screen.height())
    }

    private companion object {
        const val TAG = "FullscreenDetector"
        const val MIN_READ_GAP_MS = 350L
        const val SAFETY_NET_MS = 60_000L
    }
}

/** The screen's bounds: the current window metrics, which are already in the screen's own pixels. */
internal fun screenBoundsOf(service: AccessibilityService, windowManager: WindowManager): Rect =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds
    } else {
        val metrics = service.resources.displayMetrics
        Rect(0, 0, metrics.widthPixels, metrics.heightPixels)
    }
