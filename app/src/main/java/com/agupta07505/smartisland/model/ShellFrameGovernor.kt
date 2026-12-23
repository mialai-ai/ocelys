package com.agupta07505.smartisland.model

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * BUG-020 (consommation batterie élevée), 1.11.56 : coupe-circuit
 * de la coque. Les mesures 1.11.54/1.11.55 prouvent une boucle
 * ~60 dessins/s écran allumé qu'aucune pièce seule n'explique :
 * couche constante, taille constante, dessin vide et pulse composé
 * sans dessiner tiennent chacun, chaque pièce du pulse retirée
 * chute, le squelette chute. Stratégie de Miai : rendre le bug
 * caché inoffensif ou traçable plutôt que demander d'autres tests.
 *
 * Ce gouverneur compte les exécutions de la couche de coque
 * pendant que toutes ses entrées quantifiées sont constantes et
 * au repos (signature inchangée, aucun geste, aucune transition,
 * aucun pulse, carte fermée). Une animation légitime change la
 * signature (taille, position, échelle, alpha) ou sort du repos :
 * elle réinitialise la fenêtre et n'est jamais gelée. Le
 * visualiseur (~18 img/s) reste sous le seuil ; le texte
 * défilant du pulse, fluide au vsync à taille constante, est
 * exclu du comptage par l'éligibilité (1.11.57), comme la carte
 * développée et ses défilements, la musique en lecture
 * (visualiseur ~18 img/s) et les modes à compteur visible
 * (minuteur, chrono, enregistrement, appel, 1.11.58). Au-delà du
 * seuil soutenu, la coque passe en état statique jusqu'au
 * prochain événement réel ou l'expiration du gel, avec trace.
 *
 * Rapport 1.11.57 de Miai (8 min 18 écran allumé, CPU 63,6 %
 * d'un cœur, île 58,9 dessins/s) : le gel coupait bien
 * l'enveloppe (coque/ombre/clip ~2 100 exécutions) mais
 * l'intérieur replié continuait à ~60/s (boîtes glyphe/valeur,
 * face stabilisée, alpha d'échange, masque caméra, taille du
 * contenu, surface, sink ancêtre : ~29 200 chacun), sans
 * écriture d'état proportionnelle (minutes 2-8 : 0 à 90
 * écritures/min) ni recomposition (11). Le gel 1.11.58 couvre
 * donc aussi l'intérieur : contenu replié direct sans pile
 * animée (ni taille layout, ni masque, ni face/échange, ni
 * boîtes à lecture pulse), gate ambiant fermé sur le contenu,
 * préchauffage de carte et sink ancêtre coupés, gestes et
 * visible inchangés. Si la boucle survit malgré tout, la trace
 * de dégel nomme dessins/CPU/couches pendant le gel.
 */
object ShellFrameGovernorRules {
    /** Fenêtre d'observation avant verdict (ms). */
    const val WINDOW_MS: Long = 3_000L

    /**
     * Seuil : dessins/s soutenus à entrées constantes, au-dessus
     * du visualiseur (~18/s) et des textes défilants, très en
     * dessous de la boucle mesurée (~60/s).
     */
    const val THRESHOLD_PER_SEC: Float = 38f

    /** Gel maximal avant réessai automatique (ms). */
    const val MAX_FREEZE_MS: Long = 120_000L

    /** Identité de couche : aucun déplacement, échelle 1, opaque. */
    fun isIdentity(
        translationXPx: Float,
        translationYPx: Float,
        scaleX: Float,
        scaleY: Float,
        alpha: Float
    ): Boolean =
        abs(translationXPx) < 0.5f && abs(translationYPx) < 0.5f &&
            abs(scaleX - 1f) < 0.001f && abs(scaleY - 1f) < 0.001f &&
            alpha >= 0.999f

    /** Repos strict de la coque, conditions du comptage. */
    fun atRest(
        expanded: Boolean,
        swapActive: Boolean,
        edgeLayout: Boolean,
        alpha: Float,
        scaleX: Float,
        scaleY: Float,
        pull: Float,
        mergeAtRest: Boolean,
        holdGlow: Float,
        lockCue: Float,
        dragXPx: Float,
        dragYPx: Float,
        slideXDp: Float,
        slideYDp: Float
    ): Boolean =
        !expanded && !swapActive && !edgeLayout &&
            alpha >= 0.999f &&
            abs(scaleX - 1f) < 0.002f && abs(scaleY - 1f) < 0.002f &&
            pull == 0f && mergeAtRest &&
            holdGlow == 0f && lockCue == 0f &&
            dragXPx == 0f && dragYPx == 0f &&
            slideXDp == 0f && slideYDp == 0f

