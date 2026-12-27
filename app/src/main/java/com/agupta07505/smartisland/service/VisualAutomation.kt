/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Moteur d'automatisation visuelle (1.2.0, phase 3). Économe par
 * construction : aucun scan permanent, seulement sur événements de
 * fenêtre déjà reçus par le service (état/contenu), coalescés et
 * espacés, et seulement si l'interrupteur général est actif avec au
 * moins une règle active (ou un test armé). Parcours de nœuds borné
 * comme ScreenTextReader : champs mot de passe jamais lus, notre
 * propre paquet jamais observé, éléments invisibles ignorés.
 *
 * Garde-fous anti-boucle et anti-répétition : délai minimal par règle,
 * pas de redéclenchement tant que l'élément reste présent sauf choix
 * explicite, plafond horaire par règle, espacement global entre
 * exécutions, confirmation forcée pour le sensible (voir
 * VisualAutomationPolicy), une seule demande de confirmation à la
 * fois, carte de confirmation bornée à sa surface (jamais plein
 * écran, jamais focale), expiration automatique, retrait immédiat à
 * l'arrêt d'urgence Haut-Bas-Haut-Bas ou à la désactivation.
 * L'appui utilise ACTION_CLICK du nœud (ou de son parent cliquable) :
 * aucune capacité nouvelle du service n'est demandée.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.VisualAutomationStore
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.RecordedSequence
import com.agupta07505.smartisland.model.RecordedStep
import com.agupta07505.smartisland.model.VisualActionKind
import com.agupta07505.smartisland.model.VisualAutomationPolicy
import com.agupta07505.smartisland.model.VisualAutomationSettings
import com.agupta07505.smartisland.model.VisualLogEntry
import com.agupta07505.smartisland.model.VisualLogOutcome
import com.agupta07505.smartisland.model.VisualRule
import com.agupta07505.smartisland.util.OcelysMessage

