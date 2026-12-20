/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import android.os.Debug
import android.os.Process
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

/** Formatage pur du rapport (testable sans Android). */
object BatteryReportFormat {
    fun duration(seconds: Long): String {
        val s = seconds.coerceAtLeast(0L)
        val h = s / 3600; val m = (s % 3600) / 60; val r = s % 60
        return when {
            h > 0 -> "${h} h ${m} min ${r} s"
            m > 0 -> "${m} min ${r} s"
            else -> "${r} s"
        }
    }
    fun perMinute(count: Long, elapsedSeconds: Long): String =
        if (elapsedSeconds <= 0L) "—/min"
        else String.format(Locale.FRANCE, "%.1f/min", count * 60.0 / elapsedSeconds)
    fun percent(part: Double, total: Double): String =
        if (total <= 0.0) "—" else String.format(Locale.FRANCE, "%.1f %%", part * 100.0 / total)
    fun line(label: String, count: Long, elapsedSeconds: Long): String =
        "- $label : $count (${perMinute(count, elapsedSeconds)})"
}

/**
 * BUG-020 (consommation batterie élevée) : diagnostic local,
 * désactivé par défaut. Coupé, chaque point de mesure ne coûte
 * qu'une lecture de booléen volatil ; aucun minuteur, aucun
 * réseau, aucune écriture disque, aucune boucle d'images.
 * Activé depuis les options développeur, il compte les réveils
 * réels et le temps CPU du processus pour prouver avant/après
 * sur l'appareil. Jamais de titre, texte ou clé de notification ;
 * seuls les noms de paquets des posts sont comptés (32 max),
 * et le rapport le dit. Mémoire seulement, perdu au redémarrage.
 */
object BatteryDiagnostics {

    @Volatile
    var enabled: Boolean = false

    private val accessibilityEvents = AtomicLong(0)
    // état/fenêtres/contenu/clic/clic long/autre × propre/autre
    private val a11yOwn = Array(6) { AtomicLong(0) }
    private val a11yOther = Array(6) { AtomicLong(0) }
    private val a11yScreenOff = AtomicLong(0)
    private val windowListReads = AtomicLong(0)
    private val rootReads = AtomicLong(0)
    private val shadeReads = AtomicLong(0)
    private val rankingReads = AtomicLong(0)
    private val fullscreenReads = AtomicLong(0)
    private val transferSamples = AtomicLong(0)
    private val hotspotPolls = AtomicLong(0)
    private val gestureRefreshes = AtomicLong(0)
    private val notificationPosts = AtomicLong(0)
    private val notificationRemovals = AtomicLong(0)
    private val notificationReposts = AtomicLong(0)
    private val notificationCoalesced = AtomicLong(0)
    private val shadeCancels = AtomicLong(0)
    private val shadeRetries = AtomicLong(0)
    private val islandRecompositions = AtomicLong(0)
    private val islandDraws = AtomicLong(0)
    private val settingsRecompositions = AtomicLong(0)
    private val panelBuilds = AtomicLong(0)
    private val widgetBeats = AtomicLong(0)
    private val widgetRotations = AtomicLong(0)
    private val widgetDataSamples = AtomicLong(0)
    private val statsTicks = AtomicLong(0)
    private val gestureRebuilds = AtomicLong(0)
    private val settingsEmissions = AtomicLong(0)
    private val settingsParses = AtomicLong(0)
    private val monitorWakeups = AtomicLong(0)
    private val automationScans = AtomicLong(0)
    private val automationNodes = AtomicLong(0)
    private val feedbackFrames = AtomicLong(0)
    private val windowLayoutApplies = AtomicLong(0)

    private val topPackages = HashMap<String, Long>()

    @Volatile private var startedAtMs: Long = 0L
    @Volatile private var startedElapsedMs: Long = 0L
    @Volatile private var cpuBaselineMs: Long = -1L
    @Volatile private var mainCpuBaselineNs: Long = -1L
    @Volatile private var mainCpuThreadId: Long = -1L

    fun updateEnabled(value: Boolean) {
        if (value && !enabled) reset()
        enabled = value
    }

    fun reset() {
        listOf(accessibilityEvents, a11yScreenOff, windowListReads, rootReads,
            shadeReads, rankingReads, fullscreenReads, transferSamples, hotspotPolls,
            gestureRefreshes, notificationPosts, notificationRemovals,
            notificationReposts, notificationCoalesced, shadeCancels, shadeRetries,
            islandRecompositions, islandDraws, settingsRecompositions, panelBuilds,
            widgetBeats, widgetRotations, widgetDataSamples, statsTicks, gestureRebuilds,
            settingsEmissions, settingsParses, monitorWakeups, automationScans,
            automationNodes, feedbackFrames, windowLayoutApplies
        ).forEach { it.set(0) }
        a11yOwn.forEach { it.set(0) }
        a11yOther.forEach { it.set(0) }
        synchronized(topPackages) { topPackages.clear() }
        startedAtMs = System.currentTimeMillis()
        startedElapsedMs = SystemClock.elapsedRealtime()
        cpuBaselineMs = Process.getElapsedCpuTime()
        // Même fil à la lecture qu'à la base, sinon indisponible.
        mainCpuThreadId = Thread.currentThread().id
        mainCpuBaselineNs = Debug.threadCpuTimeNanos()
    }

