/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Maj île (1.0.0-refonte.14) : compléments Aura (idées 8 à 10) et
 * compléments 14 à 28 seulement là où la base Smart Island ne le fait
 * pas déjà. Tout est optionnel, désactivé par défaut, stocké en un seul
 * JSON tolérant dans les réglages Ocelys (export/import inclus).
 * Inspiration Aura Island (pixelpulsegb, MIT) : voir THIRD_PARTY_NOTICES.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Ordre des deux activités de la pilule divisée (bulle secondaire). */
enum class SplitOrder { Priority, MediaFirst, TimerFirst }

/** Comportement pendant Ne pas déranger, en plus du réglage existant. */
enum class IslandDndMode { Off, NoBanners, Dim }

data class OcelysIslandExtras(
    // Idée 8 — Aura : pilule divisée (ordre), règles contextuelles, accent par app.
    val splitOrder: SplitOrder = SplitOrder.Priority,
    val hideInGamesEnabled: Boolean = false,
    val gamePackages: Set<String> = emptySet(),
    val dndMode: IslandDndMode = IslandDndMode.Off,
    val accentByAppEnabled: Boolean = false,
    val accentByApp: Map<String, Long> = emptyMap(),
    // Idée 10 — anneau de charge qui s'estompe, anti-marquage OLED.
    val chargeRingEnabled: Boolean = false,
    val chargeRingFadePercent: Int = 80,
    val chargeRingThicknessDp: Float = 2.5f,
    val burnInEnabled: Boolean = false,
    val burnInAmplitudeDp: Float = 2f,
    val burnInIntervalMinutes: Int = 5,
    val burnInOpacityVariation: Boolean = false,
    /**
     * Issue #27 : exceptions de l'anti-marquage global ci-dessus.
     * Le micro-décalage ne couvrait que la pilule ; les éléments
     * flottants (boutons, barres, poignées arc et dock) et la
     * bande de statistiques restent fixes des heures, trou réel.
     * Vrai par défaut = suit le global (désactivé par défaut, donc
     * rien ne bouge sans l'interrupteur global) ; décocher une
     * surface l'exclut sans couper les autres.
     */
    val burnInElements: Boolean = true,
    val burnInStatsStrip: Boolean = true,
    /**
     * Issue #30 : carte batterie développée, température en gros
     * à la place du pourcentage (le pourcentage passe dans la
     * ligne de détail). Désactivé par défaut ; température
     * inconnue = pourcentage en gros comme avant.
     */
    val batteryTempBig: Boolean = false,
    // Idée 15 — tâche/note épinglée temporairement.
    val pinnedNoteEnabled: Boolean = false,
    val breezyCardEnabled: Boolean = false,
    val tasksOrgCardEnabled: Boolean = false,
    val pinnedNoteText: String = "",
    // Idée 16 — lever/coucher du soleil, coordonnées manuelles, sans localisation.
    val sunTimesEnabled: Boolean = false,
    val sunLatitude: Float = 48.85f,
    val sunLongitude: Float = 2.35f,
    // Idée 17 — seuils d'alerte batterie personnalisés (0 = seuils système).
    val lowBatteryAlertPercent: Int = 0,
    val chargeAlertPercent: Int = 0,
    // DEMANDE-010 — avertissement batterie chaude, désactivé par défaut.
    val batteryHotAlertEnabled: Boolean = false,
    val batteryHotAlertCelsius: Int = 40,
    // Idée 19 — vitesse de lecture média si la session l'expose.
    val mediaSpeedEnabled: Boolean = false,
    // Idée 20 — report temporaire d'une notification depuis sa carte.
    val notifSnoozeEnabled: Boolean = false,
    val notifSnoozeMinutes: Int = 15,
    // Idée 24 — activité personnalisée locale (objectif / compte à rebours).
    val customActivityEnabled: Boolean = false,
    val customActivityTitle: String = "",
    val customActivityTargetMs: Long = 0L,
    // Idée 27 — mode discret public, par application et/ou écran verrouillé.
    val discreetEnabled: Boolean = false,
    val discreetOnLock: Boolean = false,
    val discreetPackages: Set<String> = emptySet(),
    // Idée 28 — priorité manuelle par type d'activité (ids IslandMode).
    val priorityOrder: List<String> = emptyList(),
    // Idée 58 — masquage intelligent par contexte, désactivé par défaut.
    // Contextes et surfaces choisis, applications choisies et exceptions.
    // Export/import inclus via ce même JSON.
    val contextHideEnabled: Boolean = false,
    val contextHideContexts: Set<ContextHideContext> = emptySet(),
    val contextHideSurfaces: Set<ContextHideSurface> = emptySet(),
    val contextHidePackages: Set<String> = emptySet(),
    val contextHideExemptPackages: Set<String> = emptySet(),
    // DEMANDE-017 — nouvelle notification en widgets au repos :
    // passer en mode notifications. Désactivé par défaut.
    val idleWidgetsSwitchToNotificationsOnNew: Boolean = false
) {
    fun toJson(): String = JSONObject().apply {
        put("splitOrder", splitOrder.name)
        put("hideInGamesEnabled", hideInGamesEnabled)
        put("gamePackages", JSONArray(gamePackages.toList()))
        put("dndMode", dndMode.name)
        put("accentByAppEnabled", accentByAppEnabled)
        put("accentByApp", JSONObject().apply { accentByApp.forEach { (k, v) -> put(k, v) } })
        put("chargeRingEnabled", chargeRingEnabled)
        put("chargeRingFadePercent", chargeRingFadePercent)
        put("chargeRingThicknessDp", chargeRingThicknessDp.toDouble())
        put("burnInEnabled", burnInEnabled)
        put("burnInAmplitudeDp", burnInAmplitudeDp.toDouble())
        put("burnInIntervalMinutes", burnInIntervalMinutes)
        put("burnInOpacityVariation", burnInOpacityVariation)
        put("burnInElements", burnInElements)
        put("burnInStatsStrip", burnInStatsStrip)
        put("batteryTempBig", batteryTempBig)
        put("pinnedNoteEnabled", pinnedNoteEnabled)
        put("breezyCardEnabled", breezyCardEnabled)
        put("tasksOrgCardEnabled", tasksOrgCardEnabled)
        put("pinnedNoteText", pinnedNoteText)
        put("sunTimesEnabled", sunTimesEnabled)
        put("sunLatitude", sunLatitude.toDouble())
        put("sunLongitude", sunLongitude.toDouble())
        put("lowBatteryAlertPercent", lowBatteryAlertPercent)
        put("chargeAlertPercent", chargeAlertPercent)
        put("batteryHotAlertEnabled", batteryHotAlertEnabled)
        put("batteryHotAlertCelsius", batteryHotAlertCelsius)
        put("mediaSpeedEnabled", mediaSpeedEnabled)
        put("notifSnoozeEnabled", notifSnoozeEnabled)
        put("notifSnoozeMinutes", notifSnoozeMinutes)
        put("customActivityEnabled", customActivityEnabled)
        put("customActivityTitle", customActivityTitle)
        put("customActivityTargetMs", customActivityTargetMs)
        put("discreetEnabled", discreetEnabled)
        put("discreetOnLock", discreetOnLock)
        put("discreetPackages", JSONArray(discreetPackages.toList()))
        put("priorityOrder", JSONArray(priorityOrder))
        put("contextHideEnabled", contextHideEnabled)
        put("contextHideContexts", JSONArray(contextHideContexts.map { it.name }))
        put("contextHideSurfaces", JSONArray(contextHideSurfaces.map { it.name }))
        put("contextHidePackages", JSONArray(contextHidePackages.toList()))
        put("contextHideExemptPackages", JSONArray(contextHideExemptPackages.toList()))
        put("idleWidgetsSwitchToNotificationsOnNew", idleWidgetsSwitchToNotificationsOnNew)
    }.toString()

    companion object {
        val Default = OcelysIslandExtras()

        @Volatile private var cachedRaw: String? = null
        @Volatile private var cachedValue: OcelysIslandExtras = Default

        fun fromJson(raw: String?): OcelysIslandExtras {
            if (raw.isNullOrBlank()) return Default
            if (raw == cachedRaw) return cachedValue
            val parsed = parse(raw)
            cachedRaw = raw
            cachedValue = parsed
            return parsed
        }

        private fun parse(raw: String): OcelysIslandExtras {
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            fun bool(key: String, def: Boolean) = obj.opt(key) as? Boolean ?: def
            fun int(key: String, def: Int, min: Int, max: Int) =
                (obj.opt(key) as? Number)?.toInt()?.coerceIn(min, max) ?: def
            fun float(key: String, def: Float, min: Float, max: Float) =
                (obj.opt(key) as? Number)?.toFloat()?.takeIf { it.isFinite() }
                    ?.coerceIn(min, max) ?: def
            fun packages(key: String): Set<String> {
                val array = obj.optJSONArray(key) ?: return emptySet()
                return (0 until minOf(array.length(), 64))
                    .mapNotNull { array.optString(it).takeIf { p -> p.isNotBlank() && p.length <= 128 } }
                    .toSet()
            }
            val accents = mutableMapOf<String, Long>()
            obj.optJSONObject("accentByApp")?.let { map ->
                map.keys().forEach { pkg ->
                    if (pkg.length <= 128 && accents.size < 64) {
                        (map.opt(pkg) as? Number)?.toLong()?.let { accents[pkg] = it }
                    }
                }
            }
            val orderArray = obj.optJSONArray("priorityOrder")
            val order = if (orderArray == null) emptyList() else
                (0 until minOf(orderArray.length(), 16))
                    .mapNotNull { orderArray.optString(it).takeIf { s -> s.isNotBlank() } }
                    .distinct()
            fun <T : Enum<T>> enumSet(key: String, entries: List<T>): Set<T> {
                val array = obj.optJSONArray(key) ?: return emptySet()
                return (0 until minOf(array.length(), entries.size))
                    .mapNotNull { index ->
                        entries.firstOrNull { it.name == array.optString(index) }
                    }
                    .toSet()
            }
            return OcelysIslandExtras(
                splitOrder = SplitOrder.entries.firstOrNull { it.name == obj.optString("splitOrder") }
                    ?: SplitOrder.Priority,
                hideInGamesEnabled = bool("hideInGamesEnabled", false),
                gamePackages = packages("gamePackages"),
                dndMode = IslandDndMode.entries.firstOrNull { it.name == obj.optString("dndMode") }
                    ?: IslandDndMode.Off,
                accentByAppEnabled = bool("accentByAppEnabled", false),
                accentByApp = accents,
                chargeRingEnabled = bool("chargeRingEnabled", false),
                chargeRingFadePercent = int("chargeRingFadePercent", 80, 10, 100),
                chargeRingThicknessDp = float("chargeRingThicknessDp", 2.5f, 1f, 6f),
                burnInEnabled = bool("burnInEnabled", false),
                burnInAmplitudeDp = float("burnInAmplitudeDp", 2f, 0.5f, 4f),
                burnInIntervalMinutes = int("burnInIntervalMinutes", 5, 1, 60),
                burnInOpacityVariation = bool("burnInOpacityVariation", false),
                burnInElements = bool("burnInElements", true),
                burnInStatsStrip = bool("burnInStatsStrip", true),
                batteryTempBig = bool("batteryTempBig", false),
                pinnedNoteEnabled = bool("pinnedNoteEnabled", false),
                breezyCardEnabled = bool("breezyCardEnabled", false),
                tasksOrgCardEnabled = bool("tasksOrgCardEnabled", false),
                pinnedNoteText = obj.optString("pinnedNoteText").take(140),
                sunTimesEnabled = bool("sunTimesEnabled", false),
                sunLatitude = float("sunLatitude", 48.85f, -89f, 89f),
                sunLongitude = float("sunLongitude", 2.35f, -180f, 180f),
                lowBatteryAlertPercent = int("lowBatteryAlertPercent", 0, 0, 50),
                chargeAlertPercent = int("chargeAlertPercent", 0, 0, 100),
                batteryHotAlertEnabled = bool("batteryHotAlertEnabled", false),
                batteryHotAlertCelsius = int("batteryHotAlertCelsius", 40, 30, 60),
                mediaSpeedEnabled = bool("mediaSpeedEnabled", false),
                notifSnoozeEnabled = bool("notifSnoozeEnabled", false),
                notifSnoozeMinutes = int("notifSnoozeMinutes", 15, 5, 120),
                customActivityEnabled = bool("customActivityEnabled", false),
                customActivityTitle = obj.optString("customActivityTitle").take(80),
                customActivityTargetMs = (obj.opt("customActivityTargetMs") as? Number)
                    ?.toLong()?.coerceAtLeast(0L) ?: 0L,
                discreetEnabled = bool("discreetEnabled", false),
                discreetOnLock = bool("discreetOnLock", false),
                discreetPackages = packages("discreetPackages"),
                priorityOrder = order,
                contextHideEnabled = bool("contextHideEnabled", false),
                contextHideContexts = enumSet(
                    "contextHideContexts", ContextHideContext.entries
                ),
                contextHideSurfaces = enumSet(
                    "contextHideSurfaces", ContextHideSurface.entries
                ),
                contextHidePackages = packages("contextHidePackages"),
                contextHideExemptPackages = packages("contextHideExemptPackages"),
                idleWidgetsSwitchToNotificationsOnNew = bool("idleWidgetsSwitchToNotificationsOnNew", false)
            )
        }
    }
}

