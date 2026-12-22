/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

/**
 * BUG-020 (consommation batterie élevée) : horloge commune des
 * tickers en escalier. La grille de 5 ms de la 1.11.35 était
 * inefficace (mesure 1.11.35 : ~48 dessins/s île écran allumé) :
 * des tickers de périodes différentes (50, 55, 60, 80, 100, 125,
 * 200 ms) alignés sur 5 ms restent décalés les uns des autres et
 * leurs échéances ne coïncident presque jamais. Vraie coalescence :
 * chaque pas est quantifié en multiple de 55 ms (le pas du
 * visualiseur, ~18 img/s, cadence visible inchangée) et la première
 * échéance est alignée sur un multiple d'époque de 55 ms. Toutes
 * les échéances tombent alors sur la même grille et fusionnent en
 * une seule invalidation. La phase avance du pas effectif, donc la
 * période visuelle de chaque animation est inchangée ; seul le pas
 * de redessin bouge (50→55, 60→55, 80→110, 100→110, 125→110,
 * 200→220 ms), invisible sur ces animations lentes.
 */
object CoalescedTickerMath {
    const val GRID_MS = 55L

    /**
     * Pas de redessin effectif : multiple de 55 ms le plus proche
     * (minimum 55), avec 80→110 (vent/vitesse : 55 serait trop
     * rapide pour leur période, 110 reste fluide à l'œil).
     * Les longues périodes (battement, alternances) sont quantifiées
     * de même : 1 000→990, 2 500→2 475, 3 000→3 025 ms.
     */
    fun effectiveStepMs(stepMs: Long): Long {
        val step = stepMs.coerceAtLeast(1L)
        if (step == 80L) return 110L
        val multiples = (step + GRID_MS / 2L) / GRID_MS
        return (multiples * GRID_MS).coerceAtLeast(GRID_MS)
    }

    /** Première échéance alignée sur un multiple d'époque de 55 ms. */
    fun firstDueMs(nowMs: Long, stepMs: Long): Long {
        val target = nowMs + effectiveStepMs(stepMs)
        val rem = ((target % GRID_MS) + GRID_MS) % GRID_MS
        return if (rem == 0L) target else target + (GRID_MS - rem)
    }

    /** Échéance alignée pour une période longue déjà quantifiée. */
    fun alignedDueMs(nowMs: Long, periodMs: Long): Long =
        firstDueMs(nowMs, periodMs)

    /**
     * Nombre de pas dus à [nowMs] pour une échéance [dueMs] (≥ 1 si
     * l'échéance est atteinte) : un réveil en retard avance la phase
     * de tous les pas manqués en une seule écriture, sans rafale.
     */
    fun stepsDue(nowMs: Long, dueMs: Long, stepMs: Long): Long {
        val step = effectiveStepMs(stepMs)
        if (nowMs < dueMs) return 0L
        return (nowMs - dueMs) / step + 1L
    }

    /** Échéance suivante après [steps] pas effectifs, sur la grille. */
    fun advanceDueMs(dueMs: Long, stepMs: Long, steps: Long): Long =
        dueMs + effectiveStepMs(stepMs) * steps.coerceAtLeast(1L)
}

/**
 * Animations finies nommées pour le diagnostic (BUG-020) : les
 * ressorts/tweens finis ne tournent pas au repos, mais relancés en
 * boucle par des reposts ils coûtent des frames au vsync. Le registre
 * compte démarrages et relances (même instance redémarrée) par nom
 * borné, transitions seulement, coût nul diagnostic coupé (l'appelant
 * vérifie le booléen avant d'appeler).
 */
