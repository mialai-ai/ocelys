/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

/**
 * BUG-020 (consommation batterie élevée) : horloge commune des
 * tickers en escalier. Tous les pas utilisés (50, 55, 60, 80, 100,
 * 125, 200 ms…) sont des multiples de 5 ms : en alignant la première
 * échéance de chaque ticker sur la grille d'époque de 5 ms, les
 * échéances dues au même instant tombent ensemble et leurs écritures
 * de phase fusionnent en une seule invalidation de fenêtre, au lieu
 * d'être déphasées par l'instant de démarrage de chaque boucle.
 * Période moyenne de chaque ticker inchangée : seule la phase de
 * démarrage bouge, de moins de 5 ms.
 */
object CoalescedTickerMath {
    const val GRID_MS = 5L

    /** Première échéance : [nowMs] + [stepMs], arrondie au-dessus sur la grille. */
    fun firstDueMs(nowMs: Long, stepMs: Long): Long {
        val step = stepMs.coerceAtLeast(1L)
        val target = nowMs + step
        val rem = ((target % GRID_MS) + GRID_MS) % GRID_MS
        return if (rem == 0L) target else target + (GRID_MS - rem)
    }

    /**
     * Nombre de pas dus à [nowMs] pour une échéance [dueMs] (≥ 1 si
     * l'échéance est atteinte) : un réveil en retard avance la phase
     * de tous les pas manqués en une seule écriture, sans rafale.
     */
    fun stepsDue(nowMs: Long, dueMs: Long, stepMs: Long): Long {
        val step = stepMs.coerceAtLeast(1L)
        if (nowMs < dueMs) return 0L
        return (nowMs - dueMs) / step + 1L
    }

    /** Échéance suivante après [steps] pas, toujours sur la grille. */
    fun advanceDueMs(dueMs: Long, stepMs: Long, steps: Long): Long =
        dueMs + stepMs.coerceAtLeast(1L) * steps.coerceAtLeast(1L)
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
    Beat("Battement widgets au repos")
}

class FiniteAnimationRegistry {
    private class Totals {
        var starts: Long = 0L
        var restarts: Long = 0L
    }

    private val totals = HashMap<FiniteAnimationName, Totals>()
    private val seenTokens = HashSet<Any>()

    /** Un démarrage de [name] par l'instance [token]. */
    @Synchronized
    fun recordStart(token: Any, name: FiniteAnimationName) {
        val total = totals.getOrPut(name) { Totals() }
        total.starts += 1L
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
