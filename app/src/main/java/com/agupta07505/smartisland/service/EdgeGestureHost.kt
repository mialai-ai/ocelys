/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.agupta07505.smartisland.data.AppProfilesStore
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.EmergencyStop
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.os.Build
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.GravityStore
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.data.VisualAutomationStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.PanelKind
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.model.GravitySettings
import com.agupta07505.smartisland.model.PinsSettings
import com.agupta07505.smartisland.model.ProfileCondition
import com.agupta07505.smartisland.model.ToolsSettings
import java.util.Calendar
import kotlinx.coroutines.delay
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
    private val accentColor: StateFlow<Long>,
    notificationRepository: INotificationRepository? = null
) {
    // Mode une main (1.3.0) : pavé + curseur, même service, coupé
    // par l'urgence et par les exceptions « panneaux interdits ».
    private val oneHand = OneHandOverlayController(service)
    // BUG-075 : panneau de défilement à poignée déportée, mêmes
    // coupures que le mode une main (urgence, écran éteint, arrêt,
    // exception « panneaux interdits »).
    private var scrollPanelOpen: Boolean = false
    private val scrollPanel = ScrollPanelOverlayController(service) { open ->
        if (scrollPanelOpen != open) {
            scrollPanelOpen = open
            invalidateRefreshSignature()
            refresh()
        }
    }
    private var oneHandAllowed: Boolean = true
    // Bande de statistiques (DEMANDE-011) : fenêtre non tactile,
    // minuteur seulement bande visible et écran allumé, coupée par
    // l'urgence, l'écran éteint et les exceptions « panneaux
    // interdits » comme les épingles et le mode une main.
    private val statsStrip = StatsStripOverlayController(service)
    // Clavier : son paquet ne doit jamais devenir l'application
    // courante (hypothèse Miai 2026-12-27, bande de stats).
    private val inputMethods = InputMethodPackageCache(service)
    // Filtre d'écran (#13) : voile plein écran non tactile en
    // permanence, coupé par l'urgence, l'écran éteint et l'arrêt
    // comme les autres surfaces ; pas par l'exception « panneaux
    // interdits » (ce n'est pas un panneau, il ne capte rien).
    private val screenFilter = ScreenFilterOverlayController(service)
    private val executor = EdgeGestureExecutor(
        service, { previousPackage }, notificationRepository,
        foregroundPackageProvider = {
            if (inApp) service.packageName else foregroundPackage
        },
        oneHandToggle = { oneHand.toggle() },
        gravityTrigger = { triggerGravity() },
        scrollPanelToggle = { scrollPanel.toggle() },
        pauseGesturesToggle = { toggleGesturePause() }
    )
    // Gestes composés (idée 33) : moteur d'enchaînement, aucun coût
    // au repos, annulé par l'urgence, l'écran éteint et l'arrêt.
    private val compoundMatcher =
        com.agupta07505.smartisland.model.CompoundGestureMatcher()

    private fun compoundKeys(): Set<String> {
        val tools = ToolsStore.load(service)
        if (!tools.compoundGesturesEnabled) return emptySet()
        return tools.compoundGestures.filter { it.isUsable }
            .flatMap { it.steps }.toSet()
    }

    /**
     * Une étape vient d'être reconnue : avance les enchaînements,
     * montre la progression avec annulation, exécute l'action finale
     * si un enchaînement se termine. L'action directe de l'étape,
     * elle, est exécutée par l'appelant comme avant.
     */
    private fun onCompoundStep(key: String) {
        val tools = ToolsStore.load(service)
        if (!tools.compoundGesturesEnabled) return
        if (EmergencyStop.isStopped(service) || !screenOn) {
            compoundMatcher.cancel()
            CompoundFeedback.dismiss(service)
            return
        }
        val now = System.currentTimeMillis()
        val completed = compoundMatcher.onStep(
            tools.compoundGestures, key, now
        )
        if (completed != null) {
            CompoundFeedback.dismiss(service)
            com.agupta07505.smartisland.util.HapticPatterns.play(
                service,
                com.agupta07505.smartisland.model.HapticEvent.CompoundComplete,
                completed.choice.action
            )
            executor.execute(completed.choice)
            return
        }
        val progress = compoundMatcher.activeProgress(
            tools.compoundGestures, now
        )
        if (progress == null) {
            CompoundFeedback.dismiss(service)
        } else {
            com.agupta07505.smartisland.util.HapticPatterns.play(
                service,
                com.agupta07505.smartisland.model.HapticEvent.CompoundStep
            )
            CompoundFeedback.show(service, progress) {
                compoundMatcher.cancel()
            }
        }
    }

    private fun cancelCompound() {
        compoundMatcher.cancel()
        CompoundFeedback.dismiss(service)
    }

    private val overlay = EdgeGestureOverlayController(
        service,
        onGesture = { zone, trigger ->
            onCompoundStep(
                com.agupta07505.smartisland.model.CompoundStepKey
                    .edge(zone, trigger)
            )
            executor.execute(
                zone.choiceFor(trigger),
                // L'interrupteur vibration des gestes reste maître :
                // les motifs ne réactivent pas une vibration coupée.
                if (settings.vibration) {
                    com.agupta07505.smartisland.model.HapticEvent.Gesture
                } else {
                    null
                }
            )
        },
        // Deux doigts sur une zone (idée 34) : même exécuteur du
        // catalogue, même règle de vibration que les gestes de bord.
        // Coupé comme le reste par l'urgence et l'écran éteint,
        // puisque les fenêtres de zone disparaissent alors.
        onTwoFingerAction = { choice ->
            if (!EmergencyStop.isStopped(service) && screenOn) {
                executor.execute(
                    choice,
                    if (settings.vibration) {
                        com.agupta07505.smartisland.model.HapticEvent.Gesture
                    } else {
                        null
                    }
                )
            }
        }
    )

    /** Actions deux doigts armées, par surface de bord et par élément. */
    private fun twoFingerEdgeActions(): Map<String, Map<
        com.agupta07505.smartisland.model.TwoFingerGesture,
        GestureActionChoice>> {
        if (!toolsSettings.twoFingerEnabled) return emptyMap()
        return settings.zones.mapNotNull { zone ->
            val key = com.agupta07505.smartisland.model
                .TwoFingerSurfaceKey.edge(zone)
            val actions = toolsSettings.twoFingerActionsFor(key)
            if (actions.isEmpty()) null else key to actions
        }.toMap()
    }

    private fun twoFingerElementActions(): Map<String, Map<
        com.agupta07505.smartisland.model.TwoFingerGesture,
        GestureActionChoice>> {
        if (!toolsSettings.twoFingerEnabled) return emptyMap()
        return elementsSettings.elements.mapNotNull { element ->
            val key = com.agupta07505.smartisland.model
                .TwoFingerSurfaceKey.element(element.id)
            val actions = toolsSettings.twoFingerActionsFor(key)
            if (actions.isEmpty()) null else element.id to actions
        }.toMap()
    }

    // Automatisation visuelle (phase 3) : même service, même exécuteur
    // du catalogue mutualisé, aucun scan sans règle active.
    /** BUG-039 : posé par le service, force les types d'événements. */
    var onEventTypesChanged: () -> Unit = {}

    private val visualAutomation = VisualAutomationEngine(
        service,
        executeCatalog = { choice -> executor.execute(choice) },
        onEventTypesChanged = { onEventTypesChanged() }
    )

    private var settings: EdgeGestureSettings = EdgeGestureSettings.Default
    private var elementsSettings: ElementsSettings = ElementsSettings.Default
    private var toolsSettings: ToolsSettings = ToolsSettings.Default
    private var pinsSettings: PinsSettings = PinsSettings.Default
    private var gravitySettings: GravitySettings = GravitySettings.Default
    // Épingles flottantes (phase 2) : fenêtres bornées, survivent au
    // changement d'app, coupées par l'arrêt d'urgence comme le reste.
    private val pins = PinsOverlayController(service) { pin ->
        PinsStore.save(service, PinsStore.load(service).withUpdated(pin))
    }
    // Épingles capture (1.3.0) : consentement + déclenchement manuel
    // seulement ; éléments/épingles masqués le temps de la prise
    // pour ne pas se photographier eux-mêmes, puis restaurés.
    private val screenshotPins = ScreenshotPinController(
        service = service,
        foregroundPackageProvider = { foregroundPackage },
        onBeforeCapture = {
            elements.invalidate()
            elements.removeAll()
            pins.invalidate()
            pins.removeAll()
            // La bande ne doit pas se photographier elle-même.
            statsStrip.invalidate()
            statsStrip.removeAll()
            // Le voile du filtre ne doit pas teinter la capture.
            screenFilter.invalidate()
            screenFilter.removeAll()
        StepCounterController.stop(service)
        },
        // Capture : les surfaces ont été retirées avant la prise,
        // reconstruction forcée (signature effacée).
        onAfterCapture = { invalidateRefreshSignature(); refresh() }
    )
    private var profileTimerJob: Job? = null
    private var screenOn = true
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // BUG-064 : bascule économiseur natif, réarmement borné.
            if (intent?.action ==
                android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED
            ) {
                onPowerSaveModeChanged()
            }
        }
    }

    // Batterie (1.11.5) : état réel de l'écran, AOD compris
    // (DOZE = éteint pour nous), sans sondage.
    private val screenPowerWatcher =
        com.agupta07505.smartisland.util.ScreenPowerWatcher(service) { interactive ->
            if (interactive) onScreenOn() else onScreenOff()
        }

    /**
     * Batterie (1.11.5) : les événements de contenu ne sont demandés
     * au système que si une règle d'automatisation active vise
     * l'application au premier plan, ou si la page Réglages du
     * point d'accès est affichée pendant qu'il est actif. Avant,
     * automatisation armée ou point d'accès allumé demandaient le
     * flux en permanence, dans toutes les applications.
     */
    fun needsContentEvents(): Boolean =
        visualAutomation.needsContentEventsFor(foregroundPackage) ||
            (com.agupta07505.smartisland.util.HotspotSettingsAutomation.hotspotOn &&
                foregroundPackage?.contains("settings", ignoreCase = true) == true)

    /**
     * Une surface a-t-elle besoin des événements de fenêtre (état et
     * liste) ? Gestes, éléments, épingles, bande de statistiques,
     * automatisation armée, profils/exceptions par application ou
     * enregistrement de séquence. Sinon le service peut demander
     * eventTypes=0 écran allumé aussi : aucun réveil pour rien.
     */
    fun needsWindowEvents(): Boolean =
        settings.enabled || elementsSettings.enabled || pinsSettings.enabled ||
            visualAutomation.isArmedNow() || visualAutomation.isRecordingNow() ||
            toolsSettings.profilesEnabled || toolsSettings.statsStrip.enabled ||
            com.agupta07505.smartisland.util.HotspotSettingsAutomation.hotspotOn ||
            (AppProfilesStore.settings.value.enabled &&
                AppProfilesStore.settings.value.overrides.isNotEmpty())

    /** BUG-039 : clics demandés seulement pendant un enregistrement. */
    fun needsClickEvents(): Boolean = visualAutomation.needsClickEvents()

    /** Exécution réelle depuis l'onglet Actions des démonstrations. */
    private val demoActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_RECORD_SEQUENCE) {
                visualAutomation.startRecording()
                return
            }
            if (intent?.action == ACTION_RUN_SEQUENCE) {
                val id = intent.getStringExtra(EXTRA_SEQUENCE_ID).orEmpty()
                if (id.isNotBlank()) visualAutomation.runSequence(id)
                return
            }
            if (intent?.action == ACTION_VISUAL_TEST) {
                // Test d'une règle visuelle : voir sans exécuter.
                val ruleId = intent.getStringExtra(EXTRA_VISUAL_RULE_ID).orEmpty()
                if (ruleId.isNotBlank()) visualAutomation.armTest(ruleId)
                return
            }
            if (intent?.action != ACTION_DEMO_EXECUTE) return
            val action = GestureAction.fromName(intent.getStringExtra(EXTRA_ACTION))
            if (!action.supported || action == GestureAction.NONE) return
            executor.execute(
                GestureActionChoice(
                    action = action,
                    target = intent.getStringExtra(EXTRA_TARGET).orEmpty().take(2048),
                    label = intent.getStringExtra(EXTRA_LABEL).orEmpty().take(200)
                )
            )
        }
    }
    private val elements = ElementsOverlayController(
        context = service,
        onAction = { choice, compoundKey ->
            compoundKey?.let { onCompoundStep(it) }
            executor.execute(
                choice,
                if (elementsSettings.vibration) {
                    com.agupta07505.smartisland.model.HapticEvent.Element
                } else {
                    null
                }
            )
        },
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
    // BUG-040 : clavier ouvert (fenêtre IME vue par le service),
    // aucun polling — le service nous prévient quand ça change.
    private var keyboardOpen: Boolean = false
    // Idée 58 : surfaces masquées par le contexte, décision du service
    // (flux distinct, aucun sondage). Vide par défaut.
    private var contextHidden: Set<com.agupta07505.smartisland.model.ContextHideSurface> =
        emptySet()

    // Issue #27 : anti-marquage effectif des surfaces fixes hors
    // île, résolu par le service depuis les réglages île (global
    // + exceptions) et poussé ici à chaque changement, comme le
    // masquage par contexte. Aucun sondage, aucun collecteur
    // nouveau : le collecteur de réglages existant du service.
    private var burnInElementsConfig =
        com.agupta07505.smartisland.model.BurnInSurfaceConfig.Off
    private var burnInStatsConfig =
        com.agupta07505.smartisland.model.BurnInSurfaceConfig.Off

    fun onBurnInChanged(
        extras: com.agupta07505.smartisland.model.OcelysIslandExtras
    ) {
        val elementsConfig = com.agupta07505.smartisland.model
            .BurnInSurfaceConfig.forElements(extras)
        val statsConfig = com.agupta07505.smartisland.model
            .BurnInSurfaceConfig.forStatsStrip(extras)
        if (elementsConfig == burnInElementsConfig &&
            statsConfig == burnInStatsConfig
        ) {
            return
        }
        burnInElementsConfig = elementsConfig
        burnInStatsConfig = statsConfig
        // Appliqué tout de suite aux surfaces déjà affichées,
        // sans reconstruire leurs fenêtres ; écran éteint, les
        // contrôleurs n'ont aucune vue et leurs minuteurs restent
        // coupés, la reprise passe par refresh().
        elements.setBurnIn(elementsConfig)
        statsStrip.setBurnIn(statsConfig)
    }

    fun onContextHideChanged(
        surfaces: Set<com.agupta07505.smartisland.model.ContextHideSurface>
    ) {
        if (contextHidden == surfaces) return
        contextHidden = surfaces
        executor.setPanelsContextHidden(
            com.agupta07505.smartisland.model.ContextHideSurface.Panels in surfaces
        )
        refresh()
    }
    private var foregroundPackage: String? = null
    private var previousPackage: String? = null
    private var jobs: List<Job> = emptyList()

    // Batterie (chemins chauds) : signature bon marché du dernier
    // refresh() complet. Un changement d'application au premier plan
    // ne reconstruit plus les cinq contrôleurs (comparaisons
    // profondes, compoundKeys deux fois) quand ni les réglages, ni
    // le profil, ni l'exception résolue n'ont bougé — le paquet brut
    // n'entre volontairement pas dans la signature. Effacée à
    // chaque point où les fenêtres ont pu disparaître sans nous
    // (allumage, économiseur natif BUG-064, réactivation BUG-065,
    // rotation, capture, extinction, urgence, vérification
    // différée) : ces chemins reconstruisent toujours. Les
    // collecteurs de réglages, eux, changent l'identité des objets
    // et passent donc sans forçage.
    private var lastRefreshSignature: List<Any?>? = null

    private fun invalidateRefreshSignature() {
        lastRefreshSignature = null
    }

    val activeZoneCount: Int get() = overlay.activeZoneCount

    fun start() {
        StatsStripMoveBridge.startMove = { statsStrip.startMoveMode() }
        screenOn = com.agupta07505.smartisland.util.ScreenPowerState
            .isInteractiveDisplay(service)
        screenPowerWatcher.start()
        screenOn = screenPowerWatcher.interactive
        executor.pinScreenshotHandler = { screenshotPins.start() }
        executor.recordSequenceHandler = { visualAutomation.toggleRecording() }
        executor.runSequenceHandler = { id -> visualAutomation.runSequence(id) }
        executor.stopSequenceHandler = { visualAutomation.stopSequence() }
        runCatching {
            val filter = IntentFilter(ACTION_DEMO_EXECUTE).apply {
                addAction(ACTION_VISUAL_TEST)
                addAction(ACTION_RECORD_SEQUENCE)
                addAction(ACTION_RUN_SEQUENCE)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                service.registerReceiver(
                    demoActionReceiver, filter, Context.RECEIVER_NOT_EXPORTED
                )
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                service.registerReceiver(demoActionReceiver, filter)
            }
        }
        runCatching {
            val filter = IntentFilter(
                android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED
            )
            service.registerReceiver(screenReceiver, filter)
        }
        settings = EdgeGestureStore.load(service)
        elementsSettings = ElementsStore.load(service)
        toolsSettings = ToolsStore.load(service)
        pinsSettings = PinsStore.load(service)
        gravitySettings = GravityStore.load(service)
        AppProfilesStore.load(service)
        visualAutomation.onSettingsChanged(VisualAutomationStore.load(service))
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
            },
            scope.launch {
                ToolsStore.settings.collect { updated ->
                    toolsSettings = updated
                    restartProfileTimer()
                    refresh()
                }
            },
            // Exceptions par application : appliquées dès l'enregistrement,
            // sans redémarrage du service.
            scope.launch {
                AppProfilesStore.settings.collect { refresh() }
            },
            scope.launch {
                PinsStore.settings.collect { updated ->
                    pinsSettings = updated
                    refresh()
                }
            },
            scope.launch {
                GravityStore.settings.collect { updated ->
                    gravitySettings = updated
                    if (!updated.enabled) {
                        elements.cancelGravity()
                        pins.cancelGravity()
                    }
                }
            },
            scope.launch {
                VisualAutomationStore.settings.collect { updated ->
                    visualAutomation.onSettingsChanged(updated)
                }
            }
        )
    }

    fun stop() {
        invalidateRefreshSignature()
        StatsStripMoveBridge.startMove = null
        screenPowerWatcher.stop()
        cancelCompound()
        com.agupta07505.smartisland.util.OcelysMessage.dismiss()
        screenshotPins.cancel()
        elements.cancelGravity()
        pins.cancelGravity()
        runCatching { service.unregisterReceiver(demoActionReceiver) }
        runCatching { service.unregisterReceiver(screenReceiver) }
        profileTimerJob?.cancel()
        profileTimerJob = null
        visualAutomation.stop()
        oneHand.removeAll()
        scrollPanel.removeAll()
        clearGesturePause()
        statsStrip.removeAll()
        screenFilter.removeAll()
        StepCounterController.stop(service)
        executor.shutdown()
        jobs.forEach { it.cancel() }
        jobs = emptyList()
        overlay.removeAll()
        elements.removeAll()
        pins.removeAll()
    }

    fun onConfigurationChanged() {
        invalidateRefreshSignature()
        overlay.invalidate()
        elements.invalidate()
        pins.invalidate()
        oneHand.invalidate()
        scrollPanel.invalidate()
        statsStrip.invalidate()
        screenFilter.invalidate()
        refresh()
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Automatisation visuelle : état et contenu de fenêtre, filtrés
        // et coalescés dans le moteur ; rien si aucune règle active.
        visualAutomation.onAccessibilityEvent(event)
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
            } else {
                // BUG-088 : même déjà dans Ocelys, réaffirmer le
                // paquet propre à la bande ; un ancien paquet
                // repoussé par la lecture des fenêtres ne doit pas
                // garder sa position par application dans les
                // réglages (En bas + À gauche écrasés).
                statsStrip.setForegroundPackage(service.packageName)
            }
            return
        }
        // Null/inconnu/clavier/SystemUI : ignorés, la dernière
        // vraie application (et sa position de bande) est gardée.
        if (!ForegroundPackagePolicy.isRealApp(
                eventPackage, service.packageName,
                inputMethods.isInputMethodPackage(eventPackage)
            )
        ) {
            return
        }
        val wasInApp = inApp
        inApp = false
        if (eventPackage != foregroundPackage) {
            val old = foregroundPackage
            if (!old.isNullOrBlank() && old != service.packageName) {
                previousPackage = old
            }
            foregroundPackage = eventPackage
            // Batterie : le flux de contenu suit l'app au premier plan.
            onEventTypesChanged()
            // Panneau ouvert : fermé si la nouvelle app les interdit,
            // redessiné si son opacité d'exception diffère.
            executor.onForegroundAppChanged(eventPackage)
            refresh()
        } else if (wasInApp) {
            // Retour d'Ocelys vers la même application qu'avant :
            // la visibilité des zones change, reconstruction utile.
            refresh()
        } else {
            // BUG-088 : même application, pas de reconstruction,
            // mais la position par app de la bande est réassertée
            // (comparaison seule si déjà en place) au cas où un
            // déplacement précédent n'aurait pas été pris.
            statsStrip.setForegroundPackage(eventPackage)
        }
        // BUG-020 (batterie, 2026-12-19) : avant, refresh() tournait
        // à chaque événement d'état de fenêtre d'une autre app
        // (dialogues, activités internes, menus…), même quand
        // l'application au premier plan ne changeait pas : profil,
        // exception par app et visibilité sont alors identiques,
        // la reconstruction ne pouvait rien changer. Les bascules
        // horaires ont leur minuteur, le clavier son callback, la
        // rotation son onConfigurationChanged.
    }

    /**
     * Retour Miai 2026-12-27 : la bande de stats semblait attendre
     * la première interaction dans l'application ouverte avant de
     * prendre sa position. Cause : l'hôte ne suivait le premier
     * plan que sur TYPE_WINDOW_STATE_CHANGED, alors que certaines
     * transitions (lanceur, récents, retour d'application) ne
     * livrent d'abord que TYPE_WINDOWS_CHANGED, déjà lu par le
     * service pour son propre premier plan. Le service pousse ici
     * le paquet résolu par cette lecture existante : événementiel,
     * aucun sondage, aucune lecture supplémentaire. La signature
     * de refresh contient la position effective de la bande, donc
     * elle se replace dès le changement d'application, sans
     * toucher à l'écran. Lanceur et applications sans position
     * propre retombent sur la position globale ou le bord.
     */
    fun onForegroundPackageResolved(packageName: String?) {
        if (packageName.isNullOrBlank()) return
        if (packageName != service.packageName &&
            !ForegroundPackagePolicy.isRealApp(
                packageName, service.packageName,
                inputMethods.isInputMethodPackage(packageName)
            )
        ) {
            return
        }
        if (packageName == service.packageName) {
            if (!inApp) {
                inApp = true
                refresh()
            } else {
                statsStrip.setForegroundPackage(service.packageName)
            }
            return
        }
        val wasInApp = inApp
        inApp = false
        if (packageName != foregroundPackage) {
            val old = foregroundPackage
            if (!old.isNullOrBlank() && old != service.packageName) {
                previousPackage = old
            }
            foregroundPackage = packageName
            onEventTypesChanged()
            executor.onForegroundAppChanged(packageName)
            refresh()
        } else if (wasInApp) {
            refresh()
        } else {
            // BUG-088 : resynchronisation service -> hôte même
            // sans changement côté service (les deux détecteurs
            // pouvaient diverger sans jamais se recaler) ;
            // réassertion de la position, sans reconstruction.
            statsStrip.setForegroundPackage(packageName)
        }
    }

    /** Bascule horaire réelle : réveil à la minute suivante, seulement si un profil horaire est actif. */
    private fun restartProfileTimer() {
        profileTimerJob?.cancel()
        profileTimerJob = null
        val needsTimer = toolsSettings.profilesEnabled &&
            toolsSettings.profiles.any {
                it.enabled && it.condition == ProfileCondition.Time
            }
        if (!needsTimer || !screenOn) return
        profileTimerJob = scope.launch {
            while (true) {
                val calendar = Calendar.getInstance()
                val delayMs = 60_000L -
                    (calendar.get(Calendar.SECOND) * 1_000L +
                        calendar.get(Calendar.MILLISECOND)) + 250L
                delay(delayMs)
                refresh()
            }
        }
    }

    fun emergencyStop() {
        invalidateRefreshSignature()
        // Urgence Haut-Bas ×3 prioritaire : gravité annulée et
        // capteur coupé, comme tous les overlays. Enchaînement composé
        // annulé, panneau (tiroir compris) fermé par executor.shutdown.
        cancelCompound()
        screenshotPins.cancel()
        elements.cancelGravity()
        pins.cancelGravity()
        visualAutomation.stop()
        executor.shutdown()
        overlay.removeAll()
        elements.removeAll()
        // Urgence Haut-Bas ×3 : les épingles sont coupées aussi.
        pins.removeAll()
        // Urgence Haut-Bas ×3 : le mode une main est coupé aussi.
        oneHand.removeAll()
        scrollPanel.removeAll()
        clearGesturePause()
        // Urgence Haut-Bas ×3 : la bande de statistiques aussi,
        // minuteur compris.
        statsStrip.removeAll()
        // Urgence Haut-Bas ×3 : le voile du filtre aussi,
        // même s'il est non tactile (retrait immédiat et visible).
        screenFilter.removeAll()
        StepCounterController.stop(service)
    }

    // BUG-075 : pause transitoire des zones de gestes (10 s),
    // jamais persistée : crash, écran éteint ou urgence ne peuvent
    // pas laisser les gestes coupés. Compte à rebours visible non
    // tactile, réactivation automatique par refresh() qui réapplique
    // profil, exception par app, contexte et clavier du moment.
    private var gesturesPaused: Boolean = false
    private var pauseDeadlineMs: Long = 0L
    private val pauseHandler =
        android.os.Handler(android.os.Looper.getMainLooper())
    private val pauseTick = object : Runnable {
        override fun run() {
            val remainingMs = pauseDeadlineMs -
                android.os.SystemClock.elapsedRealtime()
            if (remainingMs <= 0L) {
                endGesturePause(refreshAfter = true)
                return
            }
            val seconds = ((remainingMs + 999L) / 1000L).toInt()
            GesturePauseFeedback.show(service, seconds)
            pauseHandler.postDelayed(this, minOf(1000L, remainingMs))
        }
    }

    fun toggleGesturePause() {
        if (EmergencyStop.isStopped(service) || !screenOn) return
        if (gesturesPaused) {
            endGesturePause(refreshAfter = true)
            return
        }
        gesturesPaused = true
        pauseDeadlineMs = android.os.SystemClock.elapsedRealtime() + 10_000L
        cancelCompound()
        invalidateRefreshSignature()
        refresh()
        GesturePauseFeedback.show(service, 10)
        pauseHandler.removeCallbacks(pauseTick)
        pauseHandler.postDelayed(pauseTick, 1000L)
    }

    private fun endGesturePause(refreshAfter: Boolean) {
        pauseHandler.removeCallbacks(pauseTick)
        gesturesPaused = false
        GesturePauseFeedback.dismiss(service)
        if (refreshAfter) {
            invalidateRefreshSignature()
            refresh()
        }
    }

    private fun clearGesturePause() {
        if (gesturesPaused) endGesturePause(refreshAfter = false)
        else GesturePauseFeedback.dismiss(service)
    }

    /**
     * Déclenche la gravité (action dédiée, geste, élément, macro ou démo).
     * 1.11.5 : la détection de secousse par accéléromètre a été retirée
     * (capteur permanent pour un petit plus) ; aucun capteur ne reste.
     * Désactivée par défaut : sans l'interrupteur, rien ne bouge.
     * Les animations réduites du système sont respectées dans
     * l'animateur. Aucune fenêtre nouvelle, aucun plein écran.
     */
    fun triggerGravity() {
        if (EmergencyStop.isStopped(service)) return
        val settings = GravityStore.load(service)
        gravitySettings = settings
        if (!settings.enabled) return
        if (settings.applyToElements) {
            elements.playGravity(settings.elementsStyle, settings.intensityPercent)
        }
        if (settings.applyToPins) {
            pins.playGravity(settings.pinsStyle, settings.intensityPercent)
        }
    }

    fun refreshNow() = refresh()

    /** Retour physique : un panneau ouvert se ferme en premier. */
    fun closePanelIfOpen(): Boolean = executor.closePanelIfOpen()

    /** BUG-040 : le service signale l'ouverture/fermeture du clavier. */
    fun onKeyboardChanged(open: Boolean) {
        if (keyboardOpen == open) return
        keyboardOpen = open
        // Ne reconstruire que si l'option est active : sinon zéro coût.
        if (settings.disableLowerSideZonesWithKeyboard) refresh()
    }

    /**
     * BUG-024 : réactivation après arrêt d'urgence. Ne pas se fier
     * aux caches d'état des contrôleurs (c'est eux qui laissaient
     * les gestes morts) : tout est invalidé puis reconstruit depuis
     * les réglages relus, secousse et automatisation visuelle
     * réarmées comme au démarrage. L'île est relancée par le
     * service, qui appelle ceci avant de la réafficher.
     */
    /**
     * BUG-046 (fermer Ocelys depuis les récents natifs : île reste,
     * gestes disparaissent). Cause : ouvrir Ocelys pose inApp=true,
     * ce qui masque gestes et éléments (sauf « actifs dans l'app »).
     * Fermer la tâche depuis les récents ne produit pas forcément
     * d'événement de fenêtre d'une autre application — l'écran des
     * récents est SystemUI, ignoré ici, et le lanceur déjà repris
     * derrière peut ne rien émettre. inApp restait donc vrai pour
     * toujours : gestes et éléments masqués en silence, pendant que
     * l'île, qui ne dépend pas de inApp, ne bougeait pas. La tâche
     * fermée n'est plus au premier plan par définition : on sort de
     * l'état « dans l'app », on oublie l'application au premier plan
     * et le clavier, puis reconstruction complète comme après
     * l'urgence. L'arrêt d'urgence et l'écran éteint restent
     * respectés par refresh() : rien ne ressuscite dans ces cas,
     * mais l'état est propre pour la reprise.
     */
    fun onTaskRemoved() {
        inApp = false
        foregroundPackage = null
        keyboardOpen = false
        reactivateOverlays()
    }

    /**
     * BUG-065 (après réactivation de l'accessibilité : île affichée,
     * gestes morts). Désactiver le service fait retirer par Android
     * les fenêtres TYPE_ACCESSIBILITY_OVERLAY, mais le processus et
     * cet hôte peuvent survivre : ensureEdgeGestures() voyait un
     * hôte non nul et ne reconstruisait rien, pendant que l'île,
     * elle, était réaffichée par updateOverlaySession(). Les caches
     * croyaient les zones encore attachées. À chaque reconnexion :
     * état de premier plan oublié, caches invalidés, reconstruction
     * complète depuis les réglages relus, puis vérification unique
     * différée. Aucun sondage ; urgence et écran éteint respectés
     * par refresh().
     */
    fun onServiceReconnected() {
        screenOn = com.agupta07505.smartisland.util.ScreenPowerState
            .isInteractiveDisplay(service)
        screenPowerWatcher.refresh()
        inApp = false
        foregroundPackage = null
        keyboardOpen = false
        reactivateOverlays()
        scheduleWindowRecoveryCheck()
    }

    /** Service délié par le système : ne pas garder de caches de fenêtres mortes. */
    fun onServiceUnbound() {
        invalidateRefreshSignature()
        // Macro coupée sans toast : le service est délié, rien ne
        // doit continuer à exécuter des actions en arrière-plan.
        executor.cancelMacro()
        cancelCompound()
        screenshotPins.cancel()
        visualAutomation.stop()
        overlay.removeAll()
        elements.removeAll()
        pins.removeAll()
        oneHand.removeAll()
        scrollPanel.removeAll()
        clearGesturePause()
        statsStrip.removeAll()
        screenFilter.removeAll()
        StepCounterController.stop(service)
        overlay.invalidate()
        elements.invalidate()
        pins.invalidate()
        oneHand.invalidate()
        scrollPanel.invalidate()
        statsStrip.invalidate()
        screenFilter.invalidate()
    }

    /**
     * BUG-046, vérification différée unique : vrai si des zones
     * devraient être à l'écran mais qu'aucune fenêtre de geste
     * n'existe (retrait par le système après le callback, par
     * exemple). Aucun polling : le service n'appelle ceci qu'une
     * fois, peu après la fermeture de la tâche.
     */
    fun needsWindowRecovery(): Boolean =
        screenOn &&
            !gesturesPaused &&
            !EmergencyStop.isStopped(service) &&
            settings.enabled &&
            (settings.activeInApp || !inApp) &&
            overlay.activeZoneCount == 0 &&
            settings.zones.any {
                it.enabled && (it.hasAnyAction() || settings.zoneVisible(it))
            }

    fun reactivateOverlays() {
        // BUG-065 : reconstruction complète, jamais un refresh
        // court-circuité par la signature.
        invalidateRefreshSignature()
        settings = EdgeGestureStore.load(service)
        elementsSettings = ElementsStore.load(service)
        toolsSettings = ToolsStore.load(service)
        pinsSettings = PinsStore.load(service)
        gravitySettings = GravityStore.load(service)
        overlay.invalidate()
        elements.invalidate()
        pins.invalidate()
        oneHand.invalidate()
        scrollPanel.invalidate()
        statsStrip.invalidate()
        screenFilter.invalidate()
        visualAutomation.onSettingsChanged(VisualAutomationStore.load(service))
        restartProfileTimer()
        refresh()
    }

    /**
     * BUG-020 (batterie en veille, socle île + gestes) : écran éteint,
     * aucune fenêtre de geste/élément/épingle ne reste attachée, aucun
     * minuteur de profil ne réveille le processus. Tout revient à
     * l'allumage, réglages inchangés.
     */
    fun onScreenOff() {
        if (!screenOn) return
        screenOn = false
        invalidateRefreshSignature()
        // Macro coupée sans toast à l'extinction/AOD : aucune
        // action ne doit s'exécuter écran éteint.
        executor.cancelMacro()
        // Quiescence : enchaînement annulé, panneau fermé (tiroir
        // compris), rien ne reste attaché ni ne réveille en veille.
        cancelCompound()
        com.agupta07505.smartisland.util.OcelysMessage.dismiss()
        executor.closePanelIfOpen()
        executor.stopCaffeine()
        // Quiescence : enregistrement, rejeu et cartes de
        // confirmation coupés écran éteint, rien ne tourne en veille.
        visualAutomation.stop()
        keyboardOpen = false
        profileTimerJob?.cancel()
        profileTimerJob = null
        screenshotPins.cancel()
        elements.cancelGravity()
        pins.cancelGravity()
        overlay.removeAll()
        elements.removeAll()
        pins.removeAll()
        oneHand.removeAll()
        scrollPanel.removeAll()
        clearGesturePause()
        // Quiescence : bande retirée et minuteur arrêté écran
        // éteint, aucune lecture de statistiques en veille.
        statsStrip.removeAll()
        // Quiescence : voile du filtre retiré écran éteint/AOD,
        // aucune fenêtre ne reste attachée en veille.
        screenFilter.removeAll()
        StepCounterController.stop(service)
    }

    fun onScreenOn() {
        screenOn = true
        invalidateRefreshSignature()
        restartProfileTimer()
        refresh()
        scheduleWindowRecoveryCheck()
    }

    /**
     * BUG-064 (gestes arrêtés en économiseur natif, île présente) :
     * le système peut retirer ou geler les fenêtres de zones sans
     * événement, pendant que l'île, autre fenêtre, survit. À chaque
     * bascule du mode, réarmement unique : caches invalidés (le
     * contrôleur pouvait croire ses zones encore attachées),
     * reconstruction depuis les réglages, puis une vérification
     * différée unique. Aucun sondage, aucun contournement des
     * restrictions : seulement réattacher nos propres fenêtres si
     * l'écran est allumé et que les gestes sont activés.
     */
    private fun onPowerSaveModeChanged() {
        if (!screenOn) return
        invalidateRefreshSignature()
        overlay.invalidate()
        elements.invalidate()
        refresh()
        scheduleWindowRecoveryCheck()
    }

    private var recoveryCheckScheduled = false

    /** Vérification unique différée, jamais de boucle. */
    private fun scheduleWindowRecoveryCheck() {
        if (recoveryCheckScheduled) return
        recoveryCheckScheduled = true
        android.os.Handler(android.os.Looper.getMainLooper())
            .postDelayed({
                recoveryCheckScheduled = false
                if (needsWindowRecovery()) {
                    invalidateRefreshSignature()
                    overlay.invalidate()
                    elements.invalidate()
                    refresh()
                }
            }, 1_500L)
    }

    private fun refresh() {
        BatteryDiagnostics.onGestureRefresh()
        // Les surfaces actives ont pu changer : le service réévalue
        // les types d'événements demandés (cache côté service).
        onEventTypesChanged()
        if (!screenOn) {
            // Écran éteint : les fenêtres sont retirées, la reprise
            // reconstruit toujours (voir aussi onScreenOff).
            invalidateRefreshSignature()
            return
        }
        if (EmergencyStop.isStopped(service)) {
            invalidateRefreshSignature()
            screenshotPins.cancel()
                overlay.removeAll()
            elements.removeAll()
            pins.removeAll()
            oneHand.removeAll()
        scrollPanel.removeAll()
        clearGesturePause()
            statsStrip.removeAll()
            screenFilter.removeAll()
        StepCounterController.stop(service)
            return
        }
        val calendar = Calendar.getInstance()
        val minuteOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 +
            calendar.get(Calendar.MINUTE)
        val landscape = service.resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        val profile = toolsSettings.activeProfile(
            minuteOfDay, foregroundPackage, landscape
        )
        // Précédence : exception par application (la plus spécifique),
        // puis profil Ocelys actif, puis réglage global.
        val appProfiles = AppProfilesStore.settings.value
        val appOverride = appProfiles
            .activeOverrideFor(if (inApp) service.packageName else foregroundPackage)
        // Signature bon marché : identité des réglages (les
        // collecteurs émettent de nouveaux objets), accent, contexte
        // d'affichage, orientation et dimensions, et seulement les
        // effets résolus du profil et de l'exception par application
        // (pas le paquet brut : deux applications sans exception ni
        // profil différent donnent le même refresh). Égale à la
        // précédente = les contrôleurs affichent déjà exactement
        // ceci, on ne les réveille pas.
        val configuration = service.resources.configuration
        val signature = listOf<Any?>(
            System.identityHashCode(settings),
            System.identityHashCode(elementsSettings),
            System.identityHashCode(toolsSettings),
            System.identityHashCode(pinsSettings),
            System.identityHashCode(appProfiles),
            accentColor.value,
            burnInElementsConfig,
            burnInStatsConfig,
            inApp,
            keyboardOpen,
            contextHidden,
            gesturesPaused,
            scrollPanelOpen,
            configuration.orientation,
            configuration.screenWidthDp,
            configuration.screenHeightDp,
            appOverride?.gestures,
            appOverride?.elements,
            appOverride?.panels,
            profile?.gesturesOverride,
            profile?.elementsOverride,
            // DEMANDE-016 : position de la bande pour cette
            // application (pas le paquet brut : deux applications
            // à même position effective ne reconstruisent rien).
            if (toolsSettings.statsStrip.enabled &&
                toolsSettings.statsStrip.perAppPosition
            ) {
                // Issue #42 : dans Ocelys, la bande montre la
                // position globale (celle qu'on y déplace), pas une
                // position « pour Ocelys ».
                toolsSettings.statsStrip.positionFor(
                    if (inApp) null else foregroundPackage
                )
            } else {
                null
            }
        )
        if (signature == lastRefreshSignature) {
            statsStrip.setForegroundPackage(
                if (inApp) service.packageName else foregroundPackage
            )
            return
        }
        BatteryDiagnostics.onGestureRebuild()
        val gesturesEnabled = appOverride?.gestures ?: profile?.gesturesOverride
        val elementsEnabled = appOverride?.elements ?: profile?.elementsOverride
        val effectiveGestures = gesturesEnabled
            ?.let { settings.copy(enabled = it) } ?: settings
        val effectiveElements = elementsEnabled
            ?.let { elementsSettings.copy(enabled = it) } ?: elementsSettings
        val visible = (settings.activeInApp || !inApp) &&
            !gesturesPaused && !scrollPanelOpen &&
            com.agupta07505.smartisland.model.ContextHideSurface.Gestures !in contextHidden
        // BUG-040 : clavier ouvert + option active = zones latérales
        // basses retirées (segment 2 = tiers du bas, gauche/droite).
        val keyboardFiltered = if (keyboardOpen &&
            effectiveGestures.disableLowerSideZonesWithKeyboard
        ) {
            effectiveGestures.copy(
                zones = effectiveGestures.zones.map { zone ->
                    if ((zone.edge == GestureEdge.LEFT ||
                            zone.edge == GestureEdge.RIGHT) &&
                        zone.segment == 2
                    ) {
                        zone.copy(enabled = false)
                    } else {
                        zone
                    }
                }
            )
        } else {
            effectiveGestures
        }
        overlay.update(
            keyboardFiltered, accentColor.value.toInt(), visible,
            compoundKeys = compoundKeys(),
            twoFingerActions = twoFingerEdgeActions(),
            twoFingerPreviewEnabled = toolsSettings.twoFingerPreviewEnabled
        )
        val elementsVisible = (elementsSettings.activeInApp || !inApp) &&
            com.agupta07505.smartisland.model.ContextHideSurface.Elements !in contextHidden
        elements.setBurnIn(burnInElementsConfig)
        elements.update(
            effectiveElements, elementsVisible,
            swipeHoldMs = settings.swipeHoldMs,
            compoundKeys = compoundKeys(),
            twoFingerActions = twoFingerElementActions(),
            twoFingerPreviewEnabled = toolsSettings.twoFingerPreviewEnabled,
            previewDisplay = settings.previewDisplay,
            accentColor = accentColor.value.toInt()
        )
        // Épingles : visibles d'une app à l'autre, sauf exception
        // « panneaux interdits » de l'app au premier plan (phase 1).
        pins.update(
            settings = pinsSettings,
            visible = pinsSettings.enabled && appOverride?.panels != false &&
                com.agupta07505.smartisland.model.ContextHideSurface.Panels !in contextHidden,
            opacityPercent = toolsSettings.opacityFor(PanelKind.Pins),
            oledBlack = toolsSettings.panelOledBlack
        )
        // Mode une main : même exception « panneaux interdits » que
        // les épingles ; réglages appliqués à chaud s'il est ouvert.
        oneHandAllowed = appOverride?.panels != false &&
            com.agupta07505.smartisland.model.ContextHideSurface.Panels !in contextHidden
        oneHand.onSettingsChanged(toolsSettings, oneHandAllowed)
        scrollPanel.onSettingsChanged(toolsSettings, oneHandAllowed)
        // Bande de statistiques : visible aussi dans Ocelys, comme
        // aperçu direct pendant le réglage ; coupée par
        // l'exception « panneaux interdits » de l'app au premier
        // plan. Le paquet au premier plan (événements existants,
        // aucun sondage) sert à la position par application.
        statsStrip.setBurnIn(burnInStatsConfig)
        statsStrip.update(
            toolsSettings,
            allowed = appOverride?.panels != false &&
                com.agupta07505.smartisland.model.ContextHideSurface.StatsStrip !in contextHidden,
            foregroundPackage = if (inApp) {
                service.packageName
            } else {
                foregroundPackage
            }
        )
        // Filtre d'écran (#13) : voile non tactile, visible aussi
        // dans Ocelys (aperçu direct pendant le réglage de
        // l'intensité). Ni l'exception « panneaux interdits » ni le
        // masquage de contexte ne le coupent : il ne capte aucun
        // toucher et son but est justement de couvrir tout
        // l'affichage. Urgence et écran éteint, eux, le retirent
        // (branches ci-dessus et onScreenOff).
        screenFilter.update(toolsSettings.screenFilter)
        // Compteur de pas (#29) : armé seulement activé, permission
        // accordée, capteur présent et écran allumé (refresh ne
        // tourne qu'écran allumé) ; coupé écran éteint/urgence.
        StepCounterController.update(
            service, toolsSettings.stepCounter, screenOn = true
        )
        // Posée seulement après application complète : un échec en
        // cours de route laisse la prochaine demande reconstruire.
        lastRefreshSignature = signature
    }
}


const val ACTION_DEMO_EXECUTE = "dev.miai.orbittouch.DEMO_EXECUTE"
const val EXTRA_ACTION = "action"
const val EXTRA_TARGET = "target"
const val EXTRA_LABEL = "label"

/** Envoie une action à exécuter réellement par le service d'accessibilité. */
fun sendDemoAction(context: Context, choice: GestureActionChoice) {
    context.sendBroadcast(
        Intent(ACTION_DEMO_EXECUTE)
            .setPackage(context.packageName)
            .putExtra(EXTRA_ACTION, choice.action.name)
            .putExtra(EXTRA_TARGET, choice.target)
            .putExtra(EXTRA_LABEL, choice.label)
    )
}
