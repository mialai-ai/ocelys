/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Issue #44 (vibrations orphelines) : historique diagnostic borné
 * des vibrations réellement émises par Ocelys, avec leur source,
 * pour pouvoir nommer une vibration ressentie sans cause visible
 * au lieu de deviner. Mémoire seulement, jamais persisté, jamais
 * exporté hors du rapport diagnostic que Miai partage lui-même.
 * Aucun minuteur, aucun écouteur : une entrée n'est écrite qu'au
 * moment même de vibrer (ou de décider de ne pas vibrer).
 *
 * Regroupement : deux vibrations non urgentes à moins de
 * [COALESCE_MS] l'une de l'autre sont presque toujours le même
 * geste raconté deux fois (retour du geste + ouverture/fermeture
 * de l'île, par exemple). La seconde est donc avalée et notée
 * comme telle dans l'historique. Urgence et minuteur ne sont
 * jamais avalés.
 */

package com.agupta07505.smartisland.util

/** Une vibration émise, avalée par regroupement, ou coupée. */
data class VibrationEntry(
    val atMs: Long,
    val source: String,
    val emitted: Boolean,
    val note: String = ""
)

object VibrationHistory {

    /** Plafond d'entrées gardées en mémoire. */
    const val MAX_ENTRIES = 32

    /** Fenêtre de regroupement de deux vibrations non urgentes. */
    const val COALESCE_MS = 90L

    private val entries = ArrayDeque<VibrationEntry>()
    private var lastEmittedAtMs: Long = Long.MIN_VALUE

    /**
     * Décide si une vibration non urgente peut partir maintenant.
     * Si oui, elle est notée comme émise ; sinon elle est notée
     * comme avalée (regroupement) et l'appelant ne vibre pas.
     * [nowMs] est injectable pour les tests.
     */
    @Synchronized
    fun claim(source: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        val sinceLast = nowMs - lastEmittedAtMs
        return if (lastEmittedAtMs != Long.MIN_VALUE && sinceLast in 0 until COALESCE_MS) {
            add(VibrationEntry(nowMs, source, emitted = false, note = "regroupée"))
            false
        } else {
            lastEmittedAtMs = nowMs
            add(VibrationEntry(nowMs, source, emitted = true))
            true
        }
    }

    /** Vibration urgente (urgence, minuteur) : jamais avalée. */
    @Synchronized
    fun recordUrgent(source: String, nowMs: Long = System.currentTimeMillis()) {
        lastEmittedAtMs = nowMs
        add(VibrationEntry(nowMs, source, emitted = true, note = "urgente"))
    }

    /** Vibration décidée puis coupée (automatique sans toucher…). */
    @Synchronized
    fun recordSuppressed(
        source: String,
        note: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        add(VibrationEntry(nowMs, source, emitted = false, note = note))
    }

    /** Copie bornée, de la plus récente à la plus ancienne. */
    @Synchronized
    fun snapshot(): List<VibrationEntry> = entries.reversed()

    @Synchronized
    fun clear() {
        entries.clear()
        lastEmittedAtMs = Long.MIN_VALUE
    }

    private fun add(entry: VibrationEntry) {
        entries.addLast(entry)
        while (entries.size > MAX_ENTRIES) entries.removeFirst()
    }
}
