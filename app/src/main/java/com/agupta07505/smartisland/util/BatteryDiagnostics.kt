/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import java.util.concurrent.atomic.AtomicLong

/**
 * BUG-020 (batterie, 2026-12-19) : compteurs locaux de diagnostic,
 * désactivés par défaut. Quand ils sont éteints, chaque point de
 * mesure ne coûte qu'une lecture de booléen volatil ; aucun minuteur,
 * aucun réseau, aucune écriture disque. Quand Miai les active depuis
 * les options développeur, ils comptent les réveils réels du socle
 * (événements d'accessibilité, lectures de la liste des fenêtres,
 * sondages) pour mesurer avant/après sur l'appareil au lieu de
 * deviner. Compteurs en mémoire seulement : effaçables, perdus au
 * redémarrage du processus, jamais exportés automatiquement.
 */
object BatteryDiagnostics {

    @Volatile
    var enabled: Boolean = false

    private val accessibilityEvents = AtomicLong(0)
    private val windowListReads = AtomicLong(0)
    private val fullscreenReads = AtomicLong(0)
    private val transferSamples = AtomicLong(0)
    private val hotspotPolls = AtomicLong(0)
    private val gestureRefreshes = AtomicLong(0)
    private val notificationPosts = AtomicLong(0)
    private val islandRecompositions = AtomicLong(0)
    private val settingsEmissions = AtomicLong(0)
    // 1.8.0 (refonte batterie de fond) : parses réels des réglages,
    // réveils des moniteurs, scans d'automatisation et frames de
    // retour gestes, pour le retest comparatif même protocole.
    private val settingsParses = AtomicLong(0)
    private val monitorWakeups = AtomicLong(0)
    private val automationScans = AtomicLong(0)
    private val feedbackFrames = AtomicLong(0)
    private val windowLayoutApplies = AtomicLong(0)

    @Volatile
    private var startedAtMs: Long = 0L

    fun updateEnabled(value: Boolean) {
        if (value && !enabled) {
            reset()
            startedAtMs = System.currentTimeMillis()
        }
        enabled = value
    }

    fun reset() {
        accessibilityEvents.set(0)
        windowListReads.set(0)
        fullscreenReads.set(0)
        transferSamples.set(0)
        hotspotPolls.set(0)
        gestureRefreshes.set(0)
        notificationPosts.set(0)
        islandRecompositions.set(0)
        settingsEmissions.set(0)
        settingsParses.set(0)
        monitorWakeups.set(0)
        automationScans.set(0)
        feedbackFrames.set(0)
        windowLayoutApplies.set(0)
        startedAtMs = System.currentTimeMillis()
    }

    fun onAccessibilityEvent() {
        if (enabled) accessibilityEvents.incrementAndGet()
    }

    fun onWindowListRead() {
        if (enabled) windowListReads.incrementAndGet()
    }

    fun onFullscreenRead() {
        if (enabled) fullscreenReads.incrementAndGet()
    }

    fun onTransferSample() {
        if (enabled) transferSamples.incrementAndGet()
    }

    fun onHotspotPoll() {
        if (enabled) hotspotPolls.incrementAndGet()
    }

    fun onGestureRefresh() {
        if (enabled) gestureRefreshes.incrementAndGet()
    }

    fun onNotificationPost() {
        if (enabled) notificationPosts.incrementAndGet()
    }

    fun onIslandRecomposition() {
        if (enabled) islandRecompositions.incrementAndGet()
    }

    fun onSettingsEmission() {
        if (enabled) settingsEmissions.incrementAndGet()
    }

    fun onSettingsParse() {
        if (enabled) settingsParses.incrementAndGet()
    }

    fun onMonitorWakeup() {
        if (enabled) monitorWakeups.incrementAndGet()
    }

    fun onAutomationScan() {
        if (enabled) automationScans.incrementAndGet()
    }

    fun onFeedbackFrame() {
        if (enabled) feedbackFrames.incrementAndGet()
    }

    fun onWindowLayoutApply() {
        if (enabled) windowLayoutApplies.incrementAndGet()
    }

    /** Libellé français et valeur, dans l'ordre d'affichage. */
    fun snapshot(): List<Pair<String, Long>> = listOf(
        "Événements d'accessibilité reçus" to accessibilityEvents.get(),
        "Lectures de la liste des fenêtres" to windowListReads.get(),
        "Lectures plein écran (barre de statut)" to fullscreenReads.get(),
        "Échantillons de vitesse réseau" to transferSamples.get(),
        "Sondages point d'accès" to hotspotPolls.get(),
        "Reconstructions gestes/éléments" to gestureRefreshes.get(),
        "Notifications reçues" to notificationPosts.get(),
        "Recompositions de l'île" to islandRecompositions.get(),
        "Émissions de réglages relues" to settingsEmissions.get(),
        "Analyses complètes des réglages" to settingsParses.get(),
        "Réveils des moniteurs (transfert, point d'accès…)" to monitorWakeups.get(),
        "Scans d'automatisation visuelle" to automationScans.get(),
        "Images de retour visuel des gestes" to feedbackFrames.get(),
        "Applications de la disposition de fenêtre de l'île" to windowLayoutApplies.get()
    )

    /** Secondes écoulées depuis l'activation ou la dernière remise à zéro. */
    fun elapsedSeconds(): Long =
        if (startedAtMs <= 0L) 0L
        else ((System.currentTimeMillis() - startedAtMs) / 1000L).coerceAtLeast(0L)
}
