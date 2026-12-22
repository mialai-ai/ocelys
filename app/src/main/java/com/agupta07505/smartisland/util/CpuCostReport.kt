/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import java.util.Locale
import kotlin.math.abs

/**
 * DEMANDE-023 : coût CPU de chaque ligne du diagnostic, pour repérer
 * une tâche qui ne se termine jamais ou disproportionnée. Modèle pur
 * (testable sans Android) : le rapport fournit les lignes, ce fichier
 * trie, borne l'estimation du rendu et formate.
 *
 * Honnêteté d'attribution, jamais mélangée :
 * - [Kind.Measured] : durée chronométrée (nanoTime) ou CPU de fil lu
 *   dans /proc, diagnostic activé seulement ;
 * - [Kind.Estimated] : répartition bornée du résidu (CPU écran allumé
 *   moins les postes mesurés), étiquetée estimée, jamais présentée
 *   comme mesurée ; les lignes estimées se recoupent entre elles
 *   (rendu, surfaces, couches) et ne s'additionnent pas ;
 * - [Kind.Unattributed] : compteur sans chronométrage propre, coût
 *   inconnu mais inclus dans le résidu estimé du rendu ou dans les
 *   fils ; une ligne à très haut compteur et coût inconnu reste
 *   visible dans le tri (après les coûts connus).
 */
object CpuCostReport {

    enum class Kind(val label: String) {
        Measured("mesuré"),
        Estimated("estimé"),
        Unattributed("non attribué")
    }

    data class Row(
        val label: String,
        val kind: Kind,
        /** Coût total sur la fenêtre (ms CPU), null si inconnu. */
        val totalMs: Double?,
        /** Maximum d'une exécution (ms), null si non mesuré. */
        val maxMs: Double? = null,
        /** Nombre d'exécutions/appels/dessins, null si sans objet. */
        val executions: Long? = null,
        /** Fil ou sous-arbre responsable. */
        val attribution: String,
        /** Durée de référence propre à la ligne (ms), si elle diffère. */
        val durationMs: Long? = null
    ) {
        /** Moyenne par exécution (ms), dérivée du total, jamais un max. */
        val averageMs: Double?
            get() = if (totalMs != null && executions != null && executions > 0L) {
                totalMs / executions
            } else null
    }

    /**
     * Résidu borné attribuable au rendu : CPU écran allumé moins les
     * postes mesurés hors rendu. Jamais négatif, jamais au-dessus du
     * CPU écran allumé. C'est une estimation haute : elle contient
     * aussi tout ce qui n'est pas chronométré (accessibilité,
     * notifications, gestes, GC…), le rapport le dit.
     */
    fun renderResidualMs(cpuScreenOnMs: Long, measuredNonRenderMs: Double): Double {
        if (cpuScreenOnMs <= 0L) return 0.0
        return (cpuScreenOnMs - measuredNonRenderMs).coerceIn(0.0, cpuScreenOnMs.toDouble())
    }

    /** Part d'un cœur sur le temps écran allumé, en %. */
    fun coreSharePercent(totalMs: Double, screenOnMs: Long): Double? =
        if (screenOnMs <= 0L) null else totalMs * 100.0 / screenOnMs

    /** Trié par part décroissante ; coûts inconnus en fin, par compteur décroissant. */
    fun sorted(rows: List<Row>): List<Row> = rows.sortedWith(
        compareByDescending<Row> { it.totalMs != null }
            .thenByDescending { it.totalMs ?: 0.0 }
            .thenByDescending { it.executions ?: 0L }
            .thenBy { it.label }
    )

    private fun fmtMs(ms: Double): String = when {
        ms < 1.0 -> String.format(Locale.FRANCE, "%.2f ms", ms)
        ms < 1000.0 -> String.format(Locale.FRANCE, "%.1f ms", ms)
        else -> BatteryReportFormat.duration((ms / 1000.0).toLong()) +
            " (" + String.format(Locale.FRANCE, "%.0f ms", ms) + ")"
    }

    fun formatRow(row: Row, screenOnMs: Long): String {
        val parts = mutableListOf<String>()
        parts += row.kind.label
        if (row.totalMs != null) {
            parts += "total " + fmtMs(row.totalMs)
            coreSharePercent(row.totalMs, screenOnMs)?.let { share ->
                parts += String.format(Locale.FRANCE, "%.2f %% d'un cœur écran allumé", share)
            }
        } else {
            parts += "total inconnu (inclus dans le résidu ou les fils)"
        }
        row.executions?.let { parts += "$it exécution(s)" }
        row.averageMs?.let { parts += "moyenne " + fmtMs(it) + "/exécution" }
        if (row.maxMs != null) {
            parts += "max " + fmtMs(row.maxMs) + "/exécution"
        } else if (row.executions != null && row.executions > 0L) {
            parts += "max/exécution non mesuré"
        }
        row.durationMs?.let {
            parts += "durée de référence " + BatteryReportFormat.duration(it / 1000L)
        }
        parts += "attribution : " + row.attribution
        return "- ${row.label} : " + parts.joinToString(", ")
    }

    fun formatSection(
        rows: List<Row>,
        screenOnMs: Long,
        cpuScreenOnMs: Long,
        measuredNonRenderMs: Double,
        renderResidualMs: Double
    ): List<String> {
        val lines = mutableListOf<String>()
        lines += "Coûts CPU par ligne (DEMANDE-023, triés par part décroissante) :"
        lines += "- référence : écran allumé " +
            BatteryReportFormat.duration(screenOnMs / 1000L) +
            ", CPU écran allumé " + BatteryReportFormat.cpuMs(cpuScreenOnMs) +
            " ; postes mesurés hors rendu " + fmtMs(measuredNonRenderMs) +
            " ; résidu estimé du rendu et du non chronométré " +
            fmtMs(renderResidualMs) + " (borné entre 0 et le CPU écran allumé)"
        lines += "- lecture : « mesuré » = chronométré ou CPU de fil ; " +
            "« estimé » = part du résidu, les lignes estimées se recoupent " +
            "(rendu, surfaces, couches) et ne s'additionnent pas ; " +
            "« non attribué » = compteur sans chronométrage, coût inclus " +
            "dans le résidu ou les fils. Une tâche sans fin se voit à un " +
            "compteur ou un total qui grandit sans rapport avec l'écran allumé."
        sorted(rows).forEach { lines += formatRow(it, screenOnMs) }
        return lines
    }

    /** Écart absolu au-delà duquel une entrée de couche a vraiment changé. */
    fun inputChanged(previous: Float, next: Float, epsilon: Float): Boolean =
        previous.isNaN() || abs(next - previous) > epsilon
}
