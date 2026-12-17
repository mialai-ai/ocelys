/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Intégrations locales opt-in (nuit 1.0.0-refonte.15) :
 * - applications récentes suivies localement par le service
 *   d'accessibilité déjà actif (aucun usage-stats, aucun réseau) ;
 * - Breezy Weather via son partage de données Gadgetbridge
 *   (broadcast local, températures en kelvin) ;
 * - Tasks.org via son fournisseur de contenu OpenTasks
 *   (content://org.tasks.opentasks/tasks, lecture seule).
 * Aucune donnée inventée : app absente ou permission refusée =
 * état vide honnête. Breezy Weather : LGPL-3.0, Tasks.org : GPL-3.0,
 * inspiration Kvaesitso (aucun code repris).
 */

package com.agupta07505.smartisland.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.agupta07505.smartisland.data.ToolsStore
import org.json.JSONObject
import kotlin.math.roundToInt

/** Applications récentes, suivies localement si l'opt-in est actif. */
object RecentAppsStore {
    private const val PREFS = "ocelys_recent_apps"
    private const val KEY = "packages"
    private const val MAX = 12
    @Volatile private var trackingCache: Boolean? = null
    @Volatile private var cacheAtMs: Long = 0L

    fun record(context: Context, packageName: String?) {
        val pkg = packageName?.takeIf { it.isNotBlank() } ?: return
        if (pkg == context.packageName) return
        val now = System.currentTimeMillis()
        val tracking = trackingCache?.takeIf { now - cacheAtMs < 30_000L }
            ?: ToolsStore.load(context).recentsTrackingEnabled.also {
                trackingCache = it
                cacheAtMs = now
            }
        if (!tracking) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getString(KEY, "").orEmpty()
            .split("\n").filter { it.isNotBlank() }
        if (current.firstOrNull() == pkg) return
        val next = (listOf(pkg) + current.filter { it != pkg }).take(MAX)
        prefs.edit().putString(KEY, next.joinToString("\n")).apply()
    }

    fun list(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty()
            .split("\n").filter { it.isNotBlank() }.take(MAX)

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }
}

data class BreezyWeather(
    val location: String,
    val tempCelsius: Int?,
    val condition: String,
    val minCelsius: Int?,
    val maxCelsius: Int?,
    val humidity: Int?,
    val updatedAtMs: Long,
    val conditionCode: Int? = null,
    val feelsLikeCelsius: Int? = null,
    val windKmh: Float? = null,
    val windDirectionDeg: Int? = null,
    val uvIndex: Float? = null,
    val precipProbability: Int? = null,
    val sunriseSec: Long = 0L,
    val sunsetSec: Long = 0L
)

object BreezyStore {
    const val PACKAGE = "org.breezyweather"
    private const val PREFS = "ocelys_breezy"
    private const val KEY = "weather_json"

    fun installed(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun save(context: Context, json: String) {
        // Borné : on ne garde que le JSON du premier lieu.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, json.take(16_384))
            .putLong("at", System.currentTimeMillis()).apply()
    }

    fun load(context: Context): BreezyWeather? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null) ?: return null
        return runCatching {
            val json = JSONObject(raw)
            fun kelvinToCelsius(key: String): Int? {
                val value = json.optDouble(key, Double.NaN)
                if (value.isNaN() || value <= 0.0) return null
                return (value - 273.15).roundToInt()
            }
            fun firstDouble(vararg keys: String): Double? {
                for (key in keys) {
                    val value = json.optDouble(key, Double.NaN)
                    if (!value.isNaN()) return value
                }
                return null
            }
            fun firstLong(vararg keys: String): Long {
                for (key in keys) {
                    val value = json.optLong(key, 0L)
                    if (value > 0L) return value
                }
                return 0L
            }
            // Gadgetbridge wind speed is km/h in current Breezy exports;
            // accept the alternate key spellings without inventing data.
            val wind = firstDouble("windSpeed", "currentWindSpeed", "wind_speed")
                ?.takeIf { it >= 0.0 }?.toFloat()
            BreezyWeather(
                location = json.optString("location", "").take(80),
                tempCelsius = kelvinToCelsius("currentTemp"),
                condition = json.optString("currentCondition", "").take(120),
                minCelsius = kelvinToCelsius("todayMinTemp"),
                maxCelsius = kelvinToCelsius("todayMaxTemp"),
                humidity = json.optInt("currentHumidity", -1).takeIf { it in 0..100 },
                updatedAtMs = prefs.getLong("at", 0L),
                conditionCode = json.optInt("currentConditionCode", Int.MIN_VALUE)
                    .takeIf { it != Int.MIN_VALUE },
                feelsLikeCelsius = kelvinToCelsius("feelsLikeTemp")
                    ?: kelvinToCelsius("currentFeelsLikeTemp"),
                windKmh = wind,
                windDirectionDeg = firstDouble("windDirection", "currentWindDirection")
                    ?.roundToInt()?.takeIf { it in 0..360 },
                uvIndex = firstDouble("uvIndex", "currentUvIndex")
                    ?.takeIf { it >= 0.0 }?.toFloat(),
                precipProbability = json.optInt("precipProbability", -1)
                    .takeIf { it in 0..100 },
                sunriseSec = firstLong("sunrise", "sunriseTime"),
                sunsetSec = firstLong("sunset", "sunsetTime")
            )
        }.getOrNull()
    }
}

