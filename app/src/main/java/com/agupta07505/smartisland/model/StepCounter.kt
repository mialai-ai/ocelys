/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Compteur de pas (#29) : décision de Miai du 2026-12-27.
 * Permission ACTIVITY_RECOGNITION demandée seulement à l'activation,
 * après explication ; fonction désactivée par défaut. Trois
 * emplacements activables séparément (panneau dédié, bande de
 * statistiques, île au repos), chacun avec ses coches pas du jour /
 * objectif et progression / historique adaptées à la surface.
 * Lecture écran allumé seulement, environ toutes les minutes ;
 * rien écran éteint, le total cumulé du capteur est récupéré au
 * réveil. Capteur absent ou permission refusée : affichage masqué,
 * message clair dans les réglages, aucune estimation accéléromètre.
 */

package com.agupta07505.smartisland.model

import org.json.JSONObject

/** Emplacement d'affichage du compteur de pas. */
enum class StepSurface { Panel, StatsStrip, Island }

/** Contenu cochable, par emplacement. */
enum class StepContent { Today, Goal, History }

data class StepCounterSettings(
    /** Interrupteur maître : désactivé par défaut, rien d'imposé. */
    val enabled: Boolean = false,
    /** Objectif quotidien en pas, borné à la lecture. */
    val dailyGoal: Int = DEFAULT_GOAL,
    val panelEnabled: Boolean = true,
    val panelToday: Boolean = true,
    val panelGoal: Boolean = true,
    val panelHistory: Boolean = true,
    val statsEnabled: Boolean = true,
    val statsToday: Boolean = true,
    val statsGoal: Boolean = false,
    val statsHistory: Boolean = false,
    val islandEnabled: Boolean = true,
    val islandToday: Boolean = true,
    val islandGoal: Boolean = false,
    val islandHistory: Boolean = true
) {
    fun surfaceEnabled(surface: StepSurface): Boolean = enabled && when (surface) {
        StepSurface.Panel -> panelEnabled
        StepSurface.StatsStrip -> statsEnabled
        StepSurface.Island -> islandEnabled
    }

    fun contentEnabled(surface: StepSurface, content: StepContent): Boolean =
        when (surface) {
            StepSurface.Panel -> when (content) {
                StepContent.Today -> panelToday
                StepContent.Goal -> panelGoal
                StepContent.History -> panelHistory
            }
            StepSurface.StatsStrip -> when (content) {
                StepContent.Today -> statsToday
                StepContent.Goal -> statsGoal
                StepContent.History -> statsHistory
            }
            StepSurface.Island -> when (content) {
                StepContent.Today -> islandToday
                StepContent.Goal -> islandGoal
                StepContent.History -> islandHistory
            }
        }

    fun withSurface(surface: StepSurface, shown: Boolean): StepCounterSettings =
        when (surface) {
            StepSurface.Panel -> copy(panelEnabled = shown)
            StepSurface.StatsStrip -> copy(statsEnabled = shown)
            StepSurface.Island -> copy(islandEnabled = shown)
        }

    fun withContent(
        surface: StepSurface,
        content: StepContent,
        shown: Boolean
    ): StepCounterSettings = when (surface) {
        StepSurface.Panel -> when (content) {
            StepContent.Today -> copy(panelToday = shown)
            StepContent.Goal -> copy(panelGoal = shown)
            StepContent.History -> copy(panelHistory = shown)
        }
        StepSurface.StatsStrip -> when (content) {
            StepContent.Today -> copy(statsToday = shown)
            StepContent.Goal -> copy(statsGoal = shown)
            StepContent.History -> copy(statsHistory = shown)
        }
        StepSurface.Island -> when (content) {
            StepContent.Today -> copy(islandToday = shown)
            StepContent.Goal -> copy(islandGoal = shown)
            StepContent.History -> copy(islandHistory = shown)
        }
    }

    /** Objectif effectif, toujours dans les bornes proposées. */
    val effectiveGoal: Int get() = dailyGoal.coerceIn(MIN_GOAL, MAX_GOAL)

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("dailyGoal", effectiveGoal)
        put("panelEnabled", panelEnabled)
        put("panelToday", panelToday)
        put("panelGoal", panelGoal)
        put("panelHistory", panelHistory)
        put("statsEnabled", statsEnabled)
        put("statsToday", statsToday)
        put("statsGoal", statsGoal)
        put("statsHistory", statsHistory)
        put("islandEnabled", islandEnabled)
        put("islandToday", islandToday)
        put("islandGoal", islandGoal)
        put("islandHistory", islandHistory)
    }

    companion object {
        val Default = StepCounterSettings()
        const val MIN_GOAL = 1_000
        const val MAX_GOAL = 30_000
        const val DEFAULT_GOAL = 10_000

        fun fromJson(json: JSONObject?): StepCounterSettings {
            if (json == null) return Default
            fun bool(key: String, default: Boolean): Boolean =
                json.opt(key) as? Boolean ?: default
            val goal = (json.opt("dailyGoal") as? Number)?.toInt()
                ?: DEFAULT_GOAL
            return StepCounterSettings(
                enabled = bool("enabled", false),
                dailyGoal = goal.coerceIn(MIN_GOAL, MAX_GOAL),
                panelEnabled = bool("panelEnabled", true),
                panelToday = bool("panelToday", true),
                panelGoal = bool("panelGoal", true),
                panelHistory = bool("panelHistory", true),
                statsEnabled = bool("statsEnabled", true),
                statsToday = bool("statsToday", true),
                statsGoal = bool("statsGoal", false),
                statsHistory = bool("statsHistory", false),
                islandEnabled = bool("islandEnabled", true),
                islandToday = bool("islandToday", true),
                islandGoal = bool("islandGoal", false),
                islandHistory = bool("islandHistory", true)
            )
        }
    }
}

