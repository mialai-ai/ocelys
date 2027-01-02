/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.Manifest
import android.content.ComponentName
import android.media.session.MediaSession
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.agupta07505.smartisland.model.CityResult
import com.agupta07505.smartisland.model.DailyUsage
import com.agupta07505.smartisland.model.IdleWidgetKind
import com.agupta07505.smartisland.model.ModeStatus
import com.agupta07505.smartisland.model.NetConnection
import com.agupta07505.smartisland.model.NetUsage
import com.agupta07505.smartisland.model.NotificationCounts
import com.agupta07505.smartisland.model.NotificationSummary
import com.agupta07505.smartisland.model.WeatherConfig
import com.agupta07505.smartisland.model.WeatherDisplay
import com.agupta07505.smartisland.model.WeatherExtras
import com.agupta07505.smartisland.model.WeatherParser
import com.agupta07505.smartisland.model.WeatherPrefs
import com.agupta07505.smartisland.model.WeatherReadouts
import com.agupta07505.smartisland.model.WeatherRefresh
import com.agupta07505.smartisland.model.WeatherSnapshot
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.WidgetIslandContent
import com.agupta07505.smartisland.service.BreezyStore
import com.agupta07505.smartisland.service.BreezyWeather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

class IdleWidgetData internal constructor() {
    /** Wall clock, refreshed every minute (and when the time or zone changes). */
    var nowMs by mutableLongStateOf(System.currentTimeMillis())
        internal set

    /** Battery level 0..100, or -1 until it is known. */
    var batteryPercent by mutableIntStateOf(-1)
        internal set
    var charging by mutableStateOf(false)
        internal set

    /** Battery voltage in mV, 0 = unknown. */
    var batteryVoltageMv by mutableIntStateOf(0)
        internal set

    /** Battery temperature in tenths of a degree Celsius, [NO_TEMPERATURE] = unknown. */
    var batteryTempTenthsC by mutableIntStateOf(NO_TEMPERATURE)
        internal set

    /** Time until the battery is full (ms), -1 = the system cannot tell. */
    var chargeTimeRemainingMs by mutableLongStateOf(-1L)
        internal set

    var batteryCurrentRaw by mutableLongStateOf(Long.MIN_VALUE)
        internal set

    /** When the battery is expected to run out (epoch ms) while it is not charging. */
    var batteryEmptyAtMs by mutableLongStateOf(0L)
        internal set

    /** When the next alarm rings (epoch ms), 0 = none. */
    var nextAlarmMs by mutableLongStateOf(0L)
        internal set

    /** Device-wide traffic in the last couple of seconds, bytes per second. */
    var speedBytesPerSecond by mutableLongStateOf(0L)
        internal set
    var speedIsUpload by mutableStateOf(false)
        internal set

    /** What the device is connected to (read with the speed). */
    var connection by mutableStateOf(NetConnection.None)
        internal set
    var usageToday by mutableStateOf(DailyUsage())
        internal set

    /** Next calendar event within 24 hours, for the date widget. */
    var nextEvent by mutableStateOf<com.agupta07505.smartisland.model.NextEvent?>(null)
        internal set

    /** True while Android's Data Saver is switched on; the net speed island says so. */
    var dataSaver by mutableStateOf(false)
        internal set

    /** 2 directions on their own (bytes per second), for the widget island. */
    var downBytesPerSecond by mutableLongStateOf(0L)
        internal set
    var upBytesPerSecond by mutableLongStateOf(0L)
        internal set

    var weather by mutableStateOf<WeatherSnapshot?>(null)
        internal set

    /** Unread messages and mail, in total and per app (see [NotificationCountTracker]). */
    var notificationSummary by mutableStateOf(NotificationSummary.Empty)
        internal set

    /** Do Not Disturb mode that is on, or [ModeStatus.Off]. */
    var mode by mutableStateOf(ModeStatus.Off)
        internal set

