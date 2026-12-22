/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import java.util.Locale

/**
 * BUG-020 (consommation batterie élevée) : bissection automatique
 * séquentielle. Les coupures manuelles 1-14 courtes n'ont rien
 * discriminé et la coupure 14 longue n'a chuté que partiellement :
 * il faut chaque sous-arbre tour à tour, en segments bornés
 * comparables (stabilisation exclue, puis mesure), sans coche
 * manuelle, avec retour automatique au comportement normal.
 * Plan et verdicts purs, testables sans Android.
 */
object AutoBisectPlan {
    const val SETTLE_SECONDS = 10
    const val MEASURE_SECONDS = 60

    /**
     * Un segment : coupure appliquée (null = référence normale).
     * [mask] est le masque effectif, bits fins croisés compris ;
     * par défaut celui de la coupure nommée.
     */
    data class Segment(
        val label: String,
        val cut: BisectCut?,
        /** Segment spécial : écouteur de dessin diagnostic détaché. */
        val withoutDrawListener: Boolean = false,
        val mask: Int = cut?.bit ?: 0
    )

    /**
     * Référence, chaque coupure existante dans l'ordre numéroté,
     * référence sans écouteur de dessin (discrimine le coût propre
     * du diagnostic), puis référence finale (contrôle de dérive :
     * si elle diffère de la première, la boucle dépend du temps ou
     * d'un événement, pas seulement du sous-arbre coupé).
     */
    fun segments(): List<Segment> {
        val b = BatteryDiagnostics
        fun cross(label: String, mask: Int) = Segment(label, null, mask = mask)
        val shellEmpty = BisectCut.ShellOnlyEmpty.bit
        val outside = BisectCut.OutsideShell.bit
        val inner = BisectCut.InnerContent.bit
        val envelope = BisectCut.ShellEnvelope.bit
        val secondary = BisectCut.Secondary.bit
        return listOf(Segment("Référence (aucune coupure)", null)) +
            // Coupures 1-8 déjà mesurées sans chute (1.11.52) :
            // on ne les rejoue pas, on garde 9-14 comme ancres.
            BisectCut.entries.drop(8).map { Segment(it.label, it) } +
            // Partition croisée 2D (1.11.53) : chaque segment ne
            // laisse qu'un morceau composé, coque et hors-coque
            // coupés tour à tour. Le morceau seul qui tient
            // ~60 surface/s nomme un chemin qui entretient la
            // boucle ; s'ils chutent tous, c'est l'interaction
            // entre morceaux (état lu des deux côtés).
            listOf(
                cross(
                    "Croisé A : enveloppe + couche coque seules " +
                        "(intérieur et hors-coque coupés)",
                    outside or inner
                ),
                cross(
                    "Croisé B : intérieur coque seul " +
                        "(enveloppe/couche et hors-coque coupés)",
                    outside or envelope
                ),
                cross(
                    "Croisé C : contenu replié seul, visualiseur " +
                        "compris (tout le reste coupé)",
                    outside or envelope or BisectCut.Ticks.bit or
                        BisectCut.CardHost.bit
                ),
                cross(
                    "Croisé D : couche graphique coque seule, " +
                        "aucun dessin (intérieur et hors-coque coupés)",
                    outside or inner or BisectCut.ShellSurface.bit or
                        BisectCut.Shadow.bit or BisectCut.Clip.bit
                ),
                cross(
                    "Croisé E : hors-coque sans groupe secondaire " +
                        "(île-widget/pulse/Face ID/bord/fantôme seuls, coque vide)",
                    shellEmpty or secondary
                ),
                cross(
                    "Croisé F : groupe secondaire seul " +
                        "(coque vide, reste du hors-coque coupé)",
                    shellEmpty or b.BIT_OUTSIDE_SHELL
                ),
                cross(
                    "Croisé G : bulle secondaire seule " +
                        "(coque vide, extras et reste hors-coque coupés)",
                    shellEmpty or b.BIT_OUTSIDE_SHELL or
                        b.BIT_CUT_SECONDARY_EXTRAS
                ),
                cross(
                    "Croisé H : extras secondaires seuls " +
                        "(coin/fusion/pastilles/tertiaire, coque vide)",
                    shellEmpty or b.BIT_OUTSIDE_SHELL or
                        b.BIT_CUT_SECONDARY_BUBBLE
                ),
                cross(
                    "Croisé I : île-widget seule, fermée " +
                        "(coque vide, reste hors-coque coupé)",
                    shellEmpty or secondary or b.BIT_CUT_PULSE_FACE_EDGE
                ),
                cross(
                    "Croisé J : pulse/Face ID/bord/fantôme seuls " +
                        "(coque vide, île-widget coupée)",
                    shellEmpty or secondary or b.BIT_CUT_WIDGET_ISLAND
                ),
                cross(
                    "Croisé K : contenu replié seul, visualiseur " +
                        "figé (tout le reste coupé)",
                    outside or envelope or BisectCut.Ticks.bit or
                        BisectCut.CardHost.bit or b.BIT_CUT_VISUALIZER
                )
            ) +
            Segment(
                "Référence sans écouteur de dessin du diagnostic",
                null, withoutDrawListener = true
            ) +
            Segment("Référence finale (contrôle de dérive)", null)
    }

