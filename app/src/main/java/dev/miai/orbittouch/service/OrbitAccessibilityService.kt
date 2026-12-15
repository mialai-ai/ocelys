// Attention : Code généré par IA
package dev.miai.orbittouch.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import dev.miai.orbittouch.MainActivity
import dev.miai.orbittouch.arcdock.ArcDockOverlayController
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.floating.FloatingOverlayController
import dev.miai.orbittouch.gestures.ActionExecutor
import dev.miai.orbittouch.gestures.FreeZoneOverlayController
import dev.miai.orbittouch.gestures.GestureOverlayController
import dev.miai.orbittouch.island.IslandOverlayController
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.OrbitProfile
import dev.miai.orbittouch.model.Phase6Settings
import dev.miai.orbittouch.model.ProfileCondition
import dev.miai.orbittouch.model.WidgetKind
import dev.miai.orbittouch.widgets.WidgetOverlayController
import java.util.Calendar

/**
 * Service d'accessibilité d'Orbit Touch.
 *
 * Il ne lit jamais le contenu de l'écran (canRetrieveWindowContent=false
 * dans la configuration) : il reçoit uniquement les changements de fenêtre
 * pour savoir quelle application est au premier plan, héberge les zones
 * de gestes, les boutons flottants, la Smart Island, les zones libres et
 * les widgets, et exécute les actions demandées par l'utilisateur.
 */
class OrbitAccessibilityService : AccessibilityService() {

