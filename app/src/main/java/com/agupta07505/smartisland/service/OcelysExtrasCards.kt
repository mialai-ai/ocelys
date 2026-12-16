/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Idées 15, 16 et 24 : cartes locales de l'île (note épinglée,
 * lever/coucher du soleil calculés sur l'appareil, activité
 * personnalisée). Aucune permission, aucun réseau, aucun sondage :
 * émission au changement de réglage, puis un seul rappel différé
 * toutes les 15 minutes tant qu'une de ces cartes est activée.
 */
package com.agupta07505.smartisland.service

import android.os.Handler
import android.os.Looper
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.OcelysIslandRules

internal object OcelysExtrasCards {
    const val PINNED_KEY = "ocelys.pinned_note"
    const val SUN_KEY = "ocelys.sun_times"
    const val CUSTOM_KEY = "ocelys.custom_activity"

    private val handler = Handler(Looper.getMainLooper())
    private var lastJson: String? = null
    private var pending: Runnable? = null

    fun onSettings(
        repository: INotificationRepository,
        settings: SmartIslandSettings,
        force: Boolean = false
    ) {
        if (!force && settings.ocelysIslandExtrasJson == lastJson) return
        lastJson = settings.ocelysIslandExtrasJson
        val extras = settings.ocelysExtras()
        val now = System.currentTimeMillis()
        val pkg = "dev.miai.orbittouch"

        if (extras.pinnedNoteEnabled && extras.pinnedNoteText.isNotBlank()) {
            repository.postNotification(
                IslandNotification(
                    key = PINNED_KEY,
                    packageName = pkg,
                    appName = "Ocelys",
                    title = extras.pinnedNoteText,
                    text = "Note épinglée",
                    timeMillis = now,
                    mode = IslandMode.LiveActivity,
                    quietArrival = true
                )
            )
        } else {
            repository.removeNotification(PINNED_KEY)
        }

        if (extras.sunTimesEnabled) {
            val sun = OcelysIslandRules.sunTimesToday(extras, now)
            repository.postNotification(
                IslandNotification(
                    key = SUN_KEY,
                    packageName = pkg,
                    appName = "Ocelys",
                    title = "Soleil ${OcelysIslandRules.formatMinutes(sun.sunriseMinutes)}" +
                        " – ${OcelysIslandRules.formatMinutes(sun.sunsetMinutes)}",
                    text = "Lever et coucher du soleil",
                    timeMillis = now,
                    mode = IslandMode.LiveActivity,
                    quietArrival = true
                )
            )
        } else {
            repository.removeNotification(SUN_KEY)
        }

        if (extras.customActivityEnabled &&
            extras.customActivityTitle.isNotBlank() &&
            extras.customActivityTargetMs > 0L
        ) {
            repository.postNotification(
                IslandNotification(
                    key = CUSTOM_KEY,
                    packageName = pkg,
                    appName = "Ocelys",
                    title = extras.customActivityTitle,
                    text = OcelysIslandRules.countdownText(
                        extras.customActivityTargetMs, now
                    ),
                    timeMillis = extras.customActivityTargetMs,
                    mode = IslandMode.LiveActivity,
                    quietArrival = true
                )
            )
        } else {
            repository.removeNotification(CUSTOM_KEY)
        }

        pending?.let { handler.removeCallbacks(it) }
        pending = null
        if (extras.sunTimesEnabled || extras.customActivityEnabled) {
            val runnable = Runnable {
                lastJson = null
                onSettings(repository, settings, force = true)
            }
            pending = runnable
            handler.postDelayed(runnable, 15 * 60_000L)
        }
    }
}
