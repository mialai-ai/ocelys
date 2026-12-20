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

import android.content.Context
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
    const val BREEZY_KEY = "ocelys.breezy_weather"
    const val TASKSORG_KEY = "ocelys.tasks_org"

    private val handler = Handler(Looper.getMainLooper())
    private var lastJson: String? = null
    private var pending: Runnable? = null
    // Batterie (1.11.5) : le rappel de 15 min ne tourne pas écran
    // éteint/AOD ; les cartes sont repostées à l'allumage.
    private var lastContext: Context? = null
    private var lastRepository: INotificationRepository? = null
    private var lastSettings: SmartIslandSettings? = null
    private var screenWatcher: com.agupta07505.smartisland.util.ScreenPowerWatcher? = null

    private fun ensureScreenWatcher(context: Context) {
        if (screenWatcher != null) return
        screenWatcher = com.agupta07505.smartisland.util.ScreenPowerWatcher(
            context.applicationContext
        ) { interactive ->
            if (interactive) {
                val c = lastContext; val r = lastRepository; val st = lastSettings
                if (c != null && r != null && st != null) {
                    lastJson = null
                    onSettings(c, r, st, force = true)
                }
            } else {
                pending?.let { handler.removeCallbacks(it) }
                pending = null
            }
        }.also { it.start() }
    }

    fun onSettings(
        context: Context,
        repository: INotificationRepository,
        settings: SmartIslandSettings,
        force: Boolean = false
    ) {
        lastContext = context.applicationContext
        lastRepository = repository
        lastSettings = settings
        ensureScreenWatcher(context)
        if (!com.agupta07505.smartisland.util.ScreenPowerState
                .isInteractiveDisplay(context)
        ) {
            // Écran éteint/AOD : aucun travail, reprise à l'allumage.
            pending?.let { handler.removeCallbacks(it) }
            pending = null
            return
        }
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

        // Intégrations locales : données réelles ou rien, jamais inventées.
        val breezy = if (extras.breezyCardEnabled) BreezyStore.load(context) else null
        if (breezy != null && breezy.tempCelsius != null) {
            repository.postNotification(
                IslandNotification(
                    key = BREEZY_KEY,
                    packageName = BreezyStore.PACKAGE,
                    appName = "Breezy Weather",
                    title = "${breezy.tempCelsius} °C" +
                        if (breezy.condition.isNotBlank()) " · ${breezy.condition}" else "",
                    text = breezy.location.ifBlank { "Breezy Weather" },
                    timeMillis = breezy.updatedAtMs.takeIf { it > 0L } ?: now,
                    mode = IslandMode.LiveActivity,
                    quietArrival = true
                )
            )
        } else {
            repository.removeNotification(BREEZY_KEY)
        }

        val nextTask = if (extras.tasksOrgCardEnabled) {
            TasksOrgReader.upcoming(context, limit = 1).firstOrNull()
        } else null
        if (nextTask != null) {
            repository.postNotification(
                IslandNotification(
                    key = TASKSORG_KEY,
                    packageName = TasksOrgReader.PACKAGE,
                    appName = "Tasks.org",
                    title = nextTask.title,
                    text = "Prochaine tâche Tasks.org",
                    timeMillis = nextTask.dueMs ?: now,
                    mode = IslandMode.LiveActivity,
                    quietArrival = true
                )
            )
        } else {
            repository.removeNotification(TASKSORG_KEY)
        }

        pending?.let { handler.removeCallbacks(it) }
        pending = null
        if (extras.sunTimesEnabled || extras.customActivityEnabled ||
            extras.breezyCardEnabled || extras.tasksOrgCardEnabled) {
            val runnable = Runnable {
                lastJson = null
                onSettings(context, repository, settings, force = true)
            }
            pending = runnable
            handler.postDelayed(runnable, 15 * 60_000L)
        }
    }
}
