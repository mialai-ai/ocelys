/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Compteur de pas (#29) : lecture du capteur matériel
 * TYPE_STEP_COUNTER, écran allumé seulement. Le capteur compte en
 * matériel ; l'écouteur est enregistré avec une latence de rapport
 * d'environ une minute (batching), donc le processeur n'est réveillé
 * qu'environ toutes les minutes, et seulement fonction activée,
 * permission accordée, capteur présent et écran allumé. Écran
 * éteint, urgence ou désactivation : écouteur retiré, rien ne
 * tourne ; au réveil, le total cumulé est relu et les pas faits
 * écran éteint sont récupérés. Aucune estimation accéléromètre,
 * aucun réseau, historique local borné (30 jours) jamais exporté.
 */

package com.agupta07505.smartisland.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.agupta07505.smartisland.model.StepAvailability
import com.agupta07505.smartisland.model.StepCounterSettings
import com.agupta07505.smartisland.model.StepCounterState
import com.agupta07505.smartisland.model.StepDay
import com.agupta07505.smartisland.model.StepDayMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object StepCounterController : SensorEventListener {

    /** Latence de rapport demandée : environ une lecture toutes les 15 secondes. */
    private const val REPORT_LATENCY_US = 15_000_000
    private const val MAX_HISTORY_DAYS = 30
    private const val PREFS = "ocelys_step_counter"

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(StepCounterState())
    val state: StateFlow<StepCounterState> = _state

    private var appContext: Context? = null
    private var registered = false
    private var snapshot = StepDayMath.Snapshot()
    private var history: List<StepDay> = emptyList()
    private var loaded = false
    private var lastReadingAt: Long = 0L
    private var lastEventTimestampNs: Long = 0L
    private var registrationGeneration: Int = 0
    private val diagnosticReadings = ArrayDeque<String>()

    /** Vrai si le téléphone a un capteur de pas matériel. */
    fun hasSensor(context: Context): Boolean {
        val manager = context.getSystemService(Context.SENSOR_SERVICE)
            as? SensorManager ?: return false
        return manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null
    }

    /** Permission accordée (ou inutile avant Android 10). */
    fun hasPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED

    /**
     * Point d'entrée unique, appelé par l'hôte gestes et les
     * réglages : arme ou désarme selon réglages, permission,
     * capteur et écran. Idempotent, aucun sondage.
     */
    @Synchronized
    fun update(
        context: Context,
        settings: StepCounterSettings,
        screenOn: Boolean
    ) {
        appContext = context.applicationContext
        ensureLoaded(context)
        if (!settings.enabled) {
            unregister(context)
            _state.value = StepCounterState(
                StepAvailability.Disabled, -1, history,
                lastReadingAt, snapshot.lastTotal, false, diagnosticSummary()
            )
            return
        }
        if (!hasSensor(context)) {
            unregister(context)
            _state.value = StepCounterState(
                StepAvailability.NoSensor, -1, history,
                lastReadingAt, snapshot.lastTotal, false, diagnosticSummary()
            )
            return
        }
        if (!hasPermission(context)) {
            unregister(context)
            _state.value = StepCounterState(
                StepAvailability.PermissionDenied, -1, history,
                lastReadingAt, snapshot.lastTotal, false, diagnosticSummary()
            )
            return
        }
        if (!screenOn) {
            // Rien écran éteint : écouteur retiré, dernière valeur
            // conservée pour l'affichage au réveil.
            unregister(context)
            return
        }
        register(context)
        if (_state.value.availability == StepAvailability.Disabled ||
            _state.value.availability == StepAvailability.PermissionDenied ||
            _state.value.availability == StepAvailability.NoSensor
        ) {
            _state.value = StepCounterState(
                if (snapshot.todaySteps >= 0 &&
                    snapshot.date == LocalDate.now().toString()
                ) {
                    StepAvailability.Ready
                } else {
                    StepAvailability.Waiting
                },
                if (snapshot.date == LocalDate.now().toString()) {
                    snapshot.todaySteps
                } else {
                    -1
                },
                history,
                lastReadingAt,
                snapshot.lastTotal,
                registered,
                diagnosticSummary()
            )
        } else if (_state.value.listening != registered) {
            _state.value = _state.value.copy(
                listening = registered, diagnostic = diagnosticSummary()
            )
        }
    }

    /** Arrêt complet : écran éteint, urgence, service arrêté. */
    @Synchronized
    fun stop(context: Context) {
        unregister(context)
    }

    @Synchronized
    private fun register(context: Context) {
        if (registered) return
        val manager = context.getSystemService(Context.SENSOR_SERVICE)
            as? SensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: return
        // Batching matériel : le capteur accumule, Android ne nous
        // réveille qu'environ toutes les minutes écran allumé.
        registered = runCatching {
            manager.registerListener(
                this, sensor,
                SensorManager.SENSOR_DELAY_NORMAL,
                REPORT_LATENCY_US,
                mainHandler
            )
        }.getOrDefault(false)
        if (registered) {
            registrationGeneration += 1
            // Récupère tout de suite le total cumulé déjà en
            // attente dans le capteur (réveil, ouverture réglages),
            // sans sondage : un flush borné par réarmement.
            runCatching { manager.flush(this) }
        }
    }

    @Synchronized
    private fun unregister(context: Context) {
        val wasRegistered = registered
        registered = false
        if (wasRegistered) registrationGeneration += 1
        val manager = context.getSystemService(Context.SENSOR_SERVICE)
            as? SensorManager ?: return
        // Toujours désenregistrer, même si notre drapeau croyait
        // l'écouteur absent : une seule écoute, jamais de doublon
        // survivant à un réarmement.
        runCatching { manager.unregisterListener(this) }
    }

    private fun diagnosticSummary(): String =
        diagnosticReadings.joinToString(" | ")

    private fun recordDiagnostic(entry: String) {
        diagnosticReadings.addLast(entry)
        while (diagnosticReadings.size > 12) {
            diagnosticReadings.removeFirst()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val value = event?.values?.firstOrNull() ?: return
        if (!value.isFinite() || value < 0f) return
        val context = appContext ?: return
        synchronized(this) {
            val now = System.currentTimeMillis()
            val total = value.toLong()
            if (!registered) {
                recordDiagnostic("$now total=$total ignore=desarme")
                return
            }
            val eventTimestamp = event.timestamp
            if (eventTimestamp > 0L &&
                eventTimestamp <= lastEventTimestampNs
            ) {
                recordDiagnostic(
                    "$now total=$total ignore=ancien-ou-doublon " +
                        "gen=$registrationGeneration"
                )
                _state.value = _state.value.copy(
                    diagnostic = diagnosticSummary()
                )
                return
            }
            if (eventTimestamp > 0L) {
                lastEventTimestampNs = eventTimestamp
            }
            ensureLoaded(context)
            val beforeTotal = snapshot.lastTotal
            val beforeSteps = snapshot.todaySteps
            val result = StepDayMath.onReading(
                snapshot,
                LocalDate.now().toString(),
                total
            )
            snapshot = result.snapshot
            result.closedDay?.let { closed ->
                history = (listOf(closed) +
                    history.filter { it.date != closed.date })
                    .sortedByDescending { it.date }
                    .take(MAX_HISTORY_DAYS)
            }
            lastReadingAt = now
            recordDiagnostic(
                "$now total=$total deltaTotal=" +
                    "${if (beforeTotal >= 0) total - beforeTotal else 0} " +
                    "pas=$beforeSteps->${result.todaySteps} " +
                    "gen=$registrationGeneration"
            )
            persist(context)
            _state.value = StepCounterState(
                StepAvailability.Ready, result.todaySteps, history,
                lastReadingAt, snapshot.lastTotal, registered,
                diagnosticSummary()
            )
        }
    }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        snapshot = StepDayMath.Snapshot(
            date = prefs.getString("date", "") ?: "",
            baselineTotal = prefs.getLong("baselineTotal", -1L),
            lastTotal = prefs.getLong("lastTotal", -1L),
            todaySteps = prefs.getInt("todaySteps", -1)
        )
        lastReadingAt = prefs.getLong("lastReadingAt", 0L)
        history = runCatching {
            val array = JSONArray(prefs.getString("history", "[]") ?: "[]")
            (0 until minOf(array.length(), MAX_HISTORY_DAYS))
                .mapNotNull { index ->
                    val obj = array.optJSONObject(index) ?: return@mapNotNull null
                    val date = obj.optString("date", "")
                    val steps = obj.optInt("steps", -1)
                    if (date.isBlank() || steps < 0) null
                    else StepDay(date, steps)
                }
        }.getOrDefault(emptyList())
    }

    private fun persist(context: Context) {
        val array = JSONArray().apply {
            history.take(MAX_HISTORY_DAYS).forEach { day ->
                put(JSONObject().apply {
                    put("date", day.date)
                    put("steps", day.steps)
                })
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("date", snapshot.date)
            .putLong("baselineTotal", snapshot.baselineTotal)
            .putLong("lastTotal", snapshot.lastTotal)
            .putInt("todaySteps", snapshot.todaySteps)
            .putLong("lastReadingAt", lastReadingAt)
            .putString("history", array.toString())
            .apply()
    }
}