/** Logique pure des compléments île, testable sans Android. */
object OcelysIslandRules {

    /** Alpha de l'anneau de charge : plein jusqu'au seuil, puis s'estompe jusqu'à 100 %. */
    fun chargeRingAlpha(percent: Float, fadePercent: Int): Float {
        val fade = fadePercent.coerceIn(10, 100).toFloat()
        if (percent <= fade) return 1f
        if (fade >= 100f) return 1f
        return (1f - (percent - fade) / (100f - fade)).coerceIn(0f, 1f)
    }

    /** Décalage anti-marquage : cycle lent de positions autour de l'origine. */
    fun burnInOffset(step: Long, amplitudeDp: Float): Pair<Float, Float> {
        val positions = listOf(
            0f to 0f, 1f to 0f, 1f to 1f, 0f to 1f,
            -1f to 1f, -1f to 0f, -1f to -1f, 0f to -1f, 1f to -1f
        )
        val (x, y) = positions[Math.floorMod(step, positions.size.toLong()).toInt()]
        return x * amplitudeDp to y * amplitudeDp
    }

    /** Variation d'opacité anti-marquage, très légère (0,92 à 1). */
    fun burnInAlpha(step: Long, variation: Boolean): Float =
        if (!variation) 1f else 0.92f + 0.02f * Math.floorMod(step, 5L).toInt()