class VisualAutomationEngine(
    private val service: AccessibilityService,
    /** Exécute une action du catalogue mutualisé (exécuteur existant). */
    private val executeCatalog: (GestureActionChoice) -> Unit,
    /** BUG-039 : les types d'événements demandés changent (clics). */
    private val onEventTypesChanged: () -> Unit = {}
) {
    private val handler = Handler(Looper.getMainLooper())
    private var settings: VisualAutomationSettings = VisualAutomationSettings.Default

    private var lastScanMs = 0L
    private var scanPending = false
    private val scanRunnable = Runnable {
        scanPending = false
        scan()
    }

    /** Règle -> élément actuellement présent (paquet + texte normalisé). */
    private val present = mutableMapOf<String, String>()
    private val lastTriggerMs = mutableMapOf<String, Long>()
    private val triggerHistory = mutableMapOf<String, ArrayDeque<Long>>()
    private var lastExecutionMs = 0L

    /** Test armé depuis l'écran des règles : voir sans exécuter. */
    private var testRuleId: String? = null
    private var testArmedAtMs = 0L

    private var confirmView: View? = null
    private var confirmRuleId: String? = null
    private val confirmTimeout = Runnable { expireConfirmation() }

    fun onSettingsChanged(updated: VisualAutomationSettings) {
        val wasArmed = isArmed()
        settings = updated
        // 1.8.0 : armer/désarmer une règle doit changer les types
        // d'événements demandés tout de suite (CONTENT_CHANGED
        // seulement automatisation armée), sans attendre un événement.
        if (isArmed() != wasArmed) onEventTypesChanged()
        if (!updated.recorderEnabled && recording) {
            // Interrupteur coupé pendant un enregistrement : on
            // jette tout, rien n'est gardé en silence.
            cancelRecording(announce = false)
        }
        if (!updated.enabled) {
            // Désactivation : la demande en cours disparaît, rien ne
            // peut plus se déclencher ; les règles sont conservées.
            dismissConfirmation(logOutcome = null)
            present.clear()
        }
    }

    /** Arrêt du service ou urgence Haut-Bas-Haut-Bas : tout disparaît. */
    fun stop() {
        handler.removeCallbacks(scanRunnable)
        scanPending = false
        testRuleId = null
        present.clear()
        dismissConfirmation(logOutcome = null)
        // Urgence / arrêt du service : enregistrement et rejeu
        // coupés, cartes retirées, rien ne survit en arrière-plan.
        if (recording) cancelRecording(announce = false)
        dismissSequenceCard()
        stopSequence(announce = false)
    }

    fun armTest(ruleId: String) {
        testRuleId = ruleId
        testArmedAtMs = SystemClock.elapsedRealtime()
        onEventTypesChanged()
        toast(service.getString(R.string.visual_test_armed))
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        // BUG-039 : pendant un enregistrement, seuls les clics
        // comptent ; l'automatisation visuelle ne scanne pas en
        // même temps (pas d'interférence, pas de double coût).
        if (recording) {
            if (type == AccessibilityEvent.TYPE_VIEW_CLICKED ||
                type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
            ) {
                captureClick(event, type == AccessibilityEvent.TYPE_VIEW_LONG_CLICKED)
            }
            return
        }
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return
        val eventPackage = event.packageName?.toString().orEmpty()
        // Anti-boucle : nos propres fenêtres (île, panneaux, carte de
        // confirmation) ne déclenchent jamais de scan.
        if (eventPackage.isEmpty() || eventPackage == service.packageName) return
        if (!isArmed()) return
        if (EmergencyStop.isStopped(service)) return
        // 1.8.0 : aucune règle ne vise ce paquet (et pas de test armé
        // sur lui) = aucun scan, aucun parcours d'arbre. Avant, chaque
        // CONTENT_CHANGED de n'importe quelle app lançait un scan qui
        // ne découvrait l'inapplicabilité qu'après rootInActiveWindow.
        val testRule = testRuleId?.let { id -> settings.rules.firstOrNull { it.id == id } }
        val applicable = (settings.activeRules + listOfNotNull(testRule)).any { rule ->
            (rule.packageName.isBlank() && eventPackage != SYSTEM_UI) ||
                rule.packageName == eventPackage
        }
        if (!applicable) return
        scheduleScan()
    }

    fun isArmedNow(): Boolean = isArmed()

    /**
     * Batterie (1.11.5) : le flux WINDOW_CONTENT_CHANGED, le plus
     * coûteux, n'est demandé que si une règle active (ou un test
     * armé) vise l'application au premier plan. Une règle « toutes
     * les applications » le demande partout sauf l'interface
     * système, comme le scan. Premier plan inconnu : pas de flux,
     * l'événement d'état de fenêtre suffira à le connaître puis à
     * basculer les types.
     */
    fun needsContentEventsFor(foregroundPackage: String?): Boolean {
        if (!isArmed() || foregroundPackage.isNullOrBlank()) return false
        if (foregroundPackage == service.packageName) return false
        val testRule = testRuleId?.let { id -> settings.rules.firstOrNull { it.id == id } }
        return (settings.activeRules + listOfNotNull(testRule)).any { rule ->
            (rule.packageName.isBlank() && foregroundPackage != SYSTEM_UI) ||
                rule.packageName == foregroundPackage
        }
    }

    /** BUG-039 : événements de clic demandés seulement en enregistrement. */
    fun needsClickEvents(): Boolean = recording

    fun isRecordingNow(): Boolean = recording

    private fun isArmed(): Boolean =
        settings.activeRules.isNotEmpty() || testRuleId != null

    /** Coalescence : au plus un scan par intervalle, le dernier gagne. */
    private fun scheduleScan() {
        val now = SystemClock.elapsedRealtime()
        val since = now - lastScanMs
        if (since >= SCAN_MIN_INTERVAL_MS) {
            handler.removeCallbacks(scanRunnable)
            scanPending = false
            scan()
        } else if (!scanPending) {
            scanPending = true
            handler.postDelayed(scanRunnable, SCAN_MIN_INTERVAL_MS - since)
        }
    }

    private data class Match(
        val rule: VisualRule,
        val node: AccessibilityNodeInfo,
        val matchedText: String,
        val packageName: String
    )

    private fun scan() {
        lastScanMs = SystemClock.elapsedRealtime()
        com.agupta07505.smartisland.util.BatteryDiagnostics.onAutomationScan()
        if (!isArmed() || EmergencyStop.isStopped(service)) return
        expireTestIfNeeded()
        com.agupta07505.smartisland.util.BatteryDiagnostics.onRootRead()
        val root = runCatching {
            com.agupta07505.smartisland.util.BatteryDiagnostics.timed(
                com.agupta07505.smartisland.util.BatteryDiagnostics.rootIpcTime
            ) { service.rootInActiveWindow }
        }.getOrNull() ?: return
        val rootPackage = root.packageName?.toString().orEmpty()
        if (rootPackage.isEmpty() || rootPackage == service.packageName) return

        val testRule = testRuleId?.let { id ->
            settings.rules.firstOrNull { it.id == id }
        }
        val rules = (settings.activeRules + listOfNotNull(testRule))
            .distinctBy { it.id }
            .filter { rule ->
                rule.packageName.isBlank() || rule.packageName == rootPackage
            }
            // L'interface système n'est observée que si une règle la vise
            // explicitement : pas de déclenchement surprise sur un
            // dialogue système avec une règle « toutes les apps ».
            .filter { rule ->
                rootPackage != SYSTEM_UI || rule.packageName == SYSTEM_UI
            }
        if (rules.isEmpty()) {
            // Plus aucune règle applicable ici : les présences des
            // autres apps ne doivent pas bloquer un retour ultérieur.
            present.keys.retainAll(settings.rules.map { it.id }.toSet())
            return
        }

        val matches = findMatches(root, rootPackage, rules)
        val matchedIds = matches.map { it.rule.id }.toSet()
        // Élément disparu : la règle pourra redéclencher à sa réapparition.
        present.keys.removeAll { it !in matchedIds }

        for (match in matches) {
            handle(match, isTest = match.rule.id == testRuleId)
        }
    }

    /**
     * Parcours itératif borné, partagé par toutes les règles : un seul
     * passage, premier élément correspondant par règle.
     */
    private fun findMatches(
        root: AccessibilityNodeInfo,
        rootPackage: String,
        rules: List<VisualRule>
    ): List<Match> {
        val remaining = rules.toMutableList()
        val found = mutableListOf<Match>()
        val bounds = Rect()
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_NODES && remaining.isNotEmpty()) {
            val (node, depth) = stack.removeLast()
            visited++
            runCatching {
                if (node.isPassword) return@runCatching
                val nodePackage = node.packageName?.toString().orEmpty()
                if (nodePackage == service.packageName) return@runCatching
                if (node.isVisibleToUser) {
                    val label = node.text?.toString()?.trim().orEmpty()
                        .ifBlank {
                            node.contentDescription?.toString()?.trim().orEmpty()
                        }
                    if (label.isNotBlank()) {
                        node.getBoundsInScreen(bounds)
                        if (bounds.width() > 0 && bounds.height() > 0) {
                            val hit = remaining.filter { rule ->
                                VisualAutomationPolicy.matches(
                                    rule.query, label, rule.matchMode
                                )
                            }
                            hit.forEach { rule ->
                                found += Match(
                                    rule = rule,
                                    node = node,
                                    matchedText = label.take(MAX_MATCHED_CHARS),
                                    packageName = rootPackage
                                )
                                remaining.remove(rule)
                            }
                        }
                    }
                }
                if (depth < MAX_DEPTH) {
                    for (i in node.childCount - 1 downTo 0) {
                        node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                    }
                }
            }
        }
        com.agupta07505.smartisland.util.BatteryDiagnostics.onAutomationNodes(visited)
        return found
    }

    private fun handle(match: Match, isTest: Boolean) {
        val rule = match.rule
        val presenceKey = match.packageName + "|" +
            VisualAutomationPolicy.normalize(match.matchedText)
        val wasPresent = present[rule.id] == presenceKey
        present[rule.id] = presenceKey

        if (isTest) {
            testRuleId = null
            log(match, VisualLogOutcome.Test)
            toast(
                service.getString(
                    R.string.visual_test_seen,
                    rule.name.ifBlank { rule.query },
                    match.matchedText
                )
            )
            return
        }

        // Anti-répétition : tant que l'élément reste présent, un seul
        // déclenchement, sauf si la règle demande explicitement de
        // répéter (le délai minimal et le plafond s'appliquent alors).
        if (wasPresent && !rule.repeatWhilePresent) return

        val now = SystemClock.elapsedRealtime()
        val cooldownMs = rule.cooldownSeconds.coerceIn(5, 3600) * 1000L
        if (now - (lastTriggerMs[rule.id] ?: 0L) < cooldownMs) return
        if (now - lastExecutionMs < GLOBAL_MIN_INTERVAL_MS) return
        val history = triggerHistory.getOrPut(rule.id) { ArrayDeque() }
        while (history.isNotEmpty() && now - history.first() > HOUR_MS) {
            history.removeFirst()
        }
        if (history.size >= rule.maxPerHour.coerceIn(1, 200)) return

        // Le déclenchement est consommé dès maintenant, confirmation
        // comprise : refuser ne relance pas une demande en boucle.
        lastTriggerMs[rule.id] = now
        history.addLast(now)

        if (VisualAutomationPolicy.needsConfirmation(rule, match.matchedText)) {
            if (confirmView != null) return // une seule demande à la fois
            showConfirmation(match)
        } else {
            execute(match, VisualLogOutcome.Executed)
        }
    }

    private fun execute(match: Match, outcome: VisualLogOutcome) {
        if (EmergencyStop.isStopped(service)) return
        lastExecutionMs = SystemClock.elapsedRealtime()
        when (match.rule.actionKind) {
            VisualActionKind.ClickElement -> {
                if (clickNode(match.node)) {
                    log(match, outcome)
                } else {
                    log(match, VisualLogOutcome.ClickFailed)
                    toast(service.getString(R.string.visual_click_failed))
                }
            }
            VisualActionKind.Catalog -> {
                if (VisualAutomationPolicy.isAllowed(match.rule.choice.action)) {
                    executeCatalog(match.rule.choice)
                    log(match, outcome)
                } else {
                    log(match, VisualLogOutcome.ClickFailed)
                }
            }
        }
    }

    /**
     * Appui via ACTION_CLICK : le nœud, sinon son parent cliquable
     * proche. Aucun geste synthétique (capacité non demandée) : si
     * rien n'est cliquable, l'échec est journalisé et dit.
     */
    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops <= MAX_CLICK_PARENT_HOPS) {
            val target = current
            if (target.isEnabled && target.isClickable) {
                val clicked = runCatching {
                    target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }.getOrDefault(false)
                if (clicked) return true
            }
            current = runCatching { target.parent }.getOrNull()
            hops++
        }
        return false
    }


    // --- BUG-039 : enregistrement et rejeu de séquences ---
    //
    // Capture bornée : clics et appuis longs seulement, libellé et
    // application de l'élément, délai entre étapes. Jamais un champ
    // mot de passe, jamais un champ de saisie (donc jamais le texte
    // tapé), jamais notre propre fenêtre ni l'interface système,
    // jamais un code à chiffres seul. Plafond d'étapes et de durée,
    // arrêt évident dans la pilule, annulation à tout moment,
    // confirmation avant sauvegarde, journal local. Les événements
    // de clic ne sont demandés au système que pendant
    // l'enregistrement (voir needsClickEvents et le service).

    private var recording = false
    private val recordedSteps = mutableListOf<RecordedStep>()
    private var lastRecordedAtMs = 0L
    private var recordingView: View? = null
    private var recordingCountView: TextView? = null
    private val recordingTimeout = Runnable {
        if (recording) {
            toast(service.getString(R.string.recorder_timeout))
            stopRecording()
        }
    }
    private var pendingSequence: RecordedSequence? = null
    private var sequenceCardView: View? = null
    private val sequenceCardTimeout = Runnable {
        // Sauvegarde comme rejeu : sans réponse, rien ne se garde
        // ni ne s'exécute, la carte disparaît.
        if (pendingSequence != null) {
            pendingSequence = null
            toast(service.getString(R.string.recorder_expired))
        }
        dismissSequenceCard()
    }
    private var runningSequence: RecordedSequence? = null
    private var sequenceStepIndex = 0
    private var sequenceRetries = 0
    private val sequenceRunnable = Runnable { runNextSequenceStep() }

    /** Action du catalogue : démarrer, ou arrêter si déjà en cours. */
    fun toggleRecording() {
        if (recording) stopRecording() else startRecording()
    }

    fun startRecording() {
        if (recording) return
        if (!settings.recorderEnabled) {
            toast(service.getString(R.string.recorder_disabled))
            return
        }
        if (EmergencyStop.isStopped(service)) return
        recording = true
        recordedSteps.clear()
        lastRecordedAtMs = SystemClock.elapsedRealtime()
        showRecordingPill()
        handler.removeCallbacks(recordingTimeout)
        handler.postDelayed(recordingTimeout, RECORDING_MAX_MS)
        onEventTypesChanged()
        toast(service.getString(R.string.recorder_start_hint))
    }

    fun stopRecording() {
        if (!recording) return
        recording = false
        handler.removeCallbacks(recordingTimeout)
        dismissRecordingPill()
        onEventTypesChanged()
        if (recordedSteps.isEmpty()) {
            toast(service.getString(R.string.recorder_empty))
            return
        }
        val sequence = RecordedSequence(
            name = "",
            steps = recordedSteps.toList()
        )
        recordedSteps.clear()
        pendingSequence = sequence
        showSaveConfirmation(sequence)
    }

    fun cancelRecording(announce: Boolean = true) {
        if (!recording && recordingView == null) return
        recording = false
        recordedSteps.clear()
        handler.removeCallbacks(recordingTimeout)
        dismissRecordingPill()
        onEventTypesChanged()
        if (announce) toast(service.getString(R.string.recorder_cancelled))
    }

    private fun captureClick(event: AccessibilityEvent, longClick: Boolean) {
        if (EmergencyStop.isStopped(service)) {
            cancelRecording(announce = false)
            return
        }
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isEmpty() || pkg == service.packageName || pkg == SYSTEM_UI) {
            return
        }
        val node = runCatching { event.source }.getOrNull() ?: return
        val label = runCatching {
            if (node.isPassword || node.isEditable) return@runCatching ""
            val className = node.className?.toString().orEmpty()
            if (className.contains("EditText")) return@runCatching ""
            node.contentDescription?.toString()?.trim().orEmpty()
                .ifBlank { node.text?.toString()?.trim().orEmpty() }
        }.getOrDefault("")
        if (label.isBlank()) return
        // Un code à chiffres seul (OTP, PIN affiché) n'est jamais gardé.
        if (label.length in 4..8 && label.all { it.isDigit() }) return
        val now = SystemClock.elapsedRealtime()
        val delay = if (recordedSteps.isEmpty()) {
            400L
        } else {
            (now - lastRecordedAtMs).coerceIn(0L, RecordedStep.MAX_DELAY_MS)
        }
        lastRecordedAtMs = now
        recordedSteps += RecordedStep(
            label = label.take(RecordedStep.MAX_LABEL_CHARS),
            packageName = pkg,
            longClick = longClick,
            delayBeforeMs = delay
        )
        updateRecordingPill()
        if (recordedSteps.size >= RecordedSequence.MAX_STEPS) {
            toast(service.getString(R.string.recorder_cap_reached))
            stopRecording()
        }
    }


    /**
     * Issue #26 : bouton compact des surfaces d'enregistrement.
     * Les Button par défaut (largeur minimale, marges internes et
     * fond système) rendaient la pilule énorme : texte complet +
     * « Arrêter » + « Annuler » dépassaient la largeur d'écran, la
     * fenêtre WRAP_CONTENT était rognée et un bouton devenait
     * incliquable. Ici : pilule dessinée, hauteur tactile 48 dp,
     * largeur au texte, jamais de minimum imposé.
     */
    private fun compactButton(
        label: String,
        primary: Boolean,
        onClick: () -> Unit
    ): TextView {
        val density = service.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        return TextView(service).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = false
            minHeight = dp(48)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(
                    if (primary) Color.rgb(178, 44, 44)
                    else Color.argb(46, 255, 255, 255)
                )
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.marginStart = dp(8)
            layoutParams = params
            setOnClickListener { onClick() }
        }
    }

    private fun showRecordingPill() {
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager ?: return
        val density = service.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val screenWidth = service.resources.displayMetrics.widthPixels
        val pill = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.rgb(24, 24, 28))
                setStroke(dp(1), Color.argb(120, 255, 120, 120))
            }
        }
        recordingCountView = TextView(service).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            // Le libellé cède la place aux boutons, jamais l'inverse :
            // tronqué proprement plutôt que boutons hors écran.
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        pill.addView(
            recordingCountView,
            LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        )
        pill.addView(compactButton(
            service.getString(R.string.recorder_stop), primary = true
        ) { stopRecording() })
        pill.addView(compactButton(
            service.getString(R.string.recorder_cancel), primary = false
        ) { cancelRecording() })
        // Largeur bornée à l'écran (issue #26) : la pilule ne peut
        // plus dépasser ni être rognée, boutons toujours cliquables.
        val params = WindowManager.LayoutParams(
            minOf(dp(380), (screenWidth * 0.94f).toInt()),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(110)
        }
        runCatching { windowManager.addView(pill, params) }
            .onSuccess {
                recordingView = pill
                updateRecordingPill()
            }
            .onFailure {
                // Sans pilule d'arrêt visible, pas d'enregistrement.
                recording = false
                recordedSteps.clear()
                onEventTypesChanged()
            }
    }

    private fun updateRecordingPill() {
        recordingCountView?.text = service.getString(
            R.string.recorder_recording
        ) + " · " + service.getString(
            R.string.recorder_steps_count, recordedSteps.size
        )
    }

    private fun dismissRecordingPill() {
        val view = recordingView ?: return
        recordingView = null
        recordingCountView = null
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager
        if (view.parent != null) {
            runCatching { windowManager?.removeView(view) }
        }
    }

    private fun showSaveConfirmation(sequence: RecordedSequence) {
        val summary = sequence.steps.take(8)
            .joinToString(", ") { it.label } +
            if (sequence.steps.size > 8) ", …" else ""
        showSequenceCard(
            title = service.getString(R.string.recorder_confirm_title),
            text = service.getString(
                R.string.recorder_confirm_text, sequence.steps.size, summary
            ),
            acceptLabel = service.getString(R.string.recorder_save),
            refuseLabel = service.getString(R.string.recorder_discard),
            onAccept = {
                pendingSequence = null
                val current = VisualAutomationStore.load(service)
                val named = sequence.copy(
                    name = service.getString(
                        R.string.sequence_unnamed, current.sequences.size + 1
                    )
                )
                VisualAutomationStore.save(service, current.withSequence(named))
                settings = VisualAutomationStore.load(service)
                logSequence(named, VisualLogOutcome.Recorded)
                toast(service.getString(R.string.recorder_saved))
            },
            onRefuse = {
                pendingSequence = null
                toast(service.getString(R.string.recorder_cancelled))
            }
        )
    }

    /** Rejeu sur demande explicite ; confirmation si sensible. */
    fun runSequence(sequenceId: String) {
        if (EmergencyStop.isStopped(service)) return
        val sequence = settings.sequences.firstOrNull { it.id == sequenceId }
        if (!settings.recorderEnabled || sequence == null ||
            !sequence.enabled || sequence.steps.isEmpty()
        ) {
            toast(service.getString(R.string.sequence_not_found))
            return
        }
        if (sequence.needsRunConfirmation) {
            val sensitive = sequence.steps
                .filter { it.looksSensitive }
                .joinToString(", ") { it.label }
            showSequenceCard(
                title = service.getString(R.string.sequence_confirm_run_title),
                text = service.getString(
                    R.string.sequence_confirm_run_text, sensitive
                ),
                acceptLabel = service.getString(
                    R.string.sequence_confirm_run_accept
                ),
                refuseLabel = service.getString(R.string.recorder_cancel),
                onAccept = { executeSequence(sequence) },
                onRefuse = {
                    logSequence(sequence, VisualLogOutcome.SequenceRefused)
                    toast(service.getString(R.string.sequence_refused))
                }
            )
        } else {
            executeSequence(sequence)
        }
    }

    private fun executeSequence(sequence: RecordedSequence) {
        stopSequence(announce = false)
        runningSequence = sequence
        sequenceStepIndex = 0
        sequenceRetries = 0
        toast(service.getString(R.string.sequence_running))
        handler.postDelayed(sequenceRunnable, 350L)
    }

    fun stopSequence(announce: Boolean = true) {
        handler.removeCallbacks(sequenceRunnable)
        if (runningSequence != null && announce) {
            toast(service.getString(R.string.sequence_stopped))
        }
        runningSequence = null
        sequenceStepIndex = 0
        sequenceRetries = 0
    }

    private fun runNextSequenceStep() {
        val sequence = runningSequence ?: return
        if (EmergencyStop.isStopped(service)) {
            stopSequence(announce = false)
            return
        }
        val step = sequence.steps.getOrNull(sequenceStepIndex)
        if (step == null) {
            runningSequence = null
            logSequence(sequence, VisualLogOutcome.SequenceExecuted)
            toast(service.getString(R.string.sequence_done))
            return
        }
        val rule = VisualRule(
            query = step.label,
            matchMode = com.agupta07505.smartisland.model.VisualMatchMode.Exact,
            packageName = step.packageName
        )
        val match = freshMatch(rule)
        val clicked = match != null && if (step.longClick) {
            longClickNode(match.node)
        } else {
            clickNode(match.node)
        }
        if (!clicked) {
            // Réessais bornés : l'écran peut encore se charger.
            if (sequenceRetries < SEQUENCE_MAX_RETRIES) {
                sequenceRetries++
                handler.postDelayed(sequenceRunnable, SEQUENCE_RETRY_MS)
                return
            }
            runningSequence = null
            logSequence(sequence, VisualLogOutcome.SequenceFailed, step.label)
            toast(service.getString(R.string.sequence_failed, step.label))
            return
        }
        sequenceRetries = 0
        sequenceStepIndex++
        val next = sequence.steps.getOrNull(sequenceStepIndex)
        val delay = next?.delayBeforeMs?.coerceIn(250L, RecordedStep.MAX_DELAY_MS)
            ?: 250L
        handler.postDelayed(sequenceRunnable, delay)
    }

    private fun longClickNode(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops <= MAX_CLICK_PARENT_HOPS) {
            val target = current
            if (target.isEnabled && target.isLongClickable) {
                val done = runCatching {
                    target.performAction(
                        AccessibilityNodeInfo.ACTION_LONG_CLICK
                    )
                }.getOrDefault(false)
                if (done) return true
            }
            current = runCatching { target.parent }.getOrNull()
            hops++
        }
        return false
    }

    private fun logSequence(
        sequence: RecordedSequence,
        outcome: VisualLogOutcome,
        matchedText: String = ""
    ) {
        VisualAutomationStore.appendLog(
            service,
            VisualLogEntry(
                ruleId = sequence.id,
                ruleName = sequence.name,
                packageName = sequence.steps.firstOrNull()?.packageName.orEmpty(),
                matchedText = matchedText.take(MAX_MATCHED_CHARS),
                actionLabel = service.getString(
                    R.string.gesture_action_run_sequence
                ),
                outcome = outcome
            )
        )
    }

    /** Carte bornée partagée sauvegarde/rejeu, jamais plein écran. */
    private fun showSequenceCard(
        title: String,
        text: String,
        acceptLabel: String,
        refuseLabel: String,
        onAccept: () -> Unit,
        onRefuse: () -> Unit
    ) {
        dismissSequenceCard()
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager ?: return
        val density = service.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val screenWidth = service.resources.displayMetrics.widthPixels
        val width = minOf(dp(340), (screenWidth * 0.88f).toInt())
        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.rgb(24, 24, 28))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
        }
        card.addView(TextView(service).apply {
            this.text = title
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        })
        card.addView(TextView(service).apply {
            this.text = text
            setTextColor(Color.rgb(210, 210, 216))
            textSize = 14f
            setPadding(0, dp(6), 0, dp(10))
        })
        val buttons = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        buttons.addView(compactButton(refuseLabel, primary = false) {
            dismissSequenceCard()
            onRefuse()
        })
        buttons.addView(compactButton(acceptLabel, primary = true) {
            dismissSequenceCard()
            onAccept()
        })
        card.addView(buttons)
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        runCatching { windowManager.addView(card, params) }
            .onSuccess {
                sequenceCardView = card
                handler.removeCallbacks(sequenceCardTimeout)
                handler.postDelayed(sequenceCardTimeout, CONFIRM_TIMEOUT_MS * 3)
            }
            .onFailure {
                // Sans confirmation visible, rien ne se garde ni
                // ne s'exécute en silence.
                pendingSequence = null
            }
    }

    private fun dismissSequenceCard() {
        handler.removeCallbacks(sequenceCardTimeout)
        val view = sequenceCardView ?: return
        sequenceCardView = null
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager
        if (view.parent != null) {
            runCatching { windowManager?.removeView(view) }
        }
    }

    // --- Confirmation bornée, jamais plein écran, jamais focale ---

    private fun showConfirmation(match: Match) {
        val rule = match.rule
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager ?: return
        val density = service.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val screenWidth = service.resources.displayMetrics.widthPixels
        val width = minOf(dp(340), (screenWidth * 0.88f).toInt())

        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.rgb(24, 24, 28))
                setStroke(dp(1), Color.argb(90, 255, 255, 255))
            }
        }
        card.addView(TextView(service).apply {
            text = service.getString(R.string.visual_confirm_title)
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        })
        card.addView(TextView(service).apply {
            text = service.getString(
                R.string.visual_confirm_text,
                rule.name.ifBlank { rule.query },
                match.matchedText,
                actionLabel(rule)
            )
            setTextColor(Color.rgb(210, 210, 216))
            textSize = 14f
            setPadding(0, dp(6), 0, dp(10))
        })
        val buttons = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        buttons.addView(compactButton(
            service.getString(R.string.visual_confirm_refuse), primary = false
        ) {
            dismissConfirmation(logOutcome = null)
            log(match, VisualLogOutcome.Refused)
        })
        buttons.addView(compactButton(
            service.getString(R.string.visual_confirm_accept), primary = true
        ) {
            dismissConfirmation(logOutcome = null)
            // Re-scan frais : le nœud d'origine peut être périmé,
            // et l'élément a pu disparaître entre-temps.
            val fresh = freshMatch(rule)
            if (fresh != null) {
                execute(fresh, VisualLogOutcome.Confirmed)
            } else {
                log(match, VisualLogOutcome.ClickFailed)
                toast(service.getString(R.string.visual_click_failed))
            }
        })
        card.addView(buttons)

        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        runCatching { windowManager.addView(card, params) }
            .onSuccess {
                confirmView = card
                confirmRuleId = rule.id
                handler.removeCallbacks(confirmTimeout)
                handler.postDelayed(confirmTimeout, CONFIRM_TIMEOUT_MS)
            }
            .onFailure {
                // Sans carte, pas d'exécution silencieuse du sensible.
                log(match, VisualLogOutcome.ConfirmationExpired)
            }
    }

    private fun freshMatch(rule: VisualRule): Match? {
        val root = runCatching { service.rootInActiveWindow }.getOrNull()
            ?: return null
        val rootPackage = root.packageName?.toString().orEmpty()
        if (rootPackage.isEmpty() || rootPackage == service.packageName) return null
        if (rule.packageName.isNotBlank() && rule.packageName != rootPackage) {
            return null
        }
        return findMatches(root, rootPackage, listOf(rule)).firstOrNull()
    }

    private fun expireConfirmation() {
        val ruleId = confirmRuleId
        dismissConfirmation(logOutcome = null)
        if (ruleId != null) {
            val rule = settings.rules.firstOrNull { it.id == ruleId }
            if (rule != null) {
                VisualAutomationStore.appendLog(
                    service,
                    VisualLogEntry(
                        ruleId = rule.id,
                        ruleName = rule.name.ifBlank { rule.query },
                        packageName = rule.packageName,
                        matchedText = rule.query,
                        actionLabel = actionLabel(rule),
                        outcome = VisualLogOutcome.ConfirmationExpired
                    )
                )
            }
        }
    }

    private fun dismissConfirmation(logOutcome: VisualLogOutcome?) {
        handler.removeCallbacks(confirmTimeout)
        val view = confirmView ?: return
        confirmView = null
        confirmRuleId = null
        val windowManager = service.getSystemService(
            Context.WINDOW_SERVICE
        ) as? WindowManager
        if (view.parent != null) {
            runCatching { windowManager?.removeView(view) }
        }
    }

    private fun expireTestIfNeeded() {
        val armedAt = testArmedAtMs
        if (testRuleId != null &&
            SystemClock.elapsedRealtime() - armedAt > TEST_TIMEOUT_MS
        ) {
            testRuleId = null
            toast(service.getString(R.string.visual_test_timeout))
        }
    }

    private fun actionLabel(rule: VisualRule): String =
        when (rule.actionKind) {
            VisualActionKind.ClickElement ->
                service.getString(R.string.visual_action_click)
            VisualActionKind.Catalog ->
                rule.choice.label.ifBlank { rule.choice.action.name }
        }

    private fun log(match: Match, outcome: VisualLogOutcome) {
        VisualAutomationStore.appendLog(
            service,
            VisualLogEntry(
                ruleId = match.rule.id,
                ruleName = match.rule.name.ifBlank { match.rule.query },
                packageName = match.packageName,
                matchedText = match.matchedText,
                actionLabel = actionLabel(match.rule),
                outcome = outcome
            )
        )
    }

    private fun toast(message: String) {
        OcelysMessage.show(service, message, long = false)
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        // 1.8.0 : coalescence 700 -> 1500 ms, les rafales de contenu
        // (scroll, animations) ne scannent plus qu'au plus 40 fois/min.
        const val SCAN_MIN_INTERVAL_MS = 1_500L
        const val GLOBAL_MIN_INTERVAL_MS = 1_500L
        const val CONFIRM_TIMEOUT_MS = 20_000L
        const val TEST_TIMEOUT_MS = 120_000L
        const val HOUR_MS = 3_600_000L
        const val MAX_NODES = 600
        const val MAX_DEPTH = 40
        const val MAX_MATCHED_CHARS = 200
        const val MAX_CLICK_PARENT_HOPS = 6
        const val RECORDING_MAX_MS = 5 * 60_000L
        const val SEQUENCE_MAX_RETRIES = 6
        const val SEQUENCE_RETRY_MS = 500L
    }
}

