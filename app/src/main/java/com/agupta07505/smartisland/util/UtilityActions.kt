/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.accessibilityservice.AccessibilityService
import android.app.ActivityManager
import android.app.NotificationManager
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.telephony.SubscriptionManager
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.model.UtilityType
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.agupta07505.smartisland.util.OcelysMessage
import java.io.File

private const val TAG = "UtilityActions"
private const val TORCH_HOLD_MS = 60_000L
// #F10 : les exports CSV partagés via FileProvider sont préservés
// du clear cache, mais les plus anciens de plus de 7 jours sont
// nettoyés pour borner leur accumulation.
private const val EXPORTS_MAX_AGE_MS = 7 * 24 * 60 * 60 * 1000L

object UtilityBridge {
    @Volatile var collapse: (() -> Unit)? = null
    @Volatile var globalAction: ((Int) -> Boolean)? = null

    /** Opens the package in a floating window; returns whether it was started. */
    @Volatile var openFloating: ((String) -> Boolean)? = null

    /** Opens a system page (an intent) in a floating window. */
    @Volatile var openIntentFloating: ((Intent) -> Boolean)? = null

    /** The flashlight tile switched the torch: the island follows at the tap, not when the camera confirms. */
    @Volatile var torchToggled: ((Boolean) -> Unit)? = null

    fun clear() {
        torchToggled = null
        collapse = null
        globalAction = null
        openFloating = null
        openIntentFloating = null
    }
}