    /**
     * Décalage anti-marquage d'une surface collée à un bord
     * latéral (poignée arc/dock) : jamais vers l'extérieur, sinon
     * la poignée serait rognée par le bord de l'écran. Le cycle
     * vertical reste entier, l'horizontal est replié vers
     * l'intérieur. [edge] null = surface libre, cycle complet.
     */
    fun burnInOffsetForEdge(
        step: Long,
        amplitudeDp: Float,
        edge: ElementEdge?
    ): Pair<Float, Float> {
        val (x, y) = burnInOffset(step, amplitudeDp)
        return when (edge) {
            null -> x to y
            ElementEdge.Left -> kotlin.math.abs(x) to y
            ElementEdge.Right -> -kotlin.math.abs(x) to y
        }
    }

    /** Décision de l'avertissement batterie chaude (DEMANDE-010). */
    data class HotBatteryDecision(val alert: Boolean, val announced: Boolean)

    /**
     * Une seule alerte par dépassement du seuil : réarmement seulement
     * après redescente de 2 °C sous le seuil (hystérésis), et au plus une
     * alerte toutes les 15 minutes même si la température oscille.
     * Écran éteint, l'alerte est reportée (pas marquée annoncée) pour être
     * montrée au réveil si la batterie est toujours chaude, sans réveiller
     * l'appareil. Au premier échantillon (démarrage du service), un état
     * déjà chaud est adopté en silence, comme l'état de charge.
     * [tempTenthsC] hors 1..1000 = température inconnue, aucun effet.
     */
    fun hotBatteryDecision(
        enabled: Boolean,
        thresholdCelsius: Int,
        tempTenthsC: Int,
        announced: Boolean,
        lastAlertMs: Long,
        nowMs: Long,
        screenInteractive: Boolean,
        firstSample: Boolean
    ): HotBatteryDecision {
        if (tempTenthsC !in 1..1000) return HotBatteryDecision(false, announced)
        if (!enabled) return HotBatteryDecision(false, false)
        val thresholdTenths = thresholdCelsius.coerceIn(30, 60) * 10
        if (tempTenthsC <= thresholdTenths - 20) return HotBatteryDecision(false, false)
        if (tempTenthsC < thresholdTenths) return HotBatteryDecision(false, announced)
        if (announced) return HotBatteryDecision(false, true)
        if (firstSample) return HotBatteryDecision(false, true)
        if (!screenInteractive) return HotBatteryDecision(false, false)
        if (lastAlertMs > 0L && nowMs - lastAlertMs < 15 * 60_000L) {
            return HotBatteryDecision(false, true)
        }
        return HotBatteryDecision(true, true)
    }

