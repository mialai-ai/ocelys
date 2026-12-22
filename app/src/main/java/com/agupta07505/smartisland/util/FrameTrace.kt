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
 * Écritures d'état Compose échantillonnées (BUG-020, 1.11.51) :
 * la 1.11.50 comptait par instance avec un plafond de 96 clés ;
 * « autres instances » (20 274 écritures) était le débordement,
 * et son écrivain échantillonné (dernier échantillon écrasé)
 * ne nommait rien. Ici : agrégation par étiquette lisible ou
 * par type, nombre d'instances distinctes (borné, dit « ≥ » au
 * plafond) et écrivains échantillonnés comptés (1 pile sur 16
 * écritures), pour nommer le vrai écrivain même si les
 * instances tournent. Borné, diagnostic activé seulement.
 */
internal class StateWriteTrace(
    private val maxKeys: Int = 64,
    private val maxInstances: Int = 16384,
    private val maxCallers: Int = 32
) {
    internal class Entry(
        var writes: Long = 0,
        val instances: MutableSet<Int> = HashSet(),
        var instancesCapped: Boolean = false,
        val callers: MutableMap<String, Long> = HashMap(),
        var otherCallerSamples: Long = 0
    )

    private val entries = LinkedHashMap<String, Entry>()
    private var totalWrites: Long = 0

    @Synchronized
    fun reset() {
        entries.clear()
        totalWrites = 0
    }

    /** Retourne vrai si cet appel doit échantillonner la pile. */
    @Synchronized
    fun onWrite(key: String, identity: Int): Boolean {
        totalWrites++
        val entry = entries[key] ?: if (entries.size < maxKeys) {
            Entry().also { entries[key] = it }
        } else {
            entries.getOrPut("autres types") { Entry() }
        }
        entry.writes++
        if (entry.instances.size < maxInstances) {
            entry.instances.add(identity)
        } else if (identity !in entry.instances) {
            entry.instancesCapped = true
        }
        return entry.writes == 1L || entry.writes % 16L == 0L
    }

    @Synchronized
    fun recordCaller(key: String, caller: String) {
        if (caller.isBlank()) return
        val entry = entries[key] ?: entries["autres types"] ?: return
        val known = entry.callers[caller]
        if (known != null) entry.callers[caller] = known + 1
        else if (entry.callers.size < maxCallers) entry.callers[caller] = 1
        else entry.otherCallerSamples++
    }

    @Synchronized
    fun snapshot(): Pair<Long, List<Pair<String, Entry>>> =
        totalWrites to entries.entries
            .sortedByDescending { it.value.writes }
            .map { (key, e) ->
                key to Entry(
                    e.writes, HashSet(e.instances), e.instancesCapped,
                    HashMap(e.callers), e.otherCallerSamples
                )
            }
}
