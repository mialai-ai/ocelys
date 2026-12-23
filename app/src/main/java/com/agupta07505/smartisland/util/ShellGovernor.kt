package com.agupta07505.smartisland.util

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
 * couche, ombre, clip) par la configuration statique mesurée en
 * chute en 1.11.55 (taille fixe, fond dessiné sans état, contenu
 * et gestes inchangés). Dégel sur événement réel (notification,
 * touche, expansion, orientation, réglages, écran) ou après
 * [ShellFrameGovernorRules.MAX_FREEZE_MS].
 *
 * Chaque déclenchement et dégel laisse une trace horodatée
 * persistée (bornée), relue par le rapport diagnostic même si le
 * diagnostic était coupé au moment du gel.
 */
object ShellGovernor {
    private val logic = ShellFrameGovernorLogic()
    private var baseline: BatteryDiagnostics.GovernorBaseline? = null
    private var appContext: Context? = null
    private var contextKey: String? = null
    private var frozenContextKey: String? = null
    private val traces = ArrayDeque<String>()
    private var tracesLoaded = false

    var frozen: FrozenShell? by mutableStateOf(null)
        private set

    /** Contexte courant + accès persistance, posé en composition. */
    @Synchronized
    fun bind(context: Context, key: String) {
        if (appContext == null) {
            appContext = context.applicationContext
            loadTraces()
        }
        if (key != contextKey) {
            val changed = contextKey != null
            contextKey = key
            if (changed && frozen != null && key != frozenContextKey) {
                unfreezeLocked("événement réel (contexte changé)")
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
            if (logic.windowJustStarted) {
                baseline = BatteryDiagnostics.captureGovernorBaseline()
            }
            verdict
        } ?: return
        synchronized(this) {
            if (frozen != null) return
            frozenContextKey = contextKey
            frozen = FrozenShell(
                widthDp, heightDp, offsetXDp, offsetYDp,
                radiusDp, topRoundness, surfaceAlpha,
                SystemClock.elapsedRealtime()
            )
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
                    "${trip.signature.scaleYMilli} millièmes ; $delta. " +
                    "Coque figée en état statique (taille fixe, sans " +
                    "couche/ombre/clip/taille animée) jusqu'au prochain " +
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
        if (frozen == null) return
        frozen = null
        frozenContextKey = null
        logic.reset()
        baseline = null
        val stamp = SimpleDateFormat(
            "dd/MM/yyyy HH:mm:ss", Locale.FRANCE
        ).format(Date())
        addTraceLocked("dégel $stamp : $reason, enveloppe normale reprise.")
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
    private const val MAX_TRACES = 24
}