const val ACTION_VISUAL_TEST = "dev.miai.orbittouch.VISUAL_TEST"
const val ACTION_RECORD_SEQUENCE = "dev.miai.orbittouch.RECORD_SEQUENCE"
const val ACTION_RUN_SEQUENCE = "dev.miai.orbittouch.RUN_SEQUENCE"
const val EXTRA_SEQUENCE_ID = "sequenceId"
const val EXTRA_VISUAL_RULE_ID = "ruleId"

/** Arme le test d'une règle : le service signale l'élément vu, sans agir. */
fun sendVisualRuleTest(context: Context, ruleId: String) {
    context.sendBroadcast(
        Intent(ACTION_VISUAL_TEST)
            .setPackage(context.packageName)
            .putExtra(EXTRA_VISUAL_RULE_ID, ruleId)
    )
}

/** Démarre un enregistrement depuis l'écran Automatisation visuelle. */
fun sendRecordSequence(context: Context) {
    context.sendBroadcast(
        Intent(ACTION_RECORD_SEQUENCE).setPackage(context.packageName)
    )
}

/** Rejoue une séquence depuis l'écran Automatisation visuelle. */
fun sendRunSequence(context: Context, sequenceId: String) {
    context.sendBroadcast(
        Intent(ACTION_RUN_SEQUENCE)
            .setPackage(context.packageName)
            .putExtra(EXTRA_SEQUENCE_ID, sequenceId)
    )
}