    private lateinit var store: SettingsStore
    private lateinit var overlay: GestureOverlayController
    private lateinit var floatingOverlay: FloatingOverlayController
    private lateinit var islandOverlay: IslandOverlayController
    private lateinit var freeZoneOverlay: FreeZoneOverlayController
    private lateinit var widgetOverlay: WidgetOverlayController
    private lateinit var arcDockOverlay: ArcDockOverlayController
    private lateinit var executor: ActionExecutor
    private var foregroundPackage: String? = null
    private var macroDepth = 0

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
        executor = ActionExecutor(
            service = this,
            previousPackageProvider = { previousPackage },
            onPhase6Action = { choice -> executePhase6Action(choice) },
        )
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
        freeZoneOverlay = FreeZoneOverlayController(this) { choice ->
            executor.execute(choice)
        }
        widgetOverlay = WidgetOverlayController(this) { updated ->
            store.savePhase6(updated)
        }
        arcDockOverlay = ArcDockOverlayController(this) { choice ->
            executor.execute(choice)
        }
        instance = this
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
            eventClass != "dev.miai.orbittouch.MainActivity" &&
            eventClass != "dev.miai.orbittouch.island.IslandReplyActivity"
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
            if (::widgetOverlay.isInitialized) {
                widgetOverlay.onForegroundAppChanged()
            }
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
        if (instance === this) instance = null
        activeZoneCount = 0
        activeFloatingCount = 0
        activeIslandCount = 0
        activeFreeZoneCount = 0
        if (::store.isInitialized) store.removeListener(prefsListener)
        if (::overlay.isInitialized) overlay.removeAll()
        if (::floatingOverlay.isInitialized) floatingOverlay.removeAll()
        if (::islandOverlay.isInitialized) islandOverlay.removeAll()
        if (::freeZoneOverlay.isInitialized) freeZoneOverlay.removeAll()
        if (::widgetOverlay.isInitialized) widgetOverlay.hide()
        activeArcDockCount = 0
        if (::arcDockOverlay.isInitialized) arcDockOverlay.removeAll()
        super.onDestroy()
    }

    /** Profil applicable : condition app/orientation/horaire, sinon manuel. */
    private fun activeProfile(phase6: Phase6Settings): OrbitProfile? {
        val landscape = resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val conditional = phase6.profiles.firstOrNull { profile ->
            when (profile.condition) {
                ProfileCondition.APP ->
                    profile.packageName.isNotBlank() &&
                        profile.packageName == foregroundPackage
                ProfileCondition.ORIENTATION -> profile.landscape == landscape
                ProfileCondition.TIME -> if (profile.startHour <= profile.endHour) {
                    hour in profile.startHour until profile.endHour
                } else {
                    hour >= profile.startHour || hour < profile.endHour
                }
                ProfileCondition.MANUAL -> false
            }
        }
        if (conditional != null) return conditional
        return phase6.profiles.firstOrNull {
            it.id == phase6.activeProfileId &&
                it.condition == ProfileCondition.MANUAL
        }
    }

    private fun refreshOverlay() {
        if (!::overlay.isInitialized || !::store.isInitialized) return
        val settings = store.loadGestures()
        val phase6 = store.loadPhase6()
        val profile = activeProfile(phase6)
        val accent = store.loadAccentColor(DEFAULT_ACCENT).toInt()
        val inApp = foregroundPackage == packageName
        // Zones masquées dans Orbit Touch pour ne pas gêner les réglages,
        // sauf si l'utilisateur les active aussi dans l'app pour tester.
        val visible = settings.activeInApp || !inApp
        overlay.update(
            if (profile?.gesturesEnabled == false) {
                settings.copy(enabled = false)
            } else {
                settings
            },
            accent, visible,
        )
        activeZoneCount = overlay.activeZoneCount
        if (::floatingOverlay.isInitialized) {
            val floating = store.loadFloating()
            val floatingVisible = floating.activeInApp || settings.activeInApp ||
                !inApp
            floatingOverlay.update(
                if (profile?.floatingEnabled == false) {
                    floating.copy(enabled = false)
                } else {
                    floating
                },
                accent, floatingVisible,
            )
            activeFloatingCount = floatingOverlay.activeItemCount
        }
        if (::islandOverlay.isInitialized) {
            val island = store.loadIsland()
            val islandVisible = island.activeInApp || !inApp
            islandOverlay.update(
                if (profile?.islandEnabled == false) {
                    island.copy(enabled = false)
                } else {
                    island
                },
                accent, islandVisible, foregroundPackage,
            )
            activeIslandCount = islandOverlay.activeCount
        }
        if (::freeZoneOverlay.isInitialized) {
            val freeVisible = phase6.freeZonesActiveInApp || !inApp
            freeZoneOverlay.update(
                if (profile?.freeZonesEnabled == false) {
                    phase6.copy(freeZonesEnabled = false)
                } else {
                    phase6
                },
                accent, freeVisible, foregroundPackage,
            )
            activeFreeZoneCount = freeZoneOverlay.activeCount
        }
        if (::widgetOverlay.isInitialized) {
            widgetOverlay.update(
                if (profile?.widgetsEnabled == false) {
                    phase6.copy(widgetsEnabled = false)
                } else {
                    phase6
                },
                accent,
            )
        }
        if (::arcDockOverlay.isInitialized) {
            val arcDock = store.loadArcDock()
            // Arc et dock visibles hors de l'app ; dans l'app seulement si
            // l'option « aussi dans Orbit Touch » est active (test/réglage).
            val arcVisible = arcDock.arc.activeInApp || !inApp
            val dockVisible = arcDock.dock.activeInApp || !inApp
            arcDockOverlay.update(
                arcDock.copy(
                    arc = if (arcVisible) arcDock.arc
                    else arcDock.arc.copy(enabled = false),
                    dock = if (dockVisible) arcDock.dock
                    else arcDock.dock.copy(enabled = false),
                ),
                accent, true,
            )
            activeArcDockCount = arcDockOverlay.activeCount
        }
    }

    fun showWidget(kind: WidgetKind) {
        if (!::widgetOverlay.isInitialized || !::store.isInitialized) return
        refreshOverlay()
        widgetOverlay.show(kind)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun executePhase6Action(choice: ActionChoice) {
        when (choice.action) {
            GestureAction.TOGGLE_WIDGET -> {
                val kind = runCatching {
                    WidgetKind.valueOf(choice.packageName)
                }.getOrDefault(WidgetKind.CONTROLS)
                refreshOverlay()
                widgetOverlay.toggle(kind)
            }
            GestureAction.VOLUME_PANEL, GestureAction.BRIGHTNESS_PANEL -> {
                refreshOverlay()
                widgetOverlay.toggle(WidgetKind.CONTROLS)
            }
            GestureAction.CLIPBOARD_PANEL -> {
                refreshOverlay()
                widgetOverlay.toggle(WidgetKind.CLIPBOARD)
            }
            GestureAction.RUN_MACRO -> runMacro(choice.packageName)
            GestureAction.PASTE_TEXT -> pasteText(choice.packageName)
            GestureAction.ROTATION_AUTO -> toggleRotation()
            GestureAction.DO_NOT_DISTURB -> toggleDoNotDisturb()
            GestureAction.TIMER_EXPRESS -> startExpressTimer(choice)
            GestureAction.OPEN_SETTING -> openSetting(choice.packageName)
            GestureAction.SWITCH_PROFILE -> switchProfile(choice)
            GestureAction.SUBMENU ->
                toast("Le sous-menu s'ouvre depuis un menu de bouton flottant")
            GestureAction.INPUT_METHOD -> showInputMethodPicker()
            else -> Unit
        }
    }

    private fun runMacro(macroId: String) {
        if (macroDepth >= 2) {
            toast("Macro interrompue : imbrication trop profonde")
            return
        }
        val macro = store.loadPhase6().macros.firstOrNull { it.id == macroId }
        if (macro == null || macro.steps.isEmpty()) {
            toast("Macro introuvable ou vide")
            return
        }
        macroDepth++
        var delayMs = 0L
        macro.steps.take(20).forEach { step ->
            handler.postDelayed({
                runCatching { executor.execute(step.choice) }
            }, delayMs)
            delayMs += step.delayMs.coerceIn(0L, 10_000L)
        }
        handler.postDelayed({ macroDepth-- }, delayMs + 100L)
    }

    /**
     * Coller un texte enregistré : sans lecture du contenu de l'écran,
     * Android ne permet pas d'insérer le texte à la place de l'utilisateur.
     * On copie donc le texte et on le dit clairement ; un appui long dans
     * le champ de saisie permet de coller.
     */
    private fun pasteText(text: String) {
        if (text.isBlank()) {
            toast("Aucun texte enregistré associé")
            return
        }
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Orbit Touch", text))
        toast("Texte copié : appui long dans le champ pour coller")
    }

    private fun toggleRotation() {
        if (!Settings.System.canWrite(this)) {
            openWriteSettings("rotation automatique")
            return
        }
        runCatching {
            val current = Settings.System.getInt(
                contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0,
            )
            val next = if (current == 1) 0 else 1
            Settings.System.putInt(
                contentResolver, Settings.System.ACCELEROMETER_ROTATION, next,
            )
            toast(
                if (next == 1) {
                    "Rotation automatique activée"
                } else {
                    "Rotation automatique désactivée"
                },
            )
        }.onFailure { toast("Rotation automatique indisponible") }
    }

    private fun toggleDoNotDisturb() {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager == null || !manager.isNotificationPolicyAccessGranted) {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            toast("Autorisez Orbit Touch à gérer le mode Ne pas déranger")
            return
        }
        runCatching {
            val active = manager.currentInterruptionFilter !=
                NotificationManager.INTERRUPTION_FILTER_ALL
            manager.setInterruptionFilter(
                if (active) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                },
            )
            toast(if (active) "Ne pas déranger désactivé" else "Ne pas déranger activé")
        }.onFailure { toast("Ne pas déranger indisponible") }
    }

    private fun startExpressTimer(choice: ActionChoice) {
        val minutes = choice.packageName.toFloatOrNull()?.coerceIn(1f, 240f) ?: 5f
        val island = store.loadIsland()
        store.saveIsland(
            island.copy(
                enabled = true,
                timerModule = true,
                timerDurationMinutes = minutes,
                timerRunning = true,
                timerEndEpochMs = System.currentTimeMillis() +
                    (minutes * 60_000f).toLong(),
                timerRemainingMs = 0L,
            ),
        )
        toast("Minuteur de ${minutes.toInt()} min démarré")
        refreshOverlay()
    }

    private fun openSetting(key: String) {
        val action = when (key) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "input" -> Settings.ACTION_INPUT_METHOD_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        runCatching {
            startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    private fun switchProfile(choice: ActionChoice) {
        val phase6 = store.loadPhase6()
        val profile = phase6.profiles.firstOrNull { it.id == choice.packageName }
        if (profile == null) {
            toast("Profil introuvable")
            return
        }
        val nextId = if (phase6.activeProfileId == profile.id) "" else profile.id
        store.savePhase6(phase6.copy(activeProfileId = nextId))
        toast(
            if (nextId.isEmpty()) {
                "Profil ${profile.name} désactivé"
            } else {
                "Profil ${profile.name} activé"
            },
        )
        refreshOverlay()
    }

    /**
     * Sélecteur système de méthode de saisie. Depuis un service, certains
     * constructeurs (MIUI notamment) peuvent le bloquer : repli propre
     * vers les réglages de saisie, avec message clair.
     */
    private fun showInputMethodPicker() {
        val manager = getSystemService(InputMethodManager::class.java)
        val shown = runCatching {
            manager?.showInputMethodPicker()
            true
        }.getOrDefault(false)
        if (!shown) {
            toast("Sélecteur bloqué par le système : ouverture des réglages de saisie")
            openSetting("input")
        }
    }

    private fun openWriteSettings(feature: String) {
        runCatching {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:$packageName"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        toast("Autorisez Orbit Touch à modifier les réglages système ($feature)")
    }

    companion object {
        private const val DEFAULT_ACCENT = 0xFF6750A4L

        @Volatile
        private var instance: OrbitAccessibilityService? = null

        /** Affiche un widget depuis l'écran de réglages (aperçu/test). */
        fun showWidget(kind: WidgetKind) {
            instance?.showWidget(kind)
        }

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

        @Volatile
        var activeFreeZoneCount: Int = 0
            private set

        @Volatile
        var activeArcDockCount: Int = 0
            private set
    }
}