enum class FiniteAnimationName(val label: String) {
    Pulse("Pulse (ressort d'arrivée / pic)"),
    Swap("Échange de carte (fondu swap)"),
    Secondary("Bulle secondaire (alpha/échelle/largeur)"),
    Tertiary("Mini-pilule tertiaire (alpha/échelle)"),
    Corner("Pilule de coin (alpha)"),
    SinkPeek("Sink / peek (présence masquage)"),
    Prewarm("Préchauffage carte développée"),
    Beat("Battement widgets au repos"),
    // BUG-020 : transitions finies auparavant non comptées — un
    // AnimatedContent/Crossfade relancé en boucle (alternances,
    // chiffres, glyphes) demande des frames au vsync hors registre.
    // Comptées par les wrappers gatés (snap copie invisible).
    AnimatedContent("AnimatedContent (alternances, chiffres, glyphes)"),
    Crossfade("Crossfade (fondus de faces)")
}

class FiniteAnimationRegistry {
    private class Totals {
        var starts: Long = 0L
        var restarts: Long = 0L
    }

    private val totals = HashMap<FiniteAnimationName, Totals>()
    private val seenTokens = HashSet<Any>()

    companion object {
        const val MAX_TOKENS = 256
    }

    /** Un démarrage de [name] par l'instance [token]. */
    @Synchronized
    fun recordStart(token: Any, name: FiniteAnimationName) {
        val total = totals.getOrPut(name) { Totals() }
        total.starts += 1L
        // Ensemble borné : au-delà du plafond on repart à vide, les
        // relances anciennes deviennent invisibles (dit dans le
        // rapport via le plafond), jamais de croissance sans limite.
        if (seenTokens.size >= MAX_TOKENS && token !in seenTokens) {
            seenTokens.clear()
        }
        if (!seenTokens.add(token)) total.restarts += 1L
    }

    @Synchronized
    fun reset() {
        totals.clear()
        seenTokens.clear()
    }

    data class Row(val name: FiniteAnimationName, val starts: Long, val restarts: Long)

    @Synchronized
    fun snapshot(): List<Row> = FiniteAnimationName.entries.mapNotNull { name ->
        totals[name]?.takeIf { it.starts > 0L }?.let { Row(name, it.starts, it.restarts) }
    }

    /** Persistance bornée : compteurs par nom, jetons non persistés. */
    @Synchronized
    fun counts(): Map<FiniteAnimationName, Pair<Long, Long>> =
        totals.mapValues { it.value.starts to it.value.restarts }

    @Synchronized
    fun restore(counts: Map<FiniteAnimationName, Pair<Long, Long>>) {
        totals.clear()
        seenTokens.clear()
        counts.forEach { (name, pair) ->
            if (pair.first > 0L) totals[name] = Totals().also {
                it.starts = pair.first
                it.restarts = pair.second
            }
        }
    }
}

/**
 * Réconciliation des dessins d'une surface (BUG-020) : l'agrégat doit
 * valoir vivantes + retirées + repris de sauvegarde + débordement du
 * plafond de clés retirées. Le résidu est affiché même à zéro : un
 * écart non expliqué se voit au lieu de se perdre.
 */
data class DrawReconciliation(
    val aggregate: Long,
    val live: Long,
    val retired: Long,
    val restored: Long,
    val overflow: Long
) {
    val explained: Long get() = live + retired + restored + overflow
    val residual: Long get() = aggregate - explained
}

/**
 * Accumulateur pur des segments écran allumé / éteint / inconnu et du
 * CPU ventilé par segment (BUG-020). L'état inconnu couvre le
 * processus mort (redémarrage) et les anciennes sauvegardes sans
 * segments : jamais compté comme allumé ni éteint. Le CPU est
 * échantillonné aux bascules et aux checkpoints ; entre deux
 * échantillons il est attribué au segment courant, ce qui est dit
 * dans le rapport. Aucun minuteur : transitions et checkpoints
 * seulement.
 */
class ScreenSegmentAccumulator {
    var screenOnMs: Long = 0L
        private set
    var screenOffMs: Long = 0L
        private set
    var screenUnknownMs: Long = 0L
        private set
    var cpuOnMs: Long = 0L
        private set
    var cpuOffMs: Long = 0L
        private set
    var cpuUnknownMs: Long = 0L
        private set