    fun totalSeconds(): Int =
        segments().size * (SETTLE_SECONDS + MEASURE_SECONDS)
}

/** Résultat mesuré d'un segment (fenêtre de mesure seule). */
data class AutoBisectResult(
    val label: String,
    val measureSeconds: Double,
    val islandDrawsPerSecond: Double,
    val surfaceDrawsPerSecond: Double,
    val cpuPercentOfCore: Double,
    val secondaryExecPerSecond: Double,
    val shellExecPerSecond: Double,
    val widthChangesPerSecond: Double,
    val stateWritesPerSecond: Double,
    val rootInvalidatesPerSecond: Double,
    val rootRequestLayoutsPerSecond: Double,
    val accessibilityEventsPerSecond: Double,
    val insetsPerSecond: Double,
    val touchRelayPerSecond: Double,
    val topWriters: String,
    val note: String = "",
    /** Couches les plus exécutées du segment (diagnostic). */
    val topLayers: String = ""
) {
    /** Ligne persistable (séparateur tabulation, textes nettoyés). */
    fun encode(): String = listOf(
        label, measureSeconds, islandDrawsPerSecond,
        surfaceDrawsPerSecond, cpuPercentOfCore,
        secondaryExecPerSecond, shellExecPerSecond,
        widthChangesPerSecond, stateWritesPerSecond,
        rootInvalidatesPerSecond, rootRequestLayoutsPerSecond,
        accessibilityEventsPerSecond, insetsPerSecond,
        touchRelayPerSecond, topWriters, note, topLayers
    ).joinToString("\t") { it.toString().replace("\t", " ").replace("\n", " ") }

    companion object {
        fun decode(line: String): AutoBisectResult? {
            val p = line.split("\t")
            if (p.size < 16) return null
            fun d(i: Int) = p[i].toDoubleOrNull() ?: 0.0
            return AutoBisectResult(
                p[0], d(1), d(2), d(3), d(4), d(5), d(6), d(7), d(8),
                d(9), d(10), d(11), d(12), d(13), p[14], p[15],
                p.getOrElse(16) { "" }
            )
        }
    }
}

object AutoBisectReport {
    private fun f(v: Double): String =
        String.format(Locale.FRANCE, "%.1f", v)