    /** Compteur de pas (#29) : état capteur + réglages emplacement. */
    var stepState by mutableStateOf(
        com.agupta07505.smartisland.model.StepCounterState()
    )
        internal set
    var stepSettings by mutableStateOf(
        com.agupta07505.smartisland.model.StepCounterSettings.Default
    )
        internal set

    /** Session musicale réelle pour le widget Musique, null sans lecture ni pause connue. */
    var music by mutableStateOf<MediaSnapshot?>(null)
        internal set

    companion object {
        const val NO_TEMPERATURE = Int.MIN_VALUE
    }
}

@Composable
fun rememberIdleWidgetData(
    kinds: List<IdleWidgetKind>,
    active: Boolean,
    allowNetwork: Boolean,
    /** Where the weather's place comes from */
    weather: WeatherPrefs = WeatherPrefs(),
    /**
     * Batterie (1.11.5) : widgets réellement affichés. Leurs boucles
     * de données tournent ; les autres kinds ne font qu'une lecture
     * ponctuelle (disponibilité dans la rotation), sans boucle.
     */
    liveKinds: Set<IdleWidgetKind> = kinds.toSet()
): IdleWidgetData {
    val context = LocalContext.current.applicationContext
    val data = remember { IdleWidgetData() }
    val wantsBattery = active && IdleWidgetKind.Battery in kinds
    val wantsAlarm = active && IdleWidgetKind.NextAlarm in kinds
    val wantsTime = active && (IdleWidgetKind.Clock in kinds || IdleWidgetKind.LiveClock in kinds
        || IdleWidgetKind.Date in kinds || wantsAlarm)
    val wantsSpeed = active && IdleWidgetKind.NetSpeed in kinds
    val wantsWind = IdleWidgetKind.Wind in kinds
    // BUG-008 : la météo au repos vient de Breezy Weather en local,
    // aucun réseau Ocelys, donc pas de garde allowNetwork ici.
    val wantsWeather = active && (IdleWidgetKind.Weather in kinds || wantsWind)
    val wantsNotifications = active && IdleWidgetKind.Notifications in kinds
    val wantsMode = active && IdleWidgetKind.Modes in kinds
    val wantsSteps = active && IdleWidgetKind.Steps in kinds
    val wantsMusic = active && IdleWidgetKind.Music in kinds

    NotificationSummaryEffect(data, wantsNotifications)
    ModeEffects(context, data, wantsMode, live = IdleWidgetKind.Modes in liveKinds)
    StepEffects(context, data, wantsSteps)
    MusicEffect(context, data, wantsMusic)
    ClockBatteryAlarmEffect(context, data, wantsTime, wantsBattery, wantsAlarm)
    CalendarEffect(
        context, data,
        wantsCalendar = active && IdleWidgetKind.Date in kinds,
        live = IdleWidgetKind.Date in liveKinds
    )
    NetSpeedEffect(context, data, wantsSpeed, live = IdleWidgetKind.NetSpeed in liveKinds)
    WeatherEffect(
        context, data, wantsWeather, wantsWind, weather,
        live = IdleWidgetKind.Weather in liveKinds || IdleWidgetKind.Wind in liveKinds
    )
    return data
}

@Composable
@NonRestartableComposable
private fun NotificationSummaryEffect(data: IdleWidgetData, wantsNotifications: Boolean) {
    LaunchedEffect(wantsNotifications) {
        if (!wantsNotifications) {
            data.notificationSummary = NotificationSummary.Empty
            return@LaunchedEffect
        }
        NotificationCountTracker.entries.collect { data.notificationSummary = NotificationCounts.summarize(it) }
    }
}