    /** État courant : vrai allumé, faux éteint (AOD compris), null inconnu. */
    var currentOn: Boolean? = null
        private set
    private var segmentStartElapsedMs: Long = -1L
    private var segmentStartCpuMs: Long = -1L

    /** Ouvre le segment initial (ou rouvre après restauration). */
    @Synchronized
    fun start(nowElapsedMs: Long, cpuMs: Long, on: Boolean?) {
        currentOn = on
        segmentStartElapsedMs = nowElapsedMs
        segmentStartCpuMs = cpuMs
    }

    /** Ferme le segment courant dans les totaux, sans en ouvrir d'autre. */
    @Synchronized
    fun closeSegment(nowElapsedMs: Long, cpuMs: Long) {
        if (segmentStartElapsedMs < 0L) return
        val duration = (nowElapsedMs - segmentStartElapsedMs).coerceAtLeast(0L)
        val cpu = if (segmentStartCpuMs >= 0L && cpuMs >= segmentStartCpuMs) {
            cpuMs - segmentStartCpuMs
        } else 0L
        when (currentOn) {
            true -> { screenOnMs += duration; cpuOnMs += cpu }
            false -> { screenOffMs += duration; cpuOffMs += cpu }
            null -> { screenUnknownMs += duration; cpuUnknownMs += cpu }
        }
        segmentStartElapsedMs = -1L
        segmentStartCpuMs = -1L
    }

    /** Bascule d'écran : ferme l'ancien segment, ouvre le nouveau. */
    @Synchronized
    fun transition(nowElapsedMs: Long, cpuMs: Long, on: Boolean) {
        if (segmentStartElapsedMs >= 0L && currentOn == on) return
        closeSegment(nowElapsedMs, cpuMs)
        start(nowElapsedMs, cpuMs, on)
    }

    /**
     * Checkpoint (sauvegarde périodique) : ferme puis rouvre le même
     * segment, pour que les totaux persistés soient complets.
     */
    @Synchronized
    fun checkpoint(nowElapsedMs: Long, cpuMs: Long) {
        val on = currentOn
        closeSegment(nowElapsedMs, cpuMs)
        start(nowElapsedMs, cpuMs, on)
    }

    /** Temps inconnu explicite (processus mort, ancienne sauvegarde). */
    @Synchronized
    fun addUnknown(durationMs: Long) {
        if (durationMs > 0L) screenUnknownMs += durationMs
    }

    data class Snapshot(
        val screenOnMs: Long,
        val screenOffMs: Long,
        val screenUnknownMs: Long,
        val cpuOnMs: Long,
        val cpuOffMs: Long,
        val cpuUnknownMs: Long,
        val currentOn: Boolean?
    ) {
        /** CPU % d'un cœur écran allumé, la référence comparable. */
        val cpuPercentCoreScreenOn: Double?
            get() = if (screenOnMs > 0L) cpuOnMs * 100.0 / screenOnMs else null
    }

    /** Totaux segment ouvert inclus, sans le fermer. */
    @Synchronized
    fun snapshot(nowElapsedMs: Long, cpuMs: Long): Snapshot {
        var on = screenOnMs
        var off = screenOffMs
        var unknown = screenUnknownMs
        var cpuOn = cpuOnMs
        var cpuOff = cpuOffMs
        var cpuUnknown = cpuUnknownMs
        if (segmentStartElapsedMs >= 0L) {
            val duration = (nowElapsedMs - segmentStartElapsedMs).coerceAtLeast(0L)
            val cpu = if (segmentStartCpuMs >= 0L && cpuMs >= segmentStartCpuMs) {
                cpuMs - segmentStartCpuMs
            } else 0L
            when (currentOn) {
                true -> { on += duration; cpuOn += cpu }
                false -> { off += duration; cpuOff += cpu }
                null -> { unknown += duration; cpuUnknown += cpu }
            }
        }
        return Snapshot(on, off, unknown, cpuOn, cpuOff, cpuUnknown, currentOn)
    }