    fun onAccessibilityEvent() { if (enabled) accessibilityEvents.incrementAndGet() }

    fun onAccessibilityEvent(eventType: Int, ownPackage: Boolean, screenOn: Boolean) {
        if (!enabled) return
        accessibilityEvents.incrementAndGet()
        if (!screenOn) a11yScreenOff.incrementAndGet()
        val index = when (eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> 0
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> 1
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> 2
            AccessibilityEvent.TYPE_VIEW_CLICKED -> 3
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> 4
            else -> 5
        }
        (if (ownPackage) a11yOwn else a11yOther)[index].incrementAndGet()
    }

    fun onWindowListRead() { if (enabled) windowListReads.incrementAndGet() }
    fun onRootRead() { if (enabled) rootReads.incrementAndGet() }
    fun onShadeRead() { if (enabled) shadeReads.incrementAndGet() }
    fun onRankingRead() { if (enabled) rankingReads.incrementAndGet() }
    fun onFullscreenRead() { if (enabled) fullscreenReads.incrementAndGet() }
    fun onTransferSample() { if (enabled) transferSamples.incrementAndGet() }
    fun onHotspotPoll() { if (enabled) hotspotPolls.incrementAndGet() }
    fun onGestureRefresh() { if (enabled) gestureRefreshes.incrementAndGet() }

    fun onNotificationPost(packageName: String? = null, repost: Boolean = false) {
        if (!enabled) return
        notificationPosts.incrementAndGet()
        if (repost) notificationReposts.incrementAndGet()
        if (!packageName.isNullOrBlank()) synchronized(topPackages) {
            val key = when {
                topPackages.containsKey(packageName) -> packageName
                topPackages.size < MAX_TOP_PACKAGES -> packageName
                else -> OTHER_PACKAGE
            }
            topPackages[key] = (topPackages[key] ?: 0L) + 1L
        }
    }

    fun onNotificationRemoval() { if (enabled) notificationRemovals.incrementAndGet() }
    fun onNotificationCoalesced() { if (enabled) notificationCoalesced.incrementAndGet() }
    fun onShadeCancel() { if (enabled) shadeCancels.incrementAndGet() }
    fun onShadeRetry() { if (enabled) shadeRetries.incrementAndGet() }
    fun onIslandRecomposition() { if (enabled) islandRecompositions.incrementAndGet() }
    /** Phase dessin seulement : incrément, aucune lecture d'état. */
    fun onIslandDraw() { if (enabled) islandDraws.incrementAndGet() }
    fun onSettingsRecomposition() { if (enabled) settingsRecompositions.incrementAndGet() }
    fun onPanelBuild() { if (enabled) panelBuilds.incrementAndGet() }
    fun onWidgetBeat() { if (enabled) widgetBeats.incrementAndGet() }
    fun onWidgetRotation() { if (enabled) widgetRotations.incrementAndGet() }
    fun onWidgetDataSample() { if (enabled) widgetDataSamples.incrementAndGet() }
    fun onStatsTick() { if (enabled) statsTicks.incrementAndGet() }
    fun onGestureRebuild() { if (enabled) gestureRebuilds.incrementAndGet() }
    fun onSettingsEmission() { if (enabled) settingsEmissions.incrementAndGet() }
    fun onSettingsParse() { if (enabled) settingsParses.incrementAndGet() }
    fun onMonitorWakeup() { if (enabled) monitorWakeups.incrementAndGet() }
    fun onAutomationScan() { if (enabled) automationScans.incrementAndGet() }
    fun onAutomationNodes(nodes: Int) {
        if (enabled && nodes > 0) automationNodes.addAndGet(nodes.toLong())
    }
    fun onFeedbackFrame() { if (enabled) feedbackFrames.incrementAndGet() }
    fun onWindowLayoutApply() { if (enabled) windowLayoutApplies.incrementAndGet() }

    fun elapsedSeconds(): Long =
        if (startedElapsedMs <= 0L) 0L
        else ((SystemClock.elapsedRealtime() - startedElapsedMs) / 1000L).coerceAtLeast(0L)

