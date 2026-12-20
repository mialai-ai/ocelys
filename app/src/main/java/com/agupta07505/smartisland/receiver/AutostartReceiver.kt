/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.service.ReminderNotifications
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AutostartReceiver : BroadcastReceiver() {

    @Inject lateinit var settingsRepository: SmartIslandSettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        runCatchingLogged("AutostartReceiver", "Autostart broadcast callback failed") {
            val action = intent.action ?: return@runCatchingLogged
            // Batterie : ni USER_PRESENT (travail sans effet à chaque
            // déverrouillage) ni LOCKED_BOOT_COMPLETED.
            if (action != Intent.ACTION_BOOT_COMPLETED &&
                action != Intent.ACTION_MY_PACKAGE_REPLACED
            ) return@runCatchingLogged

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    runSuspendCatchingLogged(
                        "AutostartReceiver",
                        "Failed handling autostart broadcast"
                    ) {
                        // Pense-bêtes (BUG-034) : ré-épinglés après
                        // redémarrage ou mise à jour, seulement si
                        // l'option est active ; aucun travail sinon.
                        // Pense-bêtes ré-épinglés au boot et après mise à jour.
                        ReminderNotifications.postAll(context)
                        // Réglages lus seulement au boot : le seul
                        // travail qui en dépend y est.
                        if (action == Intent.ACTION_BOOT_COMPLETED) {
                            val settings = settingsRepository.settings.first()
                            // Status bar hiding is unavailable in Ocelys: a non-persistent
                            // setting left on by a restored backup is switched off at boot,
                            // as it was when the hide could not be kept after a reboot.
                            if (settings.statusBarHidden && !settings.statusBarHidePersistent) {
                                settingsRepository.setStatusBarHidden(false)
                            }
                        }
                    }
                } finally {
                    runCatchingLogged("AutostartReceiver", "goAsync finish failed") {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
