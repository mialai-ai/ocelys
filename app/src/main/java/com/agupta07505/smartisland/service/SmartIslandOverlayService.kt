/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.agupta07505.smartisland.data.AppProfilesStore
import com.agupta07505.smartisland.data.EmergencySequence
import com.agupta07505.smartisland.data.EmergencySequenceDetector
import com.agupta07505.smartisland.data.ForegroundPackageStore
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandCommand
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.IslandEvent
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.data.collapsedCompanionSizeDp
import com.agupta07505.smartisland.data.forOrientation
import com.agupta07505.smartisland.model.BackStepRules
import com.agupta07505.smartisland.model.ExemptMode
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.cutoutCardCount
import com.agupta07505.smartisland.model.hasSecondaryCutout
import com.agupta07505.smartisland.model.notchCompanionPlan
import com.agupta07505.smartisland.ui.CollapsedGroupSpan
import com.agupta07505.smartisland.ui.IslandViewModel
import com.agupta07505.smartisland.ui.collapsedGroupSpan
import com.agupta07505.smartisland.ui.collapsedTopShiftDp
import com.agupta07505.smartisland.ui.expanded.SystemNight
import com.agupta07505.smartisland.util.ScreenPowerState
import com.agupta07505.smartisland.util.ScreenPowerWatcher
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.BatterySurface
import com.agupta07505.smartisland.util.FaceIdController
import com.agupta07505.smartisland.util.FullscreenProbe
import com.agupta07505.smartisland.util.FullscreenProbeRunner
import com.agupta07505.smartisland.util.HotspotSettingsAutomation
import com.agupta07505.smartisland.util.InAppStopwatch
import com.agupta07505.smartisland.util.InAppTimer
import com.agupta07505.smartisland.util.ShadeDetector
import com.agupta07505.smartisland.util.SilentActionGuard
import com.agupta07505.smartisland.util.StatusBarReapplier
import com.agupta07505.smartisland.util.SystemAnimScale
import com.agupta07505.smartisland.util.TorchController
import com.agupta07505.smartisland.util.UsageForegroundSource
import com.agupta07505.smartisland.util.UtilityBridge
import com.agupta07505.smartisland.util.runCatchingLogged
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmartIslandOverlayService : AccessibilityService() {
    private lateinit var windowManager: WindowManager
    @Inject lateinit var repository: SmartIslandSettingsRepository
    @Inject lateinit var notificationRepository: INotificationRepository
    private var islandView: OverlayComposeView? = null
    private var fullscreenProbe: FullscreenProbeRunner? = null
    private var fullscreenHide: OverlayFullscreenHide? = null
    private val overlayOwners = OverlayViewTreeOwners()
    private lateinit var systemEventReceiver: SystemEventReceiver
    private val viewModelHolder = OverlayViewModelHolder()
    private val viewModel: IslandViewModel get() = viewModelHolder.get()
    private var isLockScreenActive: Boolean = false
    private var systemEventReceiverRegistered = false
    private var screenStateReceiverRegistered = false
    private val foreground = OverlayForeground(this) { destroyed }
    private val isTouchableRegionSupported = MutableStateFlow(false)
    @Volatile private var destroyed = false
    private var isWindowExpanded: Boolean = false
    private var widgetWindowOpen: Boolean = false
    private var widgetWindowJob: Job? = null
    private var collapseJob: Job? = null
    private var lastParams: WindowManager.LayoutParams? = null
    // BUG-021 (volet de notifications impossible à descendre) : en état
    // réduit, la fenêtre visuelle pleine largeur est NON tactile et un
    // relais tactile borné à la pilule transmet les touches au contenu.
    // Le bord haut reste ainsi libre pour le glissement système.
    private var touchRelayView: View? = null
    private var lastRelayRect: Rect? = null
    private var relayScreenX = 0
    private var relayScreenY = 0
    private var visualWindowY = 0
    private var lastEventTypesCheckMs = 0L
    // BUG-020 (batterie en veille, socle île + gestes) : état écran
    // suivi pour une quiescence complète écran éteint, voir
    // onScreenOffQuiesce / onScreenOnResume.
    @Volatile private var screenOn = true
    @Volatile private var screenQuiesced = false
    private var appliedEventTypes: Int? = null
    private var contentEventsWanted: Boolean? = null
    private var clickEventsWanted = false

    private var eventMonitors: OverlayEventMonitors? = null

    // Ocelys edge gestures, hosted by this same accessibility service
    private val gestureAccent = MutableStateFlow(SmartIslandSettings.Default.accentColor)
    private var edgeGestures: EdgeGestureHost? = null

    private val serviceScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Main.immediate +
            CoroutineExceptionHandler { _, error ->
                AppLogRecorder.e(TAG, "unhandled overlay coroutine failure", error)
            }
    )

    // lazy: the repositories are injected in onCreate, a field initializer would read them before that
    private val torch by lazy {
        OverlayTorchController(
            context = this,
            scope = serviceScope,
            repository = repository,
            notificationRepository = notificationRepository,
            viewModelHolder = viewModelHolder,
            isDestroyed = { destroyed },
        )
    }

    private val faceUnlock = OverlayFaceUnlockController(
        context = this,
        scope = serviceScope,
        viewModelHolder = viewModelHolder,
    )

    private val statusBarReapplier by lazy { StatusBarReapplier() }

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            runCatchingLogged(TAG, "Screen-state callback failed") {
                if (destroyed || !viewModelHolder.ready) return@runCatchingLogged
                if (intent.action == Intent.ACTION_USER_PRESENT) {
                    // Déverrouillage : reprise immédiate et complète si
                    // l'allumage n'a pas déjà tout restauré (AOD inclus).
                    if (!screenOn || screenQuiesced) onScreenOnResume()
                    setLocked(false)
                    faceUnlock.onUserPresent()
                    statusBarReapplier.trigger("unlock")
                    applyWindowLayout()
                    // BUG-091 : déverrouillage = réévaluation unique
                    // plein écran/jeu, aucun sondage.
                    scheduleVisibilityReevaluation("déverrouillage")
                }
            }
        }
    }

    /**
     * Batterie (1.11.5) : état réel de l'écran, mode « toujours
     * afficher » compris. SCREEN_OFF seul ne suffit pas : en AOD,
     * l'affichage est en DOZE et non interactif. Le watcher croise
     * isInteractive, l'état d'affichage et les broadcasts, sans
     * sondage, et ne signale que les vraies bascules.
     */
    private val screenPowerWatcher by lazy { ScreenPowerWatcher(this) { interactive ->
        runCatchingLogged(TAG, "Screen power callback failed") {
            if (destroyed) return@runCatchingLogged
            if (interactive) {
                if (viewModelHolder.ready) onScreenOnResume()
            } else {
                onScreenOffQuiesce()
            }
        }
    } }

    /**
     * BUG-020 (drain en veille confirmé : -10 % en 2 h écran éteint
     * contre -1 % sans l'app, configuration île + gestes seuls).
     * Avant : la fenêtre Compose de l'île restait attachée écran
     * éteint (cycle de vie seulement STARTED), le service de premier
     * plan tournait, les moniteurs du socle sondaient en permanence
     * (vitesse de transfert toutes les ~10 s, point d'accès toutes
     * les 30 s, callbacks connectivité/volume/appareil), les zones
     * de gestes restaient attachées et le service d'accessibilité
     * continuait de recevoir les événements de fenêtres. Le processus
     * ne dormait jamais profondément.
     * Écran éteint désormais : fenêtre île et relais retirés
     * (composition disposée), cycle de vie CREATED, moniteurs du
     * socle arrêtés, fenêtres gestes/éléments/épingles retirées,
     * premier plan arrêté, aucun événement d'accessibilité demandé.
     * La séquence d'urgence volume reste détectée (touches filtrées,
     * indépendantes des types d'événements). Tout est restauré à
     * l'allumage, réglages inchangés.
     */
    private fun onScreenOffQuiesce() {
        if (screenQuiesced && !screenOn) return
        screenOn = false
        screenQuiesced = true
        if (viewModelHolder.ready) viewModel.setScreenInteractive(false)
        torch.setScreenOn(false)
        viewModel.widgetIsland.close(snap = true)
        statusBarReapplier.stopWatcher()
        // The shade closes with the screen; its window event may come late
        shade.shadeOpen = false
        viewModel.setShadeOpen(false)
        setLocked(true)
        // BUG-091 : le type jeu/vidéo ne survit pas à l'extinction ;
        // il est relu au premier plan réel à la reprise.
        if (viewModelHolder.ready) updateForegroundKind(null)
        runCatchingLogged(TAG, "screen off face unlock failed") { faceUnlock.onScreenOff() }
        runCatchingLogged(TAG, "screen off hide refresh failed") { fullscreenHide?.forceRefresh() }
        runCatchingLogged(TAG, "screen off gestures failed") { edgeGestures?.onScreenOff() }
        // 1.8.0 : ACTION_BATTERY_CHANGED (sticky, fréquent) ne réveille
        // plus le processus écran éteint ; ré-enregistré à l'allumage,
        // le sticky redonne l'état courant immédiatement.
        runCatchingLogged(TAG, "screen off receiver failed") {
            unregisterSystemEventReceiver()
        }
        runCatchingLogged(TAG, "screen off monitors failed") { eventMonitors?.stop() }
        eventMonitors = null
        // Écran éteint propre : retrait confirmé, orphelines réessayées.
        runCatchingLogged(TAG, "screen off island teardown failed") {
            removeCollapsedWindow()
            IslandProcessRegistry.retryOrphans()
        }
        overlayOwners.pause()
        foreground.stopSafely()
        updateAccessibilityEventTypes(force = true)
    }

    private fun onScreenOnResume() {
        // Reprise très rapide et idempotente : caches de fenêtres
        // invalidés, tout est restauré sans attendre un événement
        // d'une autre application (BUG-065/064 non régressés).
        screenOn = true
        screenQuiesced = false
        if (viewModelHolder.ready) viewModel.setScreenInteractive(true)
        lastParams = null
        lastRelayRect = null
        windowPackageCache.clear()
        torch.setScreenOn(true)
        overlayOwners.resume()
        // IPC unique de reprise : à l'allumage, l'état réel du
        // verrouillage est relu une fois, le cache suit ensuite.
        setLocked(isKeyguardLocked())
        faceUnlock.onScreenOn(isLockScreenActive)
        statusBarReapplier.trigger("screen on")
        statusBarReapplier.startWatcher()
        reconcileSystemEventReceiver(viewModel.displaySettings.value)
        if (systemEventReceiverRegistered) systemEventReceiver.onScreenOn(this)
        if (eventMonitors == null && viewModelHolder.ready) startEventMonitors()
        edgeGestures?.onScreenOn()
        updateAccessibilityEventTypes(force = true)
        if (viewModelHolder.ready && viewModel.displaySettings.value.enabled) {
            foreground.ensureStarted()
            ensureCollapsedWindow()
        }
        applyWindowLayout()
        // BUG-091 : allumage = une relecture fenêtres bornée pour
        // réévaluer plein écran et jeu sur l'app réellement devant,
        // au lieu d'attendre un événement d'une autre application.
        scheduleVisibilityReevaluation("allumage écran")
    }

    private val visibilityReevaluationRunnable = Runnable {
        if (destroyed || !screenOn || !viewModelHolder.ready) return@Runnable
        runCatchingLogged(TAG, "Visibility reevaluation failed") {
            val locked = isKeyguardLocked()
            setLocked(locked)
            refreshWindowsNow(locked)
            fullscreenHide?.forceRefresh()
        }
    }

    /** Une seule relecture différée, jamais un sondage continu. */
    private fun scheduleVisibilityReevaluation(reason: String) {
        windowHandler.removeCallbacks(visibilityReevaluationRunnable)
        windowHandler.postDelayed(
            visibilityReevaluationRunnable,
            VISIBILITY_REEVALUATION_DELAY_MS
        )
        AppLogRecorder.i("IslandVisibility", "réévaluation programmée : $reason")
    }

    // Fallback sync: check if keyguard locked state changed on window changes
    /**
     * BUG-020 (batterie) : TYPE_WINDOW_CONTENT_CHANGED est le flux le
     * plus coûteux (chaque scroll/animation de chaque app). Il n'est
     * demandé au système que si l'automatisation visuelle est armée ou
     * le point d'accès actif ; sinon seuls état et liste de fenêtres
     * arrivent, regroupés à 200 ms par notificationTimeout.
     */
    private fun updateAccessibilityEventTypes(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastEventTypesCheckMs < 5_000L) return
        lastEventTypesCheckMs = now
        // Écran éteint/AOD : aucun événement demandé au système.
        // Écran allumé mais aucune surface active (île coupée,
        // gestes/éléments/épingles/automatisation coupés, aucune
        // exception par app ni profil) : aucun événement non plus.
        val islandEnabled = viewModelHolder.ready &&
            viewModel.displaySettings.value.enabled
        val needsWindow = screenOn &&
            (islandEnabled || edgeGestures?.needsWindowEvents() == true)
        val wanted = needsWindow && edgeGestures?.needsContentEvents() == true
        // BUG-039 : clics seulement pendant un enregistrement de
        // séquence explicite ; écran éteint, toujours aucun événement.
        val clicksWanted = needsWindow && edgeGestures?.needsClickEvents() == true
        if (!force && contentEventsWanted == wanted &&
            clickEventsWanted == clicksWanted
        ) return
        // 1.8.0 : le cache n'est posé qu'après succès. Avant, un échec
        // (serviceInfo null à la connexion, info rejetée) laissait le
        // cache croire les types appliqués : CONTENT_CHANGED pouvait
        // rester demandé en permanence, ou jamais demandé.
        val applied = runCatchingLogged(TAG, "eventTypes update failed") {
            val info = serviceInfo ?: return@runCatchingLogged false
            val types = if (!needsWindow) 0 else
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                (if (wanted) AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED else 0) or
                (if (clicksWanted) {
                    AccessibilityEvent.TYPE_VIEW_CLICKED or
                        AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
                } else 0)
            if (appliedEventTypes == types) return@runCatchingLogged true
            info.eventTypes = types
            appliedEventTypes = types
            info.notificationTimeout = 200L
            serviceInfo = info
            true
        } ?: false
        if (applied) {
            contentEventsWanted = wanted
            clickEventsWanted = clicksWanted
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        BatteryDiagnostics.onAccessibilityEvent(
            event?.eventType ?: 0,
            event?.packageName?.toString() == packageName,
            screenOn
        )
        if (!screenOn) return
        updateAccessibilityEventTypes()
        // Edge gestures first: its anti-loop filter ignores our overlay
        // windows and only tracks real foreground changes.
        runCatchingLogged(TAG, "Edge gesture event failed") {
            edgeGestures?.onAccessibilityEvent(event)
        }
        runCatchingLogged(TAG, "onAccessibilityEvent failed") {
            if (destroyed || !viewModelHolder.ready) return@runCatchingLogged
            val eventType = event?.eventType
            val nowMs = SystemClock.elapsedRealtime()
            // 1.8.0 : nos propres fenêtres (île qui grandit/réduit,
            // relais, zones de gestes) émettent TYPE_WINDOWS_CHANGED à
            // chaque relayout : ignorées tôt, elles ne relancent plus
            // ni lecture IPC, ni plein écran, ni refresh — c'était la
            // boucle fenêtres propres -> événements -> lectures ->
            // relayout -> événements. Le plein écran suit désormais la
            // lecture partagée de refreshWindowsNow, pas un IPC séparé.
            val ownWindowEvent = event?.packageName?.toString() == packageName &&
                (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
                    eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
            if (ownWindowEvent) {
                // BUG-091 : nos overlays restent ignorés (anti-boucle),
                // mais ouvrir un écran Ocelys est une sortie
                // d'application : premier plan propre, type jeu/vidéo
                // effacé et une relecture plein écran. Avant, sortir
                // d'un jeu/plein écran vers les réglages ne réévaluait
                // rien et l'île restait masquée dans nos propres écrans.
                val eventClass = event?.className?.toString().orEmpty()
                val ownScreen = eventType ==
                    AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                    (eventClass.endsWith("MainActivity") ||
                        eventClass.endsWith("PickerActivity"))
                if (ownScreen) {
                    if (viewModel.foregroundPackage.value != packageName) {
                        viewModel.foregroundPackage.value = packageName
                        ForegroundPackageStore.update(packageName)
                    }
                    updateForegroundKind(packageName)
                    edgeGestures?.onForegroundPackageResolved(packageName)
                    scheduleVisibilityReevaluation("ouverture d'un écran Ocelys")
                }
                return@runCatchingLogged
            }
            if ((eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
                    eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) &&
                event?.packageName?.toString()?.contains("settings", ignoreCase = true) == true &&
                // BUG-020 : la racine (IPC coûteux) n'est lue
                // qu'après les gardes point d'accès/délai ; avant,
                // chaque événement des réglages la payait pour rien.
                HotspotSettingsAutomation.wantsWindow(nowMs)
            ) {
                BatteryDiagnostics.onRootRead()
                val root = BatteryDiagnostics.timed(BatteryDiagnostics.rootIpcTime) {
                    rootInActiveWindow
                }
                HotspotSettingsAutomation.onWindow(root, nowMs)
            }
            if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                // Contenu seul : aucun travail ici (l'automatisation a
                // déjà été servie plus haut, le verrouillage arrive par
                // état de fenêtre et ACTION_USER_PRESENT).
                return@runCatchingLogged
            }
            if (nowMs - lastKeyguardPollMs < KEYGUARD_POLL_MS) {
                // Rafale : le verrouillage ne change pas en 1 s, mais le
                // premier plan ci-dessous doit quand même suivre.
                val lockedNow = isLockScreenActive
                var fg = false
                if (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
                    eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                ) {
                    fg = refreshWindowsThrottled(lockedNow)
                }
                if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    handleOpenedPackage(event, lockedNow, fg)
                }
                return@runCatchingLogged
            }
            lastKeyguardPollMs = nowMs
            val locked = isKeyguardLocked()
            if (isLockScreenActive != locked) {
                setLocked(locked)
                if (locked) viewModel.widgetIsland.close(snap = true)
                applyWindowLayout()
            }

            var foregroundFromWindows = false
            if (eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED ||
                eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            ) {
                // Bursts are coalesced (see refreshWindowsThrottled);
                // own windows were already ignored above.
                foregroundFromWindows = refreshWindowsThrottled(locked)
            }
            if (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                handleOpenedPackage(event, locked, foregroundFromWindows)
            }
        }
    }

    private fun handleOpenedPackage(
        event: AccessibilityEvent?,
        locked: Boolean,
        foregroundFromWindows: Boolean
    ) {
        val openedPackage = event?.packageName?.toString()
        if (openedPackage.isNullOrEmpty() || openedPackage == "null" ||
            openedPackage == packageName ||
            openedPackage == "com.android.systemui" ||
            inputMethods.isInputMethodPackage(openedPackage)
        ) return
        // BUG-020 : même paquet + même classe sous 1 s = doublon
        // (rafales d'état en jeu) ; le premier passage a déjà posé
        // premier plan, exceptions et disposition.
        val openedClass = event?.className?.toString().orEmpty()
        val openedNow = SystemClock.elapsedRealtime()
        if (openedPackage == lastOpenedPackage && openedClass == lastOpenedClass &&
            openedNow - lastOpenedAtMs < 1_000L &&
            viewModel.foregroundPackage.value == openedPackage
        ) return
        lastOpenedPackage = openedPackage
        lastOpenedClass = openedClass
        lastOpenedAtMs = openedNow
        // another app's window came up
        viewModel.widgetIsland.close(snap = false, graceMs = WIDGET_ISLAND_EVENT_GRACE_MS)
        // a recorder's Save/Stop opened its app
        if (SilentActionGuard.consume(openedPackage)) {
            windowHandler.postDelayed({
                if (!destroyed) performGlobalAction(GLOBAL_ACTION_BACK)
            }, SILENT_BACK_DELAY_MS)
            return
        }
        // BUG-091 : sortie d'application = type jeu/vidéo relu pour
        // la nouvelle app et plein écran réévalué, même si la lecture
        // des fenêtres avait déjà posé le même paquet (avant, le type
        // n'était relu qu'au changement de paquet sur ce chemin et un
        // ancien « jeu » pouvait survivre à la sortie du jeu).
        updateForegroundKind(openedPackage)
        if (!locked) fullscreenHide?.forceRefresh()
        if (!foregroundFromWindows) {
            if (viewModel.foregroundPackage.value != openedPackage) {
                viewModel.foregroundPackage.value = openedPackage
                ForegroundPackageStore.update(openedPackage)
            }
            // Récents locaux opt-in (BUG-017) : ce chemin pose le
            // premier plan sans passer par refreshForegroundApp, qui
            // voyait ensuite « aucun changement » et ne notait jamais
            // l'application. Noter ici aussi ; le magasin déduplique
            // et vérifie l'opt-in.
            if (!locked) RecentAppsStore.record(this, openedPackage)
        }
        // BUG-088 : ce chemin posait le premier plan de l'île
        // sans jamais le pousser à l'hôte gestes/stats ; si
        // l'événement d'état avait été filtré ou manqué côté
        // hôte, la bande restait à la position de l'ancienne
        // application. Poussée idempotente, dédupliquée là-bas.
        if (!locked) edgeGestures?.onForegroundPackageResolved(openedPackage)
        applyWindowLayout()
        // Dialogs also trigger window changes, so leave notification dismissal to explicit actions.
    }

    // Idée 58 : catégorie jeu/vidéo de l'app au premier plan, lue
    // seulement au changement d'app et seulement si un contexte
    // jeu/vidéo est coché ; cache borné, aucun sondage.
    private val foregroundKindCache =
        HashMap<String, com.agupta07505.smartisland.model.ForegroundAppKind>()

    private fun updateForegroundKind(packageName: String?) {
        val extras = viewModel.settingsSnapshot().ocelysExtras()
        if (!com.agupta07505.smartisland.model.ContextHideRules
                .wantsAppKind(extras) || packageName.isNullOrBlank()
        ) {
            viewModel.setForegroundKind(
                com.agupta07505.smartisland.model.ForegroundAppKind.Other
            )
            return
        }
        val kind = foregroundKindCache[packageName] ?: run {
            val category = runCatchingLogged(TAG, "Reading app category failed") {
                packageManager.getApplicationInfo(packageName, 0).category
            }
            val resolved = when (category) {
                android.content.pm.ApplicationInfo.CATEGORY_GAME ->
                    com.agupta07505.smartisland.model.ForegroundAppKind.Game
                android.content.pm.ApplicationInfo.CATEGORY_VIDEO ->
                    com.agupta07505.smartisland.model.ForegroundAppKind.Video
                else -> com.agupta07505.smartisland.model.ForegroundAppKind.Other
            }
            if (foregroundKindCache.size >= 64) foregroundKindCache.clear()
            foregroundKindCache[packageName] = resolved
            resolved
        }
        viewModel.setForegroundKind(kind)
    }

    private fun refreshForegroundApp(
        locked: Boolean,
        windowList: List<AccessibilityWindowInfo>
    ): Boolean {
        imeTopPx = runCatchingLogged(TAG, "Reading the keyboard window failed") {
            val bounds = Rect()
            windowList.filter { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
                .minOfOrNull { w -> w.getBoundsInScreen(bounds); bounds.top }
        } ?: Int.MAX_VALUE
        // BUG-040 : même lecture, aucun coût ajouté — prévenir les
        // gestes de bord que le clavier est ouvert ou fermé.
        edgeGestures?.onKeyboardChanged(imeTopPx != Int.MAX_VALUE)
        // Idée 58 : même signal clavier pour le masquage par contexte.
        viewModel.setKeyboardOpen(imeTopPx != Int.MAX_VALUE)
        val ignoredPackage: (String) -> Boolean = { pkg ->
            pkg == packageName || pkg == ShadeDetector.SYSTEM_UI || inputMethods.isInputMethodPackage(pkg)
        }
        // Batterie : racines paresseuses. ForegroundApp.pick ne retient
        // que la première fenêtre application focalisée non ignorée,
        // sinon la première active non ignorée ; les autres racines
        // (IPC chacune) ne sont plus lues. Sémantique inchangée, y
        // compris le cas « paquet vide sur fenêtre focalisée/active »
        // ci-dessous : sans choix, toutes les focalisées/actives ont
        // été résolues, donc l'absence de paquet est connue.
        val appTypeWindows = windowList.filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION
        }
        var picked: String? = null
        var ownAppForeground = false
        var emptyFocusedOrActive = false
        runCatchingLogged(TAG, "Reading windows for the foreground app failed") {
            val ordered = appTypeWindows.filter { it.isFocused } +
                appTypeWindows.filter { !it.isFocused && it.isActive }
            for (w in ordered) {
                val pkg = windowPackage(w)
                if (pkg.isNullOrEmpty()) {
                    emptyFocusedOrActive = true
                } else if (pkg == packageName) {
                    // BUG-088 : notre propre écran (réglages) est
                    // au premier plan. L'ignorer puis retomber sur
                    // l'ancien paquet repoussait l'application
                    // précédente vers l'hôte, qui appliquait sa
                    // position par application dans les réglages.
                    ownAppForeground = true
                    break
                } else if (!ignoredPackage(pkg)) {
                    picked = pkg
                    break
                }
            }
            true
        } ?: return false
        var fromUsage = false
        if (picked == null && !locked && appTypeWindows.isEmpty()) {
            picked = usageForeground.current(ignoredPackage)
            fromUsage = picked != null
        }
        if (picked == null && !locked && emptyFocusedOrActive) return false
        val next = picked ?: if (ownAppForeground && !locked) {
            packageName
        } else if (locked) {
            null
        } else {
            viewModel.foregroundPackage.value
        }
        // Bande de stats (retours Miai 2026-12-27 et BUG-088) :
        // pousser le premier plan résolu par les fenêtres à
        // l'hôte, qui ne voyait que les événements d'état et
        // plaçait la bande seulement à la première interaction.
        // Poussé même sans changement côté île : le chemin
        // « app ouverte » ci-dessous posait le premier plan de
        // l'île sans pousser à l'hôte, les deux détecteurs
        // pouvaient alors diverger définitivement et la bande
        // gardait la position d'une autre application alors que
        // la sonde plein écran affichait la bonne. L'hôte
        // déduplique et réaffirme la position sans reconstruire. Même
        // lecture, aucun sondage.
        if (!locked) edgeGestures?.onForegroundPackageResolved(next)
        // BUG-091 : type jeu/vidéo réaffirmé à chaque lecture
        // tranchée (cache borné, aucun IPC si déjà connu). Premier
        // plan inconnu ou verrouillé : aucun jeu prouvé, le type
        // retombe à Other au lieu de garder l'ancien jeu et de
        // masquer l'île indéfiniment ; le paquet gardé pour la
        // bande de stats, lui, ne change pas.
        updateForegroundKind(if (picked == null && !ownAppForeground) null else next)
        if (next != viewModel.foregroundPackage.value) {
            viewModel.foregroundPackage.value = next
            ForegroundPackageStore.update(next)
            updateForegroundKind(next)
            // Récents locaux opt-in : aucun usage-stats, voir Integrations.kt.
            if (!locked && next != packageName) {
                RecentAppsStore.record(this, next)
            }
            applyWindowLayout()
        }
        return true
    }

    /** Top of the keyboard window, Int.MAX_VALUE with none: touches on it are typing, not a tap away from the island. */
    @Volatile private var imeTopPx = Int.MAX_VALUE
    private var lastKeyguardPollMs = 0L
    private var lastOpenedPackage: String? = null
    private var lastOpenedClass: String = ""
    private var lastOpenedAtMs = 0L
    private var lastWindowRefreshMs = 0L
    private var windowRefreshPending = false
    private val windowHandler by lazy { Handler(Looper.getMainLooper()) }
    private val geometry: OverlayTouchGeometry by lazy {
        OverlayTouchGeometry(
            service = this,
            viewModelHolder = viewModelHolder,
            rotation = rotation,
            touchRegionSupported = { isTouchableRegionSupported.value },
        )
    }
    private val launcher by lazy {
        OverlayAppLauncher(
            service = this,
            notificationRepository = notificationRepository,
            windowHandler = windowHandler,
            viewModelHolder = viewModelHolder,
            isReady = { !destroyed && viewModelHolder.ready },
        )
    }
    private val windowRefreshRunnable = Runnable {
        windowRefreshPending = false
        if (destroyed || !viewModelHolder.ready) return@Runnable
        runCatchingLogged(TAG, "Trailing window refresh failed") {
            val locked = isKeyguardLocked()
            setLocked(locked)
            refreshWindowsNow(locked)
        }
    }

    private val windowPackageCache = HashMap<Int, String>()

    private val usageForeground by lazy { UsageForegroundSource(applicationContext) }

    private fun windowPackage(w: AccessibilityWindowInfo): String? {
        windowPackageCache[w.id]?.let { return it }
        BatteryDiagnostics.onRootRead()
        val pkg = BatteryDiagnostics.timed(BatteryDiagnostics.rootIpcTime) {
            w.root?.packageName?.toString()
        } ?: return null
        if (windowPackageCache.size >= WINDOW_PACKAGE_CACHE_MAX) windowPackageCache.clear()
        windowPackageCache[w.id] = pkg
        return pkg
    }

    private fun refreshWindowsThrottled(locked: Boolean): Boolean {
        val now = SystemClock.elapsedRealtime()
        val since = now - lastWindowRefreshMs
        // BUG-020 : plein écran, premier plan inchangé, les
        // lectures fenêtres sont fusionnées à 1 s (le jeu émet des
        // rafales) ; un changement de premier plan repasse par
        // handleOpenedPackage et la lecture différée ci-dessous.
        val minMs = if (viewModel.fullscreenHidden.value) 1_000L else WINDOW_REFRESH_MIN_MS
        if (since >= minMs) {
            windowHandler.removeCallbacks(windowRefreshRunnable)
            windowRefreshPending = false
            return refreshWindowsNow(locked)
        }
        if (!windowRefreshPending) {
            windowRefreshPending = true
            windowHandler.postDelayed(windowRefreshRunnable, minMs - since)
        }
        return true
    }

    private var settleScanArmedAtMs = 0L
    private val settleScanRunnable = Runnable {
        if (destroyed || !viewModelHolder.ready) return@Runnable
        // BUG-020 : plafond dur — si une lecture fenêtres a déjà
        // eu lieu depuis l'armement, le scan de stabilisation est
        // annulé au lieu de relire toute la liste.
        if (lastWindowRefreshMs > settleScanArmedAtMs) return@Runnable
        runCatchingLogged(TAG, "Settle window scan failed") {
            val locked = isKeyguardLocked()
            setLocked(locked)
            refreshWindowsNow(locked, schedule = false)
        }
    }

    private fun scheduleSettleScans() {
        // BUG-020 (batterie, 2026-12-19) : un seul scan de
        // stabilisation au lieu de deux. Le second (1,1 s) relisait
        // toute la liste des fenêtres après chaque rafale ; si
        // l'application au premier plan bouge encore à ce moment,
        // son événement d'état relance de toute façon une lecture.
        windowHandler.removeCallbacks(settleScanRunnable)
        settleScanArmedAtMs = SystemClock.elapsedRealtime()
        windowHandler.postDelayed(settleScanRunnable, SETTLE_SCAN_FIRST_MS)
    }

    private fun refreshWindowsNow(locked: Boolean, schedule: Boolean = true): Boolean {
        lastWindowRefreshMs = SystemClock.elapsedRealtime()
        // 1.8.0 : UNE lecture IPC pour premier plan + volet + plein
        // écran. Avant : cette lecture + celle du détecteur plein
        // écran à chaque événement + son sondage 10 s + un scan de
        // stabilisation systématique après chaque rafale.
        BatteryDiagnostics.onWindowListRead()
        val list = runCatchingLogged(TAG, "Reading the window list failed") {
            BatteryDiagnostics.timed(BatteryDiagnostics.windowListIpcTime) { windows.toList() }
        } ?: return false
        // BUG-088 : purger le cache paquet par fenêtre des
        // fenêtres disparues. Un id de fenêtre réutilisé par une
        // autre application relisait sinon l'ancien paquet en
        // cache, pendant que la sonde plein écran, qui relit la
        // racine, affichait la bonne application.
        windowPackageCache.keys.retainAll(list.map { it.id }.toSet())
        val beforeForeground = viewModel.foregroundPackage.value
        val beforeShade = shade.shadeOpen
        val beforeIme = imeTopPx
        val beforeFullscreen = viewModel.fullscreenHidden.value
        shade.refreshShadeState(locked, list)
        fullscreenHide?.refreshFrom(list)
        val handled = refreshForegroundApp(locked, list)
        val changed = beforeForeground != viewModel.foregroundPackage.value ||
            beforeShade != shade.shadeOpen ||
            beforeIme != imeTopPx ||
            beforeFullscreen != viewModel.fullscreenHidden.value
        // Stabilisation seulement si quelque chose a bougé (ou si la
        // lecture n'a pas pu trancher le premier plan : rattrapage).
        if (schedule && (changed || !handled)) scheduleSettleScans()
        return handled
    }

    private val shade = OverlayShadeTracker(
        service = this,
        viewModel = { viewModel },
        windowPackage = { windowPackage(it) },
    )
    private val inputMethods = InputMethodPackageCache(this)

    /** The press of Back the expanded island took, so its repeats and its release do not reach the app below. */
    private var backKeyTaken = false

    // BUG-005 (tactile totalement bloqué) : séquence volume d'urgence.
    // L'ancien Volume haut + bas maintenus ouvre le menu d'accessibilité
    // du système sur l'appareil de test : abandonné. Défaut : alternance
    // Haut, Bas répété trois fois en 15 s maximum, sans rapidité (voir EmergencyStop).
    private val emergencyHandler = Handler(Looper.getMainLooper())
    private val emergencyDetector = EmergencySequenceDetector()
    private val emergencyHoldRunnable = Runnable {
        if (emergencyDetector.holdReached(SystemClock.uptimeMillis())) {
            emergencyDetector.reset()
            triggerEmergencyStop()
        }
    }
    private var reactivateReceiver: BroadcastReceiver? = null

    /**
     * Back key (a hardware key or the 3-button bar). It closes the widget island, and an expanded island that owns
     * Back (one the user opened, held with the white pill or with a selected text) takes it: a selection first, then
     * the card's steps, then the island itself. The back gesture reaches the focused overlay window instead
     * ([OverlayComposeView])
     */
    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event == null || destroyed) return false
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        ) {
            // Détection d'urgence avant tout autre garde-fou : elle doit
            // marcher même si l'île est coupée ou pas encore prête.
            val isUp = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
            val sequence = EmergencyStop.currentSequence(this)
            when (event.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (event.repeatCount == 0) {
                        val triggered = emergencyDetector.onKeyDown(
                            sequence, isUp, event.eventTime
                        )
                        if (sequence == EmergencySequence.HoldDown && !isUp) {
                            emergencyHandler.removeCallbacks(emergencyHoldRunnable)
                            emergencyHandler.postDelayed(
                                emergencyHoldRunnable,
                                EmergencySequenceDetector.HOLD_MS
                            )
                        }
                        updateAccessibilityEventTypes(force = true)
        EmergencyStop.updateDiagnostic { diag ->
                            diag.copy(
                                volumeUpPressed = if (isUp) true else diag.volumeUpPressed,
                                volumeDownPressed = if (!isUp) true else diag.volumeDownPressed,
                                lastKeyLabel = if (isUp) "Volume haut" else "Volume bas",
                                lastKeyAtMs = System.currentTimeMillis(),
                                sequenceProgress = emergencyDetector.currentProgress,
                                sequenceTarget = emergencyDetector.target(sequence)
                            )
                        }
                        if (triggered) triggerEmergencyStop()
                    }
                    if (viewModelHolder.ready) {
                        eventMonitors?.onVolumeKeyPressed(event.keyCode)
                    }
                }
                KeyEvent.ACTION_UP -> {
                    emergencyDetector.onKeyUp(sequence, isUp)
                    if (sequence == EmergencySequence.HoldDown && !isUp) {
                        emergencyHandler.removeCallbacks(emergencyHoldRunnable)
                    }
                    EmergencyStop.updateDiagnostic { diag ->
                        diag.copy(
                            volumeUpPressed = if (isUp) false else diag.volumeUpPressed,
                            volumeDownPressed = if (!isUp) false else diag.volumeDownPressed,
                            sequenceProgress = emergencyDetector.currentProgress,
                            sequenceTarget = emergencyDetector.target(sequence)
                        )
                    }
                }
            }
            // Jamais consommées : le volume et les combinaisons système
            // restent intacts.
            return false
        }
        if (!viewModelHolder.ready) return false
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.keyCode == KeyEvent.KEYCODE_VOLUME_MUTE
        ) {
            eventMonitors?.onVolumeKeyPressed(event.keyCode)
            return false
        }
        if (event.keyCode != KeyEvent.KEYCODE_BACK) return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount > 0) return backKeyTaken
                // BUG-042 : panneau ouvert (non focalisable) fermé
                // par le retour, avant l'île.
                if (edgeGestures?.closePanelIfOpen() == true) {
                    backKeyTaken = true
                    return true
                }
                viewModel.widgetIsland.close(snap = false)
                backKeyTaken = viewModel.handleBack()
                return backKeyTaken
            }
            KeyEvent.ACTION_UP -> {
                val taken = backKeyTaken
                backKeyTaken = false
                return taken
            }
        }
        return false
    }

    /** BUG-005 : coupe immédiatement tous les overlays Ocelys. */
    private fun triggerEmergencyStop() {
        EmergencyStop.setStopped(this, true)
        // Confirmation d'urgence, elle aussi coupée en mode
        // silencieux si le réglage est actif : l'arrêt des overlays,
        // lui, reste immédiat et visible.
        com.agupta07505.smartisland.util.VibrationGate.vibrate(
            this,
            android.os.VibrationEffect.createWaveform(
                longArrayOf(0, 180, 90, 180), -1
            ),
            source = "urgence volume"
        )
        if (viewModelHolder.ready) viewModel.collapse()
        edgeGestures?.emergencyStop()
        IslandControlBridge.clear()
        removeCollapsedWindow()
        EmergencyStop.updateDiagnostic {
            it.copy(lastTriggerAtMs = System.currentTimeMillis(), sequenceProgress = 0)
        }
        AppLogRecorder.w("EmergencyStop", "overlays coupés par la séquence volume d'urgence")
    }

    /**
     * BUG-091 (île ne s'affiche plus, même après urgence et
     * redémarrage) : réactivation explicite = état transitoire de
     * visibilité réinitialisé sans perdre les réglages, fenêtre île
     * retirée puis recréée, signature de layout invalidée. Avant,
     * la réactivation retrouvait bascule/plein écran/jeu coincés et
     * une fenêtre existante invisible, et ne recréait rien.
     */
    private fun recoverIslandVisibility(reason: String) {
        if (destroyed || !viewModelHolder.ready) return
        viewModel.resetTransientVisibility(reason)
        lastLayoutSignature = null
        removeCollapsedWindow()
        IslandProcessRegistry.retryOrphans()
        if (screenOn && !EmergencyStop.isStopped(this) &&
            viewModel.displaySettings.value.enabled
        ) {
            foreground.ensureStarted()
            ensureCollapsedWindow()
            islandView?.visibility = View.VISIBLE
            applyWindowLayout()
            scheduleVisibilityReevaluation(reason)
        }
        com.agupta07505.smartisland.model.IslandVisibilityDiagnostic.recordWindow(
            "après réactivation ($reason) : attachée=${islandView?.isAttachedToWindow} " +
                "visibilité=${islandView?.visibility} alpha=${islandView?.alpha} " +
                (fullscreenHide?.diagnostic() ?: "")
        )
        AppLogRecorder.w("IslandVisibility", "île réactivée et recréée : $reason")
    }

    private fun registerReactivateReceiver() {
        if (reactivateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: android.content.Context?, intent: Intent?) {
                if (intent?.action == EmergencyStop.ACTION_TEST_STOP) {
                    triggerEmergencyStop()
                    return
                }
                if (intent?.action != EmergencyStop.ACTION_REACTIVATE) return
                EmergencyStop.setStopped(this@SmartIslandOverlayService, false)
                // BUG-024 : reconstruction complète (gestes compris),
                // pas un simple refresh qui pouvait retrouver les
                // caches d'état d'avant l'urgence et ne rien recréer.
                edgeGestures?.reactivateOverlays()
                installIslandControlBridge()
                // BUG-091 : réactivation explicite recrée l'île et
                // réinitialise l'état de visibilité coincé.
                recoverIslandVisibility("réactivation explicite après urgence")
            }
        }
        reactivateReceiver = receiver
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(
                    receiver,
                    IntentFilter(EmergencyStop.ACTION_REACTIVATE).apply {
                        addAction(EmergencyStop.ACTION_TEST_STOP)
                    },
                    android.content.Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(receiver, IntentFilter(EmergencyStop.ACTION_REACTIVATE).apply {
                    addAction(EmergencyStop.ACTION_TEST_STOP)
                })
            }
        }
    }

    override fun onInterrupt() {
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        SystemNight.update(newConfig.uiMode)
        // wrapped: a throw here would make Android disable the service automatically
        runCatchingLogged(TAG, "onConfigurationChanged failed") {
            if (destroyed || !viewModelHolder.ready) return@runCatchingLogged
            // Only a real turn hides the island
            val turned = newConfig.orientation != rotation.lastConfigOrientation
            rotation.lastConfigOrientation = newConfig.orientation
            geometry.invalidateCutout()
            statusBarReapplier.trigger("configuration change")
            if (turned) {
                // the window list has no status bar for a moment while the screen turns
                fullscreenHide?.holdForRotation()
                rotation.beginRotationVeil(quarterTurn = true)
            }
            rotation.refreshOrientation()
            edgeGestures?.onConfigurationChanged()
            applyWindowLayout()
            // BUG-091 : après rotation, une relecture bornée une fois
            // la liste des fenêtres stabilisée (le hold plein écran
            // couvre l'intervalle), jamais un sondage.
            if (turned) scheduleVisibilityReevaluation("rotation")
            // The same settling delay applies after a configuration change.
            rotation.scheduleOrientationRefresh()
        }
    }

    private val rotation: OverlayRotationController = OverlayRotationController(
        service = this,
        scope = serviceScope,
        viewModelHolder = viewModelHolder,
        isDestroyed = { destroyed },
        invalidateCutout = { geometry.invalidateCutout() },
        applyWindowParams = { updateWindowLayoutParams(isWindowExpanded, it) },
    )

    override fun onCreate() {
        super.onCreate()
        destroyed = false
        screenOn = ScreenPowerState.isInteractiveDisplay(this)
        screenQuiesced = !screenOn
        // Exceptions par application : chargées avant le ViewModel pour
        // que l'île les applique dès le premier plan connu.
        AppProfilesStore.load(this)
        registerReactivateReceiver()
        // the system animator duration scale (Developer options / Remove animations)
        SystemAnimScale.start(this)

        runCatchingLogged(TAG, "createNotificationChannel failed") {
            foreground.createChannel()
        }

        val resolvedWindowManager = runCatchingLogged(TAG, "WindowManager initialization failed") {
            getSystemService(WindowManager::class.java)
        }
        if (resolvedWindowManager == null) {
            AppLogRecorder.e(TAG, "WindowManager unavailable, overlay cannot start")
            return
        }
        windowManager = resolvedWindowManager

        // Developer options test of fullscreen detection, off until the switch is turned on
        val probe = FullscreenProbeRunner(this, resolvedWindowManager) { islandView }
        fullscreenProbe = probe
        serviceScope.launch {
            FullscreenProbe.enabled.collect { on -> if (on) probe.start() else probe.stop() }
        }

        val initializedViewModel = runCatchingLogged(TAG, "Overlay ViewModel initialization failed") {
            // Lifecycle must be restored before the service-owned ViewModel is created
            overlayOwners.resume()
            ViewModelProvider(
                overlayOwners,
                IslandViewModel.provideFactory(repository, notificationRepository)
            )[IslandViewModel::class.java]
        }
        if (initializedViewModel == null) {
            AppLogRecorder.e(TAG, "overlay ViewModel unavailable, overlay cannot start")
            return
        }
        viewModelHolder.set(initializedViewModel)
        rotation.lastConfigOrientation = resources.configuration.orientation
        rotation.refreshOrientation()
        rotation.registerRotationListener()
        registerSystemReceivers()
        torch.setScreenOn(screenOn)
        torch.start()
        startEventMonitors()
        faceUnlock.start(isLockScreenActive)
        startStateCollectors()
        startLayoutRefreshCollectors()
        installIslandControlBridge()
        startFullscreenHide(resolvedWindowManager)
        // Ocelys edge gestures (optional, off by default)
        ensureEdgeGestures()
    }

    /**
     * BUG-046 : l'hôte gestes/éléments/épingles ne doit jamais
     * manquer pendant que le service et l'île vivent. Créé une
     * seule fois ; rappelé aux points de reprise du cycle de vie
     * (connexion du service, fermeture de la tâche) au cas où sa
     * création initiale aurait échoué. Vérification nulle, aucun
     * coût permanent.
     */
    /**
     * BUG-043 : actions du panneau bas de contrôle de l'île.
     * Réinstallées à chaque connexion (le ViewModel peut être
     * nouveau), retirées à la déliaison, à la destruction et à
     * l'arrêt d'urgence Haut-Bas ×3.
     */
    private fun installIslandControlBridge() {
        if (!viewModelHolder.ready) return
        IslandControlBridge.state = {
            IslandControlState(
                cards = viewModel.visibleNotifications.value,
                selectedIndex = viewModel.selectedIndex.value
            )
        }
        IslandControlBridge.openIsland = { viewModel.openForControlPanel() }
        IslandControlBridge.holdIsland = { held ->
            viewModel.setAutoCollapseHeld(held)
            if (held) viewModel.openForControlPanel()
        }
        IslandControlBridge.next = { viewModel.switchNotification(true) }
        IslandControlBridge.previous = { viewModel.switchNotification(false) }
        IslandControlBridge.dismissCurrent = {
            viewModel.dismissCurrentKeepingIslandOpen()
        }
        IslandControlBridge.openCurrent = {
            viewModel.visibleNotifications.value
                .getOrNull(viewModel.selectedIndex.value)
                ?.let { launcher.openNotification(it) }
        }
        IslandControlBridge.replyCurrent = {
            viewModel.replyToCurrentFromPanel()
        }
    }

    private fun ensureEdgeGestures() {
        if (destroyed || edgeGestures != null) return
        runCatchingLogged(TAG, "Edge gestures start failed") {
            edgeGestures = EdgeGestureHost(this, serviceScope, gestureAccent, notificationRepository)
                .also { host ->
                    host.onEventTypesChanged = {
                        updateAccessibilityEventTypes(force = true)
                    }
                    host.start()
                    // Issue #27 : config anti-marquage initiale,
                    // les changements suivent le collecteur de
                    // réglages existant ci-dessous.
                    host.onBurnInChanged(
                        viewModel.settingsSnapshot().ocelysExtras()
                    )
                }
        }
    }

    private fun startFullscreenHide(wm: WindowManager) {
        val hide = OverlayFullscreenHide(
            service = this,
            windowManager = wm,
            scope = serviceScope,
            viewModel = viewModel,
            isDestroyed = { destroyed },
            isLockScreenActive = { isLockScreenActive },
            relayout = {
                applyWindowLayout()
                islandView?.requestLayout()
            }
        )
        fullscreenHide = hide
        hide.start()
    }

    private fun registerSystemReceivers() {
        systemEventReceiver = SystemEventReceiver(
            notificationRepository,
            settingsProvider = { viewModel.displaySettings.value },
            isBatteryCardExpanded = {
                viewModel.expanded.value &&
                    viewModel.currentShownNotification()?.mode == IslandMode.Battery
            }
        )
        reconcileSystemEventReceiver(viewModel.displaySettings.value)

        setLocked(isKeyguardLocked())

        screenPowerWatcher.start()
        screenOn = screenPowerWatcher.interactive
        screenQuiesced = !screenOn
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
        }
        runCatchingLogged(TAG, "registerReceiver screenStateReceiver failed") {
            registerNotExported(screenStateReceiver, screenFilter)
            screenStateReceiverRegistered = true
        }
    }

    // BUG-062 (Bluetooth suspect, service désactivé) : ce récepteur
    // n'est enregistré que si l'île est activée ET qu'au moins un
    // événement qu'il sert est activé, avec un filtre limité aux
    // groupes utiles. Avant, il vivait dès que le service
    // d'accessibilité vivait, île coupée comprise : chaque
    // ACTION_BATTERY_CHANGED et chaque connexion/déconnexion
    // Bluetooth réveillait le processus pour des cartes qui ne
    // pouvaient pas paraître. Aucun appel Bluetooth ici, seulement
    // l'écoute ; mais un processus qui dort est un suspect de moins.
    private var systemEventFilterKey: String? = null

    private fun reconcileSystemEventReceiver(settings: SmartIslandSettings) {
        if (destroyed || !screenOn || !::systemEventReceiver.isInitialized) {
            unregisterSystemEventReceiver()
            return
        }
        val extras = settings.ocelysExtras()
        val bluetooth = settings.enabled && (
            settings.isEventEnabled(IslandEvent.BLUETOOTH.id) ||
                settings.isEventEnabled(IslandEvent.BLUETOOTH_DISCONNECTED.id)
            )
        // Batterie (chemins chauds) : trois groupes indépendants.
        // ACTION_BATTERY_CHANGED est fréquent (chaque pour cent,
        // chaque variation de température) : il n'est écouté que
        // si une carte de niveau peut paraître (pleine charge,
        // batterie faible, batterie chaude, seuil de charge).
        // Branchement et économiseur seuls ne le réveillent plus.
        val plug = settings.enabled && (
            settings.isEventEnabled(IslandEvent.PLUGGED_IN.id) ||
                settings.isEventEnabled(IslandEvent.PLUGGED_OUT.id)
            )
        val saver = settings.enabled &&
            settings.isEventEnabled(IslandEvent.BATTERY_SAVER.id)
        val level = settings.enabled && (
            settings.isEventEnabled(IslandEvent.FULLY_CHARGED.id) ||
                settings.isEventEnabled(IslandEvent.LOW_BATTERY.id) ||
                settings.isEventEnabled(IslandEvent.BATTERY_HOT.id) ||
                extras.batteryHotAlertEnabled ||
                extras.lowBatteryAlertPercent > 0 ||
                extras.chargeAlertPercent in 1..99
            )
        val key = listOfNotNull(
            if (bluetooth) "bluetooth" else null,
            if (plug) "plug" else null,
            if (saver) "saver" else null,
            if (level) "level" else null
        ).joinToString("+").ifEmpty { null }
        if (key == systemEventFilterKey) return
        unregisterSystemEventReceiver()
        if (key == null) return
        runCatchingLogged(TAG, "registerReceiver failed") {
            registerNotExported(
                systemEventReceiver,
                systemEventFilter(
                    bluetooth = bluetooth, plug = plug,
                    saver = saver, level = level
                )
            )
            systemEventReceiverRegistered = true
            systemEventFilterKey = key
            // Sans groupe niveau, le sticky ACTION_BATTERY_CHANGED
            // ne sera pas livré : adoption de l'état initial par
            // une lecture unique du sticky, comme avant (état de
            // charge connu avant le premier événement branchement
            // ou économiseur). Avec le niveau, la livraison du
            // sticky à l'enregistrement s'en charge.
            if (!level && (plug || saver)) {
                systemEventReceiver.adoptInitialBatteryState(this)
            }
        }
    }

    private fun systemEventFilter(
        bluetooth: Boolean,
        plug: Boolean,
        saver: Boolean,
        level: Boolean
    ) =
        IntentFilter().apply {
            if (plug) {
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
            }
            if (saver) {
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            }
            if (level) {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
            }
            if (bluetooth) {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
            }
        }

    private fun unregisterSystemEventReceiver() {
        if (!systemEventReceiverRegistered || !::systemEventReceiver.isInitialized) return
        runCatchingLogged(TAG, "unregisterReceiver system events failed") {
            unregisterReceiver(systemEventReceiver)
        }
        systemEventReceiverRegistered = false
        systemEventFilterKey = null
    }

    /** Not exported where the flag exists (Android 13+); older versions only have the plain call. */
    private fun registerNotExported(receiver: BroadcastReceiver, filter: IntentFilter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    private fun startEventMonitors() {
        if (!screenOn) return
        eventMonitors = OverlayEventMonitors(
            context = this,
            scope = serviceScope,
            repository = notificationRepository,
            settings = { viewModel.displaySettings.value },
            settingsFlow = viewModel.displaySettings,
            shadeOpen = viewModel.shadeOpen,
            // Île masquée par le contexte : les sondages des
            // moniteurs se coupent, les récepteurs ponctuels restent.
            // BUG-020 : plein écran masqué et pilule masquée
            // coupent aussi les sondages (transfert par débit,
            // point d'accès), comme l'exemption Off ; reprise
            // immédiate au peek / à la réapparition.
            islandVisibleFlow = combine(
                viewModel.islandExemption,
                viewModel.fullscreenHidden,
                viewModel.pillHidden
            ) { exempt, fullscreen, pill ->
                exempt != ExemptMode.Off && !fullscreen && !pill
            },
            islandVisibleNow = {
                viewModel.islandExemption.value != ExemptMode.Off &&
                    !viewModel.fullscreenHidden.value && !viewModel.pillHidden.value
            },
            isVolumeCardExpanded = {
                viewModel.expanded.value &&
                    viewModel.currentShownNotification()?.mode == IslandMode.Volume
            }
        ).also { it.start() }
    }

    private fun startStateCollectors() {
        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Exempt-app visibility collector failed") {
                // The island's window is hidden (off) or dead
                viewModel.islandExemption.collectLatest { mode ->
                    AppLogRecorder.i("Exempt") {
                        "mode=$mode foreground=${viewModel.foregroundPackage.value} " +
                            "off=${viewModel.settingsSnapshot().islandExemptApps} static=${viewModel.settingsSnapshot().islandExemptAppsStatic} " +
                            "offLandscape=${viewModel.settingsSnapshot().islandExemptAppsLandscape}"
                    }
                    if (!islandActive()) return@collectLatest
                    applyWindowLayout()
                }
            }
        }

        // Idée 58 : décision de contexte distincte, appliquée aux
        // gestes/éléments/panneaux/bande seulement quand elle change.
        // Écran éteint, rien ne se reconstruit : la reprise relit l'état.
        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Context hide collector failed") {
                viewModel.contextHiddenSurfaces.collectLatest { surfaces ->
                    if (destroyed || !screenOn) return@collectLatest
                    edgeGestures?.onContextHideChanged(surfaces)
                }
            }
        }

        launchRelayoutOn("Face ID collector failed", FaceIdController.state)

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Settings collector failed") {
                repository.settings.collect { settings ->
                    gestureAccent.value = settings.accentColor
                    edgeGestures?.onBurnInChanged(settings.ocelysExtras())
                    if (destroyed) return@collect
                    AppLogRecorder.applySetting(applicationContext, settings.recordLogs)
                    reconcileSystemEventReceiver(settings)
                    // BUG-091 : réactiver l'île dans les réglages est
                    // une réactivation explicite : état transitoire
                    // réinitialisé et fenêtre recréée, réglages gardés.
                    val wasEnabled = lastIslandEnabled
                    lastIslandEnabled = settings.enabled
                    updateOverlaySession(settings.enabled)
                    if (settings.enabled && wasEnabled == false) {
                        recoverIslandVisibility("île réactivée dans les réglages")
                    }
                    updateAccessibilityEventTypes(force = true)
                    OcelysExtrasCards.onSettings(applicationContext, notificationRepository, settings)
                }
            }
        }

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Status bar collector failed") {
                combine(
                    repository.settings
                        .map { (it.statusBarHidden to it.statusBarPlan()) to (it.statusBarHideDynamic to it.enabled) }
                        .distinctUntilChanged(),
                    viewModel.pillNeedsStatusBarClear,
                    viewModel.expanded,
                    FaceIdController.state.map { it.active }.distinctUntilChanged()
                ) { (hideConfig, dynamicConfig), needed, expanded, faceIdActive ->
                    val (hidden, plan) = hideConfig
                    val (dynamic, islandEnabled) = dynamicConfig
                    val expandedCardOpen = expanded || viewModel.appsLauncherOpen.value || viewModel.widgetIsland.open.value
                    Triple(hidden, plan, dynamic to (needed || (islandEnabled && faceIdActive && !expandedCardOpen)))
                }.collect { (hidden, plan, dynamicState) ->
                    if (destroyed) return@collect
                    val (dynamic, needed) = dynamicState
                    statusBarReapplier.onSettings(
                        hidden = hidden,
                        plan = plan,
                        dynamic = dynamic,
                        dynamicActive = needed
                    )
                }
            }
        }

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Cutout placement collector failed") {
                viewModel.settings.map {
                    listOf(it.cameraCutoutStyle, it.cameraCutoutX, it.cameraCutoutY, it.cameraCutoutWidth,
                        it.cameraCutoutHeight)
                }.distinctUntilChanged().collect {
                    if (destroyed) return@collect
                    rotation.refreshOrientation()
                }
            }
        }

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Expanded-state collector failed") {
                viewModel.expanded.collectLatest { expanded ->
                    if (!islandActive()) return@collectLatest
                    collapseJob?.cancel()
                    if (expanded) {
                        isWindowExpanded = true
                        updateWindowLayoutParams(true, viewModel.displaySettings.value)
                    } else {
                        collapseJob = serviceScope.launch {
                            delay(AUTO_COLLAPSE_DELAY_MS)
                            isWindowExpanded = false
                            updateWindowLayoutParams(false, viewModel.displaySettings.value)
                        }
                    }
                }
            }
        }

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Widget-island collector failed") {
                // The widget island is drawn in the full window and a tap outside it closes it
                viewModel.widgetIsland.open.collectLatest { open ->
                    if (!islandActive()) return@collectLatest
                    widgetWindowJob?.cancel()
                    if (open) {
                        widgetWindowOpen = true
                        applyWindowLayout()
                        islandView?.requestLayout()
                    } else {
                        // Touches go through to the app again at once (the region is the pill's again)
                        islandView?.requestLayout()
                        widgetWindowJob = serviceScope.launch {
                            if (!viewModel.widgetIsland.snapPending) delay(WIDGET_WINDOW_LINGER_MS)
                            widgetWindowOpen = false
                            applyWindowLayout()
                        }
                    }
                }
            }
        }
    }

    /** Collectors that only re-apply the window layout when their state changes. */
    private fun startLayoutRefreshCollectors() {
        launchRelayoutOn("Shade visibility collector failed", viewModel.shadeOpen)
        launchRelayoutOn("Rotation-morph collector failed", viewModel.rotationMorphActive, requestLayout = true)
        // The window flag and the touchable region depend on it: re-apply when it flips
        launchRelayoutOn("Auto-expanded collector failed", viewModel.autoExpanded, requestLayout = true)
        launchRelayoutOn(
            "Hold and selection collector failed",
            combine(viewModel.autoCollapsePinnedState, viewModel.textSelecting) { held, selecting -> held || selecting }
                .distinctUntilChanged()
        )
        launchRelayoutOn("Pill-hidden collector failed", viewModel.pillHidden)
        launchRelayoutOn("Notifications-state collector failed", viewModel.visibleNotifications)

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Effective-settings collector failed") {
                viewModel.displaySettings.collectLatest { effective ->
                    faceUnlock.configure(effective)
                    if (destroyed || !effective.enabled) {
                        return@collectLatest
                    }
                    // Routé par la signature : un changement de
                    // réglage sans effet géométrique (couleur,
                    // événement…) ne relayoute plus la fenêtre.
                    // Les appels directs rares (rotation, déployé,
                    // session) restent directs.
                    applyWindowLayout()
                }
            }
        }

        // The dot is a separate touch target
        launchRelayoutOn(
            "Landscape idle-dot collector failed",
            combine(
                viewModel.idleDot,
                viewModel.visibleNotifications.map { it.isNotEmpty() }.distinctUntilChanged(),
                viewModel.landscapeWidgetPill
            ) { dot, hasCards, widgetPill -> Triple(dot, hasCards, widgetPill) }
        )

        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Back-owner collector failed") {
                viewModel.expanded
                    .collectLatest { open ->
                        if (!islandActive()) return@collectLatest
                        applyWindowLayout()
                        if (open && (viewModel.isInputActive.value ||
                                viewModel.expandedModalSurfaceOpen())
                        ) {
                            islandView?.post { islandView?.requestFocus() }
                        }
                    }
            }
        }

        launchRelayoutOn("Input-active collector failed", viewModel.isInputActive)
        // BUG-001 : la hauteur de fenêtre suit la surface développée visible
        launchRelayoutOn(
            "Expanded-surface collector failed",
            viewModel.expandedSurfaceBounds.map { it?.bottom ?: 0 }
                .distinctUntilChanged()
        )
        // Issue #58 : le relais tactile suit la coquille repliée
        // élargie (pulse, texte défilant). Quantifié par pas de
        // 16 px : pendant le ressort d'élargissement, quelques
        // relayouts bornés, aucun au repos.
        launchRelayoutOn(
            "Collapsed-surface collector failed",
            viewModel.collapsedSurfaceBounds.map { bounds ->
                bounds?.let {
                    listOf(it.left / 16, it.top / 16, it.right / 16, it.bottom / 16)
                }
            }.distinctUntilChanged()
        )
    }

    /** Re-applies the window layout each time [trigger] changes, while the island is on. */
    private fun launchRelayoutOn(failureLabel: String, trigger: Flow<*>, requestLayout: Boolean = false) {
        serviceScope.launch {
            runSuspendCatchingLogged(TAG, failureLabel) {
                trigger.collectLatest {
                    if (!islandActive()) return@collectLatest
                    applyWindowLayout()
                    if (requestLayout) islandView?.requestLayout()
                }
            }
        }
    }

    private fun islandActive(): Boolean = !destroyed && viewModel.displaySettings.value.enabled

    // 1.8.0 : signature des seuls états qui changent la fenêtre ou le
    // relais tactile. applyWindowLayout était appelé par une dizaine
    // de collecteurs et à chaque événement de fenêtre, et recalculait
    // tout (dont un IPC keyguard) même quand rien n'avait bougé —
    // puis le relayout réémettait des événements de fenêtres.
    private var lastLayoutSignature: List<Any?>? = null

    private fun applyWindowLayout() {
        if (!viewModelHolder.ready) return
        val settings = viewModel.displaySettings.value
        val cards = viewModel.visibleNotifications.value
        // Batterie (chemins chauds) : signature structurelle des
        // seuls champs de géométrie/visibilité des réglages et
        // résumé des cartes, au lieu de l'identité des objets.
        // Avant, chaque nouvel objet réglages (couleur, événement,
        // historique…) et chaque nouvelle liste de cartes (texte
        // qui change) relayoutait la fenêtre et le relais tactile.
        val signature = listOf<Any?>(
            isWindowExpanded,
            settings.enabled,
            settings.width,
            settings.height,
            settings.xOffset,
            settings.yOffset,
            settings.enableNotchMode,
            settings.idleCutout,
            settings.circlePosition,
            settings.enableAppShortcuts,
            settings.hideInShade,
            settings.showOnLockScreen,
            settings.showInLandscape,
            settings.landscapeLayoutStyle,
            settings.edgePill,
            settings.cameraCutoutManual,
            settings.cameraCutoutStyle,
            settings.cameraCutoutX,
            settings.cameraCutoutY,
            settings.cameraCutoutWidth,
            settings.cameraCutoutHeight,
            cards.size,
            cutoutCardCount(
                cards, viewModel.expanded.value, viewModel.selectedIndex.value
            ),
            notchCompanionPlan(
                cards,
                viewModel.selectedIndex.value
                    .coerceIn(0, (cards.size - 1).coerceAtLeast(0)),
                viewModel.expanded.value
            ).earShown,
            viewModel.pillHidden.value,
            viewModel.hasIdleStoredCards.value,
            viewModel.expanded.value,
            viewModel.selectedIndex.value,
            viewModel.shadeOpen.value,
            viewModel.fullscreenHidden.value,
            viewModel.exemptionNow(),
            viewModel.rotationMorphActive.value,
            viewModel.isInputActive.value,
            viewModel.autoExpanded.value,
            viewModel.expandedSurfaceBounds.value?.bottom ?: 0,
            // Issue #58 : bornes repliées quantifiées, même pas
            // que le collecteur ci-dessus.
            viewModel.collapsedSurfaceBounds.value?.let {
                listOf(it.left / 16, it.top / 16, it.right / 16, it.bottom / 16)
            },
            viewModel.landscapeWidgetPill.value,
            viewModel.idleDot.value,
            widgetWindowOpen,
            viewModel.expandedModalSurfaceOpen(),
            isLockScreenActive,
            resources.configuration.orientation,
            resources.displayMetrics.widthPixels,
            resources.displayMetrics.heightPixels,
            FaceIdController.state.value,
            islandView != null
        )
        if (signature == lastLayoutSignature) return
        lastLayoutSignature = signature
        BatteryDiagnostics.onWindowLayoutApply()
        updateWindowLayoutParams(isWindowExpanded, settings)
    }

    private fun isKeyguardLocked(): Boolean =
        (getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isKeyguardLocked == true

    /**
     * Batterie (chemins chauds) : cache centralisé du verrouillage.
     * Tous les points d'écriture passent ici pour poser ensemble
     * l'état du service et celui du ViewModel — un cache périmé
     * côté ViewModel exposerait le contenu sur l'écran de
     * verrouillage, donc aucun écrivain ne doit contourner ceci.
     * Le chemin layout lit ce cache au lieu de relire le keyguard
     * en IPC à chaque application ; l'IPC ne reste qu'aux points
     * bornés qui alimentent le cache (reprise à l'allumage,
     * sondage d'événement de fenêtre borné à 1 s, scans différés,
     * démarrage) et aux événements USER_PRESENT/extinction.
     */
    private fun setLocked(locked: Boolean) {
        isLockScreenActive = locked
        if (viewModelHolder.ready && viewModel.isLocked.value != locked) {
            viewModel.isLocked.value = locked
        }
    }

    private fun landscapeNow(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    override fun onServiceConnected() {
        SystemNight.update(resources.configuration.uiMode)
        super.onServiceConnected()
        markConnected(this)
        // BUG-020 : réclamer la génération du processus retire les
        // fenêtres d'une ancienne instance du service (reliaison
        // même processus) avant toute création : une principale max.
        runCatchingLogged(TAG, "island generation claim failed") {
            IslandProcessRegistry.claim(this)
        }
        // BUG-005 : après une mise à jour qui change la config XML, Android
        // peut garder l'ancienne info tant que le service n'est pas
        // réactivé. On force le filtrage des touches à l'exécution.
        runCatching {
            val info = serviceInfo
            if (info != null &&
                info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS == 0
            ) {
                info.flags = info.flags or
                    AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                serviceInfo = info
            }
        }
        // 1.8.0 : forcer les types d'événements dès la connexion.
        // La config XML peut demander plus (contenu) et Android peut
        // garder l'ancienne info après une mise à jour ; sans ce
        // forçage, CONTENT_CHANGED pouvait rester actif en permanence
        // jusqu'au premier événement qui re-déclenche le contrôle.
        contentEventsWanted = null
        appliedEventTypes = null
        updateAccessibilityEventTypes(force = true)
        EmergencyStop.updateDiagnostic { diag ->
            diag.copy(
                serviceConnected = true,
                filterKeyEventsActive = runCatching {
                    (serviceInfo?.flags ?: 0) and
                        AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS != 0
                }.getOrDefault(false)
            )
        }
        SystemServiceRecovery.resetAccessibilityRefreshAttempt()
        launcher.installUtilityBridge()
        installIslandControlBridge()
        InAppStopwatch.restore(this)
        InAppTimer.restore(this)
        // BUG-076 : reprendre le diagnostic batterie persisté.
        BatteryDiagnostics.restore(this)
        // DEMANDE-018 : restauration des pense-bêtes à la connexion
        // du service (après redémarrage, le service se relie tout
        // seul) ; idempotent, juste importance, retrait explicite.
        ReminderNotifications.postAll(this)
        AppLogRecorder.i("OverlayLifecycle", "overlay service bound (pid=${Process.myPid()})")
        // BUG-046/BUG-065 : reconnexion du service = état cohérent
        // complet, île et gestes ensemble, jamais l'un sans l'autre.
        // Un hôte survivant à la désactivation a des fenêtres mortes
        // et des caches périmés : le reconstruire, pas seulement le
        // créer s'il manque.
        ensureEdgeGestures()
        edgeGestures?.onServiceReconnected()
        if (destroyed || !viewModelHolder.ready) return
        // SystemUI may have restarted while the service was down.
        statusBarReapplier.trigger("service connected")
        statusBarReapplier.startWatcher()
        serviceScope.launch {
            runSuspendCatchingLogged(TAG, "Service reconnect failed") {
                val settings = repository.settingsNow()
                updateOverlaySession(settings.enabled)
                // BUG-091 : migration unique de l'état de visibilité.
                // Un état bascule/plein écran/jeu coincé d'avant la
                // 1.12.17 est réinitialisé une fois, fenêtre recréée,
                // réglages conservés ; ensuite, seules les
                // réactivations explicites réinitialisent.
                val prefs = getSharedPreferences(
                    "ocelys_visibility_recovery", MODE_PRIVATE
                )
                if (prefs.getInt("version", 0) < 1) {
                    prefs.edit().putInt("version", 1).apply()
                    if (settings.enabled && !EmergencyStop.isStopped(
                            this@SmartIslandOverlayService
                        )
                    ) {
                        recoverIslandVisibility(
                            "migration unique état de visibilité 1.12.17"
                        )
                    } else if (viewModelHolder.ready) {
                        viewModel.resetTransientVisibility(
                            "migration unique état de visibilité 1.12.17"
                        )
                    }
                }
            }
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        markDisconnected(this)
        // BUG-020 : teardown fenêtre d'abord, chaque étape gardée —
        // avant, onUnbind ne retirait aucune fenêtre et un déliage/
        // reliaison même processus pouvait doubler la principale.
        runCatchingLogged(TAG, "unbind island teardown failed") {
            removeCollapsedWindow()
        }
        runCatchingLogged(TAG, "unbind orphan retry failed") {
            IslandProcessRegistry.retryOrphans()
        }
        EmergencyStop.updateDiagnostic {
            it.copy(serviceConnected = false, volumeUpPressed = false, volumeDownPressed = false)
        }
        runCatchingLogged(TAG, "unbind probe stop failed") { fullscreenProbe?.stop() }
        runCatchingLogged(TAG, "unbind hide stop failed") { fullscreenHide?.stop() }
        runCatchingLogged(TAG, "unbind gestures failed") { edgeGestures?.onServiceUnbound() }
        SystemServiceRecovery.resetAccessibilityRefreshAttempt()
        UtilityBridge.clear()
        IslandControlBridge.clear()
        AppLogRecorder.w("OverlayLifecycle", "overlay service unbound by the system")
        return true
    }

    /**
     * BUG-046 (fermer Ocelys depuis les récents natifs : « l'île
     * n'a pas bougé mais les gestes ont disparu »). Avant, ce
     * callback ne restaurait que l'île et le premier plan. Or
     * fermer la tâche ne tue ni le processus ni ce service
     * d'accessibilité (lié par le système, fenêtres
     * TYPE_ACCESSIBILITY_OVERLAY) : l'île restait, mais l'hôte des
     * gestes gardait inApp=true — posé à l'ouverture d'Ocelys et
     * jamais levé, aucun événement de fenêtre d'une autre app
     * n'étant garanti après les récents — donc gestes et éléments
     * restaient masqués « dans l'app » en silence. Désormais :
     * restauration cohérente et complète, île + premier plan +
     * gestes/éléments/épingles/one-hand/automatisation, réglages
     * relus et caches invalidés. L'arrêt d'urgence et la
     * quiescence écran éteint (BUG-020) restent respectés par les
     * gardes existantes : rien ne ressuscite dans ces cas.
     * Si le système tue quand même le processus, il relie le
     * service d'accessibilité et onCreate reconstruit tout ; si
     * l'arrêt est forcé (force-stop), Android désactive le service
     * et seule la réouverture d'Ocelys le relance
     * (SystemServiceRecovery, expliqué dans Autorisations).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        runCatchingLogged(TAG, "onTaskRemoved recovery failed") {
            if (destroyed) return@runCatchingLogged
            AppLogRecorder.i(
                "OverlayLifecycle",
                "task removed from recents, restoring island and gestures"
            )
            ensureEdgeGestures()
            edgeGestures?.onTaskRemoved()
            if (viewModelHolder.ready &&
                viewModel.displaySettings.value.enabled &&
                screenOn &&
                !EmergencyStop.isStopped(this)
            ) {
                foreground.ensureStarted()
                ensureCollapsedWindow()
                applyWindowLayout()
            }
            // Vérification unique différée : si le système retire
            // des fenêtres après ce callback, on reconstruit une
            // fois. Aucun polling, aucun réveil écran éteint
            // (les gardes ci-dessous et dans l'hôte s'en chargent).
            windowHandler.removeCallbacks(taskRemovedRecoveryRunnable)
            windowHandler.postDelayed(
                taskRemovedRecoveryRunnable,
                TASK_REMOVED_RECOVERY_DELAY_MS
            )
        }
    }

    private val taskRemovedRecoveryRunnable = Runnable {
        runCatchingLogged(TAG, "onTaskRemoved delayed recovery failed") {
            if (destroyed || !screenOn || EmergencyStop.isStopped(this)) {
                return@runCatchingLogged
            }
            ensureEdgeGestures()
            if (edgeGestures?.needsWindowRecovery() == true) {
                AppLogRecorder.w(
                    "OverlayLifecycle",
                    "gesture windows missing after task removal, rebuilding"
                )
                edgeGestures?.onTaskRemoved()
            }
            if (viewModelHolder.ready &&
                viewModel.displaySettings.value.enabled &&
                islandView == null
            ) {
                foreground.ensureStarted()
                ensureCollapsedWindow()
                applyWindowLayout()
            }
        }
    }

    override fun onDestroy() {
        if (destroyed) return
        AppLogRecorder.w("OverlayLifecycle", "overlay service destroyed (pid=${Process.myPid()})")
        destroyed = true
        markDisconnected(this)
        // BUG-020 : fenêtre retirée en premier, avant tout arrêt qui
        // pourrait lever et laisser une surface tactile orpheline.
        runCatchingLogged(TAG, "destroy island teardown failed") {
            removeCollapsedWindow()
        }
        runCatchingLogged(TAG, "destroy orphan retry failed") {
            IslandProcessRegistry.retryOrphans()
        }
        UtilityBridge.clear()
        IslandControlBridge.clear()
        SystemAnimScale.stop(this)
        fullscreenProbe?.stop()
        fullscreenHide?.stop()
        runCatchingLogged(TAG, "rotation unregister failed") { rotation.unregisterRotationListener() }
        statusBarReapplier.stopWatcher()
        StatusBarReapplier.clearShared()
        TorchController.stopPattern()
        serviceScope.cancel()
        windowHandler.removeCallbacks(windowRefreshRunnable)
        windowHandler.removeCallbacks(settleScanRunnable)
        windowHandler.removeCallbacks(taskRemovedRecoveryRunnable)
        windowRefreshPending = false
        windowPackageCache.clear()

        if (::systemEventReceiver.isInitialized) {
            runCatchingLogged(TAG, "SystemEventReceiver release failed") { systemEventReceiver.release() }
        }
        if (::systemEventReceiver.isInitialized && systemEventReceiverRegistered) {
            runCatchingLogged(TAG, "unregisterReceiver failed") {
                unregisterReceiver(systemEventReceiver)
            }
            systemEventReceiverRegistered = false
        }
        runCatchingLogged(TAG, "screen watcher stop failed") { screenPowerWatcher.stop() }
        if (screenStateReceiverRegistered) {
            runCatchingLogged(TAG, "unregisterReceiver screenStateReceiver failed") {
                unregisterReceiver(screenStateReceiver)
            }
            screenStateReceiverRegistered = false
        }
        emergencyHandler.removeCallbacks(emergencyHoldRunnable)
        reactivateReceiver?.let { runCatching { unregisterReceiver(it) } }
        reactivateReceiver = null
        runCatchingLogged(TAG, "torch stop failed") { torch.stop() }
        runCatchingLogged(TAG, "gestures stop failed") { edgeGestures?.stop() }
        edgeGestures = null

        runCatchingLogged(TAG, "monitors stop failed") { eventMonitors?.stop() }
        eventMonitors = null
        runCatchingLogged(TAG, "face unlock stop failed") { faceUnlock.stop() }

        removeCollapsedWindow()
        foreground.stopSafely()
        runCatchingLogged(TAG, "Overlay owners destroy failed") {
            overlayOwners.destroy()
        }
        super.onDestroy()
    }

    private fun updateOverlaySession(enabled: Boolean) {
        if (enabled) startOverlaySession() else stopOverlaySession()
    }

    private fun startOverlaySession() {
        if (!screenOn) return
        if (destroyed || !::windowManager.isInitialized || !viewModelHolder.ready) return
        foreground.ensureStarted()
        ensureCollapsedWindow()
        updateWindowLayoutParams(
            isWindowExpanded,
            viewModel.settingsSnapshot().forOrientation(viewModel.orientation.value)
        )
        // The listener's own import runs when it connects
        if (!shadeSyncRequested) {
            shadeSyncRequested = true
            notificationRepository.sendCommand(SmartIslandCommand.SyncShade)
        }
    }

    private var shadeSyncRequested = false

    // BUG-091 : transition d'activation de l'île, null avant la
    // première lecture (pas une réactivation).
    private var lastIslandEnabled: Boolean? = null

    private fun stopOverlaySession() {
        shadeSyncRequested = false
        removeCollapsedWindow()
        foreground.stopSafely()
        if (viewModelHolder.ready) {
            viewModel.collapse()
        }
    }

    private val statusBarHeight: Float
        get() {
            val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
            val heightPx = if (resourceId > 0) resources.getDimensionPixelSize(resourceId) else 0
            val heightDp = heightPx / resources.displayMetrics.density
            return if (heightDp > 0f) heightDp else 24f
        }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureCollapsedWindow() =
        IslandProcessRegistry.withWindowLock { ensureCollapsedWindowLocked() }

    private fun ensureCollapsedWindowLocked() {
        // BUG-076 (BadTokenException, journal du 2026-12-21) :
        // TYPE_ACCESSIBILITY_OVERLAY exige un service connecté ;
        // avant onServiceConnected, addView lève BadTokenException
        // (token null). onServiceConnected relance la session,
        // la fenêtre sera créée alors, sans exception.
        if (!isSystemConnected) return
        if (!screenOn) return
        if (EmergencyStop.isStopped(this)) return
        if (destroyed ||
            !::windowManager.isInitialized ||
            !viewModelHolder.ready
        ) return
        // BUG-020 : une principale max par processus. Référence
        // périmée non attachée = teardown reprenable puis recréation ;
        // référence perdue mais fenêtre vivante au registre = retrait
        // confirmé avant création, jamais de doublon silencieux.
        runCatchingLogged(TAG, "island generation claim failed") {
            IslandProcessRegistry.claim(this)
            IslandProcessRegistry.retryOrphans()
        }
        if (islandView != null && islandView?.isAttachedToWindow != true) {
            removeCollapsedWindow()
        }
        IslandProcessRegistry.liveMain()?.let { orphan ->
            if (orphan !== islandView) {
                IslandProcessRegistry.noteDuplicate("principale vivante distincte")
                IslandProcessRegistry.removeConfirmed(orphan)
            }
        }
        IslandProcessRegistry.liveRelay()?.let { orphan ->
            if (orphan !== touchRelayView) {
                IslandProcessRegistry.noteDuplicate("relais vivant distinct")
                IslandProcessRegistry.removeConfirmed(orphan)
            }
        }
        if (islandView != null) return
        try {
            islandView = OverlayComposeView(this) {
                // Back while the window has focus (the back gesture), see onKeyEvent for the key of a 3-button bar
                !destroyed && viewModelHolder.ready && viewModel.handleBack()
            }.apply {
                // Cache centralisé, pas de relecture IPC (setLocked).
                val isLocked = isLockScreenActive
                val isLandscape = landscapeNow()
                val isHidden = hideOverlay(viewModel.displaySettings.value, isLocked, isLandscape)
                visibility = if (isHidden) View.GONE else View.VISIBLE

                installOverlayViewTreeOwners()
                isFocusable = true
                isFocusableInTouchMode = true
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
                setContent {
                    OverlayIslandContent(
                        context = this@SmartIslandOverlayService,
                        viewModel = viewModel,
                        statusBarHeight = { statusBarHeight },
                        launcher = launcher,
                        onReorderPinnedApps = { order ->
                            serviceScope.launch { repository.setShortcutPackages(order) }
                        },
                        onOpenNotificationShade = {
                            performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                            viewModel.collapse()
                        },
                    )
                }

                // hidden by a fullscreen app: only the cutout is touchable, and a tap there shows the island. The view
                // takes these touches itself, the content would answer them as taps on the island otherwise
                onShadeSwipe = {
                    performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                    viewModel.collapse()
                }
                hiddenNow = { viewModel.fullscreenHidden.value }
                // Idée 36 : retour visuel de l'île, relu au tap (aucun
                // redémarrage). Sans style commun ni exception île,
                // legacy NONE = exactement comme avant. Fenêtre de
                // retour existante, non tactile, animations réduites
                // respectées par EdgeGestureFeedback.
                onIslandTapFeedback = { rawX, rawY ->
                    if (!destroyed && !EmergencyStop.isStopped(
                            this@SmartIslandOverlayService
                        )
                    ) {
                        val style = ToolsStore.load(
                            this@SmartIslandOverlayService
                        ).visualFeedback.resolve(
                            FeedbackFamily.Island,
                            legacy = GestureAnimation.NONE
                        )
                        if (style != GestureAnimation.NONE) {
                            EdgeGestureFeedback.showAt(
                                this@SmartIslandOverlayService,
                                rawX, rawY, gestureAccent.value.toInt(), style
                            )
                        }
                    }
                }
                hiddenTouch = { event -> fullscreenHide?.onHiddenTouch(this, event) }

                // a touch outside the expanded island's region, it also reaches the app below
                setOnTouchListener { _, event ->
                    if (event.actionMasked == MotionEvent.ACTION_OUTSIDE &&
                        // Leave island text selected while typing in the app below.
                        event.rawY < imeTopPx
                    ) {
                        if (!viewModel.autoExpanded.value) viewModel.clearTextSelection()
                        // BUG-066 : hors carte = fermer le volet de
                        // l'île, touche toujours non consommée.
                        viewModel.onOutsideTap()
                    }
                    false
                }

                touchableRegion.setupTouchableRegion(this)
            }
            val islandParams = collapsedParams(viewModel.displaySettings.value)
            val added = runCatchingLogged(TAG, "windowManager.addView failed") {
                windowManager.addView(islandView, islandParams)
                true
            }
            if (added == true) {
                islandView?.let {
                    IslandProcessRegistry.registerMain(this, it)
                    BatteryDiagnostics.registerWindow(it, BatterySurface.Island, islandParams, "principale")
                }
            } else {
                // Échec d'ajout : nettoyage confirmé avant oubli.
                val failed = islandView
                if (failed == null ||
                    IslandProcessRegistry.removeConfirmed(failed)
                ) {
                    islandView = null
                }
            }
        } catch (e: Exception) {
            AppLogRecorder.e(TAG, "ensureCollapsedWindow failed", e)
            val failed = islandView
            if (failed == null ||
                IslandProcessRegistry.removeConfirmed(failed)
            ) {
                islandView = null
            }
        }
    }

    private val touchableRegion by lazy {
        OverlayTouchableRegion(
            service = this,
            viewModelHolder = viewModelHolder,
            geometry = geometry,
            rotation = rotation,
            isTouchableRegionSupported = isTouchableRegionSupported,
            onListenerRegistered = {
                if (viewModelHolder.ready && !isWindowExpanded) {
                    updateWindowLayoutParams(false, viewModel.displaySettings.value)
                }
            },
        )
    }

    private class CollapsedGroup(val span: CollapsedGroupSpan, val groupWidthPx: Float, val windowXPx: Int)

    /** Where the collapsed pill, with the companion circle in split mode, sits across the screen. */
    private fun collapsedGroup(
        settings: SmartIslandSettings,
        isLandscape: Boolean,
        screenWidthPx: Float,
        density: Float,
        isSplitMode: Boolean
    ): CollapsedGroup {
        val isCircleLeft = geometry.circleLeftNow(settings, isLandscape)
        val mainWidthPx = settings.width * density
        val circleSizePx = collapsedCompanionSizeDp(settings) * density
        val compactGapPx = 8f * density
        // landscape: the cutout may touch the screen edge, the camera sits right at it
        val edgePaddingPx = if (settings.idleCutout || (isLandscape && !settings.enableNotchMode)) 0f else 8f * density
        val groupWidthPx = mainWidthPx + if (isSplitMode) compactGapPx + circleSizePx else 0f

        val span = collapsedGroupSpan(
            geometry.placedMainLeftPx(settings, isLandscape, screenWidthPx, density, mainWidthPx),
            screenWidthPx, edgePaddingPx, mainWidthPx, circleSizePx, compactGapPx, isSplitMode, isCircleLeft,
            if (settings.enableNotchMode) settings.xOffset * density else null
        )
        return CollapsedGroup(span, groupWidthPx, span.windowXPx(screenWidthPx))
    }

    private fun overlayLayoutParams(
        width: Int,
        height: Int,
        flags: Int,
        x: Int,
        y: Int,
        softInputMode: Int = 0
    ): WindowManager.LayoutParams = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        flags,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        this.x = x
        this.y = y
        this.softInputMode = softInputMode
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    // Hide the window itself so the cutout and any closing card disappear together.
    private fun hideOverlay(settings: SmartIslandSettings, locked: Boolean, landscape: Boolean): Boolean =
        (settings.hideInShade && viewModel.shadeOpen.value) || (locked && !settings.showOnLockScreen) ||
            (landscape && !settings.showInLandscape) || viewModel.exemptionNow() == ExemptMode.Off

    private fun updateWindowLayoutParams(expanded: Boolean, settings: SmartIslandSettings) {
        if (!screenOn) return
        if (EmergencyStop.isStopped(this)) {
            removeCollapsedWindow()
            return
        }
        if (destroyed || !::windowManager.isInitialized || !viewModelHolder.ready) return
        val view = islandView ?: return
        val density = resources.displayMetrics.density
        val screenWidthPx = rotation.screenWidthPxNow().toFloat()

        // Cache centralisé (setLocked) : plus de relecture IPC du
        // keyguard à chaque application du layout. Resynchronisation
        // bon marché au cas où le ViewModel aurait été créé après
        // la dernière écriture du cache.
        val isLocked = isLockScreenActive
        if (viewModel.isLocked.value != isLocked) {
            viewModel.isLocked.value = isLocked
        }

        val isLandscape = landscapeNow()
        val visibleCount = viewModel.visibleNotifications.value.size
        val isHidden = hideOverlay(settings, isLocked, isLandscape)
        val isStatic = !isHidden && viewModel.exemptionNow() == ExemptMode.Static

        val targetVisibility = if (isHidden) View.GONE else View.VISIBLE
        if (view.visibility != targetVisibility) {
            view.visibility = targetVisibility
        }
        // BUG-091 : état fenêtre au diagnostic, layout déjà borné
        // par signature, aucun coût au repos.
        com.agupta07505.smartisland.model.IslandVisibilityDiagnostic.recordWindow(
            "attachée=${view.isAttachedToWindow} visibilité=${view.visibility} " +
                "alpha=${view.alpha} fenêtreMasquée=$isHidden " +
                "urgence=${EmergencyStop.isStopped(this)} " +
                (fullscreenHide?.diagnostic() ?: "")
        )

        val isSplitMode = !isStatic && (hasSecondaryCutout(
            cutoutCardCount(
                viewModel.visibleNotifications.value, viewModel.expanded.value,
                viewModel.selectedIndex.value
            )
        ))
        val group = collapsedGroup(settings, isLandscape, screenWidthPx, density, isSplitMode)
        val span = group.span
        val groupWidthPx = group.groupWidthPx
        val windowXPx = group.windowXPx

        val topShiftDp = collapsedTopShiftDp(
            isLandscape, settings.enableNotchMode, settings.yOffset
        )
        val dotRect = geometry.idleDotRectPx(
            settings, visibleCount > 0 || viewModel.landscapeWidgetPill.value, span.startPx, span.endPx,
            (settings.height + 16f + topShiftDp) * density, density, screenWidthPx.toInt(),
            isLandscape = isLandscape
        )
        // BUG-020/BUG-021 : plus de fenêtre pré-grandie plein écran
        // (preGrown) qui s'appuyait sur la région tactile par réflexion :
        // composition plein écran permanente et risque tactile si la
        // région n'est pas honorée. Hauteur bornée à la bande réduite.
        // the square scan is taller than the collapsed window
        val faceIdState = FaceIdController.state.value
        val fullWindow = expanded || widgetWindowOpen || viewModel.rotationMorphActive.value ||
            (faceIdState.active && faceIdState.style != FaceIdController.Style.Cutout)
        // BUG-001 rouvert : sans le contournement d’API cachée retiré à la refonte, la
        // région tactile par réflexion peut échouer sur cet appareil et la
        // fenêtre plein écran intercepte alors tout, clavier compris. En
        // état développé ordinaire, la fenêtre est donc bornée en hauteur
        // à la surface visible de l'île : géométriquement, elle ne couvre
        // plus le clavier. Cadre complet réservé aux sous-surfaces modales.
        val modalSurface = expanded && viewModel.expandedModalSurfaceOpen()
        val surfaceBottom = viewModel.expandedSurfaceBounds.value?.bottom ?: 0
        val screenHeightPx = resources.displayMetrics.heightPixels
        val boundedExpandedHeight = if (expanded && !modalSurface &&
            !widgetWindowOpen && !viewModel.rotationMorphActive.value
        ) {
            val fallback = (320f * density).toInt()
            val wanted = if (surfaceBottom > 0) {
                surfaceBottom + (24f * density).toInt()
            } else {
                fallback
            }
            wanted.coerceIn(
                ((settings.height + 16f + topShiftDp) * density).toInt(),
                (screenHeightPx * 0.62f).toInt().coerceAtLeast(1)
            )
        } else {
            null
        }
        val h = if (boundedExpandedHeight != null) {
            boundedExpandedHeight
        } else if (fullWindow) {
            // BUG-005 : jamais de fenêtre tactile plein écran durable.
            // Même modale/widget, la fenêtre est plafonnée à 85 % de la
            // hauteur : une bande tactile libre subsiste toujours en bas.
            (screenHeightPx * 0.85f).toInt().coerceAtLeast(1)
        } else {
            maxOf(
                ((settings.height + 16f + topShiftDp) * density).toInt(),
                dotRect?.bottom ?: 0
            )
        }
        // BUG-012 (île réduite, coins arrondis perdus, texte coupé) :
        // la fenêtre réduite était bornée à la largeur du groupe au
        // repos (+ 32 dp) quand la région tactile par réflexion est
        // indisponible (retrait du contournement d'API cachée à la
        // refonte). Le pulse d'une nouvelle activité élargit la
        // coquille bien au-delà (texte long, ouverture en grand
        // désactivée donc pas de fenêtre pleine largeur) : la fenêtre
        // la rognait au carré, textes tronqués des deux côtés.
        // Largeur pleine donc, hauteur toujours bornée à la bande de
        // la pilule en réduit : aucun risque tactile plein écran.
        val w = WindowManager.LayoutParams.MATCH_PARENT
        val isInput = viewModel.isInputActive.value && expanded
        val passiveOpen = viewModel.autoExpanded.value
        // BUG-001 rouvert : un état développé ordinaire ne prend jamais le
        // focus (le vol de focus rend le clavier inerte sur cet appareil,
        // même quand les touches passent). Focus réservé à la saisie de
        // réponse et aux sous-surfaces modales explicites.
        val focusFlags = when {
            isInput -> 0
            modalSurface -> WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM
            else -> WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        val watchOutside = if (expanded && !passiveOpen && !isInput) {
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        } else 0
        val decorativeDot = settings.idleCutout && !settings.enableAppShortcuts && !fullWindow &&
            geometry.edgeHiddenTouchRectPx(settings, isLandscape, visibleCount) == null
        // BUG-021 : réduit/pulse/activité = fenêtre visuelle non tactile,
        // relais borné à la pilule (voir updateTouchRelay). Déployée,
        // modale, widget, rotation, FaceId : fenêtre tactile directe,
        // avec interception du glissement de bord haut vers le volet.
        val relayMode = !fullWindow && !isHidden && !isStatic && !decorativeDot
        val noTouch = if (isStatic || decorativeDot || relayMode) {
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else 0
        val currentFlags = focusFlags or watchOutside or noTouch or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        val currentX = 0
        val currentY = if (settings.enableNotchMode || isLandscape) 0 else settings.yOffset.dpToPx()
        val currentSoftInputMode = if (isInput) {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
        } else {
            0
        }

        visualWindowY = currentY
        updateTouchRelay(
            if (relayMode) relayRect(settings, isLandscape, visibleCount, dotRect, currentY) else null
        )

        val lp = lastParams
        if (lp != null &&
            lp.width == w &&
            lp.height == h &&
            lp.flags == currentFlags &&
            lp.x == currentX &&
            lp.y == currentY &&
            lp.softInputMode == currentSoftInputMode
        ) {
            return
        }

        val params = overlayLayoutParams(w, h, currentFlags, currentX, currentY, currentSoftInputMode)
        lastParams = params
        runCatchingLogged(TAG, "Failed to update view layout") {
            windowManager.updateViewLayout(view, params)
            BatteryDiagnostics.onWindowUpdateLayout(view, BatterySurface.Island, params, "principale")
        }
    }


    /**
     * BUG-021 (volet de notifications impossible à descendre) : rectangle
     * écran du relais tactile réduit. Borné au groupe pilule (+ point au
     * repos et cible encoche éventuels), et surtout son haut commence
     * sous la zone du glissement système (24 dp) : le bord haut entier
     * reste libre, le volet descend normalement partout, centre compris.
     */
    private fun relayRect(
        settings: SmartIslandSettings,
        isLandscape: Boolean,
        visibleCount: Int,
        dotRect: Rect?,
        visualY: Int
    ): Rect? {
        val density = resources.displayMetrics.density
        val base: Rect = when {
            viewModel.fullscreenHidden.value ->
                geometry.fullscreenCutoutTouchRectPx(settings, isLandscape)
                    ?: geometry.collapsedGroupTouchRect(settings, isLandscape).rect
            else -> {
                val group = geometry.collapsedGroupTouchRect(settings, isLandscape)
                val rect = Rect(
                    geometry.edgeTouchRectPx(settings, isLandscape, visibleCount)
                        ?: group.rect
                )
                dotRect?.let { rect.union(it) }
                geometry.cutoutTouchRect(
                    settings, isLandscape, group.rect.bottom, group.mainLeftPx
                )?.let { rect.union(it) }
                rect
            }
        }
        // Issue #58 : union avec la coquille repliée réelle. Le
        // pulse d'une notification (texte défilant) élargit la
        // pilule bien au-delà du groupe au repos ; sans cette
        // union, un appui sur le texte traversait vers
        // l'application et la notification semblait incliquable.
        // Bornes gardées : hauteur de pilule seulement (jamais une
        // surface développée périmée), écran seulement, pas de
        // 16 px pour ne pas relayouter à chaque image du ressort.
        if (!viewModel.fullscreenHidden.value) {
            viewModel.collapsedSurfaceBounds.value?.let { shell ->
                val maxShellHeightPx =
                    ((settings.height + 32f) * density).toInt()
                if (shell.width() > 0 && shell.height() in 1..maxShellHeightPx) {
                    val padPx = (4f * density).toInt()
                    // Bornes dans la fenêtre : le décalage visualY
                    // est appliqué une seule fois, plus bas.
                    val shellRect = Rect(
                        (shell.left - padPx).coerceAtLeast(0),
                        shell.top,
                        (shell.right + padPx)
                            .coerceAtMost(rotation.screenWidthPxNow()),
                        shell.bottom
                    )
                    base.union(shellRect)
                    base.left = (base.left / 16) * 16
                    base.right = ((base.right + 15) / 16) * 16
                }
            }
        }
        val screenRect = Rect(base).apply { offset(0, visualY) }
        val shadeZonePx = (24f * density).toInt()
        if (screenRect.top < shadeZonePx) screenRect.top = shadeZonePx
        if (screenRect.bottom <= screenRect.top) {
            screenRect.bottom = screenRect.top + (16f * density).toInt()
        }
        return if (screenRect.width() > 0 && screenRect.height() > 0) screenRect else null
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun updateTouchRelay(rect: Rect?) =
        IslandProcessRegistry.withWindowLock { updateTouchRelayLocked(rect) }

    private fun updateTouchRelayLocked(rect: Rect?) {
        if (rect == null || EmergencyStop.isStopped(this) || destroyed ||
            !::windowManager.isInitialized
        ) {
            removeTouchRelay()
            return
        }
        relayScreenX = rect.left
        relayScreenY = rect.top
        if (touchRelayView != null &&
            touchRelayView?.isAttachedToWindow != true
        ) {
            removeTouchRelay()
        }
        val existing = touchRelayView
        if (existing != null && lastRelayRect == rect) return
        lastRelayRect = Rect(rect)
        val params = WindowManager.LayoutParams(
            rect.width(),
            rect.height(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = rect.left
            y = rect.top
        }
        if (existing == null) {
            val relay = View(this).apply {
                setOnTouchListener { _, event ->
                    val target = islandView ?: return@setOnTouchListener false
                    val copy = MotionEvent.obtain(event)
                    copy.offsetLocation(
                        relayScreenX.toFloat(),
                        (relayScreenY - visualWindowY).toFloat()
                    )
                    val handled = target.dispatchTouchEvent(copy)
                    copy.recycle()
                    handled
                }
            }
            touchRelayView = relay
            val relayAdded = runCatchingLogged(TAG, "touch relay addView failed") {
                windowManager.addView(relay, params)
                true
            }
            if (relayAdded == true) {
                IslandProcessRegistry.registerRelay(this, relay)
                BatteryDiagnostics.registerWindow(relay, BatterySurface.Island, params, "relais tactile")
            } else if (IslandProcessRegistry.removeConfirmed(relay)) {
                touchRelayView = null; lastRelayRect = null
            }
        } else {
            runCatchingLogged(TAG, "touch relay updateViewLayout failed") {
                windowManager.updateViewLayout(existing, params)
                BatteryDiagnostics.onWindowUpdateLayout(existing, BatterySurface.Island, params, "relais tactile")
            }
        }
    }

    private fun removeTouchRelay(): Boolean {
        val relay = touchRelayView ?: return true
        // Retrait confirmé avant oubli : échec = référence gardée et
        // orpheline réessayée, jamais un relais tactile perdu.
        val removed = IslandProcessRegistry.removeConfirmed(relay)
        if (removed) {
            touchRelayView = null
            lastRelayRect = null
        } else {
            AppLogRecorder.w(TAG, "touch relay removal not confirmed, will retry")
        }
        return removed
    }

    private fun removeCollapsedWindow(): Boolean =
        IslandProcessRegistry.withWindowLock { removeCollapsedWindowLocked() }

    private fun removeCollapsedWindowLocked(): Boolean {
        // Relais tactile d'abord (sécurité tactile), puis principale ;
        // chaque retrait confirmé avant oubli de la référence.
        val relayRemoved = removeTouchRelay()
        val view = islandView ?: return relayRemoved
        collapseJob?.cancel()
        collapseJob = null
        val removed = IslandProcessRegistry.removeConfirmed(view)
        if (removed) {
            islandView = null
            lastParams = null
            lastLayoutSignature = null
            isWindowExpanded = false
        } else {
            AppLogRecorder.w(TAG, "island removal not confirmed, will retry")
        }
        return removed && relayRemoved
    }

    private fun collapsedParams(settings: SmartIslandSettings): WindowManager.LayoutParams {
        val density = resources.displayMetrics.density
        val screenWidthPx = rotation.screenWidthPxNow().toFloat()
        val isLandscapeNow = landscapeNow()
        val topShiftDp = collapsedTopShiftDp(
            isLandscapeNow, settings.enableNotchMode, settings.yOffset
        )
        val isSplitMode = viewModelHolder.ready && hasSecondaryCutout(
            cutoutCardCount(
                viewModel.visibleNotifications.value, viewModel.expanded.value,
                viewModel.selectedIndex.value
            )
        )
        val group = collapsedGroup(settings, isLandscapeNow, screenWidthPx, density, isSplitMode)
        val groupWidthPx = group.groupWidthPx
        val windowXPx = group.windowXPx

        // BUG-012 : pleine largeur dès la création, voir
        // updateWindowLayoutParams (le pulse élargi ne doit jamais
        // être rogné par la fenêtre réduite).
        val w = WindowManager.LayoutParams.MATCH_PARENT
        // BUG-021 : non tactile dès la création, le relais borné prend
        // les touches de la pilule au premier updateWindowLayoutParams.
        val currentFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        return overlayLayoutParams(
            w,
            ((settings.height + 16f + topShiftDp) * density).toInt(),
            currentFlags,
            x = 0,
            y = if (settings.enableNotchMode || isLandscapeNow) 0 else settings.yOffset.dpToPx()
        ).also {
            lastParams = it
        }
    }

    private fun Float.dpToPx(): Int = (this * resources.displayMetrics.density).toInt()

    private fun AbstractComposeView.installOverlayViewTreeOwners() {
        setViewTreeLifecycleOwner(overlayOwners)
        setViewTreeViewModelStoreOwner(overlayOwners)
        setViewTreeSavedStateRegistryOwner(overlayOwners)
    }

    companion object {
        // BUG-052 : état réel du service, observable par l'accueil.
        // « Actif » ne doit plus s'afficher quand le système n'a
        // pas relié le service après un crash.
        val connectedFlow =
            kotlinx.coroutines.flow.MutableStateFlow(false)

        // BUG-020 : connexion liée à l'instance propriétaire — un
        // ancien service délié dans le même processus ne doit pas
        // marquer déconnecté le nouveau, ni l'inverse.
        private val connectedOwner =
            java.util.concurrent.atomic.AtomicReference<Any?>(null)

        var isSystemConnected: Boolean
            get() = connectedFlow.value
            private set(value) {
                connectedFlow.value = value
            }

        fun markConnected(owner: Any) {
            connectedOwner.set(owner)
            isSystemConnected = true
        }

        fun markDisconnected(owner: Any) {
            if (connectedOwner.compareAndSet(owner, null)) {
                isSystemConnected = false
            }
        }

        private const val TAG = "SmartIslandOverlayService"
        private const val SILENT_BACK_DELAY_MS = 300L
        private const val AUTO_COLLAPSE_DELAY_MS = 750L
        private const val WIDGET_WINDOW_LINGER_MS = 700L
        private const val WIDGET_ISLAND_EVENT_GRACE_MS = 500L
        private const val KEYGUARD_POLL_MS = 1_000L
        // BUG-020 : 120 -> 350 ms entre deux lectures de la liste des
        // fenêtres (rafales d'événements bornées à ~3/s au lieu de ~8/s,
        // rattrapage différé conservé : le dernier état est toujours lu).
        private const val WINDOW_REFRESH_MIN_MS = 350L
        private const val SETTLE_SCAN_FIRST_MS = 400L
        private const val WINDOW_PACKAGE_CACHE_MAX = 96
        // BUG-046 : vérification unique après fermeture depuis les récents.
        private const val TASK_REMOVED_RECOVERY_DELAY_MS = 700L
        // BUG-091 : une relecture de reprise, après stabilisation.
        private const val VISIBILITY_REEVALUATION_DELAY_MS = 400L
    }
}