    @Synchronized
    fun reset() {
        screenOnMs = 0L; screenOffMs = 0L; screenUnknownMs = 0L
        cpuOnMs = 0L; cpuOffMs = 0L; cpuUnknownMs = 0L
        currentOn = null
        segmentStartElapsedMs = -1L
        segmentStartCpuMs = -1L
    }

    /** Reprend des totaux persistés ; le segment reste à rouvrir. */
    @Synchronized
    fun restoreTotals(
        onMs: Long, offMs: Long, unknownMs: Long,
        cpuOn: Long, cpuOff: Long, cpuUnknown: Long
    ) {
        screenOnMs = onMs.coerceAtLeast(0L)
        screenOffMs = offMs.coerceAtLeast(0L)
        screenUnknownMs = unknownMs.coerceAtLeast(0L)
        cpuOnMs = cpuOn.coerceAtLeast(0L)
        cpuOffMs = cpuOff.coerceAtLeast(0L)
        cpuUnknownMs = cpuUnknown.coerceAtLeast(0L)
        currentOn = null
        segmentStartElapsedMs = -1L
        segmentStartCpuMs = -1L
    }
}

/**
 * BUG-020 : suivi par instance de fenêtre (diagnostic seulement).
 *
 * La mesure 1.11.35 a prouvé le dénominateur faux : le callback de
 * bascule d'écran ne marquait pas les fenêtres du nouvel état
 * (éteint→allumé : le segment allumé ne s'ouvrait jamais ;
 * allumé→éteint : il restait ouvert), d'où « principale retirée
 * 69 418 dessins, attachement écran allumé 7 min 58 » soit un taux
 * fictif de 145,2/s alors que le vrai taux était ~47,8/s. Ce
 * tracker pur tient la machine à états par instance : id,
 * naissance, retrait, dessins, intervalles muraux et écran-allumé,
 * anneau borné des retirées, max simultanées par rôle, unions
 * murale/allumée (le chevauchement = somme − union prouve ou
 * innocente les doublons de fenêtres), invariants et anomalies
 * bornées, checkpoint/reprise par offsets relatifs. Aucune
 * référence à une vue : rôle lisible seulement.
 */