    /** Libellé français et valeur, dans l'ordre d'affichage. */
    fun snapshot(): List<Pair<String, Long>> = listOf(
        "Événements d'accessibilité reçus" to accessibilityEvents.get(),
        "Notifications reçues (posts)" to notificationPosts.get(),
        "Reposts même clé" to notificationReposts.get(),
        "Posts fusionnés (coalescence)" to notificationCoalesced.get(),
        "Retraits de notifications" to notificationRemovals.get(),
        "Annulations du volet" to shadeCancels.get(),
        "Nouveaux essais d'annulation du volet" to shadeRetries.get(),
        "Dessins de l'île" to islandDraws.get(),
        "Recompositions de l'île" to islandRecompositions.get(),
        "Recompositions des réglages" to settingsRecompositions.get(),
        "Constructions de panneaux" to panelBuilds.get(),
        "Battements widgets au repos" to widgetBeats.get(),
        "Rotations widgets au repos" to widgetRotations.get(),
        "Échantillons données widgets" to widgetDataSamples.get(),
        "Ticks bande de statistiques" to statsTicks.get(),
        "Reconstructions zones de gestes (après signature)" to gestureRebuilds.get(),
        "Lectures IPC fenêtres" to windowListReads.get(),
        "Lectures IPC racine" to rootReads.get(),
        "Lectures IPC volet" to shadeReads.get(),
        "Lectures IPC classement (ranking)" to rankingReads.get(),
        "Lectures plein écran (barre de statut)" to fullscreenReads.get(),
        "Échantillons de vitesse réseau" to transferSamples.get(),
        "Sondages point d'accès" to hotspotPolls.get(),
        "Reconstructions gestes/éléments" to gestureRefreshes.get(),
        "Émissions de réglages relues" to settingsEmissions.get(),
        "Analyses complètes des réglages" to settingsParses.get(),
        "Réveils des moniteurs" to monitorWakeups.get(),
        "Scans d'automatisation visuelle" to automationScans.get(),
        "Nœuds d'automatisation visités" to automationNodes.get(),
        "Images de retour visuel des gestes" to feedbackFrames.get(),
        "Applications de la disposition de fenêtre de l'île" to windowLayoutApplies.get()
    )

    /** Rapport texte français copiable/partageable/exportable. */
    fun report(versionName: String): String {
        val elapsed = elapsedSeconds()
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.FRANCE)
        val start = if (startedAtMs > 0L) fmt.format(Date(startedAtMs)) else "inconnu"
        val end = fmt.format(Date(System.currentTimeMillis()))
        val cpuNow = Process.getElapsedCpuTime()
        val cpuDeltaMs = if (cpuBaselineMs >= 0L && cpuNow >= cpuBaselineMs)
            cpuNow - cpuBaselineMs else -1L
        val mainNowNs = Debug.threadCpuTimeNanos()
        val mainDeltaMs = if (mainCpuBaselineNs >= 0L && mainNowNs >= mainCpuBaselineNs &&
            Thread.currentThread().id == mainCpuThreadId)
            (mainNowNs - mainCpuBaselineNs) / 1_000_000L else -1L
        val labels = listOf("état de fenêtre", "fenêtres", "contenu", "clic", "clic long", "autre")
        return buildString {
            appendLine("Rapport diagnostic batterie Ocelys")
            appendLine("Version : $versionName")
            appendLine("Fenêtre : $start → $end (${BatteryReportFormat.duration(elapsed)})")
            if (cpuDeltaMs >= 0L) {
                val core = BatteryReportFormat.percent(
                    cpuDeltaMs.toDouble(), (elapsed * 1000L).toDouble())
                appendLine("CPU processus : ${BatteryReportFormat.duration(cpuDeltaMs / 1000L)} " +
                    "($core d'un cœur en moyenne)")
                if (mainDeltaMs >= 0L) {
                    val share = BatteryReportFormat.percent(
                        mainDeltaMs.toDouble(), cpuDeltaMs.toDouble())
                    appendLine("CPU fil principal : ${BatteryReportFormat.duration(mainDeltaMs / 1000L)} " +
                        "($share du CPU du processus, reste " +
                        "${BatteryReportFormat.duration((cpuDeltaMs - mainDeltaMs).coerceAtLeast(0L) / 1000L)})")
                } else {
                    appendLine("CPU fil principal : indisponible sur cet appareil ou fil différent")
                }
            } else {
                appendLine("CPU processus : indisponible")
            }
            appendLine()
            appendLine("Compteurs (total et par minute) :")
            snapshot().forEach { (label, value) ->
                appendLine(BatteryReportFormat.line(label, value, elapsed))
            }
            appendLine()
            appendLine("Événements d'accessibilité par type (propre paquet / autre) :")
            labels.forEachIndexed { i, label ->
                appendLine(BatteryReportFormat.line(
                    "$label (propre)", a11yOwn[i].get(), elapsed))
                appendLine(BatteryReportFormat.line(
                    "$label (autre)", a11yOther[i].get(), elapsed))
            }
            appendLine(BatteryReportFormat.line(
                "événements écran éteint", a11yScreenOff.get(), elapsed))
            appendLine()
            appendLine("Attention : les paquets ci-dessous sont les applications " +
                "qui ont posté des notifications pendant la fenêtre (noms de " +
                "paquets seulement, jamais titre, texte ni clé).")
            val tops = synchronized(topPackages) {
                topPackages.entries.sortedByDescending { it.value }.take(10)
            }
            if (tops.isEmpty()) appendLine("- aucun post compté")
            tops.forEach { (pkg, count) ->
                appendLine(BatteryReportFormat.line(pkg, count, elapsed))
            }
        }.trimEnd()
    }

    private const val MAX_TOP_PACKAGES = 32
    private const val OTHER_PACKAGE = "(autres paquets)"
}
