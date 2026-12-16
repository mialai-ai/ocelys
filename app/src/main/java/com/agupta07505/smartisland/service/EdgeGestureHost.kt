/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.model.EdgeGestureSettings
import com.agupta07505.smartisland.model.ElementsSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Branche les gestes de bord sur le service d'accessibilité existant du
 * clone (un seul service pour l'île et les gestes).
 *
 * Filtre anti-boucle (bug de clignotement 0.2.1, acquis critique) : nos
 * fenêtres overlay émettent des événements de fenêtre avec notre paquet ;
 * seuls les événements de nos activités (MainActivity, PickerActivity)
 * comptent comme « dans Ocelys », tout le reste de notre paquet est
 * ignoré. Les zones sont masquées dans Ocelys sauf activation de
 * test ([EdgeGestureSettings.activeInApp]).
 */
class EdgeGestureHost(
    private val service: AccessibilityService,
    private val scope: CoroutineScope,
    private val accentColor: StateFlow<Long>
) {
    private val executor = EdgeGestureExecutor(service) { previousPackage }
    private val overlay = EdgeGestureOverlayController(service) { zone, trigger ->
        executor.execute(zone.choiceFor(trigger))
    }

    private var settings: EdgeGestureSettings = EdgeGestureSettings.Default
    private var elementsSettings: ElementsSettings = ElementsSettings.Default
    private val elements = ElementsOverlayController(
        context = service,
        onAction = { choice -> executor.execute(choice) },
        onPositionChanged = { element, xPercent, yPercent ->
            ElementsStore.save(
                service,
                elementsSettings.withElement(
                    element.copy(xPercent = xPercent, yPercent = yPercent)
                )
            )
        }
    )
    private var inApp: Boolean = false
    private var foregroundPackage: String? = null
    private var previousPackage: String? = null
    private var jobs: List<Job> = emptyList()

    val activeZoneCount: Int get() = overlay.activeZoneCount

    fun start() {
        settings = EdgeGestureStore.load(service)
        elementsSettings = ElementsStore.load(service)
        refresh()
        jobs = listOf(
            scope.launch {
                EdgeGestureStore.settings.collect { updated ->
                    settings = updated
                    refresh()
                }
            },
            scope.launch {
                accentColor.collect { refresh() }
            },
            scope.launch {
                ElementsStore.settings.collect { updated ->
                    elementsSettings = updated
                    refresh()
                }
            }
        )
    }

    fun stop() {
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        overlay.removeAll()
        elements.removeAll()
    }

    fun onConfigurationChanged() {
        overlay.invalidate()
        elements.invalidate()
        refresh()
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val eventPackage = event.packageName?.toString() ?: return
        val eventClass = event.className?.toString().orEmpty()
        if (eventPackage == service.packageName) {
            // Anti-boucle : seuls nos écrans comptent, pas nos overlays.
            val isOurScreen = eventClass.endsWith("MainActivity") ||
                eventClass.endsWith("PickerActivity")
            if (!isOurScreen) return
            if (!inApp) {
                inApp = true
                refresh()
            }
            return
        }
        if (eventPackage == "com.android.systemui") return
        val wasInApp = inApp
        inApp = false
        if (eventPackage != foregroundPackage) {
            val old = foregroundPackage
            if (!old.isNullOrBlank() && old != service.packageName) {
                previousPackage = old
            }
            foregroundPackage = eventPackage
        }
        if (wasInApp) refresh()
    }

    private fun refresh() {
        val visible = settings.activeInApp || !inApp
        overlay.update(settings, accentColor.value.toInt(), visible)
        val elementsVisible = elementsSettings.activeInApp || !inApp
        elements.update(elementsSettings, elementsVisible)
    }
}