class WindowInstanceTracker(
    private val maxRetired: Int = 64,
    private val maxAnomalies: Int = 32
) {
    class Instance(
        val id: Long,
        val role: String,
        val bornMs: Long
    ) {
        var removedMs: Long = -1L
        var draws: Long = 0L
        var drawsScreenOff: Long = 0L
        /** Intervalles écran-allumé fermés [début, fin). */
        val screenOnIntervals = mutableListOf<LongRange>()
        var screenOnSinceMs: Long = -1L
        val live: Boolean get() = removedMs < 0L
        fun wallMs(nowMs: Long): Long =
            ((if (live) nowMs else removedMs) - bornMs).coerceAtLeast(0L)
        fun screenOnMs(nowMs: Long): Long {
            var total = screenOnIntervals.sumOf {
                (it.last - it.first).coerceAtLeast(0L)
            }
            if (screenOnSinceMs >= 0L) {
                val end = if (live) nowMs else removedMs
                total += (end - screenOnSinceMs).coerceAtLeast(0L)
            }
            return total
        }
        fun screenOnIntervalsAt(nowMs: Long): List<LongRange> {
            if (screenOnSinceMs < 0L) return screenOnIntervals
            val end = if (live) nowMs else removedMs
            return if (end > screenOnSinceMs) {
                screenOnIntervals + listOf(screenOnSinceMs..end)
            } else screenOnIntervals
        }
    }

    private var nextId = 1L
    private val live = LinkedHashMap<Long, Instance>()
    private val retired = ArrayDeque<Instance>()
    private val anomalies = ArrayDeque<String>()
    private val maxSimultaneous = HashMap<String, Int>()
    private var screenOn: Boolean? = null
    var retiredDropped: Long = 0L
        private set
    var anomalyCount: Long = 0L
        private set

    private fun anomaly(message: String) {
        anomalyCount += 1L
        if (anomalies.size >= maxAnomalies) anomalies.removeFirst()
        anomalies.addLast(message)
    }

    /** Naissance d'une instance ; retourne son id. */
    @Synchronized
    fun born(role: String, nowMs: Long): Long {
        val instance = Instance(nextId++, role, nowMs)
        if (screenOn == true) instance.screenOnSinceMs = nowMs
        live[instance.id] = instance
        val simultaneous = live.values.count { it.role == role }
        if (simultaneous > (maxSimultaneous[role] ?: 0)) {
            maxSimultaneous[role] = simultaneous
        }
        return instance.id
    }

    @Synchronized
    fun recordDraw(id: Long, screenOff: Boolean) {
        val instance = live[id]
        if (instance == null) {
            anomaly("dessin hors instance vivante (id=$id)")
            return
        }
        instance.draws += 1L
        if (screenOff) instance.drawsScreenOff += 1L
    }

    /** Retrait confirmé d'une instance. */
    @Synchronized
    fun retire(id: Long, nowMs: Long) {
        val instance = live.remove(id)
        if (instance == null) {
            anomaly("retrait d'instance inconnue (id=$id)")
            return
        }
        if (nowMs < instance.bornMs) {
            anomaly("retrait avant naissance (id=$id, rôle=${instance.role})")
        }
        instance.removedMs = nowMs.coerceAtLeast(instance.bornMs)
        if (instance.screenOnSinceMs >= 0L) {
            if (instance.removedMs > instance.screenOnSinceMs) {
                instance.screenOnIntervals +=
                    (instance.screenOnSinceMs..instance.removedMs)
            }
            instance.screenOnSinceMs = -1L
        }
        if (instance.screenOnMs(nowMs) > instance.wallMs(nowMs)) {
            anomaly("écran allumé > mural (id=$id, rôle=${instance.role})")
        }
        retired.addLast(instance)
        while (retired.size > maxRetired) {
            retired.removeFirst()
            retiredDropped += 1L
        }
    }

    /**
     * Bascule d'écran : ferme le segment allumé des vivantes si on
     * éteint, l'ouvre si on allume. C'est le correctif du
     * dénominateur 1.11.35, testé en pur.
     */
    @Synchronized
    fun onScreenTransition(nowMs: Long, on: Boolean) {
        if (screenOn == on) return
        screenOn = on
        live.values.forEach { instance ->
            if (on) {
                if (instance.screenOnSinceMs < 0L) {
                    instance.screenOnSinceMs = nowMs.coerceAtLeast(instance.bornMs)
                }
            } else if (instance.screenOnSinceMs >= 0L) {
                if (nowMs > instance.screenOnSinceMs) {
                    instance.screenOnIntervals +=
                        (instance.screenOnSinceMs..nowMs)
                }
                instance.screenOnSinceMs = -1L
            }
        }
    }

    /** État écran initial (démarrage du suivi), sans anomalie. */
    @Synchronized
    fun setScreenState(nowMs: Long, on: Boolean?) {
        screenOn = on
        if (on == true) {
            live.values.forEach {
                if (it.screenOnSinceMs < 0L) {
                    it.screenOnSinceMs = nowMs.coerceAtLeast(it.bornMs)
                }
            }
        } else {
            live.values.forEach { it.screenOnSinceMs = -1L }
        }
    }

    /** Arrêt du diagnostic : fige les segments allumés ouverts. */
    @Synchronized
    fun freeze(nowMs: Long) {
        live.values.forEach { instance ->
            if (instance.screenOnSinceMs >= 0L) {
                if (nowMs > instance.screenOnSinceMs) {
                    instance.screenOnIntervals +=
                        (instance.screenOnSinceMs..nowMs)
                }
                instance.screenOnSinceMs = -1L
            }
        }
        screenOn = null
    }

    @Synchronized
    fun reset(nowMs: Long, on: Boolean?) {
        // Rebaser la naissance : les durées couvrent la fenêtre.
        val rebased = live.values.map { instance ->
            Instance(instance.id, instance.role, nowMs).also {
                if (on == true) it.screenOnSinceMs = nowMs
            }
        }
        live.clear()
        rebased.forEach { live[it.id] = it }
        retired.clear()
        anomalies.clear()
        anomalyCount = 0L
        retiredDropped = 0L
        maxSimultaneous.clear()
        live.values.groupBy { it.role }.forEach { (role, instances) ->
            maxSimultaneous[role] = instances.size
        }
        screenOn = on
    }

    data class RoleSnapshot(
        val role: String,
        val instances: Int,
        val liveInstances: Int,
        val maxSimultaneous: Int,
        val draws: Long,
        val drawsScreenOff: Long,
        val wallSumMs: Long,
        val wallUnionMs: Long,
        val screenOnSumMs: Long,
        val screenOnUnionMs: Long
    ) {
        val wallOverlapMs: Long get() = (wallSumMs - wallUnionMs).coerceAtLeast(0L)
        val screenOnOverlapMs: Long
            get() = (screenOnSumMs - screenOnUnionMs).coerceAtLeast(0L)
        /** Taux honnête : dessins allumés / union allumée du rôle. */
        val drawsPerSecondScreenOnUnion: Double?
            get() = if (screenOnUnionMs > 0L) {
                (draws - drawsScreenOff).coerceAtLeast(0L) * 1000.0 / screenOnUnionMs
            } else null
    }

    data class Snapshot(
        val roles: List<RoleSnapshot>,
        val instances: List<Instance>,
        val anomalies: List<String>,
        val anomalyCount: Long,
        val retiredDropped: Long
    )

    private fun unionMs(intervals: List<LongRange>): Long {
        if (intervals.isEmpty()) return 0L
        val sorted = intervals.filter { it.last > it.first }
            .sortedBy { it.first }
        if (sorted.isEmpty()) return 0L
        var total = 0L
        var start = sorted[0].first
        var end = sorted[0].last
        for (interval in sorted.drop(1)) {
            if (interval.first > end) {
                total += end - start
                start = interval.first
                end = interval.last
            } else if (interval.last > end) {
                end = interval.last
            }
        }
        return total + (end - start)
    }

    @Synchronized
    fun snapshot(nowMs: Long): Snapshot {
        val all = retired.toList() + live.values
        val roles = all.groupBy { it.role }.map { (role, instances) ->
            RoleSnapshot(
                role = role,
                instances = instances.size,
                liveInstances = instances.count { it.live },
                maxSimultaneous = maxSimultaneous[role] ?: instances.count { it.live },
                draws = instances.sumOf { it.draws },
                drawsScreenOff = instances.sumOf { it.drawsScreenOff },
                wallSumMs = instances.sumOf { it.wallMs(nowMs) },
                wallUnionMs = unionMs(instances.map {
                    it.bornMs..(if (it.live) nowMs else it.removedMs)
                }),
                screenOnSumMs = instances.sumOf { it.screenOnMs(nowMs) },
                screenOnUnionMs = unionMs(
                    instances.flatMap { it.screenOnIntervalsAt(nowMs) }
                )
            )
        }.sortedByDescending { it.draws }
        // Invariants vérifiés au snapshot, anomalies bornées.
        roles.forEach { role ->
            if (role.screenOnUnionMs > role.wallUnionMs + 1L) {
                anomaly("union allumée > union murale (rôle=${role.role})")
            }
            if (role.drawsScreenOff > role.draws) {
                anomaly("dessins éteints > dessins (rôle=${role.role})")
            }
        }
        return Snapshot(roles, all, anomalies.toList(), anomalyCount, retiredDropped)
    }

    /**
     * Checkpoint borné : offsets relatifs à [nowMs] (l'horloge
     * elapsedRealtime repart au redémarrage, les offsets survivent).
     * Format ligne : id|rôle|né|retiré|dessins|dessinsÉteints|
     * intervallesAllumés (début:fin,…). Rôle sans séparateur.
     */
    @Synchronized
    fun checkpoint(nowMs: Long): String {
        val all = retired.toList() + live.values
        return all.takeLast(maxRetired + 16).joinToString("\n") { instance ->
            val intervals = instance.screenOnIntervalsAt(nowMs)
                .joinToString(",") { "${it.first - nowMs}:${it.last - nowMs}" }
            listOf(
                instance.id.toString(),
                instance.role.replace('|', '/').replace('\n', ' '),
                (instance.bornMs - nowMs).toString(),
                if (instance.live) "" else (instance.removedMs - nowMs).toString(),
                instance.draws.toString(),
                instance.drawsScreenOff.toString(),
                intervals
            ).joinToString("|")
        }
    }

    /**
     * Reprise après redémarrage : les instances vivantes au
     * checkpoint sont fermées à l'instant de reprise (leur fenêtre
     * réelle est morte avec le processus, le trou reste inconnu).
     */
    @Synchronized
    fun restore(checkpoint: String, nowMs: Long) {
        live.clear()
        retired.clear()
        if (checkpoint.isBlank()) return
        checkpoint.lineSequence().forEach { line ->
            val parts = line.split("|")
            if (parts.size < 7) {
                anomaly("ligne checkpoint illisible")
                return@forEach
            }
            val id = parts[0].toLongOrNull() ?: return@forEach
            val born = nowMs + (parts[2].toLongOrNull() ?: 0L)
            val instance = Instance(id, parts[1], born)
            instance.draws = parts[4].toLongOrNull() ?: 0L
            instance.drawsScreenOff = parts[5].toLongOrNull() ?: 0L
            if (parts[6].isNotBlank()) {
                parts[6].split(",").forEach { pair ->
                    val bounds = pair.split(":")
                    if (bounds.size == 2) {
                        val start = nowMs + (bounds[0].toLongOrNull() ?: 0L)
                        val end = nowMs + (bounds[1].toLongOrNull() ?: 0L)
                        if (end > start) {
                            instance.screenOnIntervals += (start..end)
                        }
                    }
                }
            }
            val removedOffset = parts[3].toLongOrNull()
            instance.removedMs = if (removedOffset != null) {
                nowMs + removedOffset
            } else {
                nowMs
            }
            if (instance.removedMs < instance.bornMs) {
                instance.removedMs = instance.bornMs
            }
            retired.addLast(instance)
            if (id >= nextId) nextId = id + 1L
        }
        while (retired.size > maxRetired) {
            retired.removeFirst()
            retiredDropped += 1L
        }
        retired.groupBy { it.role }.forEach { (role, instances) ->
            val simultaneous = maxSimultaneousOf(instances)
            if (simultaneous > (maxSimultaneous[role] ?: 0)) {
                maxSimultaneous[role] = simultaneous
            }
        }
    }

    private fun maxSimultaneousOf(instances: List<Instance>): Int {
        val events = mutableListOf<Pair<Long, Int>>()
        instances.forEach {
            events += it.bornMs to 1
            events += it.removedMs to -1
        }
        var current = 0
        var max = 0
        events.sortedWith(compareBy({ it.first }, { -it.second })).forEach {
            current += it.second
            if (current > max) max = current
        }
        return max
    }
}