    fun shouldUnfreeze(
        nowMs: Long,
        frozenAtMs: Long,
        contextChanged: Boolean
    ): Boolean =
        contextChanged || nowMs - frozenAtMs >= MAX_FREEZE_MS
}

/**
 * Signature quantifiée des entrées de la coque pendant une
 * fenêtre : si elle change, du mouvement légitime a eu lieu et la
 * fenêtre repart de zéro.
 */
data class ShellRestSignature(
    val widthPx: Int,
    val heightPx: Int,
    val translationXPx: Int,
    val translationYPx: Int,
    val alphaMilli: Int,
    val scaleXMilli: Int,
    val scaleYMilli: Int
) {
    companion object {
        fun of(
            widthPx: Float,
            heightPx: Float,
            translationXPx: Float,
            translationYPx: Float,
            alpha: Float,
            scaleX: Float,
            scaleY: Float
        ): ShellRestSignature = ShellRestSignature(
            widthPx.roundToInt(),
            heightPx.roundToInt(),
            translationXPx.roundToInt(),
            translationYPx.roundToInt(),
            (alpha * 1000f).roundToInt(),
            (scaleX * 1000f).roundToInt(),
            (scaleY * 1000f).roundToInt()
        )
    }
}

/**
 * BUG-020 (1.11.58) : contexte du gel champ par champ, pour que
 * la trace de dégel nomme exactement ce qui a changé (avant :
 * « contexte changé » sans dire quoi, impossible de distinguer un
 * vrai événement d'un champ qui bouge tout seul). Pur et testable ;
 * les valeurs sont déjà des chaînes lisibles bornées par
 * l'appelant, aucune donnée de notification n'y entre (clés
 * comptées, jamais titre ni texte).
 */
object GovernorContextDiff {
    /**
     * Diff lisible entre le contexte figé au gel et le contexte
     * courant : « carte développée : non → oui ; pulse : aucun →
     * abc ». Chaîne vide si rien n'a changé.
     */
    fun format(
        frozen: List<Pair<String, String>>,
        current: List<Pair<String, String>>
    ): String {
        val now = current.toMap()
        val parts = frozen.mapNotNull { (name, before) ->
            val after = now[name] ?: return@mapNotNull "$name : $before → (absent)"
            if (after == before) null else "$name : $before → $after"
        }
        val frozenNames = frozen.map { it.first }.toSet()
        val added = current.filter { it.first !in frozenNames }
            .map { (name, value) -> "$name : (absent) → $value" }
        return (parts + added).joinToString(" ; ")
    }
}

/** Verdict du gouverneur : la boucle est prouvée sur la fenêtre. */
data class ShellGovernorTrip(
    val frames: Int,
    val windowMs: Long,
    val ratePerSec: Float,
    val signature: ShellRestSignature
)

/**
 * Logique pure du comptage, testable sans Android. Un seul fil
 * (dessin) l'appelle en pratique ; aucun état Compose ici.
 */
class ShellFrameGovernorLogic(
    private val windowMs: Long = ShellFrameGovernorRules.WINDOW_MS,
    private val thresholdPerSec: Float =
        ShellFrameGovernorRules.THRESHOLD_PER_SEC
) {
    private var windowStartMs: Long = -1L
    private var frames: Int = 0
    private var signature: ShellRestSignature? = null

    /** Vrai au premier cadre d'une nouvelle fenêtre (base trace). */
    var windowJustStarted: Boolean = false
        private set

    fun reset() {
        windowStartMs = -1L
        frames = 0
        signature = null
        windowJustStarted = false
    }

    /**
     * Un cadre de couche. [eligible] faux (hors repos, animation
     * légitime, diagnostic en bissection) réinitialise. Rend le
     * verdict quand le seuil est franchi sur toute la fenêtre.
     */
    fun onFrame(
        nowMs: Long,
        eligible: Boolean,
        frameSignature: ShellRestSignature
    ): ShellGovernorTrip? {
        windowJustStarted = false
        if (!eligible) {
            reset()
            return null
        }
        if (windowStartMs < 0L || signature != frameSignature) {
            windowStartMs = nowMs
            frames = 1
            signature = frameSignature
            windowJustStarted = true
            return null
        }
        frames++
        val elapsed = nowMs - windowStartMs
        if (elapsed < windowMs) return null
        val rate = frames * 1000f / elapsed.coerceAtLeast(1L)
        val trip = if (rate > thresholdPerSec) {
            ShellGovernorTrip(frames, elapsed, rate, frameSignature)
        } else null
        // Fenêtre suivante dans les deux cas : après un gel le
        // comptage repart proprement au dégel.
        windowStartMs = nowMs
        frames = 1
        windowJustStarted = true
        return trip
    }
}
