/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */
package com.agupta07505.smartisland.data

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * BUG-005 (tactile totalement bloqué) : arrêt d'urgence des overlays par
 * séquence de touches volume. L'ancienne combinaison Volume haut + bas
 * maintenus est abandonnée : sur l'appareil de test elle ouvre le menu
 * d'accessibilité du système, donc elle ne peut pas servir d'urgence.
 * Séquence par défaut, la plus sûre et sans conflit système connu :
 * alternance Haut, Bas répété trois fois (six appuis) en
 * 15 secondes maximum, sans rapidité. Miai a demandé trois
 * itérations au lieu de deux le 2026-12-27, après des urgences
 * déclenchées par erreur en réglant le volume. Deux autres
 * séquences sont proposées dans le diagnostic, au choix.
 * Persistant : les overlays restent coupés jusqu'à réactivation manuelle.
 */
enum class EmergencySequence {
    Alternating,
    TripleDown,
    HoldDown
}

data class EmergencyDiagnostic(
    val serviceConnected: Boolean = false,
    val filterKeyEventsActive: Boolean = false,
    val volumeUpPressed: Boolean = false,
    val volumeDownPressed: Boolean = false,
    val lastKeyLabel: String = "",
    val lastKeyAtMs: Long = 0L,
    val sequenceProgress: Int = 0,
    val sequenceTarget: Int = 6,
    val lastTriggerAtMs: Long = 0L
)

/** Détecteur pur de séquences volume, sans Android, testable. */
class EmergencySequenceDetector {
    private var progress = 0
    private var startedAtMs = 0L
    private var holdStartedAtMs = 0L

    val currentProgress: Int get() = progress

    fun target(sequence: EmergencySequence): Int = when (sequence) {
        EmergencySequence.Alternating -> 6
        EmergencySequence.TripleDown -> 3
        EmergencySequence.HoldDown -> 1
    }

    fun reset() {
        progress = 0
        startedAtMs = 0L
        holdStartedAtMs = 0L
    }

    fun onKeyDown(sequence: EmergencySequence, isUp: Boolean, nowMs: Long): Boolean {
        return when (sequence) {
            EmergencySequence.Alternating -> {
                if (progress > 0 && nowMs - startedAtMs > ALTERNATING_WINDOW_MS) progress = 0
                if (isUp == (progress % 2 == 0)) {
                    if (progress == 0) startedAtMs = nowMs
                    progress++
                } else {
                    progress = if (isUp) 1 else 0
                    if (progress == 1) startedAtMs = nowMs
                }
                if (progress >= 6) {
                    reset()
                    true
                } else false
            }
            EmergencySequence.TripleDown -> {
                if (isUp) {
                    reset()
                    false
                } else {
                    if (progress > 0 && nowMs - startedAtMs > TRIPLE_WINDOW_MS) progress = 0
                    if (progress == 0) startedAtMs = nowMs
                    progress++
                    if (progress >= 3) {
                        reset()
                        true
                    } else false
                }
            }
            EmergencySequence.HoldDown -> {
                if (isUp) {
                    reset()
                    false
                } else {
                    holdStartedAtMs = nowMs
                    progress = 1
                    false
                }
            }
        }
    }

    fun onKeyUp(sequence: EmergencySequence, isUp: Boolean) {
        if (sequence == EmergencySequence.HoldDown && !isUp) reset()
    }

    fun holdReached(nowMs: Long): Boolean =
        holdStartedAtMs > 0L && nowMs - holdStartedAtMs >= HOLD_MS

    companion object {
        const val ALTERNATING_WINDOW_MS = 15_000L
        const val TRIPLE_WINDOW_MS = 1_800L
        const val HOLD_MS = 3_000L
    }
}

object EmergencyStop {
    const val ACTION_REACTIVATE = "dev.miai.orbittouch.REACTIVATE_OVERLAYS"
    const val ACTION_TEST_STOP = "dev.miai.orbittouch.TEST_EMERGENCY_STOP"
    private const val PREFS = "ocelys_emergency"
    private const val KEY = "stopped"
    private const val KEY_SEQUENCE = "sequence"
    private val _stopped = MutableStateFlow(false)
    val stopped: StateFlow<Boolean> = _stopped
    private val _diagnostic = MutableStateFlow(EmergencyDiagnostic())
    val diagnostic: StateFlow<EmergencyDiagnostic> = _diagnostic
    private val _sequence = MutableStateFlow(EmergencySequence.Alternating)
    val sequence: StateFlow<EmergencySequence> = _sequence
    @Volatile private var loaded = false

    fun isStopped(context: Context): Boolean {
        if (!loaded) {
            val prefs = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            _stopped.value = prefs.getBoolean(KEY, false)
            _sequence.value = EmergencySequence.entries.firstOrNull {
                it.name == prefs.getString(KEY_SEQUENCE, null)
            } ?: EmergencySequence.Alternating
            loaded = true
        }
        return _stopped.value
    }

    fun currentSequence(context: Context): EmergencySequence {
        isStopped(context)
        return _sequence.value
    }

    fun setSequence(context: Context, sequence: EmergencySequence) {
        isStopped(context)
        _sequence.value = sequence
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SEQUENCE, sequence.name).apply()
    }

    fun setStopped(context: Context, value: Boolean) {
        loaded = true
        _stopped.value = value
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY, value).apply()
    }

    fun updateDiagnostic(transform: (EmergencyDiagnostic) -> EmergencyDiagnostic) {
        _diagnostic.value = transform(_diagnostic.value)
    }

    fun requestReactivate(context: Context) {
        setStopped(context, false)
        context.sendBroadcast(
            Intent(ACTION_REACTIVATE).setPackage(context.packageName)
        )
    }

    /** Test sans danger depuis le diagnostic : même arrêt, réactivable ici. */
    fun requestTestStop(context: Context) {
        context.sendBroadcast(
            Intent(ACTION_TEST_STOP).setPackage(context.packageName)
        )
    }
}
