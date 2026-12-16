/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland

import android.app.Application
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.DoNotDisturbState
import com.agupta07505.smartisland.util.quietly
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SmartIslandApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // A process the system restarted keeps recording from its first line, before settings load
        AppLogRecorder.restore(this)
        DoNotDisturbState.init(this)
        installCrashLogger()
        // Orbit Touch: no hidden-API bypass; touchable-region reflection falls back to physical bounds.
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            quietly { AppLogRecorder.recordCrash(thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

}