/**
 * Reçoit le partage de données de Breezy Weather (format Gadgetbridge).
 * Ne stocke rien si le panneau/carte Breezy n'est pas activé.
 */
class BreezyWeatherReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val tools = ToolsStore.load(context)
        if (!tools.breezyPanelEnabled) return
        val json = intent.getStringExtra("WeatherJson")?.takeIf { it.isNotBlank() }
            ?: return
        BreezyStore.save(context, json)
    }

    companion object {
        const val ACTION = "nodomain.freeyourgadget.gadgetbridge.ACTION_GENERIC_WEATHER"
    }
}

data class TasksOrgTask(val title: String, val dueMs: Long?)

object TasksOrgReader {
    const val PACKAGE = "org.tasks"
    const val PERMISSION = "org.tasks.permission.READ_TASKS"
    private val TASKS_URI: Uri = Uri.parse("content://org.tasks.opentasks/tasks")
    @Volatile private var cache: List<TasksOrgTask> = emptyList()
    @Volatile private var cacheAtMs: Long = 0L

    fun installed(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** Tâches non terminées, échéance la plus proche d'abord. Lecture seule. */
    fun upcoming(context: Context, limit: Int = 12): List<TasksOrgTask> {
        if (!installed(context) || !hasPermission(context)) return emptyList()
        val now = System.currentTimeMillis()
        if (now - cacheAtMs < 60_000L && cache.isNotEmpty()) return cache.take(limit)
        val result = runCatching {
            val tasks = mutableListOf<TasksOrgTask>()
            context.contentResolver.query(
                TASKS_URI,
                arrayOf("title", "due", "status"),
                "status IS NULL OR status < 2",
                null,
                "due ASC"
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex("title")
                val dueIdx = cursor.getColumnIndex("due")
                while (cursor.moveToNext() && tasks.size < 64) {
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx) else null
                    if (title.isNullOrBlank()) continue
                    val due = if (dueIdx >= 0 && !cursor.isNull(dueIdx)) {
                        cursor.getLong(dueIdx).takeIf { it > 0L }
                    } else null
                    tasks += TasksOrgTask(title.take(200), due)
                }
            }
            tasks.sortedWith(compareBy({ it.dueMs == null }, { it.dueMs ?: Long.MAX_VALUE }))
        }.getOrDefault(emptyList())
        cache = result
        cacheAtMs = now
        return result.take(limit)
    }
}