    /** Température en dixièmes de °C, format français : « 42 » ou « 42,5 ». */
    fun formatTenthsCelsius(tempTenthsC: Int): String {
        val whole = tempTenthsC / 10
        val tenth = tempTenthsC % 10
        return if (tenth == 0) "$whole" else "$whole,$tenth"
    }

    fun accentFor(extras: OcelysIslandExtras, packageName: String?): Long? =
        if (!extras.accentByAppEnabled || packageName.isNullOrBlank()) null
        else extras.accentByApp[packageName]

    fun hidesInForeground(extras: OcelysIslandExtras, packageName: String?): Boolean =
        extras.hideInGamesEnabled && !packageName.isNullOrBlank() &&
            packageName in extras.gamePackages

    fun isDiscreet(
        extras: OcelysIslandExtras,
        packageName: String?,
        locked: Boolean
    ): Boolean = extras.discreetEnabled &&
        ((locked && extras.discreetOnLock) ||
            (!packageName.isNullOrBlank() && packageName in extras.discreetPackages))

    /** Rang manuel (idée 28) : les types listés passent devant, dans l'ordre choisi. */
    fun manualRank(extras: OcelysIslandExtras, mode: IslandMode): Int? {
        if (extras.priorityOrder.isEmpty()) return null
        val index = extras.priorityOrder.indexOf(mode.name)
        return if (index < 0) null else index
    }

