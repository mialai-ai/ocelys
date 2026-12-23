package com.agupta07505.smartisland.util

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.agupta07505.smartisland.model.GovernorContextDiff
import com.agupta07505.smartisland.model.ShellFrameGovernorLogic
import com.agupta07505.smartisland.model.ShellFrameGovernorRules
import com.agupta07505.smartisland.model.ShellRestSignature
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** État statique figé de la coque pendant un gel du gouverneur. */
data class FrozenShell(
    val widthDp: Float,
    val heightDp: Float,
    val offsetXDp: Float,
    val offsetYDp: Float,
    val radiusDp: Float,
    val topRoundness: Float,
    val surfaceAlpha: Float,
    val frozenAtMs: Long
)

/**
 * BUG-020 (1.11.56) : coupe-circuit runtime de la coque (voir
 * [ShellFrameGovernorLogic] pour la logique pure et le pourquoi).
 *
 * Coût normal : un appel par exécution de la couche de coque,
 * quelques comparaisons d'entiers, aucune allocation tant que la
 * fenêtre ne démarre pas. Au déclenchement, [frozen] devient non
 * nul : la composition remplace l'enveloppe animée (taille animée,
 * couche, ombre, clip) et, depuis 1.11.58, la pile animée du
 * contenu replié (le rapport 1.11.57 de Miai prouve que
 * l'intérieur continuait à ~60/s pendant le gel) par la
 * configuration statique, contenu et gestes inchangés. Dégel sur
 * événement réel (notification, touche, expansion, orientation,
 * réglages, écran, pulse, plein écran, mode) ou après
 * [ShellFrameGovernorRules.MAX_FREEZE_MS].
 *
 * Chaque déclenchement et dégel laisse une trace horodatée
 * persistée (bornée), relue par le rapport diagnostic même si le
 * diagnostic était coupé au moment du gel. Diagnostic activé, la
 * trace nomme aussi dessins/CPU/couches/écrivains de la fenêtre
 * de déclenchement puis de tout le gel, et le dégel nomme le
 * champ de contexte qui a changé, valeur avant → après.
 * Diagnostic coupé : aucune de ces mesures n'est capturée.
 */
object ShellGovernor {
    private val logic = ShellFrameGovernorLogic()
    private var baseline: BatteryDiagnostics.GovernorBaseline? = null
    private var freezeBaseline: BatteryDiagnostics.GovernorBaseline? = null
    private var appContext: Context? = null
    private var contextFields: List<Pair<String, String>>? = null
    private var frozenContextFields: List<Pair<String, String>>? = null
    private val traces = ArrayDeque<String>()
    private var tracesLoaded = false

    var frozen: FrozenShell? by mutableStateOf(null)
        private set

    /**
     * Contexte courant champ par champ + accès persistance, posé
     * en composition. Un champ qui change pendant un gel dégèle,
     * et la trace dit lequel (1.11.58).
     */
    @Synchronized
    fun bind(context: Context, fields: List<Pair<String, String>>) {
        if (appContext == null) {
            appContext = context.applicationContext
            loadTraces()
        }
        val previous = contextFields
        contextFields = fields
        if (previous != null && frozen != null) {
            val frozenFields = frozenContextFields ?: previous
            val diff = GovernorContextDiff.format(frozenFields, fields)
            if (diff.isNotEmpty()) {
                unfreezeLocked("événement réel (contexte changé : $diff)")
            }
        }
    }

