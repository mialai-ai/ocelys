/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** Diagnostic only, and only while the in-app log records.
 * Batterie (1.11.5) : le fil de surveillance s'arrête écran
 * éteint/AOD et repart à l'allumage si les logs sont toujours
 * demandés. Rien ne réveille le processus en veille pour un
 * diagnostic. */
object MainThreadWatchdog {
    // BUG-020 (batterie) : 250 ms au lieu de 50, le diagnostic reste utile.
    private const val CHECK_INTERVAL_MS = 250L
    private const val STALL_MS = 500L
    private const val STACK_FRAMES = 30

    @Volatile private var running = false
    @Volatile private var lastAnswerAt = 0L
    private var thread: Thread? = null
    private var wanted = false
    private var screenWatcher: ScreenPowerWatcher? = null

    @Synchronized
    fun start(context: Context? = null) {
        wanted = true
        if (context != null && screenWatcher == null) {
            screenWatcher = ScreenPowerWatcher(context.applicationContext) { interactive ->
                synchronized(this) {
                    if (interactive) {
                        if (wanted) startThread()
                    } else {
                        stopThread()
                    }
                }
            }.also { it.start() }
        }
        val interactive = context?.let { ScreenPowerState.isInteractiveDisplay(it) } ?: true
        if (interactive) startThread()
    }

    @Synchronized
    private fun startThread() {
        if (running) return
        // No main looper (plain JVM unit tests with stubbed android.jar): nothing to watch.
        val looper = Looper.getMainLooper() ?: return
        running = true
        lastAnswerAt = SystemClock.uptimeMillis()
        val handler = Handler(looper)
        val main = looper.thread
        thread = Thread({
            var reportedStall = false
            var stallStart = 0L
            while (running) {
                val sentAt = SystemClock.uptimeMillis()
                handler.post { lastAnswerAt = SystemClock.uptimeMillis() }
                try { Thread.sleep(CHECK_INTERVAL_MS) } catch (_: InterruptedException) { return@Thread }
                val now = SystemClock.uptimeMillis()
                val waiting = now - lastAnswerAt
                if (lastAnswerAt < sentAt && waiting >= STALL_MS) {
                    if (!reportedStall) {
                        reportedStall = true
                        stallStart = lastAnswerAt
                        val stack = main.stackTrace.take(STACK_FRAMES).joinToString("\n    at ")
                        AppLogRecorder.w("MainStall", "main thread blocked for ${waiting} ms so far, running:\n    at $stack")
                    }
                } else if (reportedStall && lastAnswerAt >= sentAt) {
                    reportedStall = false
                    AppLogRecorder.w("MainStall", "main thread free again after about ${lastAnswerAt - stallStart} ms")
                }
            }
        }, "SmartIslandMainWatchdog").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stop() {
        wanted = false
        screenWatcher?.stop()
        screenWatcher = null
        stopThread()
    }

    @Synchronized
    private fun stopThread() {
        running = false
        thread?.interrupt()
        thread = null
    }
}