    /** Texte de compte à rebours de l'activité personnalisée, en français. */
    fun countdownText(targetMs: Long, nowMs: Long): String {
        val diff = targetMs - nowMs
        if (diff <= 0L) return "C'est le moment"
        val minutes = diff / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            days >= 2 -> "Dans $days jours"
            days == 1L -> "Demain"
            hours >= 1 -> "Dans ${hours} h ${minutes % 60} min"
            minutes >= 1 -> "Dans $minutes min"
            else -> "Dans moins d'une minute"
        }
    }

    data class SunTimes(val sunriseMinutes: Int?, val sunsetMinutes: Int?)

    /**
     * Lever/coucher du soleil approchés (algorithme NOAA simplifié),
     * calculés localement depuis des coordonnées saisies à la main.
     * Null aux latitudes polaires quand le soleil ne se lève/couche pas.
     */
    fun sunTimes(
        latitude: Double,
        longitude: Double,
        dayOfYear: Int,
        timeZone: TimeZone,
        dateMs: Long
    ): SunTimes {
        val zenith = Math.toRadians(90.833)
        val lngHour = longitude / 15.0
        fun compute(isSunrise: Boolean): Int? {
            val t = dayOfYear + ((if (isSunrise) 6.0 else 18.0) - lngHour) / 24.0
            val meanAnomaly = 0.9856 * t - 3.289
            var trueLongitude = meanAnomaly +
                1.916 * sin(Math.toRadians(meanAnomaly)) +
                0.020 * sin(Math.toRadians(2 * meanAnomaly)) + 282.634
            trueLongitude = (trueLongitude % 360.0 + 360.0) % 360.0
            var rightAscension = Math.toDegrees(
                kotlin.math.atan(0.91764 * tan(Math.toRadians(trueLongitude)))
            )
            rightAscension = (rightAscension % 360.0 + 360.0) % 360.0
            rightAscension += (kotlin.math.floor(trueLongitude / 90.0) * 90.0 -
                kotlin.math.floor(rightAscension / 90.0) * 90.0)
            rightAscension /= 15.0
            val sinDeclination = 0.39782 * sin(Math.toRadians(trueLongitude))
            val cosDeclination = cos(kotlin.math.asin(sinDeclination))
            val cosHourAngle = (cos(zenith) -
                sinDeclination * sin(Math.toRadians(latitude))) /
                (cosDeclination * cos(Math.toRadians(latitude)))
            if (cosHourAngle > 1.0 || cosHourAngle < -1.0) return null
            var hourAngle = Math.toDegrees(acos(cosHourAngle))
            if (isSunrise) hourAngle = 360.0 - hourAngle
            hourAngle /= 15.0
            val localMeanTime = hourAngle + rightAscension - 0.06571 * t - 6.622
            val utcHours = localMeanTime - lngHour
            val offsetHours = timeZone.getOffset(dateMs) / 3_600_000.0
            val localHours = (utcHours + offsetHours) % 24.0
            val normalized = if (localHours < 0) localHours + 24.0 else localHours
            return (normalized * 60.0).toInt().coerceIn(0, 24 * 60 - 1)
        }
        return SunTimes(compute(true), compute(false))
    }

    fun sunTimesToday(extras: OcelysIslandExtras, nowMs: Long = System.currentTimeMillis()): SunTimes {
        val calendar = Calendar.getInstance().apply { timeInMillis = nowMs }
        return sunTimes(
            extras.sunLatitude.toDouble(),
            extras.sunLongitude.toDouble(),
            calendar.get(Calendar.DAY_OF_YEAR),
            calendar.timeZone,
            nowMs
        )
    }

    fun formatMinutes(minutes: Int?): String =
        if (minutes == null) "--:--" else "%d:%02d".format(minutes / 60, minutes % 60)
}

