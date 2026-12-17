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
 * - Tasks.org en lecture seule locale : API v0 récente
 *   (content://org.tasks.api/v0/tasks) si elle est présente, sinon
 *   ancien fournisseur OpenTasks (content://org.tasks.opentasks/tasks).
 * Aucune donnée inventée : app absente ou permission refusée =
 * état vide honnête. Breezy Weather : LGPL-3.0, Tasks.org : GPL-3.0,
 * inspiration Kvaesitso (aucun code repris).
 */

package com.agupta07505.smartisland.service

import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.agupta07505.smartisland.data.ToolsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import kotlin.math.roundToInt

/** Une application récente : paquet et dernier passage au premier plan. */
data class RecentAppEntry(val packageName: String, val lastSeenMs: Long)

/**
 * Applications récentes, suivies localement si l'opt-in est actif.
 *
 * Mécanisme exact (BUG-017, transparence) : le service d'accessibilité
 * d'Ocelys, déjà actif pour l'île, remarque les changements
 * d'application au premier plan (événements de fenêtre). Quand le
 * suivi est activé, chaque nouvelle application au premier plan est
 * notée ici, dans les préférences privées d'Ocelys : nom de paquet et
 * horodatage du dernier passage, 12 entrées maximum, la plus récente
 * d'abord, sans doublon. Rien ne sort de l'appareil, aucun accès aux
 * statistiques d'utilisation du système, aucun historique avant
 * l'activation du suivi. Sont exclus : Ocelys, l'écran d'accueil
 * (lanceur), l'interface système, les claviers (exclus par le
 * service) et les paquets sans icône de lancement (fenêtres système
 * ou de fond) ; une application système avec icône, comme les
 * Réglages, est notée comme les autres. Désactiver le suivi arrête
 * l'observation sans effacer la liste ; « Effacer la liste » la vide.
 */
object RecentAppsStore {
    private const val PREFS = "ocelys_recent_apps"
    private const val KEY = "packages"
    private const val KEY_SINCE = "tracking_since_ms"
    const val MAX_ENTRIES = 12

    /** Incrémenté à chaque changement, pour rafraîchir les affichages. */
    private val versionState = MutableStateFlow(0L)
    val version: StateFlow<Long> = versionState.asStateFlow()

    @Volatile private var cachedHomePackage: String? = null
    @Volatile private var homeCheckedAtMs: Long = 0L

    fun record(context: Context, packageName: String?) {
        val pkg = packageName?.takeIf { it.isNotBlank() } ?: return
        if (pkg == context.packageName || pkg == "com.android.systemui") return
        // Aucun cache d'activation : l'interrupteur prend effet tout de
        // suite, dans les deux sens (le cache de 30 s d'avant retardait
        // le remplissage après activation).
        if (!ToolsStore.load(context).recentsTrackingEnabled) return
        if (pkg == homePackage(context)) return
        // Seules les applications ouvrables depuis le lanceur comptent :
        // les fenêtres système ou de fond sans icône ne polluent pas
        // la liste et chaque ligne du panneau reste ouvrable.
        if (context.packageManager.getLaunchIntentForPackage(pkg) == null) return
        val now = System.currentTimeMillis()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (listOf(RecentAppEntry(pkg, now)) +
            entries(context).filter { it.packageName != pkg }).take(MAX_ENTRIES)
        val editor = prefs.edit()
            .putString(KEY, next.joinToString("\n") { "${it.packageName}\t${it.lastSeenMs}" })
        if (prefs.getLong(KEY_SINCE, 0L) <= 0L) editor.putLong(KEY_SINCE, now)
        editor.apply()
        versionState.value += 1
    }

    fun entries(context: Context): List<RecentAppEntry> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "").orEmpty()
            .split("\n").mapNotNull { line ->
                // Ancien format sans horodatage : "paquet" seul, lu comme 0.
                val pkg = line.substringBefore('\t').trim()
                if (pkg.isBlank()) null
                else RecentAppEntry(pkg, line.substringAfter('\t', "0").toLongOrNull() ?: 0L)
            }
            .distinctBy { it.packageName }
            .take(MAX_ENTRIES)

    fun list(context: Context): List<String> = entries(context).map { it.packageName }

    /** Date d'activation du suivi en cours, 0 si inconnue. */
    fun trackingSinceMs(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_SINCE, 0L)

    /** À appeler quand l'interrupteur de suivi change d'état. */
    fun onTrackingChanged(context: Context, enabled: Boolean) {
        if (enabled) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_SINCE, System.currentTimeMillis()).apply()
        }
        versionState.value += 1
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
        versionState.value += 1
    }

    private fun homePackage(context: Context): String? {
        val now = System.currentTimeMillis()
        if (now - homeCheckedAtMs < 5 * 60_000L) return cachedHomePackage
        homeCheckedAtMs = now
        cachedHomePackage = runCatching {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            context.packageManager
                .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                ?.activityInfo?.packageName
        }.getOrNull()
        return cachedHomePackage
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

data class TasksOrgTask(
    val title: String,
    val dueMs: Long?,
    val dueAllDay: Boolean = false,
    val completed: Boolean = false,
    val cancelled: Boolean = false,
    /** Début futur : tâche masquée dans Tasks.org jusqu'à cette date. */
    val startMs: Long? = null
) {
    val closed: Boolean get() = completed || cancelled
}

/**
 * Résultat d'une lecture Tasks.org. [providerAvailable] faux = aucun
 * fournisseur Tasks.org ne répond (version trop ancienne) ;
 * [readError] vrai = fournisseur présent mais lecture en échec.
 * Les deux se distinguent d'une liste réellement vide.
 */
data class TasksOrgResult(
    val tasks: List<TasksOrgTask> = emptyList(),
    val totalCount: Int = 0,
    val providerAvailable: Boolean = false,
    val readError: Boolean = false
)

/**
 * Lecture locale seule de Tasks.org, toutes les tâches (BUG-016).
 *
 * Avant : ancien fournisseur OpenTasks seul, filtre SQL
 * « status IS NULL OR status < 2 » (terminées et annulées masquées),
 * tri SQL par échéance, plafond 64 lignes lues puis 12 affichées,
 * erreurs avalées en liste vide. Ce fournisseur historique ne couvre
 * pas forcément toutes les listes de Tasks.org, d'où un panneau vide
 * alors que l'application contient plein de tâches.
 *
 * Maintenant : API v0 officielle de Tasks.org d'abord
 * (content://org.tasks.api/v0/tasks, sans paramètre « completed » :
 * toutes les listes, terminées et masquées comprises, supprimées
 * exclues par Tasks.org), repli sur l'ancien fournisseur OpenTasks
 * sans aucun filtre de statut si l'API v0 est absente ou vide.
 * Seules exclusions : tâches supprimées en attente de synchronisation
 * (ancien fournisseur, drapeau _deleted). Tri lisible : tâches
 * ouvertes d'abord, puis terminées/annulées distinguées à l'écran ;
 * dans chaque groupe, échéance croissante (sans échéance en dernier)
 * puis titre. Plafond de lecture [FETCH_LIMIT], affichage plafonné
 * par le panneau avec le nombre restant annoncé.
 */
object TasksOrgReader {
    const val PACKAGE = "org.tasks"
    const val PERMISSION = "org.tasks.permission.READ_TASKS"
    const val FETCH_LIMIT = 1000
    private const val API_AUTHORITY = "org.tasks.api"
    private const val LEGACY_AUTHORITY = "org.tasks.opentasks"
    private val API_URI: Uri = Uri.parse(
        "content://$API_AUTHORITY/v0/tasks?limit=$FETCH_LIMIT"
    )
    private val LEGACY_URI: Uri = Uri.parse("content://$LEGACY_AUTHORITY/tasks")
    fun installed(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun providerAvailable(context: Context): Boolean =
        context.packageManager.resolveContentProvider(API_AUTHORITY, 0) != null ||
            context.packageManager.resolveContentProvider(LEGACY_AUTHORITY, 0) != null

    /** Toutes les tâches, tous statuts et toutes listes. Lecture seule. */
    fun all(context: Context): TasksOrgResult {
        if (!installed(context) || !hasPermission(context)) {
            return TasksOrgResult(providerAvailable = providerAvailable(context))
        }
        // Aucun cache : chaque ouverture du panneau relit Tasks.org,
        // une tâche ajoutée à l'instant doit apparaître.
        val fromApi = queryApi(context)
        val result = if (fromApi != null && fromApi.tasks.isNotEmpty()) {
            fromApi
        } else {
            val fromLegacy = queryLegacy(context)
            when {
                fromLegacy != null && fromLegacy.tasks.isNotEmpty() -> fromLegacy
                fromApi != null -> fromApi
                fromLegacy != null -> fromLegacy
                else -> TasksOrgResult(
                    providerAvailable = providerAvailable(context),
                    readError = providerAvailable(context)
                )
            }
        }
        return result.copy(
            tasks = result.tasks.sortedWith(taskOrder),
            totalCount = maxOf(result.totalCount, result.tasks.size)
        )
    }

    /**
     * Prochaine tâche pour la carte de l'île : ouverte seulement
     * (jamais une terminée), visible d'abord, échéance la plus proche.
     */
    fun upcoming(context: Context, limit: Int = 1): List<TasksOrgTask> {
        val now = System.currentTimeMillis()
        return all(context).tasks
            .filter { !it.closed }
            .sortedWith(
                compareBy(
                    { it.startMs != null && it.startMs > now },
                    { it.dueMs == null },
                    { it.dueMs ?: Long.MAX_VALUE },
                    { it.title.lowercase() }
                )
            )
            .take(limit)
    }

    private val taskOrder: Comparator<TasksOrgTask> = compareBy(
        { it.closed },
        { it.dueMs == null },
        { it.dueMs ?: Long.MAX_VALUE },
        { it.title.lowercase() }
    )

    /** API v0 : aucun SQL accepté, paramètres dans l'URI seulement. */
    private fun queryApi(context: Context): TasksOrgResult? {
        if (context.packageManager.resolveContentProvider(API_AUTHORITY, 0) == null) {
            return null
        }
        return runCatching {
            val cursor = context.contentResolver.query(
                API_URI,
                arrayOf("title", "due_date", "due_all_day", "completed_at", "start_date"),
                null, null, null
            ) ?: return null
            cursor.use {
                val titleIdx = it.getColumnIndex("title")
                val dueIdx = it.getColumnIndex("due_date")
                val allDayIdx = it.getColumnIndex("due_all_day")
                val completedIdx = it.getColumnIndex("completed_at")
                val startIdx = it.getColumnIndex("start_date")
                val tasks = mutableListOf<TasksOrgTask>()
                while (it.moveToNext()) {
                    tasks += TasksOrgTask(
                        title = titleAt(it, titleIdx),
                        dueMs = longAt(it, dueIdx),
                        dueAllDay = intAt(it, allDayIdx) == 1,
                        completed = (longAt(it, completedIdx) ?: 0L) > 0L,
                        startMs = longAt(it, startIdx)
                    )
                }
                val total = it.extras
                    ?.getInt(ContentResolver.EXTRA_TOTAL_COUNT, tasks.size)
                    ?: tasks.size
                TasksOrgResult(tasks, total, providerAvailable = true)
            }
        }.getOrNull()
    }

    /**
     * Ancien fournisseur OpenTasks : aucun filtre de statut, aucun tri
     * SQL (les échéances nulles passeraient d'abord et le plafond
     * couperait les tâches datées). Projections du plus riche au plus
     * simple si une colonne est refusée par cette version.
     */
    private fun queryLegacy(context: Context): TasksOrgResult? {
        if (context.packageManager.resolveContentProvider(LEGACY_AUTHORITY, 0) == null) {
            return null
        }
        val projections = listOf(
            arrayOf("title", "due", "status", "completed", "dtstart", "is_allday", "_deleted"),
            arrayOf("title", "due", "status", "completed", "dtstart"),
            arrayOf("title", "due", "status"),
            arrayOf("title", "due")
        )
        for (projection in projections) {
            val result = runCatching {
                val cursor = context.contentResolver.query(
                    LEGACY_URI, projection, null, null, null
                ) ?: return null
                cursor.use {
                    val titleIdx = it.getColumnIndex("title")
                    val dueIdx = it.getColumnIndex("due")
                    val statusIdx = it.getColumnIndex("status")
                    val completedIdx = it.getColumnIndex("completed")
                    val startIdx = it.getColumnIndex("dtstart")
                    val allDayIdx = it.getColumnIndex("is_allday")
                    val deletedIdx = it.getColumnIndex("_deleted")
                    val tasks = mutableListOf<TasksOrgTask>()
                    var total = 0
                    while (it.moveToNext()) {
                        // Supprimée en attente de synchronisation : pas
                        // une tâche de l'utilisateur, seule exclusion.
                        if (intAt(it, deletedIdx) == 1) continue
                        total += 1
                        if (tasks.size >= FETCH_LIMIT) continue
                        val status = intAt(it, statusIdx)
                        tasks += TasksOrgTask(
                            title = titleAt(it, titleIdx),
                            dueMs = longAt(it, dueIdx),
                            dueAllDay = intAt(it, allDayIdx) == 1,
                            completed = status == 2 ||
                                (longAt(it, completedIdx) ?: 0L) > 0L,
                            cancelled = status == 3,
                            startMs = longAt(it, startIdx)
                        )
                    }
                    TasksOrgResult(tasks, total, providerAvailable = true)
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun titleAt(cursor: android.database.Cursor, index: Int): String =
        if (index >= 0) cursor.getString(index).orEmpty().trim().take(200) else ""

    private fun longAt(cursor: android.database.Cursor, index: Int): Long? =
        if (index >= 0 && !cursor.isNull(index)) {
            cursor.getLong(index).takeIf { it > 0L }
        } else null

    private fun intAt(cursor: android.database.Cursor, index: Int): Int? =
        if (index >= 0 && !cursor.isNull(index)) cursor.getInt(index) else null
}
