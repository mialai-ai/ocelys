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
    const val SETTLE_SECONDS = 8
    const val MEASURE_SECONDS = 45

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
        val mask: Int = cut?.bit ?: 0,
        /** Second masque fin (subdivision D/J, 1.11.54). */
        val mask2: Int = 0,
        /** Segment croisé : un seul morceau composé, lecture inversée. */
        val crossed: Boolean = false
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
        fun cross(label: String, mask: Int, mask2: Int = 0) =
            Segment(label, null, mask = mask, mask2 = mask2, crossed = true)
        // Ancres 1.11.53/1.11.54, masques inchangés pour comparabilité.
        val dMask = BisectCut.OutsideShell.bit or
            BisectCut.InnerContent.bit or BisectCut.ShellSurface.bit or
            BisectCut.Shadow.bit or BisectCut.Clip.bit
        val jMask = BisectCut.ShellOnlyEmpty.bit or
            BisectCut.Secondary.bit or b.BIT_CUT_WIDGET_ISLAND
        val squelette = jMask or b.BIT_CUT_PULSE_FACE_EDGE
        // BUG-020 (1.11.55) : mesure 1.11.54, pulse seul composé
        // sans dessin (retour anticipé) et couche coque constante
        // sans lecture d'état tiennent chacun ~60 surface/s,
        // écritures ~1/s, taille coque exécutée 60/s des deux
        // côtés ; squelette, Face ID et bord seuls chutent.
        // Mécanisme non nommé : on subdivise la composition du
        // pulse pièce par pièce (SideEffect, DisposableEffect,
        // zone de fermeture, visible dérivé), la présence d'un
        // nœud frère, et le type de couche en contexte D minimal
        // combiné (gestes, cibles, couches repliées et ancêtres
        // coupés ensemble, taille constante).
        val dMinimal = b.BIT2_SIZE_CONSTANT or
            b.BIT2_CUT_MAIN_GESTURES or b.BIT2_CUT_TOUCH_TARGETS or
            b.BIT2_CUT_COLLAPSED_LAYERS or b.BIT2_CUT_HIDE_SINK or
            b.BIT2_CUT_OUTER_ALPHA or b.BIT2_CUT_BURN_IN
        val jPulse = b.BIT2_CUT_FACE_ID or b.BIT2_CUT_EDGE
        val jSibling = b.BIT2_CUT_PULSE or b.BIT2_CUT_FACE_ID or
            b.BIT2_CUT_EDGE
        return listOf(
            Segment("Référence (aucune coupure)", null),
            cross(
                "D : couche et taille constantes (ancre 1.11.54)",
                dMask, b.BIT2_LAYER_CONSTANT or b.BIT2_SIZE_CONSTANT
            ),
            cross(
                "J : pulse seul (ancre 1.11.54, Face ID et bord coupés)",
                jMask, jPulse
            ),
            cross(
                "Squelette seul : taille/gestes/cibles/ancêtres " +
                    "(ancre chute 1.11.54)",
                squelette
            ),
            // D minimal combiné : il ne reste que taille constante
            // et couche constante, tout le squelette coupé ensemble.
            cross(
                "D minimal combiné (couche et taille constantes, " +
                    "gestes/cibles/couches repliées/ancêtres coupés)",
                dMask, dMinimal or b.BIT2_LAYER_CONSTANT
            ),
            cross(
                "D minimal sans couche (taille constante seule, " +
                    "même squelette coupé)",
                dMask or b.BIT_SHELL_LAYER, dMinimal
            ),
            // Type de couche, même contexte D minimal.
            cross(
                "D couche vide (graphicsLayer sans propriété)",
                dMask, dMinimal or b.BIT2_LAYER_EMPTY
            ),
            cross(
                "D couche alpha 0,99 constante",
                dMask, dMinimal or b.BIT2_LAYER_ALPHA99
            ),
            cross(
                "D couche clip forme constante",
                dMask, dMinimal or b.BIT2_LAYER_CLIP
            ),
            cross(
                "D couche ombre constante",
                dMask, dMinimal or b.BIT2_LAYER_SHADOW
            ),
            cross(
                "D couche translation constante",
                dMask, dMinimal or b.BIT2_LAYER_TRANSLATION
            ),
            cross(
                "D couche échelle constante",
                dMask, dMinimal or b.BIT2_LAYER_SCALE
            ),
            cross(
                "D dessin vide à la place de la couche (drawBehind)",
                dMask, dMinimal or b.BIT2_LAYER_DRAWBEHIND
            ),
            // Pulse subdivisé, même contexte J pulse seul.
            cross(
                "J pulse SideEffect seul (affectation pulseCoverOf)",
                jMask, jPulse or b.BIT2_PULSE_SIDE_EFFECT_ONLY
            ),
            cross(
                "J pulse DisposableEffect seul",
                jMask, jPulse or b.BIT2_PULSE_DISPOSABLE_ONLY
            ),
            cross(
                "J pulse zone de fermeture seule " +
                    "(rememberExpandedCloseZone)",
                jMask, jPulse or b.BIT2_PULSE_CLOSEZONE_ONLY
            ),
            cross(
                "J pulse visible dérivé seul (alpha > 0 lu)",
                jMask, jPulse or b.BIT2_PULSE_VISIBLE_ONLY
            ),
            cross(
                "J pulse sans SideEffect (reste de la composition)",
                jMask, jPulse or b.BIT2_PULSE_NO_SIDE_EFFECT
            ),
            cross(
                "J pulse sans zone de fermeture",
                jMask, jPulse or b.BIT2_PULSE_NO_CLOSEZONE
            ),
            cross(
                "J pulse sans visible dérivé",
                jMask, jPulse or b.BIT2_PULSE_NO_VISIBLE
            ),
            // Présence d'un nœud frère à la place du pulse.
            cross(
                "J boîte sœur vide seule (taille pilule, aucun dessin)",
                jMask, jSibling or b.BIT2_SIBLING_BOX_EMPTY
            ),
            cross(
                "J boîte sœur couche alpha constante seule",
                jMask, jSibling or b.BIT2_SIBLING_BOX_LAYER
            ),
            cross(
                "J boîte sœur dessin vide seul (drawBehind)",
                jMask, jSibling or b.BIT2_SIBLING_BOX_DRAW
            ),
            Segment(
                "Référence sans écouteur de dessin du diagnostic",
                null, withoutDrawListener = true
            ),
            Segment("Référence finale (contrôle de dérive)", null)
        )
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
        // BUG-020 (1.11.54) : verdict croisé corrigé. Un segment
        // croisé ne compose qu'un morceau : s'il TIENT, ce morceau
        // (ou le squelette commun) entretient la boucle ; s'il
        // CHUTE, ce morceau seul est innocent. L'ancien texte
        // disait l'inverse (« source hors de ce sous-arbre »).
        val crossed = result.label.startsWith("D ") ||
            result.label.startsWith("D :") ||
            result.label.startsWith("J ") ||
            result.label.startsWith("J :") ||
            result.label.startsWith("Squelette")
        return when {
            ratio <= 0.5 -> "CHUTE franche surface " +
                "(${f(ratio * 100)} % de la référence$cpu) : " +
                if (crossed) {
                    "ce morceau seul ne tient pas la boucle " +
                        "(innocent seul, ou dépendant d'un morceau coupé)"
                } else {
                    "source dans ce sous-arbre, ou dépendante de lui"
                }
            ratio <= 0.8 -> "chute partielle surface " +
                "(${f(ratio * 100)} %$cpu) : contribution réelle " +
                "mais source partagée/relayée"
            ratio >= 1.25 -> "hausse surface (${f(ratio * 100)} %$cpu) : " +
                "dérive ou événement pendant ce segment, à recouper"
            else -> "tient surface (${f(ratio * 100)} %$cpu) : " +
                if (crossed) {
                    "ce morceau seul, ou le squelette commun, " +
                        "entretient la boucle"
                } else {
                    "source hors de ce sous-arbre, ou entretenue ailleurs"
                }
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
            "référence, ancres D couche+taille constantes et J pulse " +
            "seul de la mesure 1.11.54, squelette seul, D minimal " +
            "combiné avec et sans couche, type de couche (vide, " +
            "alpha, clip, ombre, translation, échelle, drawBehind), " +
            "pulse subdivisé pièce par pièce (SideEffect, " +
            "DisposableEffect, zone de fermeture, visible dérivé, " +
            "puis chacun retiré), boîte sœur vide/couche/dessin, " +
            "référence sans écouteur de dessin, référence finale ; " +
            "retour automatique au normal, pause écran éteint, " +
            "arrêt propre sur urgence"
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
        fun isCrossed(label: String) = label.startsWith("D ") ||
            label.startsWith("D :") || label.startsWith("J ") ||
            label.startsWith("J :") || label.startsWith("Squelette")
        val holders = results.drop(1).filter {
            baseline != null && baseline.surfaceDrawsPerSecond >= 5.0 &&
                isCrossed(it.label) &&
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
                    " ; en segment croisé (un seul morceau composé), " +
                    "une chute innocente le morceau seul, une tenue " +
                    "le nomme lui ou le squelette commun"
        }
        if (holders.isNotEmpty()) {
            out += "- morceaux seuls qui tiennent la boucle " +
                "(> 80 % surface) : " +
                holders.joinToString(", ") { "« ${it.label} »" } +
                " ; chacun entretient la boucle sans les autres, " +
                "ou lit un état partagé qui la pilote"
        } else if (baseline != null &&
            baseline.surfaceDrawsPerSecond >= 5.0 &&
            results.any { isCrossed(it.label) }
        ) {
            out += "- aucun morceau seul ne tient la boucle : " +
                "interaction entre morceaux (état lu des deux " +
                "côtés, taille/layout croisé) plutôt que source unique"
        }
        // Hypothèses D/J tranchées par segment : prouvée si le
        // morceau seul tient et que sa coupure fait chuter,
        // écartée si le morceau seul chute ou si sa coupure tient,
        // non testée si le segment manque.
        fun seg(part: String) = results.firstOrNull {
            it.label.contains(part)
        }
        fun holds(part: String): Boolean? {
            val r = seg(part) ?: return null
            val base = baseline ?: return null
            if (base.surfaceDrawsPerSecond < 5.0) return null
            return r.surfaceDrawsPerSecond >
                0.8 * base.surfaceDrawsPerSecond
        }
        fun hyp(name: String, verdict: String) {
            out += "- hypothèse $name : $verdict"
        }
        fun aloneVerdict(part: String): String = when (holds(part)) {
            true -> "prouvée suffisante seule (tient la boucle " +
                "sans les autres morceaux)"
            false -> "écartée comme source seule (chute sans les " +
                "autres morceaux)"
            null -> "non testée (segment absent ou référence basse)"
        }
        fun cutVerdict(part: String): String = when (holds(part)) {
            true -> "écartée comme nécessaire (la boucle tient " +
                "sans elle)"
            false -> "prouvée nécessaire en contexte (sa coupure " +
                "fait chuter la boucle)"
            null -> "non testée (segment absent ou référence basse)"
        }
        out += "- hypothèses pulse/couche (prouvée / écartée / non testée) :"
        hyp("squelette commun seul", aloneVerdict("Squelette seul"))
        hyp("pulse seul composé sans dessin", aloneVerdict("J : pulse seul"))
        hyp(
            "couche et taille constantes",
            aloneVerdict("D : couche et taille constantes")
        )
        hyp(
            "D minimal combiné (couche constante, squelette coupé)",
            aloneVerdict("D minimal combiné")
        )
        hyp(
            "taille constante seule sans couche (D minimal)",
            aloneVerdict("D minimal sans couche")
        )
        hyp("couche vide sans propriété", aloneVerdict("D couche vide"))
        hyp("couche alpha 0,99", aloneVerdict("D couche alpha"))
        hyp("couche clip forme constante", aloneVerdict("D couche clip"))
        hyp("couche ombre constante", aloneVerdict("D couche ombre"))
        hyp(
            "couche translation constante",
            aloneVerdict("D couche translation")
        )
        hyp("couche échelle constante", aloneVerdict("D couche échelle"))
        hyp(
            "dessin vide à la place de la couche",
            aloneVerdict("D dessin vide")
        )
        hyp(
            "pulse SideEffect seul",
            aloneVerdict("J pulse SideEffect seul")
        )
        hyp(
            "pulse DisposableEffect seul",
            aloneVerdict("J pulse DisposableEffect seul")
        )
        hyp(
            "pulse zone de fermeture seule",
            aloneVerdict("J pulse zone de fermeture seule")
        )
        hyp(
            "pulse visible dérivé seul",
            aloneVerdict("J pulse visible dérivé seul")
        )
        hyp(
            "SideEffect du pulse nécessaire",
            cutVerdict("J pulse sans SideEffect")
        )
        hyp(
            "zone de fermeture du pulse nécessaire",
            cutVerdict("J pulse sans zone de fermeture")
        )
        hyp(
            "visible dérivé du pulse nécessaire",
            cutVerdict("J pulse sans visible dérivé")
        )
        hyp("boîte sœur vide", aloneVerdict("J boîte sœur vide"))
        hyp(
            "boîte sœur couche alpha constante",
            aloneVerdict("J boîte sœur couche")
        )
        hyp(
            "boîte sœur dessin vide",
            aloneVerdict("J boîte sœur dessin")
        )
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
