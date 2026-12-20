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
import android.content.ContentValues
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

    /**
     * Batterie : dernière application effectivement notée et quand.
     * Le service d'accessibilité signale chaque événement de fenêtre,
     * y compris des dizaines de fois pour l'application déjà au
     * premier plan ; sans ce garde, chacun refaisait l'IPC lanceur,
     * la relecture et la réécriture de la liste. Même application
     * notée il y a moins d'une minute = déjà en tête de liste, on
     * sort avant tout IPC (seul l'horodatage peut avoir jusqu'à
     * 60 s de retard). Changement d'application = noté tout de
     * suite, l'ordre reste exact.
     */
    @Volatile private var lastRecordedPackage: String? = null
    @Volatile private var lastRecordedAtMs: Long = 0L
    private const val SAME_PACKAGE_MIN_AGE_MS = 60_000L

    fun record(context: Context, packageName: String?) {
        val pkg = packageName?.takeIf { it.isNotBlank() } ?: return
        if (pkg == context.packageName || pkg == "com.android.systemui") return
        // Aucun cache d'activation : l'interrupteur prend effet tout de
        // suite, dans les deux sens (le cache de 30 s d'avant retardait
        // le remplissage après activation).
        if (!ToolsStore.load(context).recentsTrackingEnabled) return
        if (pkg == lastRecordedPackage &&
            android.os.SystemClock.elapsedRealtime() - lastRecordedAtMs <
            SAME_PACKAGE_MIN_AGE_MS
        ) {
            return
        }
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
        lastRecordedPackage = pkg
        // Horloge monotone pour le garde : un changement d'heure
        // système ne doit ni le prolonger ni l'annuler.
        lastRecordedAtMs = android.os.SystemClock.elapsedRealtime()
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
        // Réactivation comme désactivation : la prochaine application
        // au premier plan doit être notée sans attendre le garde 60 s.
        lastRecordedPackage = null
        lastRecordedAtMs = 0L
        if (enabled) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY_SINCE, System.currentTimeMillis()).apply()
        }
        versionState.value += 1
    }

    fun clear(context: Context) {
        // Liste vidée : l'application au premier plan doit pouvoir
        // y revenir tout de suite, sans attendre le garde 60 s.
        lastRecordedPackage = null
        lastRecordedAtMs = 0L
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

    /**
     * Batterie (1.11.5) : incrémenté à chaque partage Breezy reçu.
     * Les consommateurs météo attendent cet événement au lieu de
     * sonder le cache toutes les 60 s (double sondage supprimé).
     */
    private val versionState = MutableStateFlow(0)
    val version: StateFlow<Int> = versionState.asStateFlow()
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
        versionState.value += 1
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
 * Ne stocke rien si le panneau Breezy n'est pas activé (la carte seule
 * ne suffit pas : autorisation inchangée).
 */
class BreezyWeatherReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        // Batterie : charge utile d'abord (broadcast sans JSON = rien
        // à lire), puis lecture ciblée du seul interrupteur, sans
        // construire tous les réglages outils.
        val json = intent.getStringExtra("WeatherJson")?.takeIf { it.isNotBlank() }
            ?: return
        if (!ToolsStore.breezyPanelEnabled(context)) return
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
    val startMs: Long? = null,
    /** Identifiants du fournisseur, si exposés (hiérarchie des sous-tâches). */
    val id: Long? = null,
    val parentId: Long? = null,
    /** Description/notes, si le fournisseur les expose en lecture. */
    val description: String = "",
    /** Liste d'appartenance (« Mia La »…), si exposée ou résolue. */
    val listName: String? = null,
    /** Priorité normalisée : "high", "medium", "low" ou null. */
    val priority: String? = null,
    /** Identifiant de liste du fournisseur, si exposé. */
    val listId: Long? = null,
    /** Liste en lecture seule côté Tasks.org (API v0 is_read_only). */
    val readOnly: Boolean = false,
    /** Tâche récurrente : la cocher avance la série (API v0). */
    val recurring: Boolean = false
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
 *
 * BUG-044 (panneau quasi aussi fonctionnel que l'app) : lecture
 * enrichie — description, liste d'appartenance, parent (sous-tâches)
 * et priorité — quand le fournisseur les expose. Batterie : la
 * requête part avec une projection explicite limitée aux colonnes
 * lues, puis replis existants (sans projection, puis minimale
 * historique) si le fournisseur refuse ; seuls les noms connus
 * présents dans le curseur sont lus. Aucune colonne devinée n'est
 * exigée : absente = champ vide à l'écran, jamais d'erreur ni de
 * donnée inventée.
 *
 * Panneau abandonné (DEMANDE-005) : lecture seule pour la carte île.
 * demandée seulement si le panneau est activé ET l'écriture
 * explicitement choisie dans les réglages. API v0 officielle
 * uniquement (content://org.tasks.api/v0/tasks, item URI pour
 * une seule tâche, colonnes title/notes/due_date/due_all_day/
 * list_id/completed_at vérifiées dans la documentation du
 * fournisseur) ; l'ancien fournisseur OpenTasks reste en lecture
 * seule. Aucune suppression, aucune écriture en masse, aucun
 * lot, aucun nouvel essai automatique. Aucun polling : lecture
 * à l'ouverture du panneau seulement.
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

    /** API v0 présente (lecture seule, panneau abandonné). */
    fun apiAvailable(context: Context): Boolean =
        context.packageManager.resolveContentProvider(API_AUTHORITY, 0) != null

    fun providerAvailable(context: Context): Boolean =
        context.packageManager.resolveContentProvider(API_AUTHORITY, 0) != null ||
            context.packageManager.resolveContentProvider(LEGACY_AUTHORITY, 0) != null

    /** Toutes les tâches, tous statuts et toutes listes. Lecture seule. */
    fun all(context: Context): TasksOrgResult {
        val result = fetch(context, light = false)
        return result.copy(
            tasks = result.tasks.sortedWith(taskOrder),
            totalCount = maxOf(result.totalCount, result.tasks.size)
        )
    }

    /**
     * Prochaine tâche pour la carte de l'île : ouverte seulement
     * (jamais une terminée), visible d'abord, échéance la plus proche.
     * Batterie : variante légère (ni description, ni liste, ni
     * récurrence, ni requête des noms de listes) et un seul tri,
     * au lieu de la lecture complète triée deux fois. Aucun cache :
     * la fraîcheur reste le choix explicite, comme pour [all].
     */
    fun upcoming(context: Context, limit: Int = 1): List<TasksOrgTask> {
        val now = System.currentTimeMillis()
        return fetch(context, light = true).tasks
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

    /**
     * Lecture brute non triée, API v0 d'abord puis ancien
     * fournisseur en repli (même arbitrage qu'avant : un résultat
     * non vide gagne, sinon le premier fournisseur qui a répondu).
     * Aucun cache : chaque lecture relit Tasks.org, une tâche
     * ajoutée à l'instant doit apparaître.
     */
    private fun fetch(context: Context, light: Boolean): TasksOrgResult {
        if (!installed(context) || !hasPermission(context)) {
            return TasksOrgResult(providerAvailable = providerAvailable(context))
        }
        val fromApi = queryApi(context, light)
        if (fromApi != null && fromApi.tasks.isNotEmpty()) return fromApi
        val fromLegacy = queryLegacy(context, light)
        return when {
            fromLegacy != null && fromLegacy.tasks.isNotEmpty() -> fromLegacy
            fromApi != null -> fromApi
            fromLegacy != null -> fromLegacy
            else -> TasksOrgResult(
                providerAvailable = providerAvailable(context),
                readError = providerAvailable(context)
            )
        }
    }

    private val taskOrder: Comparator<TasksOrgTask> = compareBy(
        { it.closed },
        { it.dueMs == null },
        { it.dueMs ?: Long.MAX_VALUE },
        { it.title.lowercase() }
    )

    /**
     * API v0 : aucun SQL accepté, paramètres dans l'URI seulement.
     * Batterie : projection explicite d'abord, limitée aux colonnes
     * réellement lues (colonnes vérifiées dans la documentation du
     * fournisseur : ni created_at/modified_at, ni tag_ids, ni
     * compteurs d'enfants ne traversent le curseur), puis les replis
     * existants — projection nulle (toutes les colonnes publiées),
     * puis minimale historique — si une colonne est refusée par
     * cette version. La variante légère ne demande ni notes, ni
     * liste, ni récurrence.
     */
    private fun queryApi(context: Context, light: Boolean): TasksOrgResult? {
        if (context.packageManager.resolveContentProvider(API_AUTHORITY, 0) == null) {
            return null
        }
        // En léger, la projection explicite est déjà la minimale
        // historique : pas de doublon en fin de chaîne.
        val projections = if (light) {
            listOf<Array<String>?>(
                arrayOf(
                    "title", "due_date", "due_all_day",
                    "completed_at", "start_date"
                ),
                null
            )
        } else {
            listOf<Array<String>?>(
                arrayOf(
                    "_id", "parent_id", "list_id", "title", "notes",
                    "due_date", "due_all_day", "completed_at",
                    "start_date", "priority", "is_read_only", "recurrence"
                ),
                null,
                arrayOf(
                    "title", "due_date", "due_all_day",
                    "completed_at", "start_date"
                )
            )
        }
        return queryProjections(context, API_URI, projections, api = true, light)
    }

    /**
     * Ancien fournisseur OpenTasks : aucun filtre de statut, aucun tri
     * SQL (les échéances nulles passeraient d'abord et le plafond
     * couperait les tâches datées). Projection explicite riche
     * d'abord, puis les replis existants — projection nulle, puis
     * du plus riche au plus simple si une colonne est refusée par
     * cette version. La variante légère ne demande ni description,
     * ni liste, ni priorité.
     */
    private fun queryLegacy(context: Context, light: Boolean): TasksOrgResult? {
        if (context.packageManager.resolveContentProvider(LEGACY_AUTHORITY, 0) == null) {
            return null
        }
        // Replis existants après la projection explicite et la
        // nulle, sans doublon : en lecture complète la riche est
        // déjà la première.
        val projections = if (light) {
            listOf<Array<String>?>(
                arrayOf(
                    "title", "due", "status", "completed",
                    "dtstart", "is_allday", "_deleted"
                ),
                null,
                arrayOf(
                    "_id", "list_id", "parent_id", "title", "description",
                    "due", "status", "completed", "dtstart", "is_allday",
                    "priority", "_deleted"
                ),
                arrayOf("title", "due", "status", "completed", "dtstart"),
                arrayOf("title", "due", "status"),
                arrayOf("title", "due")
            )
        } else {
            listOf<Array<String>?>(
                arrayOf(
                    "_id", "list_id", "parent_id", "title", "description",
                    "due", "status", "completed", "dtstart", "is_allday",
                    "priority", "_deleted"
                ),
                null,
                arrayOf(
                    "title", "due", "status", "completed",
                    "dtstart", "is_allday", "_deleted"
                ),
                arrayOf("title", "due", "status", "completed", "dtstart"),
                arrayOf("title", "due", "status"),
                arrayOf("title", "due")
            )
        }
        return queryProjections(context, LEGACY_URI, projections, api = false, light)
    }

    /**
     * Essaie les projections dans l'ordre : la première qui répond
     * avec une colonne title gagne (voir [parseTasks]). Curseur nul
     * = la demande n'a pas atteint le fournisseur, on s'arrête là
     * comme avant, sans essayer les replis.
     */
    private fun queryProjections(
        context: Context,
        uri: Uri,
        projections: List<Array<String>?>,
        api: Boolean,
        light: Boolean
    ): TasksOrgResult? {
        for (projection in projections) {
            val queried = runCatching {
                context.contentResolver.query(uri, projection, null, null, null)
            }
            // Colonne refusée par cette version : repli suivant.
            if (queried.isFailure) continue
            // Curseur nul : demande jamais arrivée au fournisseur,
            // les replis n'y changeraient rien.
            val cursor = queried.getOrNull() ?: return null
            val result = runCatching {
                cursor.use { parseTasks(context, it, api, light) }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    /**
     * Lecture générique d'un curseur de tâches : seuls les noms de
     * colonnes connus et présents sont lus (insensible à la casse),
     * donc API v0 et OpenTasks partagent le même chemin et une
     * colonne absente donne un champ vide, pas une erreur. Seule
     * exception : sans colonne title, le curseur est refusé (null)
     * pour laisser la projection suivante répondre, au lieu
     * d'accepter des tâches sans titre. En variante légère
     * ([light], carte île), description, liste et récurrence ne
     * sont ni lues ni résolues, même si un repli les a fournies.
     */
    private fun parseTasks(
        context: Context,
        cursor: android.database.Cursor,
        api: Boolean,
        light: Boolean
    ): TasksOrgResult? {
        val columns = HashMap<String, Int>()
        cursor.columnNames.forEachIndexed { index, name ->
            columns.putIfAbsent(name.lowercase(), index)
        }
        fun idx(vararg names: String): Int =
            names.firstNotNullOfOrNull { columns[it] } ?: -1
        val titleIdx = idx("title")
        if (titleIdx < 0) return null
        val idIdx = idx("id", "_id")
        val parentIdx = idx("parent_id", "parent", "parent_task_id")
        val listIdIdx = if (light) -1
            else idx("list_id", "calendar_id", "task_list_id")
        val listNameIdx = if (light) -1
            else idx("list_name", "list", "calendar_name")
        val descIdx = if (light) -1
            else idx("description", "notes", "note", "details")
        val dueIdx = idx("due_date", "due")
        val allDayIdx = idx("due_all_day", "is_allday", "due_allday")
        val completedIdx = idx("completed_at", "completed", "completion_date")
        val cancelledIdx = idx("cancelled_at", "canceled_at")
        val statusIdx = idx("status")
        val startIdx = idx("start_date", "dtstart", "hide_until", "hidden_until")
        val priorityIdx = idx("priority")
        val readOnlyIdx = idx("is_read_only", "read_only")
        val recurrenceIdx = if (light) -1 else idx("recurrence", "rrule")
        val deletedIdx = idx("_deleted", "deleted")
        val deletedAtIdx = idx("deleted_at", "deletion_date")
        val tasks = mutableListOf<TasksOrgTask>()
        val listIds = mutableListOf<Long?>()
        var total = 0
        var deletedSeen = 0
        var truncated = false
        while (cursor.moveToNext()) {
            // Supprimée en attente de synchronisation : pas une
            // tâche de l'utilisateur, seule exclusion.
            if (intAt(cursor, deletedIdx) == 1 ||
                (longAt(cursor, deletedAtIdx) ?: 0L) > 0L
            ) {
                deletedSeen += 1
                continue
            }
            total += 1
            val status = intAt(cursor, statusIdx)
            val statusText = textAt(cursor, statusIdx)?.lowercase()
            tasks += TasksOrgTask(
                title = textAt(cursor, titleIdx).orEmpty().trim().take(200),
                dueMs = longAt(cursor, dueIdx),
                dueAllDay = intAt(cursor, allDayIdx) == 1,
                completed = status == 2 || statusText == "completed" ||
                    (longAt(cursor, completedIdx) ?: 0L) > 0L,
                cancelled = status == 3 || statusText == "cancelled" ||
                    statusText == "canceled" ||
                    (longAt(cursor, cancelledIdx) ?: 0L) > 0L,
                startMs = longAt(cursor, startIdx),
                id = longAt(cursor, idIdx),
                parentId = longAt(cursor, parentIdx)?.takeIf { it != 0L },
                description = textAt(cursor, descIdx).orEmpty()
                    .trim().take(2_000),
                listName = textAt(cursor, listNameIdx)?.trim()
                    ?.takeIf { it.isNotEmpty() }?.take(80),
                priority = priorityAt(cursor, priorityIdx),
                listId = longAt(cursor, listIdIdx),
                readOnly = intAt(cursor, readOnlyIdx) == 1,
                recurring = !textAt(cursor, recurrenceIdx).isNullOrBlank()
            )
            listIds += longAt(cursor, listIdIdx)
            // Batterie : plafond atteint, on arrête de parcourir le
            // curseur (l'ancien fournisseur n'a pas de limite dans
            // l'URI et pouvait rendre bien plus que FETCH_LIMIT
            // lignes, toutes relues pour le seul comptage). Les
            // tâches gardées sont les mêmes qu'avant ; le total est
            // alors estimé depuis le nombre de lignes du curseur,
            // moins les supprimées déjà vues.
            if (tasks.size >= FETCH_LIMIT) {
                truncated = true
                break
            }
        }
        if (truncated) {
            val rowCount = runCatching { cursor.count }.getOrDefault(total)
            total = maxOf(total, rowCount - deletedSeen)
        }
        val extraTotal = cursor.extras
            ?.getInt(ContentResolver.EXTRA_TOTAL_COUNT, total) ?: total
        // Liste d'appartenance : résolue seulement si le curseur des
        // tâches donne un identifiant de liste sans son nom. Jamais
        // en variante légère : pas de requête des noms pour la carte.
        val resolved = if (!light && tasks.any { it.listName == null } &&
            listIds.any { it != null }
        ) {
            val names = queryListNames(context, api)
            if (names.isEmpty()) tasks else tasks.mapIndexed { i, task ->
                if (task.listName != null) task
                else task.copy(listName = listIds[i]?.let { names[it] })
            }
        } else tasks
        return TasksOrgResult(
            resolved, maxOf(extraTotal, total), providerAvailable = true
        )
    }

    /**
     * Noms des listes (identifiant → nom), au mieux : endpoints
     * candidats du fournisseur, échec silencieux = pas de badge
     * liste à l'écran. Une seule lecture, à l'ouverture du panneau.
     */
    private fun queryListNames(context: Context, api: Boolean): Map<Long, String> {
        val uris = if (api) listOf(
            "content://$API_AUTHORITY/v0/lists",
            "content://$API_AUTHORITY/v0/tasklists",
            "content://$API_AUTHORITY/v0/calendars"
        ) else listOf("content://$LEGACY_AUTHORITY/tasklists")
        for (uri in uris) {
            val names = runCatching {
                val cursor = context.contentResolver.query(
                    Uri.parse(uri), null, null, null, null
                ) ?: return@runCatching emptyMap()
                cursor.use {
                    val columns = HashMap<String, Int>()
                    it.columnNames.forEachIndexed { index, name ->
                        columns.putIfAbsent(name.lowercase(), index)
                    }
                    fun idx(vararg wanted: String): Int =
                        wanted.firstNotNullOfOrNull { name -> columns[name] } ?: -1
                    val idIdx = idx("id", "_id")
                    val nameIdx = idx(
                        "name", "title", "list_name", "calendar_name", "display_name"
                    )
                    if (idIdx < 0 || nameIdx < 0) return@use emptyMap()
                    val map = HashMap<Long, String>()
                    while (it.moveToNext()) {
                        val id = longAt(it, idIdx) ?: continue
                        val name = textAt(it, nameIdx)?.trim()
                            ?.takeIf { value -> value.isNotEmpty() } ?: continue
                        map[id] = name.take(80)
                    }
                    map
                }
            }.getOrDefault(emptyMap())
            if (names.isNotEmpty()) return names
        }
        return emptyMap()
    }

    /** Priorité : texte API v0 (« high »…) ou entier OpenTasks/iCalendar. */
    private fun priorityAt(cursor: android.database.Cursor, index: Int): String? {
        if (index < 0 || cursor.isNull(index)) return null
        return when (cursor.getType(index)) {
            android.database.Cursor.FIELD_TYPE_STRING ->
                when (cursor.getString(index)?.trim()?.lowercase()) {
                    "high", "highest", "1", "2", "3", "4" -> "high"
                    "medium", "normal", "5" -> "medium"
                    "low", "lowest", "6", "7", "8", "9" -> "low"
                    else -> null
                }
            android.database.Cursor.FIELD_TYPE_INTEGER,
            android.database.Cursor.FIELD_TYPE_FLOAT ->
                when (cursor.getInt(index)) {
                    in 1..4 -> "high"
                    5 -> "medium"
                    in 6..9 -> "low"
                    else -> null
                }
            else -> null
        }
    }

    private fun textAt(cursor: android.database.Cursor, index: Int): String? =
        if (index >= 0 && !cursor.isNull(index)) {
            runCatching { cursor.getString(index) }.getOrNull()
        } else null

    private fun longAt(cursor: android.database.Cursor, index: Int): Long? {
        if (index < 0 || cursor.isNull(index)) return null
        val value = runCatching {
            when (cursor.getType(index)) {
                android.database.Cursor.FIELD_TYPE_STRING ->
                    cursor.getString(index)?.trim()?.toLongOrNull()
                else -> cursor.getLong(index)
            }
        }.getOrNull()
        return value?.takeIf { it > 0L }
    }

    private fun intAt(cursor: android.database.Cursor, index: Int): Int? =
        if (index >= 0 && !cursor.isNull(index)) {
            runCatching { cursor.getInt(index) }.getOrNull()
        } else null

}

/** Une liste Tasks.org inscriptible ou non, pour le choix de liste. */