    /**
     * Un cadre de la couche de coque, phase dessin. Les valeurs
     * figées sont des primitifs : [FrozenShell] n'est construit
     * qu'au déclenchement, aucune allocation par cadre.
     */
    fun onShellFrame(
        eligible: Boolean,
        signature: ShellRestSignature,
        contextLabel: String,
        widthDp: Float,
        heightDp: Float,
        offsetXDp: Float,
        offsetYDp: Float,
        radiusDp: Float,
        topRoundness: Float,
        surfaceAlpha: Float
    ) {
        if (frozen != null) return
        val now = SystemClock.elapsedRealtime()
        val trip = synchronized(this) {
            val verdict = logic.onFrame(now, eligible, signature)
            // BUG-020 (1.11.58) : au cadre du déclenchement, la
            // logique rouvre une fenêtre (windowJustStarted) ; ne
            // pas recapturer la base à cet instant, sinon le delta
            // de la trace vaut ~0 (« top couches : aucune » dans
            // le rapport 1.11.57 alors que la coque tournait à
            // 60/s). La base reste celle du début de fenêtre.
            if (logic.windowJustStarted && verdict == null) {
                baseline = BatteryDiagnostics.captureGovernorBaseline()
            }
            verdict
        } ?: return
        synchronized(this) {
            if (frozen != null) return
            frozenContextFields = contextFields
            frozen = FrozenShell(
                widthDp, heightDp, offsetXDp, offsetYDp,
                radiusDp, topRoundness, surfaceAlpha,
                SystemClock.elapsedRealtime()
            )
            // Base du gel lui-même : le dégel mesurera dessins,
            // CPU et couches pendant tout le gel (diagnostic
            // seulement, null sinon).
            freezeBaseline = BatteryDiagnostics.captureGovernorBaseline()
            val stamp = SimpleDateFormat(
                "dd/MM/yyyy HH:mm:ss", Locale.FRANCE
            ).format(Date())
            val rate = String.format(Locale.FRANCE, "%.1f", trip.ratePerSec)
            val seconds = String.format(
                Locale.FRANCE, "%.1f", trip.windowMs / 1000f
            )
            val delta = BatteryDiagnostics.formatGovernorDelta(
                baseline, trip.windowMs / 1000f
            )
            val contextLine = frozenContextFields
                ?.joinToString(", ") { "${it.first}=${it.second}" }
                ?: "contexte inconnu"
            addTraceLocked(
                "gel $stamp : $rate dessins/s de coque pendant " +
                    "${seconds} s à entrées constantes " +
                    "(seuil ${ShellFrameGovernorRules.THRESHOLD_PER_SEC}/s), " +
                    "contexte $contextLabel, signature " +
                    "${trip.signature.widthPx}x${trip.signature.heightPx} px, " +
                    "translation ${trip.signature.translationXPx}," +
                    "${trip.signature.translationYPx} px, " +
                    "alpha ${trip.signature.alphaMilli}/1000, " +
                    "échelle ${trip.signature.scaleXMilli}/" +
                    "${trip.signature.scaleYMilli} millièmes ; $delta ; " +
                    "contexte figé : $contextLine. " +
                    "Coque et contenu replié figés en état statique " +
                    "(taille fixe, une couche graphique constante " +
                    "unique coque+contenu, sans ombre/clip/taille " +
                    "animée ni pile animée du contenu, gate ambiant " +
                    "fermé sur le contenu et les compagnons visibles, " +
                    "préchauffage, sink, pulse, Face ID, île-widget " +
                    "fermée, poignée, pastilles et " +
                    "carillon/moments/météo non composés, gestes " +
                    "inchangés) jusqu'au prochain " +
                    "événement réel ou " +
                    "${ShellFrameGovernorRules.MAX_FREEZE_MS / 1000} s."
            )
            baseline = null
        }
    }

    /** Dégel explicite (expiration, écran, urgence). */
    @Synchronized
    fun unfreeze(reason: String) = unfreezeLocked(reason)

    private fun unfreezeLocked(reason: String) {
        val wasFrozen = frozen ?: return
        frozen = null
        frozenContextFields = null
        logic.reset()
        baseline = null
        val stamp = SimpleDateFormat(
            "dd/MM/yyyy HH:mm:ss", Locale.FRANCE
        ).format(Date())
        val heldSeconds =
            (SystemClock.elapsedRealtime() - wasFrozen.frozenAtMs) / 1000f
        val held = String.format(Locale.FRANCE, "%.1f", heldSeconds)
        val stats = freezeBaseline?.let {
            BatteryDiagnostics.formatGovernorDelta(it, heldSeconds)
        } ?: "diagnostic coupé pendant le gel, dessins/CPU/couches " +
            "du gel non mesurés"
        freezeBaseline = null
        addTraceLocked(
            "dégel $stamp : $reason, enveloppe normale reprise. " +
                "Gel tenu $held s ; pendant le gel : $stats."
        )
    }

    /**
     * Gel en cours mesuré en direct pour le rapport diagnostic ;
     * null hors gel ou diagnostic coupé au moment du gel.
     */
    @Synchronized
    fun freezeStatsLine(): String? {
        val current = frozen ?: return null
        val base = freezeBaseline ?: return "diagnostic coupé au " +
            "moment du gel, dessins/CPU/couches du gel non mesurés"
        val heldSeconds =
            (SystemClock.elapsedRealtime() - current.frozenAtMs) / 1000f
        val held = String.format(Locale.FRANCE, "%.1f", heldSeconds)
        return "tenu $held s jusqu'ici ; " +
            BatteryDiagnostics.formatGovernorDelta(base, heldSeconds)
    }

    @Synchronized
    fun tracesSnapshot(): List<String> {
        if (!tracesLoaded) loadTraces()
        return traces.toList()
    }

    private fun addTraceLocked(line: String) {
        traces.addLast(line)
        while (traces.size > MAX_TRACES) traces.removeFirst()
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(KEY_TRACES, traces.joinToString("\n"))
            ?.apply()
    }

    private fun loadTraces() {
        tracesLoaded = true
        val saved = appContext
            ?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            ?.getString(KEY_TRACES, null) ?: return
        traces.clear()
        saved.lineSequence().filter { it.isNotBlank() }
            .forEach { traces.addLast(it) }
        while (traces.size > MAX_TRACES) traces.removeFirst()
    }

    private const val PREFS = "ocelys_shell_governor"
    private const val KEY_TRACES = "traces"
    private const val MAX_TRACES = 32
}