@Composable
@NonRestartableComposable
private fun ModeEffects(context: Context, data: IdleWidgetData, wantsMode: Boolean, live: Boolean) {
    // Do Not Disturb: the system announces filter and policy changes
    DisposableEffect(context, wantsMode) {
        if (!wantsMode) {
            data.mode = ModeStatus.Off
            return@DisposableEffect onDispose { }
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                data.mode = DndModeReader.read(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(NotificationManager.ACTION_NOTIFICATION_POLICY_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        data.mode = DndModeReader.read(context)
        onDispose { runCatchingLogged("IdleWidgetData", "Could not unregister the mode receiver") { context.unregisterReceiver(receiver) } }
    }
    LaunchedEffect(wantsMode, live) {
        // Filet 60 s seulement widget Modes réellement affiché ;
        // sinon le broadcast DND suffit (événement rare, code court).
        if (!wantsMode || !live) return@LaunchedEffect
        while (true) {
            delay(MODE_POLL_MS)
            val now = withContext(Dispatchers.Default) { DndModeReader.read(context) }
            if (now != data.mode) data.mode = now
        }
    }
}

@Composable
@NonRestartableComposable
private fun ClockBatteryAlarmEffect(
    context: Context,
    data: IdleWidgetData,
    wantsTime: Boolean,
    wantsBattery: Boolean,
    wantsAlarm: Boolean
) {
    DisposableEffect(context, wantsTime, wantsBattery, wantsAlarm) {
        if (!wantsTime && !wantsBattery && !wantsAlarm) return@DisposableEffect onDispose { }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                runCatchingLogged("IdleWidgetData", "Idle widget broadcast failed") {
                    when (intent?.action) {
                        Intent.ACTION_TIME_TICK, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED ->
                            data.nowMs = System.currentTimeMillis()
                        Intent.ACTION_BATTERY_CHANGED -> readBattery(context, data, intent)
                        AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> data.nextAlarmMs = nextAlarmMs(context)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            if (wantsTime) {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            if (wantsBattery) addAction(Intent.ACTION_BATTERY_CHANGED)
            if (wantsAlarm) addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        // Whatever the clock showed while the widgets were off is stale
        data.nowMs = System.currentTimeMillis()
        if (wantsAlarm) {
            data.nextAlarmMs = runCatchingLogged("IdleWidgetData", "Reading next alarm failed") { nextAlarmMs(context) } ?: 0L
        }
        // a sticky broadcast (the battery one) answers the registration itself
        val sticky = runCatchingLogged("IdleWidgetData", "Could not register the idle receiver") {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        if (wantsBattery && sticky != null && sticky.action == Intent.ACTION_BATTERY_CHANGED) {
            runCatchingLogged("IdleWidgetData", "Reading initial battery state failed") { readBattery(context, data, sticky) }
        }
        onDispose { runCatchingLogged("IdleWidgetData", "Could not unregister the battery receiver") { context.unregisterReceiver(receiver) } }
    }
}

@Composable
@NonRestartableComposable
private fun CalendarEffect(context: Context, data: IdleWidgetData, wantsCalendar: Boolean, live: Boolean) {
    LaunchedEffect(wantsCalendar, live) {
        if (!wantsCalendar) {
            data.nextEvent = null
            return@LaunchedEffect
        }
        while (true) {
            BatteryDiagnostics.onWidgetDataSample()
            runSuspendCatchingLogged("IdleWidgetData", "Calendar query failed") {
                val event = withContext(Dispatchers.IO) { CalendarReader.nextEvent(context, System.currentTimeMillis()) }
                if (event != data.nextEvent) data.nextEvent = event
            }
            // Non affiché : une lecture ponctuelle suffit à la rotation.
            if (!live) break
            delay(CALENDAR_POLL_MS)
        }
    }
}

@Composable
@NonRestartableComposable
private fun NetSpeedEffect(context: Context, data: IdleWidgetData, wantsSpeed: Boolean, live: Boolean) {
    LaunchedEffect(wantsSpeed, live) {
        if (!wantsSpeed) {
            data.speedBytesPerSecond = 0L
            data.downBytesPerSecond = 0L
            data.upBytesPerSecond = 0L
            data.connection = NetConnection.None
            data.dataSaver = false
            return@LaunchedEffect
        }
        // Non affiché : un seul échantillon (disponibilité), pas de boucle 2 s.
        sampleNetSpeed(context, data, maxSamples = if (live) Int.MAX_VALUE else 1)
    }
}

private fun todayDayKey(): Int = Calendar.getInstance().let {
    NetUsage.dayKey(it.get(Calendar.YEAR), it.get(Calendar.MONTH), it.get(Calendar.DAY_OF_MONTH))
}

private fun mobileTrafficTotal(): Long {
    val r = TrafficStats.getMobileRxBytes()
    val t = TrafficStats.getMobileTxBytes()
    return if (r == TrafficStats.UNSUPPORTED.toLong() || t == TrafficStats.UNSUPPORTED.toLong()) -1L else r + t
}

/** Samples traffic every [SPEED_SAMPLE_MS] until cancelled, the daily counter is saved when this stops. */
private suspend fun sampleNetSpeed(context: Context, data: IdleWidgetData, maxSamples: Int = Int.MAX_VALUE) {
    val store = NetUsageStore(context)
    var usage = NetUsage.rolled(store.load(), todayDayKey())
    data.usageToday = usage
    data.connection = NetConnectionReader.read(context)
    data.dataSaver = DataSaverReader.isOn(context)
    var lastRx = TrafficStats.getTotalRxBytes()
    var lastTx = TrafficStats.getTotalTxBytes()
    var lastMobile = mobileTrafficTotal()
    var lastAt = SystemClock.elapsedRealtime()
    var unsaved = 0
    var samples = 0
    try {
        while (samples < maxSamples) {
            samples++
            delay(SPEED_SAMPLE_MS)
            BatteryDiagnostics.onWidgetDataSample()
            val rx = TrafficStats.getTotalRxBytes()
            val tx = TrafficStats.getTotalTxBytes()
            val mobile = mobileTrafficTotal()
            val at = SystemClock.elapsedRealtime()
            val seconds = (at - lastAt).coerceAtLeast(1L) / 1000.0
            val connection = NetConnectionReader.read(context)
            if (connection != data.connection) data.connection = connection
            val saver = DataSaverReader.isOn(context)
            if (saver != data.dataSaver) data.dataSaver = saver
            if (rx == TrafficStats.UNSUPPORTED.toLong() || tx == TrafficStats.UNSUPPORTED.toLong()) {
                data.speedBytesPerSecond = 0L
                data.downBytesPerSecond = 0L
                data.upBytesPerSecond = 0L
            } else {
                val down = ((rx - lastRx).coerceAtLeast(0L) / seconds).toLong()
                val up = ((tx - lastTx).coerceAtLeast(0L) / seconds).toLong()
                data.speedIsUpload = up > down
                data.downBytesPerSecond = down
                data.upBytesPerSecond = up
                data.speedBytesPerSecond = maxOf(down, up)
                val total = (rx - lastRx).coerceAtLeast(0L) + (tx - lastTx).coerceAtLeast(0L)
                val mobileDelta = if (mobile >= 0L && lastMobile >= 0L) mobile - lastMobile else 0L
                val (wifiDelta, mobileShare) = NetUsage.split(total, mobileDelta)
                val next = NetUsage.add(usage, todayDayKey(), wifiDelta, mobileShare)
                if (next != usage) {
                    usage = next
                    data.usageToday = usage
                    unsaved++
                }
                // Written every half minute (and when this stops)
                if (unsaved >= USAGE_SAVE_EVERY) {
                    store.save(usage)
                    unsaved = 0
                }
            }
            lastRx = rx
            lastTx = tx
            lastMobile = mobile
            lastAt = at
        }
    } finally {
        if (unsaved > 0) store.save(usage)
    }
}

@Composable
@NonRestartableComposable
private fun WeatherEffect(
    context: Context,
    data: IdleWidgetData,
    wantsWeather: Boolean,
    wantsWind: Boolean,
    weather: WeatherPrefs,
    live: Boolean
) {
    val refreshNonce by IdleWeather.refreshNonce.collectAsState()
    LaunchedEffect(wantsWeather, wantsWind, weather, refreshNonce, live) {
        if (!wantsWeather) return@LaunchedEffect
        keepWeatherFresh(context, data, wantsWind, weather, live)
    }
}

/** Shows the cached reading, refetches when due or when it lacks what the choices need. Runs until cancelled. */
private suspend fun keepWeatherFresh(
    context: Context,
    data: IdleWidgetData,
    wantsWind: Boolean,
    weather: WeatherPrefs,
    live: Boolean
) {
    // a reading fetched for another city or provider is not shown
    data.weather = IdleWeather.cachedFor(context, weather)
    while (true) {
        val latest = IdleWeather.cachedFor(context, weather)
        if (latest == null) {
            data.weather = null
        } else if (latest.fetchedAtMs >= (data.weather?.fetchedAtMs ?: 0L)) {
            data.weather = latest
        }
        val age = System.currentTimeMillis() - (data.weather?.fetchedAtMs ?: 0L)
        // a stored reading can lack what the choices need now
        val shown = data.weather
        val missingData = (wantsWind && (shown?.windKmh ?: -1f) < 0f) ||
            (shown != null && WeatherDisplay.missingData(weather.pillMode, weather.effectiveReadouts(), shown))
        if (WeatherRefresh.shouldFetch(weather.refreshMs, shown != null, age, missingData)) {
            val fresh = IdleWeather.fetch(context, weather)
            if (fresh != null) data.weather = fresh
        }
        // Non affiché : une lecture ponctuelle suffit à la rotation.
        if (!live) break
        val shownAge = System.currentTimeMillis() - (data.weather?.fetchedAtMs ?: 0L)
        // Batterie (1.11.5) : plus de sondage 60 s. On attend le
        // prochain partage Breezy (événement) ou l'échéance de
        // fraîcheur, au plus tôt des deux.
        val waitMs = WeatherRefresh.waitMs(weather.refreshMs, data.weather != null, shownAge)
            .coerceAtLeast(60_000L)
        val seenVersion = BreezyStore.version.value
        withTimeoutOrNull(waitMs) {
            BreezyStore.version.first { it != seenVersion }
        }
    }
}

private const val SPEED_SAMPLE_MS = 2000L

private const val CALENDAR_POLL_MS = 60_000L

private const val USAGE_SAVE_EVERY = 15
// 1.8.0 : le broadcast annonce les changements DND ; filet 60 s
// au lieu d'un sondage 5 s (widget Modes actif seulement).
private const val MODE_POLL_MS = 60_000L

internal fun readBattery(context: Context, data: IdleWidgetData, intent: Intent) {
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level >= 0 && scale > 0) data.batteryPercent = (level * 100 / scale).coerceIn(0, 100)
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    data.charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    data.batteryVoltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0).coerceAtLeast(0)
    data.batteryTempTenthsC = if (intent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
        intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, IdleWidgetData.NO_TEMPERATURE)
    } else {
        IdleWidgetData.NO_TEMPERATURE
    }
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    data.batteryCurrentRaw = if (manager == null) Long.MIN_VALUE else {
        manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    }
    if (data.charging) {
        data.chargeTimeRemainingMs = if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            manager.computeChargeTimeRemaining()
        } else {
            -1L
        }
        data.batteryEmptyAtMs = 0L
    } else {
        data.chargeTimeRemainingMs = -1L
        var remainingMs = -1L
        if (Build.VERSION.SDK_INT >= 33) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            remainingMs = power?.batteryDischargePrediction?.toMillis() ?: -1L
        }
        if (remainingMs <= 0L && manager != null) {
            val counterUah = manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            remainingMs = WidgetIslandContent.dischargeRemainingMs(counterUah, data.batteryCurrentRaw)
        }
        data.batteryEmptyAtMs = if (remainingMs > 0L) System.currentTimeMillis() + remainingMs else 0L
    }
}

private fun nextAlarmMs(context: Context): Long =
    quietly { (context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager)?.nextAlarmClock?.triggerTime } ?: 0L

object IdleWeather {
    const val RETRY_MS = WeatherRefresh.RETRY_MS
    private const val TAG = "IdleWeather"
    private const val PREFS = "idle_widget_weather"
    private const val GPS_MAX_AGE_MS = 7 * 24 * 60 * 60 * 1000L
    private const val IP_MAX_AGE_MS = 6 * 60 * 60 * 1000L

    /** Bumped when a reading was fetched on request (Settings > Refresh now). */
    val refreshNonce = MutableStateFlow(0)

    fun notifyRefreshed() = refreshNonce.update { it + 1 }

    fun hasLocationPermission(context: Context): Boolean = false // location removed

    /**
     * BUG-008 : lecture météo locale depuis Breezy Weather, même source
     * opt-in que le panneau météo et la carte île. Aucun réseau Ocelys.
     * Panneau Breezy désactivé, app absente ou données absentes = null,
     * le widget reste masqué, aucune donnée inventée.
     */
    fun cached(context: Context): WeatherSnapshot? {
        if (!ToolsStore.load(context).breezyPanelEnabled) return null
        val breezy = BreezyStore.load(context) ?: return null
        return breezy.toSnapshot()
    }

    fun cachedFor(context: Context, prefs: WeatherPrefs): WeatherSnapshot? = cached(context)

    /** Keeps the last known coarse location (rounded). */
    fun captureLocation(context: Context): Boolean = false // location removed

    fun hasStoredPlace(context: Context): Boolean = cached(context) != null

    suspend fun fetch(context: Context, prefs: WeatherPrefs = WeatherPrefs()): WeatherSnapshot? =
        cached(context)

    private fun BreezyWeather.toSnapshot(): WeatherSnapshot? {
        val temp = tempCelsius ?: return null
        val nowSec = System.currentTimeMillis() / 1000L
        val isDay = when {
            sunriseSec > 0L && sunsetSec > sunriseSec -> nowSec in sunriseSec until sunsetSec
            condition.contains("nuit", ignoreCase = true) ||
                condition.contains("night", ignoreCase = true) -> false
            else -> Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 7..19
        }
        return WeatherSnapshot(
            temperatureC = temp.toFloat(),
            weatherCode = breezyWeatherCode(conditionCode, condition),
            isDay = isDay,
            fetchedAtMs = updatedAtMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            windKmh = windKmh ?: -1f,
            windDirectionDeg = windDirectionDeg ?: -1,
            feelsLikeC = feelsLikeCelsius?.toFloat() ?: Float.NaN,
            detailed = true,
            extras = WeatherExtras(
                highC = maxCelsius?.toFloat() ?: Float.NaN,
                lowC = minCelsius?.toFloat() ?: Float.NaN,
                rainChancePct = precipProbability ?: -1,
                humidityPct = humidity ?: -1,
                uvIndex = uvIndex ?: -1f,
                sunriseSec = sunriseSec,
                sunsetSec = sunsetSec,
                asked = setOf(
                    WeatherReadouts.HIGH_LOW, WeatherReadouts.HUMIDITY,
                    WeatherReadouts.UV, WeatherReadouts.RAIN, WeatherReadouts.SUN
                )
            )
        )
    }

    /**
     * Code Gadgetbridge/OpenWeatherMap quand il est fourni, sinon
     * correspondance prudente sur le texte de condition Breezy.
     * Retourne un code WMO compris par weatherLook().
     */
    private fun breezyWeatherCode(code: Int?, condition: String): Int {
        if (code != null) {
            return when (code) {
                in 200..232 -> 95 // orage
                in 300..321 -> 51 // bruine
                in 500..504 -> 61 // pluie
                511 -> 66
                in 520..531 -> 80 // averses
                in 600..622 -> 71 // neige
                in 700..781 -> 45 // brouillard
                800 -> 0 // dégagé
                801, 802 -> 2 // peu nuageux
                803, 804 -> 3 // couvert
                else -> code.takeIf { it in 0..99 } ?: 3
            }
        }
        val text = condition.lowercase(Locale.ROOT)
        return when {
            listOf("orage", "thunder", "storm").any { it in text } -> 95
            listOf("neige", "snow", "grésil", "sleet").any { it in text } -> 71
            listOf("averse", "shower").any { it in text } -> 80
            listOf("bruine", "drizzle").any { it in text } -> 51
            listOf("pluie", "rain").any { it in text } -> 61
            listOf("brouillard", "fog", "brume", "mist").any { it in text } -> 45
            listOf("couvert", "overcast").any { it in text } -> 3
            listOf("nuage", "cloud").any { it in text } -> 2
            listOf("dégagé", "ensoleillé", "clair", "clear", "sunny").any { it in text } -> 0
            else -> 3
        }
    }

    /** City search for the manual source (weather provider's geocoding service, no key). */
    suspend fun searchCities(query: String): List<CityResult> = emptyList() // geocoding network removed

}

/**
 * Compteur de pas (#29) dans l'île au repos : aucun sondage ici,
 * on écoute l'état déjà produit par le contrôleur capteur armé par
 * l'hôte écran allumé, plus les réglages pour les coches île.
 */
@Composable
@NonRestartableComposable
private fun StepEffects(context: Context, data: IdleWidgetData, wantsSteps: Boolean) {
    LaunchedEffect(wantsSteps) {
        if (!wantsSteps) {
            data.stepState =
                com.agupta07505.smartisland.model.StepCounterState()
            data.stepSettings =
                com.agupta07505.smartisland.model.StepCounterSettings.Default
            return@LaunchedEffect
        }
        ToolsStore.load(context)
        // Deux flux, une seule tâche : réglages puis état capteur.
        launch {
            ToolsStore.settings.collect { tools ->
                data.stepSettings = tools.stepCounter
            }
        }
        com.agupta07505.smartisland.service.StepCounterController.state
            .collect { data.stepState = it }
    }
}

/**
 * Choix de la session du widget Musique : une lecture en cours
 * d'abord, sinon la session en pause la plus récente. Les
 * sessions terminées ou sans titre ne sont jamais choisies.
 */
internal fun chooseIdleMusic(sessions: Collection<MediaSnapshot>): MediaSnapshot? {
    val usable = sessions.filter { !it.isSessionInactive && !it.title.isNullOrBlank() }
    return usable.lastOrNull { it.isPlaying } ?: usable.lastOrNull()
}

/**
 * Widget Musique : écoute événementielle des sessions média,
 * seulement widget sélectionné et surface active (écran allumé,
 * voir rememberIdleWidgetFrame). Aucun sondage, aucune animation ;
 * écran éteint, l'écoute est retirée et l'état effacé.
 */
@Composable
@NonRestartableComposable
private fun MusicEffect(context: Context, data: IdleWidgetData, wantsMusic: Boolean) {
    DisposableEffect(context, wantsMusic) {
        if (!wantsMusic) {
            data.music = null
            return@DisposableEffect onDispose { }
        }
        val sessions = LinkedHashMap<MediaSession.Token, MediaSnapshot>()
        val listener = ComponentName(
            context,
            com.agupta07505.smartisland.service.SmartIslandNotificationListenerService::class.java
        )
        val watcher = MediaSessionWatcher(
            context = context,
            listener = listener,
            onSnapshot = { snapshot ->
                val token = snapshot.sessionToken
                if (token != null) {
                    if (snapshot.isSessionInactive || snapshot.title.isNullOrBlank()) {
                        sessions.remove(token)
                    } else {
                        // Réinsertion : la plus récente passe en dernier.
                        sessions.remove(token)
                        sessions[token] = snapshot
                    }
                    data.music = chooseIdleMusic(sessions.values)
                }
            },
            onSessionEnded = { token, _ ->
                sessions.remove(token)
                data.music = chooseIdleMusic(sessions.values)
            }
        )
        watcher.start()
        onDispose {
            watcher.stop()
            sessions.clear()
            data.music = null
        }
    }
}
