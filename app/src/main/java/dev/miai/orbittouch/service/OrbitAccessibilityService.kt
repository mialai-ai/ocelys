// Attention : Code généré par IA
package dev.miai.orbittouch.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.gestures.ActionExecutor
import dev.miai.orbittouch.floating.FloatingOverlayController
import dev.miai.orbittouch.MainActivity
import dev.miai.orbittouch.gestures.GestureOverlayController
import dev.miai.orbittouch.island.IslandOverlayController

/**
 * Service d'accessibilité d'Orbit Touch.
 *
 * Il ne lit jamais le contenu de l'écran (canRetrieveWindowContent=false
 * dans la configuration) : il reçoit uniquement les changements de fenêtre
 * pour savoir quelle application est au premier plan, héberge les zones
 * de gestes et exécute les actions globales demandées par l'utilisateur.
 */
class OrbitAccessibilityService : AccessibilityService() {

    private lateinit var store: SettingsStore
    private lateinit var overlay: GestureOverlayController
    private lateinit var floatingOverlay: FloatingOverlayController
    private lateinit var islandOverlay: IslandOverlayController
    private lateinit var executor: ActionExecutor
    private var foregroundPackage: String? = null

    // Dernière application au premier plan avant l'actuelle, pour l'action
    // « Application précédente ». Déduite des seuls changements de fenêtre,
    // jamais stockée : elle repart de zéro à chaque démarrage du service.
    private var previousPackage: String? = null

    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = Runnable { refreshOverlay() }

    // Une sauvegarde écrit des dizaines de clés : on regroupe les
    // rafraîchissements pour ne pas recréer les zones à chaque clé.
    private val prefsListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            handler.removeCallbacks(refreshRunnable)
            handler.postDelayed(refreshRunnable, 250)
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = SettingsStore(this)
        executor = ActionExecutor(this) { previousPackage }
        overlay = GestureOverlayController(this) { zone, trigger ->
            executor.execute(zone.choiceFor(trigger))
        }
        floatingOverlay = FloatingOverlayController(
            context = this,
            onAction = { choice -> executor.execute(choice) },
            onPositionChanged = { itemId, xPercent, yPercent ->
                store.saveFloatingPosition(itemId, xPercent, yPercent)
            },
        )
        islandOverlay = IslandOverlayController(
            context = this,
            onSettingsChanged = { updated -> store.saveIsland(updated) },
            onOpenSettings = {
                runCatching {
                    startActivity(
                        Intent(this, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
            },
        )
        isRunning = true
        store.addListener(prefsListener)
        refreshOverlay()
        // Deuxième passe différée : au premier démarrage, la fenêtre au
        // premier plan n'est pas toujours connue immédiatement.
        handler.postDelayed(refreshRunnable, 600)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val eventPackage = event.packageName?.toString() ?: return
        val eventClass = event.className?.toString().orEmpty()
        // Nos zones overlay émettent elles-mêmes des événements de fenêtre
        // avec notre paquet : sans ce filtre, le service croit qu'Orbit Touch
        // passe au premier plan, masque les zones, puis les réaffiche en
        // boucle (clignotement rapide, gestes impossibles).
        if (eventPackage == packageName &&
            eventClass != "dev.miai.orbittouch.MainActivity"
        ) {
            return
        }
        if (eventPackage == "com.android.systemui") return
        if (eventPackage != foregroundPackage) {
            val old = foregroundPackage
            if (!old.isNullOrBlank() && old != packageName &&
                eventPackage != packageName
            ) {
                previousPackage = old
            }
            foregroundPackage = eventPackage
            refreshOverlay()
        }
    }

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::overlay.isInitialized) refreshOverlay()
    }

    override fun onDestroy() {
        isRunning = false
        activeZoneCount = 0
        activeFloatingCount = 0
        activeIslandCount = 0
        if (::store.isInitialized) store.removeListener(prefsListener)
        if (::overlay.isInitialized) overlay.removeAll()
        if (::floatingOverlay.isInitialized) floatingOverlay.removeAll()
        if (::islandOverlay.isInitialized) islandOverlay.removeAll()
        super.onDestroy()
    }

    private fun refreshOverlay() {
        if (!::overlay.isInitialized || !::store.isInitialized) return
        val settings = store.loadGestures()
        val accent = store.loadAccentColor(DEFAULT_ACCENT).toInt()
        // Zones masquées dans Orbit Touch pour ne pas gêner les réglages,
        // sauf si l'utilisateur les active aussi dans l'app pour tester.
        val visible = settings.activeInApp || foregroundPackage != packageName
        overlay.update(settings, accent, visible)
        activeZoneCount = overlay.activeZoneCount
        if (::floatingOverlay.isInitialized) {
            val floating = store.loadFloating()
            val floatingVisible = floating.activeInApp || settings.activeInApp ||
                foregroundPackage != packageName
            floatingOverlay.update(floating, accent, floatingVisible)
            activeFloatingCount = floatingOverlay.activeItemCount
        }
        if (::islandOverlay.isInitialized) {
            val island = store.loadIsland()
            val islandVisible = island.activeInApp || foregroundPackage != packageName
            islandOverlay.update(island, accent, islandVisible, foregroundPackage)
            activeIslandCount = islandOverlay.activeCount
        }
    }

    companion object {
        private const val DEFAULT_ACCENT = 0xFF6750A4L

        /** État du service, lu par l'écran de réglages pour le diagnostic. */
        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var activeZoneCount: Int = 0
            private set

        @Volatile
        var activeFloatingCount: Int = 0
            private set

        @Volatile
        var activeIslandCount: Int = 0
            private set
    }
}
