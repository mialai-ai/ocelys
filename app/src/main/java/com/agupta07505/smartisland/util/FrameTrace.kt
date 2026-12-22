/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

/**
 * BUG-020 (consommation batterie élevée), outil de trace demandé
 * par Miai : les compteurs agrégés disent « 58 dessins/s pendant
 * 20 min », pas QUAND la boucle s'arme ni quel événement la
 * précède. Cette trace garde, diagnostic activé seulement, un
 * seau par seconde (anneau borné de 30 min) : dessins île,
 * exécutions coque / boîte valeur / bulle secondaire / taille
 * animée, changements de largeur layout, notifications et
 * écritures d'état Compose échantillonnées. Le rapport en tire
 * la timeline par minute, la première transition soutenue vers
 * la boucle pleine et les secondes qui la précèdent, pour
 * corréler déclencheur (notification, musique, fusion) et
 * réarmement. Aucun réseau, rien de conservé diagnostic coupé.
 */
internal class FrameTrace(private val maxBuckets: Int = 1800) {

    internal class Bucket(val startElapsedMs: Long) {
        var islandDraws: Long = 0
        var shellExec: Long = 0
        var valueDraw: Long = 0
        var secondaryExec: Long = 0
        var animatedSizeExec: Long = 0
        var widthChanges: Long = 0
        var notifications: Long = 0
        var stateWrites: Long = 0
    }

    private val buckets = ArrayDeque<Bucket>()
    private var current: Bucket? = null

    @Synchronized
    fun reset() {
        buckets.clear()
        current = null
    }

    @Synchronized
    private fun bucketAt(elapsedMs: Long): Bucket {
        val start = elapsedMs - (elapsedMs % 1000L)
        val cur = current
        if (cur != null && cur.startElapsedMs == start) return cur
        val created = Bucket(start)
        buckets.addLast(created)
        while (buckets.size > maxBuckets) buckets.removeFirst()
        current = created
        return created
    }

    @Synchronized
    fun onIslandDraw(elapsedMs: Long) { bucketAt(elapsedMs).islandDraws++ }

    @Synchronized
    fun onShellExec(elapsedMs: Long) { bucketAt(elapsedMs).shellExec++ }

    @Synchronized
    fun onValueDraw(elapsedMs: Long) { bucketAt(elapsedMs).valueDraw++ }

    @Synchronized
    fun onSecondaryExec(elapsedMs: Long) { bucketAt(elapsedMs).secondaryExec++ }

    @Synchronized
    fun onAnimatedSizeExec(elapsedMs: Long) { bucketAt(elapsedMs).animatedSizeExec++ }

    @Synchronized
    fun onWidthChange(elapsedMs: Long) { bucketAt(elapsedMs).widthChanges++ }

    @Synchronized
    fun onNotification(elapsedMs: Long) { bucketAt(elapsedMs).notifications++ }

    @Synchronized
    fun onStateWrite(elapsedMs: Long) { bucketAt(elapsedMs).stateWrites++ }

    @Synchronized
    fun snapshot(): List<Bucket> = buckets.toList()

    companion object {
        /**
         * Première seconde où les dessins/s dépassent [threshold]
         * pendant [sustainSeconds] secondes consécutives présentes
         * dans la trace, ou -1. Les secondes absentes (écran
         * éteint, aucun événement) cassent la série.
         */
        fun firstSustainedLoopSecond(
            buckets: List<Bucket>,
            threshold: Long = 30L,
            sustainSeconds: Int = 5
        ): Long {
            var run = 0
            var runStart = -1L
            var prevStart = Long.MIN_VALUE
            for (bucket in buckets) {
                val consecutive = bucket.startElapsedMs == prevStart + 1000L
                if (bucket.islandDraws > threshold && (run == 0 || consecutive)) {
                    if (run == 0) runStart = bucket.startElapsedMs
                    run++
                    if (run >= sustainSeconds) return runStart
                } else {
                    run = if (bucket.islandDraws > threshold) 1 else 0
                    runStart = if (run == 1) bucket.startElapsedMs else -1L
                }
                prevStart = bucket.startElapsedMs
            }
            return -1L
        }
    }
}

/**
 * Écritures d'état Compose échantillonnées, par INSTANCE d'état
 * (BUG-020, 1.11.50) : l'agrégat par classe obfusquée de la
 * 1.11.49 (u03/q03) ne nommait ni l'état ni l'écrivain. La clé
 * est fournie par l'appelant : étiquette lisible si l'état est
 * enregistré, sinon type lisible + classe de valeur + identité.
 * Borné, diagnostic activé seulement.
 */
internal class StateWriteTrace(private val maxKeys: Int = 96) {

    internal class Entry(var writes: Long = 0, var sampledCaller: String = "")

    private val entries = LinkedHashMap<String, Entry>()
    private var totalWrites: Long = 0

    @Synchronized
    fun reset() {
        entries.clear()
        totalWrites = 0
    }

    /** Retourne vrai si cet appel doit échantillonner la pile. */
    @Synchronized
    fun onWrite(key: String): Boolean {
        totalWrites++
        val entry = entries[key] ?: if (entries.size < maxKeys) {
            Entry().also { entries[key] = it }
        } else {
            entries.getOrPut("autres instances") { Entry() }
        }
        entry.writes++
        return entry.sampledCaller.isEmpty() || entry.writes % 500L == 0L
    }

    @Synchronized
    fun recordCaller(key: String, caller: String) {
        val entry = entries[key] ?: entries["autres instances"] ?: return
        if (caller.isNotBlank()) entry.sampledCaller = caller
    }

    @Synchronized
    fun snapshot(): Pair<Long, List<Pair<String, Entry>>> =
        totalWrites to entries.entries
            .sortedByDescending { it.value.writes }
            .map { it.key to Entry(it.value.writes, it.value.sampledCaller) }
}