object UtilityActions {
    private val exceptionHandler = CoroutineExceptionHandler { _, error ->
        AppLogRecorder.e(TAG, "Unhandled utility coroutine failure", error)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val main = Handler(Looper.getMainLooper())

    fun launch(block: suspend () -> Unit) {
        scope.launch {
            runSuspendCatchingLogged(TAG, "Utility async action failed") { block() }
        }
    }

    private const val SCREENSHOT_DELAY_MS = 450L

    @Volatile var torchOn: Boolean = false
        private set
    @Volatile private var torchCallbackRegistered = false

    fun run(context: Context, type: UtilityType, calculatorPackage: String = "") {
        val app = context.applicationContext
        when (type) {
            UtilityType.Flashlight -> toggleTorch(app)
            UtilityType.WiFi -> toggleWifi(app)
            UtilityType.MobileData -> toggleMobileData(app)
            UtilityType.Hotspot -> toggleHotspot(app)
            UtilityType.ClearCache -> clearBackground(app)
            UtilityType.Screenshot -> screenshot(app)
            UtilityType.LockScreen -> lockScreen(app)
            UtilityType.ScreenRecorder -> toggleScreenRecord(app)
            // The Utilities page asks for a length first (see startTimer)
            UtilityType.Timer -> Unit
            UtilityType.Stopwatch -> toggleStopwatch(app)
            UtilityType.Calculator -> if (calculatorPackage.isNotBlank()) launchApp(app, calculatorPackage,
                floating = true)
            UtilityType.VoiceRecorder -> startFirst(app, listOf(Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)))
            // The one utility that always opens full screen, never in a floating window
            UtilityType.Camera -> startFull(app, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            UtilityType.Bluetooth -> toggleBluetooth(app)
            UtilityType.AirplaneMode -> toggleAirplane(app)
            UtilityType.AutoRotate -> toggleAutoRotate(app)
            UtilityType.DarkMode -> toggleDarkMode(app)
            UtilityType.BatterySaver -> toggleBatterySaver(app)
            UtilityType.AppWidget -> Unit
        }
    }

    private fun startFull(context: Context, intent: Intent): Boolean {
        val started = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
        if (started) UtilityBridge.collapse?.invoke() else toast(context, R.string.utility_action_failed)
        return started
    }

    fun bluetoothEnabled(context: Context): Boolean = quietly(false) {
        (context.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager)
            .adapter?.isEnabled == true
    }

    private fun toggleBluetooth(context: Context) {
        startFirst(context, listOf(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
    }

    fun airplaneModeEnabled(context: Context): Boolean =
        Settings.Global.getInt(context.applicationContext.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1

    private fun toggleAirplane(context: Context) {
        startFirst(context, listOf(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)))
    }

    fun autoRotateEnabled(context: Context): Boolean =
        Settings.System.getInt(context.applicationContext.contentResolver, Settings.System.ACCELEROMETER_ROTATION,
            0) == 1

    private fun toggleAutoRotate(context: Context) {
        val app = context.applicationContext
        if (!ensureCanWriteSettings(app)) return
        runCatchingLogged(TAG, "Could not change auto rotate") {
            Settings.System.putInt(app.contentResolver, Settings.System.ACCELEROMETER_ROTATION,
                if (autoRotateEnabled(app)) 0 else 1)
        }
    }

    /** System's night mode (not this app's own theme). */
    fun darkModeEnabled(context: Context): Boolean =
        (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun toggleDarkMode(context: Context) {
        startFirst(context, listOf(Intent(Settings.ACTION_DISPLAY_SETTINGS)))
    }

    fun batterySaverEnabled(context: Context): Boolean = quietly(false) {
        (context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    }

    private fun toggleBatterySaver(context: Context) {
        startFirst(context, listOf(Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)))
    }

    fun autoBrightnessEnabled(context: Context): Boolean =
        Settings.System.getInt(
            context.applicationContext.contentResolver,
            Settings.System.SCREEN_BRIGHTNESS_MODE,
            Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
        ) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC

    fun toggleAutoBrightness(context: Context) {
        val app = context.applicationContext
        if (!ensureCanWriteSettings(app)) return
        runCatchingLogged(TAG, "Could not change auto brightness") {
            Settings.System.putInt(
                app.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                if (autoBrightnessEnabled(app)) Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL else Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
            )
        }
    }

    fun ringerMode(context: Context): Int = quietly(AudioManager.RINGER_MODE_NORMAL) {
        (context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode
            ?: AudioManager.RINGER_MODE_NORMAL
    }

    fun dndAccessGranted(context: Context): Boolean = quietly(false) {
        (context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
            ?.isNotificationPolicyAccessGranted == true
    }

    /** Cycles the ringer: ring, then vibrate, then silent, then ring again. */
    fun toggleRinger(context: Context) {
        val app = context.applicationContext
        val am = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatchingLogged(TAG, "Could not change the ringer mode") {
            when (am.ringerMode) {
                AudioManager.RINGER_MODE_NORMAL -> am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                AudioManager.RINGER_MODE_VIBRATE -> {
                    if (dndAccessGranted(app)) {
                        try {
                            am.ringerMode = AudioManager.RINGER_MODE_SILENT
                        } catch (_: SecurityException) {
                            am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                            toast(app, R.string.utility_ringer_needs_dnd)
                        }
                    } else {
                        am.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        toast(app, R.string.utility_ringer_needs_dnd)
                    }
                }
                else -> am.ringerMode = AudioManager.RINGER_MODE_NORMAL
            }
        }
    }

    fun calculatorApps(context: Context): List<LaunchableApp> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, LaunchableApp>()
        runCatchingLogged(TAG, "Could not list the calculator apps") {
            val selector = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)
            pm.queryIntentActivities(selector, 0).forEach { info ->
                found.putIfAbsent(info.activityInfo.packageName,
                    LaunchableApp(info.activityInfo.packageName, info.loadLabel(pm).toString()))
            }
        }
        runCatchingLogged(TAG, "Could not list the launcher apps") {
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .forEach { info ->
                val pkg = info.activityInfo.packageName
                val label = info.loadLabel(pm).toString()
                if (pkg != context.packageName && (pkg.contains("calc", true) || label.contains("calc", true))) {
                    found.putIfAbsent(pkg, LaunchableApp(pkg, label))
                }
            }
        }
        return found.values.toList()
    }

    fun isInstalled(context: Context, packageName: String): Boolean =
        packageName.isNotBlank() && context.packageManager.getLaunchIntentForPackage(packageName) != null

    fun launchApp(context: Context, packageName: String, floating: Boolean) {
        if (floating && UtilityBridge.openFloating?.invoke(packageName) == true) return
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            toast(context, R.string.utility_app_missing)
            return
        }
        runCatchingLogged(TAG, "Could not launch the app") {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        UtilityBridge.collapse?.invoke()
    }

    // Batterie (1.11.5) : le callback torche est compté et
    // désenregistré quand plus personne ne regarde (tuile QS fermée,
    // grille fermée, délai après un appui). Avant, un callback
    // anonyme restait enregistré pour la vie du processus.
    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { torchOn = enabled }
    }
    private var torchWatchers = 0
    private var torchHoldUntilMs = 0L
    private val torchReleaseRunnable = Runnable { maybeUnregisterTorch() }

    /** Starts following the torch so [torchOn] is right before the first tap. */
    fun watchTorch(context: Context) {
        torchWatchers++
        registerTorchCallback(context)
    }

    /** Arrête de suivre la torche ; désenregistre si plus aucun regardeur. */
    fun unwatchTorch(context: Context) {
        if (torchWatchers > 0) torchWatchers--
        torchAppContext = context.applicationContext
        maybeUnregisterTorch()
    }

    private var torchAppContext: Context? = null

    private fun registerTorchCallback(context: Context) {
        torchAppContext = context.applicationContext
        if (torchCallbackRegistered) return
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        runCatchingLogged(TAG, "Could not follow the torch") {
            cm.registerTorchCallback(torchCallback, main)
            torchCallbackRegistered = true
        }
    }

    private fun maybeUnregisterTorch() {
        if (!torchCallbackRegistered || torchWatchers > 0) return
        val remaining = torchHoldUntilMs - android.os.SystemClock.elapsedRealtime()
        if (remaining > 0) {
            main.removeCallbacks(torchReleaseRunnable)
            main.postDelayed(torchReleaseRunnable, remaining)
            return
        }
        val context = torchAppContext ?: return
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        runCatchingLogged(TAG, "Could not stop following the torch") {
            cm.unregisterTorchCallback(torchCallback)
        }
        torchCallbackRegistered = false
    }

    private fun toggleTorch(context: Context) {
        // Suivi temporaire : l'état reste juste le temps des appuis
        // rapprochés, puis le callback est désenregistré.
        registerTorchCallback(context)
        torchHoldUntilMs = android.os.SystemClock.elapsedRealtime() + TORCH_HOLD_MS
        main.removeCallbacks(torchReleaseRunnable)
        main.postDelayed(torchReleaseRunnable, TORCH_HOLD_MS)
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        runCatchingLogged(TAG, "Could not toggle the torch") {
            // The cached torch camera: scanning every camera's characteristics on each tap is slow
            val id = TorchCapabilities.detect(context)?.cameraId
                ?: run { toast(context, R.string.utility_no_flash); return }
            val target = !torchOn
            cm.setTorchMode(id, target)
            torchOn = target
            UtilityBridge.torchToggled?.invoke(target)
        }
    }

    fun wifiEnabled(context: Context): Boolean =
        (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).isWifiEnabled

    private fun toggleWifi(context: Context) {
        // Audit : avant Android 10, setWifiEnabled exigait CHANGE_WIFI_STATE,
        // permission non déclarée (règle projet : pas de nouvelle autorisation
        // sans arbitrage) ; on ouvre les Réglages Wi-Fi, le repli de openPanel
        // prend le relais là où le panneau n'existe pas.
        openPanel(context, Settings.Panel.ACTION_WIFI, Settings.ACTION_WIFI_SETTINGS)
    }

    fun mobileDataEnabled(context: Context): Boolean {
        val app = context.applicationContext
        val subId = SubscriptionManager.getDefaultDataSubscriptionId()
        if (subId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
            val perSim = Settings.Global.getInt(app.contentResolver, "mobile_data$subId", -1)
            if (perSim != -1) return perSim == 1
        }
        return Settings.Global.getInt(app.contentResolver, "mobile_data", 1) == 1
    }

    private fun toggleMobileData(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            openPanel(context, Settings.Panel.ACTION_INTERNET_CONNECTIVITY, Settings.ACTION_DATA_ROAMING_SETTINGS)
        } else {
            startFirst(context, listOf(Intent(Settings.ACTION_DATA_ROAMING_SETTINGS),
                Intent(Settings.ACTION_WIRELESS_SETTINGS)))
        }
    }

    private fun openPanel(context: Context, panelAction: String, fallbackAction: String) {
        val shown = runCatching { context.startActivity(Intent(panelAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .isSuccess
        if (shown) {
            UtilityBridge.collapse?.invoke()
            return
        }
        startFirst(context, listOf(Intent(fallbackAction)))
    }

    private fun clearBackground(context: Context) {
        scope.launch {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val pm = context.packageManager
            val home = quietly(emptySet()) {
                pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
                    .map { it.activityInfo.packageName }.toSet()
            }
            var stopped = 0
            if (am != null) {
                runCatchingLogged(TAG, "Could not stop background apps") {
                    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                        .map { it.activityInfo.packageName }
                        .distinct()
                        .filter { it != context.packageName && it !in home }
                        .forEach { pkg -> am.killBackgroundProcesses(pkg); stopped++ }
                }
            }
            runCatchingLogged(TAG, "Could not clear the app cache") {
                val exports = File(context.cacheDir, "exports")
                context.cacheDir.listFiles()?.forEach { file ->
                    // Audit F10 : cache-path/exports (res/xml/file_paths.xml)
                    // contient les exports CSV partagés via FileProvider,
                    // pas du cache jetable — les supprimer invaliderait
                    // l'URI déjà partagée.
                    if (file == exports) return@forEach
                    file.deleteRecursively()
                }
                // Nettoyage borné des anciens exports CSV : seuls les
                // fichiers .csv de plus de 7 jours sont supprimés ; les
                // exports récents (partage en cours) sont préservés.
                val oldestAllowed = System.currentTimeMillis() - EXPORTS_MAX_AGE_MS
                exports.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.endsWith(".csv", ignoreCase = true) &&
                        file.lastModified() < oldestAllowed
                    ) {
                        file.delete()
                    }
                }
            }
            main.post { toast(context, R.string.utility_cache_cleared) }
        }
        UtilityBridge.collapse?.invoke()
    }

    private fun screenshot(context: Context) {
        UtilityBridge.collapse?.invoke()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) { toast(context, R.string.utility_needs_android_9); return }
        main.postDelayed({
            if (UtilityBridge.globalAction?.invoke(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT) != true) {
                toast(context, R.string.utility_action_failed)
            }
        }, SCREENSHOT_DELAY_MS)
    }

    private fun lockScreen(context: Context) {
        UtilityBridge.collapse?.invoke()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) { toast(context, R.string.utility_needs_android_9); return }
        if (UtilityBridge.globalAction?.invoke(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN) != true) {
            toast(context, R.string.utility_action_failed)
        }
    }

    private fun toggleScreenRecord(context: Context) {
        UtilityBridge.collapse?.invoke()
        main.postDelayed({
            if (UtilityBridge.globalAction?.invoke(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) == true) {
                toast(context, R.string.utility_recorder_use_tile)
            }
        }, SCREENSHOT_DELAY_MS)
    }

    private fun toggleHotspot(context: Context) {
        HotspotUtil.toggle(context)
        UtilityBridge.collapse?.invoke()
    }

    val TIMER_CHOICES_MINUTES: List<Int> = listOf(1, 5, 10, 15, 30)

    /**
     * Décision Miai : minuteur = horloge système seulement, aucun
     * minuteur interne concurrent. Ouvre l'horloge système avec la durée
     * demandée (confirmation dans l'horloge, pas de démarrage silencieux) ;
     * l'activité du minuteur s'affiche ensuite dans l'île si Android
     * l'expose via sa notification, comme avant.
     */
    fun startTimer(context: Context, seconds: Int) {
        val length = seconds.coerceIn(1, 24 * 60 * 60)
        val setTimer = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, length)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val showTimers = Intent(AlarmClock.ACTION_SHOW_TIMERS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startFirst(context, listOf(setTimer, showTimers))
    }

    private fun toggleStopwatch(context: Context) {
        val wasActive = InAppStopwatch.isActive
        InAppStopwatch.toggle(context)
        if (!wasActive) UtilityBridge.collapse?.invoke()
    }

    private fun startFirst(context: Context, intents: List<Intent>) {
        for (intent in intents) {
            val started = UtilityBridge.openIntentFloating?.invoke(Intent(intent)) == true ||
                runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (started) {
                UtilityBridge.collapse?.invoke()
                return
            }
        }
        toast(context, R.string.utility_action_failed)
    }

    private fun toast(context: Context, res: Int) {
        main.post { OcelysMessage.show(context, res, long = false) }
    }

    private const val BRIGHTNESS_MAX = 255
    private const val BRIGHTNESS_MIN = 1
    @Volatile private var lastWritePromptMs = 0L

    private fun ensureCanWriteSettings(app: Context): Boolean {
        if (Settings.System.canWrite(app)) return true
        val now = System.currentTimeMillis()
        if (now - lastWritePromptMs > 4000L) {
            lastWritePromptMs = now
            toast(app, R.string.utility_brightness_permission)
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${app.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startFirst(app, listOf(intent))
        }
        return false
    }

    /** Screen brightness as 0..1 (the stored 0..255 value). */
    fun brightnessFraction(context: Context): Float {
        val raw = quietly(BRIGHTNESS_MAX / 2) {
            Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        }
        return (raw.coerceIn(0, BRIGHTNESS_MAX)) / BRIGHTNESS_MAX.toFloat()
    }

    /** Sets the screen brightness from a 0..1 [fraction] (never fully black). */
    fun setBrightness(context: Context, fraction: Float) {
        val app = context.applicationContext
        if (!ensureCanWriteSettings(app)) return
        val value = (fraction.coerceIn(0f, 1f) * BRIGHTNESS_MAX).toInt().coerceIn(BRIGHTNESS_MIN, BRIGHTNESS_MAX)
        runCatchingLogged(TAG, "Could not set the brightness") {
            val resolver = app.contentResolver
            if (Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) !=
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            ) {
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            }
            if (Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1) != value) {
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, value)
            }
        }
    }

    /** Media volume as 0..1 */
    fun volumeFraction(context: Context): Float = quietly(0f) {
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@quietly 0f
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        am.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat()
    }

    /** Sets the media volume from a 0..1 [fraction], without the system's volume panel. */
    fun setVolume(context: Context, fraction: Float) {
        runCatchingLogged(TAG, "Could not set the volume") {
            val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatchingLogged
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val level = Math.round(fraction.coerceIn(0f, 1f) * max).coerceIn(0, max)
            if (am.getStreamVolume(AudioManager.STREAM_MUSIC) != level) am.setStreamVolume(AudioManager.STREAM_MUSIC,
                level, 0)
        }
    }
}