    /**
     * Verdict discriminant d'un segment contre la référence :
     * chute franche (≤ 50 % des dessins/s), chute partielle
     * (≤ 80 %), tenue, ou référence elle-même.
     */
    fun verdict(result: AutoBisectResult, baseline: AutoBisectResult?): String {
        if (baseline == null || result === baseline) return "référence"
        // BUG-020 (1.11.53) : verdict sur surface + CPU, jamais
        // sur le compteur racine île (drawBehind de la racine,
        // ~0/s même boucle à 60 surface/s en 1.11.52 : tous les
        // verdicts sortaient « non discriminant » à tort). Le
        // segment sans écouteur a surface 0 par construction :
        // seul son CPU parle.
        if (baseline.surfaceDrawsPerSecond < 5.0) {
            return "non discriminant (référence basse : boucle absente " +
                "pendant la mesure, refaire musique/notifications actives)"
        }
        val cpuRatio = if (baseline.cpuPercentOfCore > 1.0) {
            result.cpuPercentOfCore / baseline.cpuPercentOfCore
        } else 1.0
        if (result.surfaceDrawsPerSecond <= 0.0 &&
            result.label.contains("sans écouteur")
        ) {
            return "CPU ${f(cpuRatio * 100)} % de la référence " +
                "(surface non comptée, écouteur détaché) : " +
                if (cpuRatio <= 0.5) {
                    "l'écouteur du diagnostic entretenait la boucle"
                } else {
                    "boucle réelle, pas un effet de l'écouteur"
                }
        }
        val ratio = result.surfaceDrawsPerSecond /
            baseline.surfaceDrawsPerSecond
        val cpu = ", CPU ${f(cpuRatio * 100)} %"
        return when {
            ratio <= 0.5 -> "CHUTE franche surface " +
                "(${f(ratio * 100)} % de la référence$cpu) : " +
                "source dans ce sous-arbre, ou dépendante de lui"
            ratio <= 0.8 -> "chute partielle surface " +
                "(${f(ratio * 100)} %$cpu) : contribution réelle " +
                "mais source partagée/relayée"
            ratio >= 1.25 -> "hausse surface (${f(ratio * 100)} %$cpu) : " +
                "dérive ou événement pendant ce segment, à recouper"
            else -> "tient surface (${f(ratio * 100)} %$cpu) : " +
                "source hors de ce sous-arbre, ou entretenue ailleurs"
        }
    }

