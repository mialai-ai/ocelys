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
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.VisualAutomationStore
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.VisualActionKind
import com.agupta07505.smartisland.model.VisualAutomationPolicy
import com.agupta07505.smartisland.model.VisualAutomationSettings
import com.agupta07505.smartisland.model.VisualLogEntry
import com.agupta07505.smartisland.model.VisualLogOutcome
import com.agupta07505.smartisland.model.VisualRule

class VisualAutomationEngine(
    private val service: AccessibilityService,
    /** Exécute une action du catalogue mutualisé (exécuteur existant). */
    private val executeCatalog: (GestureActionChoice) -> Unit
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
        settings = updated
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
    }

    fun armTest(ruleId: String) {
        testRuleId = ruleId
        testArmedAtMs = SystemClock.elapsedRealtime()
        toast(service.getString(R.string.visual_test_armed))
    }

    fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val type = event?.eventType ?: return
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) return
        val eventPackage = event.packageName?.toString().orEmpty()
        // Anti-boucle : nos propres fenêtres (île, panneaux, carte de
        // confirmation) ne déclenchent jamais de scan.
        if (eventPackage.isEmpty() || eventPackage == service.packageName) return
        if (!isArmed()) return
        if (EmergencyStop.isStopped(service)) return
        scheduleScan()
    }

    fun isArmedNow(): Boolean = isArmed()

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
        if (!isArmed() || EmergencyStop.isStopped(service)) return
        expireTestIfNeeded()
        val root = runCatching { service.rootInActiveWindow }.getOrNull() ?: return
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
        buttons.addView(Button(service).apply {
            text = service.getString(R.string.visual_confirm_refuse)
            setOnClickListener {
                dismissConfirmation(logOutcome = null)
                log(match, VisualLogOutcome.Refused)
            }
        })
        buttons.addView(Button(service).apply {
            text = service.getString(R.string.visual_confirm_accept)
            setOnClickListener {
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
        Toast.makeText(service, message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val SYSTEM_UI = "com.android.systemui"
        const val SCAN_MIN_INTERVAL_MS = 700L
        const val GLOBAL_MIN_INTERVAL_MS = 1_500L
        const val CONFIRM_TIMEOUT_MS = 20_000L
        const val TEST_TIMEOUT_MS = 120_000L
        const val HOUR_MS = 3_600_000L
        const val MAX_NODES = 600
        const val MAX_DEPTH = 40
        const val MAX_MATCHED_CHARS = 200
        const val MAX_CLICK_PARENT_HOPS = 6
    }
}

const val ACTION_VISUAL_TEST = "dev.miai.orbittouch.VISUAL_TEST"
const val EXTRA_VISUAL_RULE_ID = "ruleId"

/** Arme le test d'une règle : le service signale l'élément vu, sans agir. */
fun sendVisualRuleTest(context: Context, ruleId: String) {
    context.sendBroadcast(
        Intent(ACTION_VISUAL_TEST)
            .setPackage(context.packageName)
            .putExtra(EXTRA_VISUAL_RULE_ID, ruleId)
    )
}