/**
 * BUG-020 (consommation batterie élevée) : registre de cycle de vie
 * par instance (idée Miai, 2026-12-22). Chaque instance suivie
 * (animation ambiante/ticker, démarrage d'animation finie,
 * composition de la coque) reçoit un id, un nom, la fonction qui
 * l'a démarrée, son heure de démarrage et son heure d'arrêt ou
 * « toujours vivante » avec son âge. Une instance anormalement
 * vieille ou un nombre vivant qui grandit par nom nomme la fuite.
 * Borné des deux côtés (vivantes et récentes arrêtées) : le
 * diagnostic ne fuit jamais lui-même, le débordement est compté.
 * Horloge murale (comparable après redémarrage), sérialisation
 * bornée pour la sauvegarde périodique du diagnostic.
 */
class InstanceLifecycleRegistry(
    private val maxAlive: Int = 64,
    private val maxRecent: Int = 64
) {
    data class Entry(
        val id: Long,
        val kind: String,
        val name: String,
        val caller: String,
        val startedAtMs: Long,
        val stoppedAtMs: Long = 0L
    ) {
        val alive: Boolean get() = stoppedAtMs <= 0L
        fun ageMs(nowMs: Long): Long =
            ((if (alive) nowMs else stoppedAtMs) - startedAtMs).coerceAtLeast(0L)
    }

    private var nextId = 1L
    private val alive = LinkedHashMap<Long, Entry>()
    private val recent = ArrayDeque<Entry>()
    var overflow: Long = 0L
        private set

    /** Démarre une instance, rend son id (0 = plafond atteint, compté). */
    @Synchronized
    fun start(kind: String, name: String, caller: String, nowMs: Long): Long {
        if (alive.size >= maxAlive) {
            overflow++
            return 0L
        }
        val id = nextId++
        alive[id] = Entry(id, clean(kind), clean(name), clean(caller), nowMs)
        return id
    }

    /** Arrête l'instance [id] ; inconnue ou déjà arrêtée = sans effet. */
    @Synchronized
    fun stop(id: Long, nowMs: Long) {
        val entry = alive.remove(id) ?: return
        recent.addLast(entry.copy(stoppedAtMs = nowMs))
        while (recent.size > maxRecent) recent.removeFirst()
    }

    /** Démarrage sans fin signalée (animation finie) : récent direct. */
    @Synchronized
    fun recordEvent(kind: String, name: String, caller: String, nowMs: Long) {
        val id = nextId++
        recent.addLast(Entry(id, clean(kind), clean(name), clean(caller), nowMs, nowMs))
        while (recent.size > maxRecent) recent.removeFirst()
    }

    @Synchronized
    fun reset() {
        alive.clear()
        recent.clear()
        overflow = 0L
    }

    @Synchronized
    fun aliveEntries(): List<Entry> = alive.values.toList()

    @Synchronized
    fun recentEntries(): List<Entry> = recent.toList()

    /** Nombre vivant par nom, décroissant. */
    @Synchronized
    fun aliveByName(): List<Pair<String, Int>> =
        alive.values.groupingBy { it.name }.eachCount().entries
            .sortedByDescending { it.value }.map { it.key to it.value }

    /** Sérialisation bornée (vivantes puis récentes), une ligne par instance. */
    @Synchronized
    fun serialize(): String = (alive.values + recent).joinToString("\n") { e ->
        listOf(e.id, e.kind, e.name, e.caller, e.startedAtMs, e.stoppedAtMs)
            .joinToString("\t")
    }

    /**
     * Reprise après redémarrage : les vivantes de la sauvegarde sont
     * arrêtées à [savedAtMs] (arrêt réel inconnu, dit dans le
     * rapport), jamais ressuscitées comme vivantes.
     */
    @Synchronized
    fun restore(serialized: String, savedAtMs: Long) {
        reset()
        if (serialized.isBlank()) return
        serialized.lineSequence().take(maxAlive + maxRecent).forEach { line ->
            val parts = line.split("\t")
            if (parts.size != 6) return@forEach
            val id = parts[0].toLongOrNull() ?: return@forEach
            val started = parts[4].toLongOrNull() ?: return@forEach
            var stopped = parts[5].toLongOrNull() ?: return@forEach
            if (stopped <= 0L) stopped = savedAtMs.coerceAtLeast(started)
            recent.addLast(Entry(id, parts[1], parts[2], parts[3], started, stopped))
            if (id >= nextId) nextId = id + 1
        }
        while (recent.size > maxRecent) recent.removeFirst()
    }

    private fun clean(value: String): String =
        value.replace('\t', ' ').replace('\n', ' ').take(80)
}