/** État de disponibilité, dit honnêtement dans les réglages. */
enum class StepAvailability {
    /** Fonction désactivée : rien n'est lu. */
    Disabled,
    /** Activée mais permission refusée/absente : affichage masqué. */
    PermissionDenied,
    /** Aucun capteur de pas matériel : affichage masqué. */
    NoSensor,
    /** En attente de la première lecture écran allumé. */
    Waiting,
    /** Valeur du jour connue. */
    Ready
}

/** Un jour d'historique local (date ISO locale, pas du jour). */
data class StepDay(val date: String, val steps: Int)

data class StepCounterState(
    val availability: StepAvailability = StepAvailability.Disabled,
    /** Pas du jour ; -1 = inconnu, jamais estimé. */
    val todaySteps: Int = -1,
    /** Historique récent, du plus récent au plus ancien, borné. */
    val history: List<StepDay> = emptyList(),
    /** Dernière lecture capteur, epoch ms ; 0 = aucune. */
    val lastReadingAt: Long = 0L,
    /** Dernier total cumulé capteur ; -1 = inconnu. */
    val sensorTotal: Long = -1L,
    /** Écouteur actuellement armé écran allumé. */
    val listening: Boolean = false,
    /** Dernières lectures bornées, diagnostic sans donnée personnelle. */
    val diagnostic: String = ""
) {
    val ready: Boolean
        get() = availability == StepAvailability.Ready && todaySteps >= 0

    /** Total des 7 derniers jours connus, aujourd'hui inclus. */
    fun lastSevenDaysTotal(): Int =
        (if (todaySteps > 0) todaySteps else 0) +
            history.take(6).sumOf { it.steps.coerceAtLeast(0) }

    /** Progression vers l'objectif, 0 à 1, -1 si inconnue. */
    fun progress(goal: Int): Float =
        if (!ready || goal <= 0) -1f
        else (todaySteps.toFloat() / goal).coerceIn(0f, 1f)
}

/**
 * Calcul pur du jour depuis le total cumulé du capteur
 * (TYPE_STEP_COUNTER : pas depuis le dernier redémarrage).
 * Aucune estimation : un total qui recule = redémarrage, on
 * conserve les pas du jour déjà connus et on repart du nouveau
 * total ; un changement de date clôture la veille avec la
 * dernière valeur connue avant bascule quand elle existe.
 */
object StepDayMath {
    /** Recul capteur ignoré comme lecture ancienne, en pas. */
    const val STALE_REGRESSION_MAX = 20L

    data class Snapshot(
        val date: String = "",
        /** Total capteur au début du jour [date]. */
        val baselineTotal: Long = -1L,
        /** Dernier total capteur lu. */
        val lastTotal: Long = -1L,
        /** Pas du jour [date] déjà connus (survit au redémarrage). */
        val todaySteps: Int = -1
    )

    data class Result(
        val snapshot: Snapshot,
        /** Jour clôturé à ranger dans l'historique, si bascule. */
        val closedDay: StepDay? = null,
        val todaySteps: Int
    )

    fun onReading(
        previous: Snapshot,
        today: String,
        sensorTotal: Long
    ): Result {
        val total = sensorTotal.coerceAtLeast(0L)
        if (previous.date.isEmpty() ||
            (previous.baselineTotal < 0L && previous.lastTotal < 0L &&
                previous.todaySteps < 0)
        ) {
            // Première lecture : on compte à partir de maintenant,
            // sans inventer les pas d'avant l'activation.
            return Result(
                Snapshot(today, total, total, 0), null, 0
            )
        }
        if (previous.date != today) {
            // Bascule de jour : la veille est clôturée avec ce qui
            // était connu ; les pas faits écran éteint depuis la
            // dernière lecture sont récupérés dans le total du
            // nouveau jour seulement si le capteur n'a pas reculé
            // (sinon redémarrage, nouveau jour repart de zéro).
            val closed = if (previous.todaySteps >= 0) {
                StepDay(previous.date, previous.todaySteps)
            } else {
                null
            }
            val steps = if (total >= previous.lastTotal &&
                previous.lastTotal >= 0L
            ) {
                // Pas depuis la dernière lecture de la veille :
                // attribués au nouveau jour, faute de mieux, et
                // dit dans les réglages.
                (total - previous.lastTotal)
                    .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            } else {
                0
            }
            return Result(
                Snapshot(today, total - steps, total, steps),
                closed,
                steps
            )
        }
        if (total < previous.lastTotal) {
            val regression = previous.lastTotal - total
            if (regression <= STALE_REGRESSION_MAX) {
                // Lecture groupée ancienne ou total capteur qui
                // recule légèrement après un réarmement : ce n'est
                // pas un redémarrage. Ignorer évite d'ajouter un
                // delta partiel déjà compté (surcomptage variable
                // signalé avec un écran système au premier plan).
                return Result(
                    previous, null, previous.todaySteps.coerceAtLeast(0)
                )
            }
            // Redémarrage : le total capteur repart de zéro, les
            // pas du jour connus sont conservés puis augmentés.
            val known = previous.todaySteps.coerceAtLeast(0)
            val steps = (known + total)
                .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            return Result(
                Snapshot(today, total - steps, total, steps),
                null,
                steps
            )
        }
        val steps = (total - previous.baselineTotal)
            .coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        return Result(
            Snapshot(today, previous.baselineTotal, total, steps),
            null,
            steps
        )
    }
}