    fun lines(
        results: List<AutoBisectResult>,
        runningLabel: String?,
        pausedReason: String?
    ): List<String> {
        val out = mutableListOf<String>()
        out += "Bissection automatique séquentielle (BUG-020) :"
        out += "- protocole : ${AutoBisectPlan.segments().size} segments, " +
            "${AutoBisectPlan.SETTLE_SECONDS} s de stabilisation exclues " +
            "+ ${AutoBisectPlan.MEASURE_SECONDS} s mesurées chacun " +
            "(~${AutoBisectPlan.totalSeconds() / 60} min écran allumé), " +
            "référence, coupures 9-14, segments croisés A-K " +
            "(un seul morceau composé à la fois), référence sans " +
            "écouteur de dessin, référence finale ; retour automatique " +
            "au normal, pause écran éteint, arrêt propre sur urgence"
        if (runningLabel != null) {
            out += "- EN COURS : $runningLabel" +
                (pausedReason?.let { " (en pause : $it)" } ?: "")
        }
        if (results.isEmpty()) {
            out += "- aucun segment terminé : lancez « Lancer la mesure " +
                "automatique » dans la carte diagnostic, écran allumé, " +
                "musique/notifications comme d'habitude, sans toucher " +
                "l'île ; copiez ensuite ce rapport"
            return out
        }
        val baseline = results.firstOrNull()
        results.forEachIndexed { index, r ->
            out += "- segment ${index + 1}/${AutoBisectPlan.segments().size} " +
                "« ${r.label} » : mesuré ${f(r.measureSeconds)} s, " +
                "racine île ${f(r.islandDrawsPerSecond)}/s, " +
                "surface ${f(r.surfaceDrawsPerSecond)}/s, " +
                "CPU ${f(r.cpuPercentOfCore)} % d'un cœur, " +
                "coque ${f(r.shellExecPerSecond)} exécutions/s, " +
                "secondaire ${f(r.secondaryExecPerSecond)}/s, " +
                "largeurs ${f(r.widthChangesPerSecond)} changements/s, " +
                "écritures d'état ${f(r.stateWritesPerSecond)}/s, " +
                "invalidate racine ${f(r.rootInvalidatesPerSecond)}/s, " +
                "requestLayout racine " +
                "${f(r.rootRequestLayoutsPerSecond)}/s, " +
                "accessibilité ${f(r.accessibilityEventsPerSecond)}/s, " +
                "insets ${f(r.insetsPerSecond)}/s, " +
                "relais tactile ${f(r.touchRelayPerSecond)}/s" +
                (if (r.note.isNotBlank()) " ; ${r.note}" else "") +
                " → ${verdict(r, baseline)}"
            if (r.topWriters.isNotBlank()) {
                out += "  top écrivains du segment : ${r.topWriters}"
            }
            if (r.topLayers.isNotBlank()) {
                out += "  top couches du segment : ${r.topLayers}"
            }
        }
        val drops = results.drop(1).filter {
            baseline != null && baseline.surfaceDrawsPerSecond >= 5.0 &&
                it.surfaceDrawsPerSecond <=
                0.5 * baseline.surfaceDrawsPerSecond &&
                !it.label.contains("sans écouteur")
        }
        val holders = results.drop(1).filter {
            baseline != null && baseline.surfaceDrawsPerSecond >= 5.0 &&
                it.label.startsWith("Croisé") &&
                it.surfaceDrawsPerSecond >
                0.8 * baseline.surfaceDrawsPerSecond
        }
        out += when {
            baseline == null || baseline.surfaceDrawsPerSecond < 5.0 ->
                "- lecture : référence basse, boucle absente pendant la " +
                    "mesure ; aucun verdict, refaire dans les conditions " +
                    "qui bouclent (musique, notifications, île widgets)"
            drops.isEmpty() ->
                "- lecture : aucune chute franche ; source relayée entre " +
                    "sous-arbres, hors composition, ou dépendante d'un " +
                    "événement absent des segments ; recouper avec les " +
                    "hypothèses ci-dessous"
            else ->
                "- lecture : chute franche surface sur " +
                    drops.joinToString(", ") { "« ${it.label} »" } +
                    " ; le plus petit sous-arbre qui chute nomme la source"
        }
        if (holders.isNotEmpty()) {
            out += "- morceaux seuls qui tiennent la boucle " +
                "(> 80 % surface) : " +
                holders.joinToString(", ") { "« ${it.label} »" } +
                " ; chacun entretient la boucle sans les autres, " +
                "ou lit un état partagé qui la pilote"
        } else if (baseline != null &&
            baseline.surfaceDrawsPerSecond >= 5.0 &&
            results.any { it.label.startsWith("Croisé") }
        ) {
            out += "- aucun morceau seul ne tient la boucle : " +
                "interaction entre morceaux (état lu des deux " +
                "côtés, taille/layout croisé) plutôt que source unique"
        }
        out += "- CSV des segments (séparateur ;) :"
        out += "segment;surface_par_s;cpu_pct_coeur;racine_ile_par_s;" +
            "coque_par_s;secondaire_par_s;ecritures_par_s;verdict"
        results.forEach { r ->
            fun csv(v: Double) =
                String.format(Locale.US, "%.2f", v)
            out += listOf(
                r.label.replace(";", ","),
                csv(r.surfaceDrawsPerSecond),
                csv(r.cpuPercentOfCore),
                csv(r.islandDrawsPerSecond),
                csv(r.shellExecPerSecond),
                csv(r.secondaryExecPerSecond),
                csv(r.stateWritesPerSecond),
                verdict(r, baseline).replace(";", ",")
            ).joinToString(";")
        }
        return out
    }
}