/**
 * Issue #27 : anti-marquage effectif d'une surface fixe hors île
 * (éléments flottants, bande de statistiques). Valeur effective =
 * interrupteur global ET exception de la surface ; amplitude et
 * intervalle sont ceux du global, un seul réglage à entretenir.
 * Les contrôleurs ne reçoivent que cette config résolue : aucun
 * minuteur ne tourne si [enabled] est faux, et le minuteur est
 * coupé avec la surface (écran éteint, urgence, désactivation).
 */
data class BurnInSurfaceConfig(
    val enabled: Boolean = false,
    val amplitudeDp: Float = 2f,
    val intervalMinutes: Int = 5
) {
    companion object {
        val Off = BurnInSurfaceConfig()

        fun forElements(extras: OcelysIslandExtras): BurnInSurfaceConfig =
            BurnInSurfaceConfig(
                enabled = extras.burnInEnabled && extras.burnInElements,
                amplitudeDp = extras.burnInAmplitudeDp,
                intervalMinutes = extras.burnInIntervalMinutes
            )

        fun forStatsStrip(extras: OcelysIslandExtras): BurnInSurfaceConfig =
            BurnInSurfaceConfig(
                enabled = extras.burnInEnabled && extras.burnInStatsStrip,
                amplitudeDp = extras.burnInAmplitudeDp,
                intervalMinutes = extras.burnInIntervalMinutes
            )
    }
}
