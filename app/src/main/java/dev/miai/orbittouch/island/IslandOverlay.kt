// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.app.AlarmManager
import android.app.KeyguardManager
import android.app.NotificationManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.provider.Settings
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.os.PowerManager
import android.net.TrafficStats
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import dev.miai.orbittouch.model.IslandBackgroundStyle
import dev.miai.orbittouch.model.IslandIdleWidget
import dev.miai.orbittouch.model.IslandLongPressAction
import dev.miai.orbittouch.model.IslandBubbleSide
import dev.miai.orbittouch.model.IslandDndMode
import dev.miai.orbittouch.model.IslandSplitOrder
import dev.miai.orbittouch.model.IslandLockPreset
import dev.miai.orbittouch.model.IslandPreset
import dev.miai.orbittouch.icons.drawOrbitIcon
import dev.miai.orbittouch.model.IslandSwipeAction
import dev.miai.orbittouch.model.IslandSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private enum class IslandKind { TIMER, CALL, NOTIFICATION, MEDIA, NETWORK, SYSTEM, CHARGING, TORCH, BLUETOOTH, IDLE }

private enum class IslandControl(val glyph: String, val label: String) {
    TIMER_PAUSE_RESUME("pause", "Pause"),
    TIMER_RESET("reset", "Réinitialiser"),
    TIMER_START("play", "Démarrer"),
    NOTIFICATION_OPEN("open", "Ouvrir"),
    NOTIFICATION_DISMISS("close", "Masquer"),
    NOTIFICATION_REPLY("reply", "Répondre"),
    NOTIFICATION_ACTION_1("orbit", "Action"),
    NOTIFICATION_ACTION_2("orbit", "Action"),
    MEDIA_PREVIOUS("previous", "Précédent"),
    MEDIA_PLAY_PAUSE("pause", "Lecture"),
    MEDIA_NEXT("next", "Suivant"),
    TORCH_TOGGLE("flash", "Torche"),
    TORCH_LEVEL_DOWN("flash", "Intensité −"),
    TORCH_LEVEL_UP("flash", "Intensité +"),
    AUDIO_OUTPUT("headphones", "Sortie audio"),
    OPEN_SETTINGS("settings", "Réglages"),
}

private data class IslandContent(
    val id: String,
    val kind: IslandKind,
    val glyph: String,
    val title: String,
    val subtitle: String,
    val compactRight: String,
    val controls: List<IslandControl>,
    val compactWidthDp: Float,
    val bitmap: Bitmap? = null,
    val progress: Float? = null,
    val notificationKey: String? = null,
    val packageName: String? = null,
)

/**
 * Clone Smart Island (0.8.0) : réécriture fidèle, dans Orbit Touch, des
 * comportements de Smart Island d'Animesh Gupta (agupta07505, GPL-3.0,
 * https://github.com/agupta07505/SmartIsland) — pilule autour du poinçon,
 * bannière/carte, bulle secondaire, regroupement, widgets de repos en
 * rotation, gestes remappables, lanceur rapide, événements système.
 * Aucun fichier source de Smart Island n'a été copié tel quel (contrôle
 * de sécurité sur le code récupéré) ; exclus : Internet/météo, Shizuku,
 * hidden-API, localisation, usage-stats. Voir THIRD_PARTY_NOTICES.md.
 */
class IslandOverlayController(
    private val context: Context,
    private val onSettingsChanged: (IslandSettings) -> Unit,
    private val onOpenSettings: () -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var view: IslandView? = null
    private var params: WindowManager.LayoutParams? = null
    private var settings: IslandSettings = IslandSettings()
    private var accentColor: Int = Color.DKGRAY
    private var foregroundPackage: String? = null
    private var expanded = false
    private var quickLauncher = false
    private var lastState: String? = null
    private var selectedActivityId: String? = null
    private var lastTopActivityId: String? = null
    private var bannerUntilMs = 0L
    private var hiddenUntilMs = 0L
    private var contentAlpha = 1f
    private var contentSlideDp = 0f
    private var geometryAnimator: ValueAnimator? = null
    /** Rect du poinçon caméra en coordonnées écran, mesuré via DisplayCutout. */
    private var cutoutRectScreen: Rect? = null
    private var vibratedTimerEnd = 0L

    private var batteryPercent: Int? = null
    private var batteryCharging = false
    private var batteryReceiver: BroadcastReceiver? = null
    private var systemReceiver: BroadcastReceiver? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var rotationObserver: ContentObserver? = null
    private var lastSystemEventAt = mutableMapOf<String, Long>()
    private var lastCellularAvailable: Boolean? = null
    private var lastWifiConnected: Boolean? = null
    private var systemEventGlyph = ""
    private var systemEventTitle = ""
    private var systemEventUntilMs = 0L
    private var lastRxBytes = -1L
    private var lastTxBytes = -1L
    private var lastTrafficMs = 0L
    private var cameraInUse = false
    private var cameraCallback: CameraManager.AvailabilityCallback? = null
    private var audioCallback: AudioManager.AudioRecordingCallback? = null
    private var micInUse = false
    private var lastVpnAvailable: Boolean? = null
    private var downloadRateBps = 0L
    private var bluetoothBatteryPercent: Int? = null
    private var bluetoothReceiver: BroadcastReceiver? = null
    private var lastContentPackage: String? = null
    private var uploadRateBps = 0L

    var activeCount: Int = 0
        private set

    private val runtimeListener: () -> Unit = { relayout(animate = true) }
    private val torchListener: () -> Unit = { relayout(animate = true) }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (view == null) return
            checkTimerFinished()
            updateNetworkSpeed()
            relayout(animate = false)
            val now = System.currentTimeMillis()
            val mediaPlaying = IslandRuntime.media?.isPlaying == true
            val delay = when {
                settings.timerRunning || mediaPlaying || now < bannerUntilMs -> 250L
                now < hiddenUntilMs -> 1_000L
                now < systemEventUntilMs -> 250L
                settings.networkSpeedModule -> 2_000L
                settings.idleWidget == IslandIdleWidget.ROTATING -> 5_000L
                else -> 20_000L
            }
            handler.postDelayed(this, delay)
        }
    }

    fun update(
        newSettings: IslandSettings,
        accent: Int,
        visible: Boolean,
        foreground: String?,
    ) {
        val metrics = context.resources.displayMetrics
        val orientation = context.resources.configuration.orientation
        val state = "$newSettings|$accent|$visible|$foreground|$orientation|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        settings = newSettings
        accentColor = accent
        foregroundPackage = foreground
        if (state == lastState && view != null) return
        lastState = state
        removeViewOnly()
        activeCount = 0
        if (!newSettings.enabled || !visible) {
            stopObservers()
            return
        }
        startObservers()
        val islandView = IslandView(context)
        val layoutParams = overlayParams()
        view = islandView
        params = layoutParams
        applyGeometry(layoutParams, animate = false)
        runCatching { windowManager.addView(islandView, layoutParams) }
            .onSuccess { activeCount = 1 }
            .onFailure {
                view = null
                params = null
            }
    }

    fun removeAll() {
        lastState = null
        expanded = false
        quickLauncher = false
        selectedActivityId = null
        removeViewOnly()
        stopObservers()
        activeCount = 0
    }

    private fun removeViewOnly() {
        handler.removeCallbacks(tickRunnable)
        geometryAnimator?.cancel()
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        params = null
    }

    private fun startObservers() {
        IslandRuntime.addListener(runtimeListener)
        TorchController.addListener(torchListener)
        TorchController.observe(context)
        if (batteryReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    readBattery(intent)
                    relayout(animate = true)
                }
            }
            val sticky = runCatching {
                context.registerReceiver(
                    receiver,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
            }.getOrNull()
            batteryReceiver = receiver
            readBattery(sticky)
        }
        if (settings.systemEventsModule && systemReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    onSystemEvent(intent ?: return)
                }
            }
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
                addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_POWER_CONNECTED)
                addAction(Intent.ACTION_POWER_DISCONNECTED)
                addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
                addAction(
                    NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED,
                )
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction("android.hardware.usb.action.USB_STATE")
                addAction("android.net.wifi.WIFI_AP_STATE_CHANGED")
            }
            runCatching { context.registerReceiver(receiver, filter) }
            systemReceiver = receiver
            startNetworkCallback()
            startRotationObserver()
        }
        if (settings.privacyDots && cameraCallback == null) {
            runCatching {
                val cameraManager =
                    context.getSystemService(CameraManager::class.java)
                val callback = object : CameraManager.AvailabilityCallback() {
                        override fun onCameraUnavailable(cameraId: String) {
                            cameraInUse = true
                            relayout(animate = false)
                        }
                        override fun onCameraAvailable(cameraId: String) {
                            cameraInUse = false
                            relayout(animate = false)
                        }
                }
                cameraCallback = callback
                cameraManager?.registerAvailabilityCallback(callback, handler)
                val audioManager =
                    context.getSystemService(AudioManager::class.java)
                val audioCb = object : AudioManager.AudioRecordingCallback() {
                    override fun onRecordingConfigChanged(
                        configs: MutableList<AudioRecordingConfiguration>?,
                    ) {
                        micInUse = !configs.isNullOrEmpty()
                        relayout(animate = false)
                    }
                }
                audioCallback = audioCb
                audioManager?.registerAudioRecordingCallback(audioCb, handler)
            }
        }
        if (settings.bluetoothBatteryModule && bluetoothReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        // Broadcast système (non public) : niveau 0..100
                        // quand l'appareil l'expose, sans BLUETOOTH_CONNECT.
                        "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                            val level = intent.getIntExtra(
                                "android.bluetooth.device.extra.BATTERY_LEVEL", -1,
                            )
                            if (level in 0..100) {
                                bluetoothBatteryPercent = level
                                relayout(animate = true)
                            }
                        }
                        BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                            bluetoothBatteryPercent = null
                            relayout(animate = true)
                        }
                    }
                }
            }
            runCatching {
                context.registerReceiver(receiver, IntentFilter().apply {
                    addAction("android.bluetooth.device.action.BATTERY_LEVEL_CHANGED")
                    addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                    addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
                })
            }.onSuccess { bluetoothReceiver = receiver }
        }
        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, 300L)
    }

    private fun showSystemEvent(category: String, glyph: String, title: String) {
        val now = System.currentTimeMillis()
        val last = lastSystemEventAt[category] ?: 0L
        // Anti-rebond : pas de spam si le système émet en rafale.
        if (now - last < 4_000L && systemEventTitle == title) return
        lastSystemEventAt[category] = now
        systemEventGlyph = glyph
        systemEventTitle = title
        systemEventUntilMs = now + 4_500L
        bannerUntilMs = systemEventUntilMs
        selectedActivityId = null
        relayout(animate = true)
    }

    private fun startNetworkCallback() {
        if (networkCallback != null) return
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) = onNetworkChanged(manager)
            override fun onLost(network: Network) = onNetworkChanged(manager)
            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities,
            ) = onNetworkChanged(manager)
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { manager.registerNetworkCallback(request, callback) }
            .onSuccess { networkCallback = callback }
    }

    private fun onNetworkChanged(manager: ConnectivityManager) {
        if (!settings.systemEventsModule) return
        var wifi = false
        var cellular = false
        var vpn = false
        runCatching {
            manager.allNetworks.forEach { network ->
                val caps = manager.getNetworkCapabilities(network)
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                    wifi = true
                }
                if (caps?.hasTransport(
                        NetworkCapabilities.TRANSPORT_CELLULAR,
                    ) == true
                ) {
                    cellular = true
                }
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                    vpn = true
                }
            }
        }
        val previousWifi = lastWifiConnected
        val previousCellular = lastCellularAvailable
        val previousVpn = lastVpnAvailable
        lastWifiConnected = wifi
        lastCellularAvailable = cellular
        lastVpnAvailable = vpn
        // Premier échantillon : état initial, pas d'animation.
        if (previousWifi == null && previousCellular == null) return
        handler.post {
            if (settings.systemEventVpn && previousVpn != null &&
                previousVpn != vpn
            ) {
                showSystemEvent(
                    "vpn", "shield", if (vpn) "VPN connecté" else "VPN déconnecté",
                )
            } else if (settings.systemEventWifi && previousWifi != null &&
                previousWifi != wifi
            ) {
                showSystemEvent(
                    "wifi", "wifi",
                    if (wifi) {
                        wifiNetworkName()?.let { "Wi-Fi connecté · $it" }
                            ?: "Wi-Fi connecté"
                    } else {
                        "Wi-Fi déconnecté"
                    },
                )
            } else if (settings.systemEventMobileData &&
                previousCellular != null && previousCellular != cellular
            ) {
                showSystemEvent(
                    "mobile", "cellular",
                    if (cellular) {
                        "Données mobiles activées"
                    } else {
                        "Données mobiles désactivées"
                    },
                )
            }
        }
    }

    /** Nom du réseau seulement s'il est accessible sans localisation. */
    private fun wifiNetworkName(): String? {
        val wifi = context.applicationContext
            .getSystemService(WifiManager::class.java) ?: return null
        @Suppress("DEPRECATION")
        val ssid = runCatching { wifi.connectionInfo?.ssid }.getOrNull()
            ?.trim()?.trim('"')
        return ssid?.takeIf {
            it.isNotBlank() && it != "<unknown ssid>" && it != "0x"
        }
    }

    private fun startRotationObserver() {
        if (rotationObserver != null) return
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                if (!settings.systemEventsModule ||
                    !settings.systemEventRotation
                ) {
                    return
                }
                val auto = runCatching {
                    Settings.System.getInt(
                        context.contentResolver,
                        Settings.System.ACCELEROMETER_ROTATION, 1,
                    )
                }.getOrDefault(1)
                showSystemEvent(
                    "rotation", "rotation",
                    if (auto == 1) {
                        "Rotation automatique"
                    } else {
                        "Rotation verrouillée"
                    },
                )
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(
                    Settings.System.ACCELEROMETER_ROTATION,
                ),
                false, observer,
            )
        }.onSuccess { rotationObserver = observer }
    }

    private fun onSystemEvent(intent: Intent) {
        // Catégorie + libellé, filtrés par les interrupteurs de réglages.
        val categorized: Triple<String, String, String>? = when (intent.action) {
            Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                if (!settings.systemEventAirplane) return
                val on = intent.getBooleanExtra("state", false)
                Triple(
                    "airplane", "airplane",
                    if (on) "Mode avion activé" else "Mode avion désactivé",
                )
            }
            WifiManager.NETWORK_STATE_CHANGED_ACTION -> {
                if (!settings.systemEventWifi) return
                val info = intent.getParcelableExtra<android.net.NetworkInfo>(
                    WifiManager.EXTRA_NETWORK_INFO,
                )
                if (info?.isConnected == true) {
                    Triple(
                        "wifi", "wifi",
                        wifiNetworkName()?.let { "Wi-Fi connecté · $it" }
                            ?: "Wi-Fi connecté",
                    )
                } else {
                    null
                }
            }
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                if (!settings.systemEventBluetooth) return
                Triple("bluetooth", "headphones", "Bluetooth connecté")
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                if (!settings.systemEventBluetooth) return
                Triple("bluetooth", "headphones", "Bluetooth déconnecté")
            }
            Intent.ACTION_POWER_CONNECTED -> {
                if (!settings.systemEventBattery) return
                Triple(
                    "battery", "flash",
                    "Charge ${batteryPercent?.let { "$it %" } ?: ""}".trim(),
                )
            }
            Intent.ACTION_POWER_DISCONNECTED -> {
                if (!settings.systemEventBattery) return
                Triple(
                    "battery", "battery",
                    "Sur batterie ${batteryPercent?.let { "$it %" } ?: ""}".trim(),
                )
            }
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                if (!settings.systemEventAudio) return
                val manager = context.getSystemService(
                    NotificationManager::class.java,
                )
                val active = manager != null &&
                    manager.currentInterruptionFilter !=
                    NotificationManager.INTERRUPTION_FILTER_ALL
                Triple(
                    "audio", "dnd",
                    if (active) {
                        "Ne pas déranger activé"
                    } else {
                        "Ne pas déranger désactivé"
                    },
                )
            }
            else -> null
        }
        if (categorized != null) {
            showSystemEvent(
                categorized.first, categorized.second, categorized.third,
            )
            return
        }
        val event = when (intent.action) {
            Intent.ACTION_HEADSET_PLUG -> {
                if (!settings.systemEventBluetooth) return
                val plugged = intent.getIntExtra("state", 0) == 1
                "headphones" to if (plugged) "Casque branché" else "Casque débranché"
            }
            AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                if (!settings.systemEventAudio) return
                val mode = intent.getIntExtra(
                    AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL,
                )
                "dnd" to when (mode) {
                    AudioManager.RINGER_MODE_SILENT -> "Mode silencieux"
                    AudioManager.RINGER_MODE_VIBRATE -> "Mode vibreur"
                    else -> "Sonnerie activée"
                }
            }
            WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                if (!settings.systemEventWifi) return
                val state = intent.getIntExtra(
                    WifiManager.EXTRA_WIFI_STATE, WifiManager.WIFI_STATE_UNKNOWN,
                )
                when (state) {
                    WifiManager.WIFI_STATE_ENABLED -> "wifi" to "Wi-Fi activé"
                    WifiManager.WIFI_STATE_DISABLED -> "wifi" to "Wi-Fi désactivé"
                    else -> return
                }
            }
            BluetoothAdapter.ACTION_STATE_CHANGED -> {
                if (!settings.systemEventBluetooth) return
                val state = intent.getIntExtra(
                    BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR,
                )
                when (state) {
                    BluetoothAdapter.STATE_ON -> "ᛒ" to "Bluetooth activé"
                    BluetoothAdapter.STATE_OFF -> "ᛒ" to "Bluetooth désactivé"
                    else -> return
                }
            }
            Intent.ACTION_BATTERY_LOW -> {
                if (!settings.systemEventBattery) return
                "battery" to "Batterie faible"
            }
            PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                if (!settings.systemEventBatterySaver) return
                val manager = context.getSystemService(PowerManager::class.java)
                "battery" to if (manager?.isPowerSaveMode == true) {
                    "Économiseur de batterie activé"
                } else {
                    "Économiseur de batterie désactivé"
                }
            }
            "android.hardware.usb.action.USB_STATE" -> {
                if (!settings.systemEventUsb) return
                val connected = intent.getBooleanExtra("connected", false)
                "usb" to if (connected) "USB connecté" else "USB déconnecté"
            }
            "android.net.wifi.WIFI_AP_STATE_CHANGED" -> {
                if (!settings.systemEventHotspot) return
                val state = intent.getIntExtra("wifi_state", 0)
                "wifi" to if (state == 13) {
                    "Point d'accès activé"
                } else {
                    "Point d'accès désactivé"
                }
            }
            else -> return
        }
        showSystemEvent(
            intent.action ?: "system", event.first, event.second,
        )
    }

    /** Débit local via TrafficStats, échantillonné au tick (2 s). */
    private fun updateNetworkSpeed() {
        if (!settings.networkSpeedModule) return
        val rx = TrafficStats.getTotalRxBytes()
        val tx = TrafficStats.getTotalTxBytes()
        val now = System.currentTimeMillis()
        if (rx < 0L || tx < 0L) {
            downloadRateBps = 0L
            uploadRateBps = 0L
            return
        }
        if (lastRxBytes >= 0L && now > lastTrafficMs) {
            val seconds = (now - lastTrafficMs) / 1000.0
            downloadRateBps = ((rx - lastRxBytes).coerceAtLeast(0L) / seconds).toLong()
            uploadRateBps = ((tx - lastTxBytes).coerceAtLeast(0L) / seconds).toLong()
        }
        lastRxBytes = rx
        lastTxBytes = tx
        lastTrafficMs = now
    }

    private fun formatRate(bytesPerSecond: Long): String = when {
        bytesPerSecond < 1_000L -> "$bytesPerSecond o/s"
        bytesPerSecond < 1_000_000L ->
            String.format(Locale.FRANCE, "%.0f Ko/s", bytesPerSecond / 1_000.0)
        bytesPerSecond < 1_000_000_000L ->
            String.format(Locale.FRANCE, "%.1f Mo/s", bytesPerSecond / 1_000_000.0)
        else -> String.format(Locale.FRANCE, "%.1f Go/s", bytesPerSecond / 1_000_000_000.0)
    }

    private fun stopObservers() {
        IslandRuntime.removeListener(runtimeListener)
        TorchController.removeListener(torchListener)
        batteryReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
        batteryReceiver = null
        systemReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
        systemReceiver = null
        networkCallback?.let { callback ->
            runCatching {
                context.getSystemService(ConnectivityManager::class.java)
                    ?.unregisterNetworkCallback(callback)
            }
        }
        networkCallback = null
        rotationObserver?.let { observer ->
            runCatching {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
        rotationObserver = null
        cameraCallback?.let { callback ->
            runCatching {
                context.getSystemService(CameraManager::class.java)
                    ?.unregisterAvailabilityCallback(callback)
            }
        }
        cameraCallback = null
        audioCallback?.let { callback ->
            runCatching {
                context.getSystemService(AudioManager::class.java)
                    ?.unregisterAudioRecordingCallback(callback)
            }
        }
        audioCallback = null
        bluetoothReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
        bluetoothReceiver = null
        cameraInUse = false
        micInUse = false
    }

    private fun readBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            batteryPercent = (level * 100f / scale).toInt().coerceIn(0, 100)
        }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun checkTimerFinished() {
        if (settings.timerModule && settings.timerFinished &&
            vibratedTimerEnd != settings.timerEndEpochMs
        ) {
            vibratedTimerEnd = settings.timerEndEpochMs
            bannerUntilMs = System.currentTimeMillis() + 8_000L
            runCatching {
                val vibrator = context.getSystemService(Vibrator::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(
                        VibrationEffect.createWaveform(
                            longArrayOf(0, 180, 120, 180, 120, 320), -1,
                        ),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(longArrayOf(0, 180, 120, 180, 120, 320), -1)
                }
            }
        }
    }

    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        return (bounds?.width() ?: metrics.widthPixels) to
            (bounds?.height() ?: metrics.heightPixels)
    }

    private fun isLandscape(): Boolean =
        context.resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE

    private fun effectiveScale(): Float {
        val percent = if (settings.separateLandscape && isLandscape()) {
            settings.landscapeSizePercent
        } else {
            settings.sizePercent
        }
        return (percent / 100f).coerceIn(0.6f, 1.5f)
    }

    private fun overlayParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            10, 10,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

    /**
     * Mesure le poinçon caméra réel via DisplayCutout (rect englobant le
     * plus large touchant le haut de l'écran). La mise en page compacte
     * réserve cette zone : aucun texte ni icône ne passe dessous.
     */
    private fun measureCutout(): Rect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val cutout = runCatching {
            windowManager.maximumWindowMetrics.windowInsets.displayCutout
                ?: windowManager.currentWindowMetrics.windowInsets.displayCutout
        }.getOrNull() ?: return null
        val rect = cutout.boundingRects
            .filter { it.width() > 0 && it.height() > 0 }
            .maxByOrNull { it.width() * it.height() }
        cutoutRectScreen = rect
        return rect
    }

    private fun relayout(animate: Boolean) {
        val currentParams = params ?: return
        val currentView = view ?: return
        detectBanner()
        applyGeometry(currentParams, animate)
        currentView.invalidate()
    }

    private fun detectBanner() {
        val top = activities().firstOrNull() ?: return
        if (top.id != lastTopActivityId) {
            val first = lastTopActivityId == null
            lastTopActivityId = top.id
            if (!first && top.kind != IslandKind.IDLE && !expanded) {
                bannerUntilMs = System.currentTimeMillis() + 4_500L
                selectedActivityId = null
            }
        }
    }

    private fun dndActive(): Boolean = runCatching {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager != null && manager.currentInterruptionFilter !=
            NotificationManager.INTERRUPTION_FILTER_ALL
    }.getOrDefault(false)

    private fun isBanner(): Boolean =
        !expanded && System.currentTimeMillis() < bannerUntilMs &&
            currentContent().kind != IslandKind.IDLE &&
            !(settings.dndMode == IslandDndMode.HIDE_BANNERS && dndActive())

    /** Règles contextuelles Aura Island : masquage selon le contexte. */
    private fun contextHidden(): Boolean {
        if (settings.hideLandscape && isLandscape()) return true
        if (settings.hideInGames && foregroundPackage in settings.gamePackages) {
            return true
        }
        if (settings.hideLocked) {
            val keyguard = context.getSystemService(KeyguardManager::class.java)
            if (keyguard?.isKeyguardLocked == true) return true
        }
        if (settings.hideFullscreen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Plein écran immersif : la barre de statut est masquée.
            // Heuristique sans permission ; certains jeux la gardent,
            // d'où la liste d'applications « jeux » en complément fiable.
            val insets = view?.rootWindowInsets
            if (insets != null &&
                !insets.isVisible(WindowInsets.Type.statusBars())
            ) {
                return true
            }
        }
        return false
    }

    /** Atténuation DND et variation d'opacité anti-marquage, combinées. */
    private fun dimFactor(): Float {
        var factor = 1f
        if (settings.dndMode == IslandDndMode.DIM && dndActive()) factor *= 0.45f
        if (settings.burnInEnabled && settings.burnInOpacityVariation) {
            val intervalMs = (settings.burnInIntervalMinutes * 60_000f)
                .toLong().coerceAtLeast(60_000L)
            val phase = (System.currentTimeMillis() / intervalMs) % 2L
            if (phase == 1L) factor *= 0.92f
        }
        return factor
    }

    /** Micro-déplacement anti-marquage, discret, autour de l'alignement. */
    private fun burnInOffsetPx(density: Float): Pair<Int, Int> {
        if (!settings.burnInEnabled) return 0 to 0
        val amp = (settings.burnInAmplitudeDp * density).toInt()
        if (amp <= 0) return 0 to 0
        val intervalMs = (settings.burnInIntervalMinutes * 60_000f)
            .toLong().coerceAtLeast(60_000L)
        val phase = ((System.currentTimeMillis() / intervalMs) % 8L).toInt()
        val offsets = listOf(
            0 to 0, amp to 0, amp to amp, 0 to amp,
            -amp to amp, -amp to 0, -amp to -amp, 0 to -amp,
        )
        return offsets[phase]
    }

    /** Deux activités côte à côte (pilule divisée), ou null. */
    private fun splitPair(): Pair<IslandContent, IslandContent>? {
        if (!settings.splitPill || expanded || isBanner()) return null
        var all = activities().filter { it.kind != IslandKind.IDLE }
        if (all.size < 2) return null
        all = when (settings.splitOrder) {
            IslandSplitOrder.PRIORITY -> all
            IslandSplitOrder.MEDIA_FIRST -> all.sortedBy {
                if (it.kind == IslandKind.MEDIA) 0 else 1
            }
            IslandSplitOrder.TIMER_FIRST -> all.sortedBy {
                if (it.kind == IslandKind.TIMER) 0 else 1
            }
        }
        val selected = all.firstOrNull { it.id == selectedActivityId }
        val first = selected ?: all.first()
        val second = all.firstOrNull { it.id != first.id } ?: return null
        return first to second
    }

    private fun applyGeometry(
        layoutParams: WindowManager.LayoutParams,
        animate: Boolean,
    ) {
        val currentView = view ?: return
        val density = context.resources.displayMetrics.density
        val (screenWidth, _) = screenSize()
        val scale = effectiveScale()
        if (System.currentTimeMillis() < hiddenUntilMs || contextHidden()) {
            layoutParams.width = 1
            layoutParams.height = 1
            layoutParams.x = screenWidth / 2
            layoutParams.y = 0
            runCatching { windowManager.updateViewLayout(currentView, layoutParams) }
            return
        }
        val content = currentContent()
        val banner = isBanner()
        val split = splitPair()
        val hasBubble = split == null && !expanded && !banner &&
            secondaryContent() != null
        val bubbleDp = if (hasBubble) 46f else 0f
        val cutout = if (settings.alignCamera) measureCutout() else null
        val cutoutWidthDp = if (cutout != null) cutout.width() / density else 0f
        var mainWidthDp = when {
            expanded -> min(372f, screenWidth / density - 16f)
            banner -> min(344f, screenWidth / density - 24f)
            else -> content.compactWidthDp
        }
        if (split != null) {
            mainWidthDp = min(332f, screenWidth / density - 20f)
        }
        mainWidthDp = when (settings.preset) {
            IslandPreset.COMPACT -> min(mainWidthDp, if (expanded) 344f else 188f)
            IslandPreset.WIDE -> max(mainWidthDp, if (expanded) 364f else 252f)
            else -> mainWidthDp
        }
        // Réserve du poinçon : en compact, l'île est centrée sur le trou et
        // assez large pour loger une zone à gauche et une zone à droite,
        // sans qu'aucun contenu ne passe sous la caméra.
        if (cutout != null && !expanded && !banner) {
            val sideDp = when {
                content.kind == IslandKind.IDLE &&
                    settings.idleWidget == IslandIdleWidget.MINIMAL -> 46f
                content.kind == IslandKind.MEDIA -> 118f
                else -> 112f
            }
            mainWidthDp = max(mainWidthDp, cutoutWidthDp + sideDp)
            mainWidthDp = min(mainWidthDp, screenWidth / density - bubbleDp - 12f)
        }
        val widthDp = (mainWidthDp + bubbleDp) * scale
        val heightDp = when {
            expanded -> when {
                quickLauncher -> 168f
                content.kind == IslandKind.NOTIFICATION -> 184f
                content.kind == IslandKind.MEDIA -> 176f
                content.kind == IslandKind.TIMER -> 170f
                content.kind == IslandKind.CHARGING -> 158f
                else -> 160f
            }
            banner -> 78f
            split != null -> 42f
            content.kind == IslandKind.IDLE -> 34f
            else -> 38f
        } * scale
        val widthPx = (widthDp * density).toInt().coerceAtLeast(48)
        val heightPx = (heightDp * density).toInt().coerceAtLeast(30)
        val positionX = if (settings.separateLandscape && isLandscape()) {
            settings.landscapePositionXPercent
        } else {
            settings.positionXPercent
        }
        val offsetY = if (settings.separateLandscape && isLandscape()) {
            settings.landscapeOffsetYDp
        } else {
            settings.offsetYDp
        }
        var x = (positionX / 100f * (screenWidth - widthPx)).toInt()
        var y = (offsetY * density).toInt()
        if (settings.preset == IslandPreset.CORNER && !settings.alignCamera) {
            x = screenWidth - widthPx - (10f * density).toInt()
        }
        if (cutout != null) {
            val mainWidthPx = (mainWidthDp * scale * density).toInt()
            x = cutout.centerX() - mainWidthPx / 2
            y = if (expanded || banner) {
                max((6f * density).toInt(), cutout.top - (2f * density).toInt())
            } else {
                // Pilule centrée verticalement sur le poinçon, comme Smart Island.
                max(0, cutout.centerY() - heightPx / 2)
            }
        }
        x = x.coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
        y = y.coerceAtLeast(0)
        val (burnDx, burnDy) = burnInOffsetPx(density)
        x += burnDx
        y = (y + burnDy).coerceAtLeast(0)
        if (settings.notchDocked && !expanded && !banner) y = 0
        if (!animate || layoutParams.width <= 10) {
            geometryAnimator?.cancel()
            layoutParams.width = widthPx
            layoutParams.height = heightPx
            layoutParams.x = x
            layoutParams.y = y
            contentAlpha = 1f
            contentSlideDp = 0f
            runCatching { windowManager.updateViewLayout(currentView, layoutParams) }
            return
        }
        if (layoutParams.width == widthPx && layoutParams.height == heightPx &&
            layoutParams.x == x && layoutParams.y == y
        ) {
            return
        }
        geometryAnimator?.cancel()
        val startWidth = layoutParams.width
        val startHeight = layoutParams.height
        val startX = layoutParams.x
        val startY = layoutParams.y
        val speed = (settings.animationSpeedPercent / 100f).coerceIn(0.5f, 2f)
        geometryAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = (340f / speed).toLong().coerceIn(150L, 700L)
            interpolator = OvershootInterpolator(0.85f)
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                val clamped = fraction.coerceIn(0f, 1.08f)
                layoutParams.width =
                    (startWidth + (widthPx - startWidth) * clamped).toInt()
                        .coerceAtLeast(40)
                layoutParams.height =
                    (startHeight + (heightPx - startHeight) * clamped).toInt()
                        .coerceAtLeast(28)
                layoutParams.x = (startX + (x - startX) * fraction).toInt()
                layoutParams.y = (startY + (y - startY) * fraction).toInt()
                contentAlpha = 0.35f + 0.65f * fraction.coerceIn(0f, 1f)
                contentSlideDp = (1f - fraction.coerceIn(0f, 1f)) * 8f
                runCatching { windowManager.updateViewLayout(currentView, layoutParams) }
                currentView.invalidate()
            }
        }.also { it.start() }
    }

    private fun activities(): List<IslandContent> {
        val result = mutableListOf<IslandContent>()
        val now = System.currentTimeMillis()
        if (settings.timerModule) {
            val remaining = settings.timerRemainingNow(now)
            if (remaining != null) {
                val totalMs = (settings.timerDurationMinutes * 60_000f).toLong()
                    .coerceAtLeast(1L)
                result.add(
                    if (remaining <= 0L) {
                        IslandContent(
                            "timer", IslandKind.TIMER, "timer", "Minuteur terminé",
                            "Touchez pour réinitialiser", "0:00",
                            listOf(IslandControl.TIMER_RESET), 176f,
                            progress = 1f,
                        )
                    } else {
                        IslandContent(
                            "timer", IslandKind.TIMER, "timer", formatDuration(remaining),
                            if (settings.timerRunning) {
                                "Minuteur en cours"
                            } else {
                                "Minuteur en pause"
                            },
                            formatDuration(remaining),
                            listOf(
                                IslandControl.TIMER_PAUSE_RESUME,
                                IslandControl.TIMER_RESET,
                            ),
                            156f,
                            progress = 1f - (remaining.toFloat() / totalMs)
                                .coerceIn(0f, 1f),
                        )
                    },
                )
            }
        }
        if (settings.systemEventsModule && now < systemEventUntilMs) {
            result.add(
                IslandContent(
                    "system", IslandKind.SYSTEM, systemEventGlyph,
                    systemEventTitle, "Événement système", "",
                    emptyList(), 196f,
                ),
            )
        }
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val locked = keyguard?.isKeyguardLocked == true
        if (settings.notificationsModule &&
            foregroundPackage !in settings.excludedPackages
        ) {
            IslandRuntime.notifications
                .filter { it.packageName != foregroundPackage }
                .filter {
                    !locked || when (settings.lockPreset) {
                        IslandLockPreset.ALL -> true
                        IslandLockPreset.MESSAGES -> it.replyAction != null
                        IslandLockPreset.CALLS -> it.isCall
                        IslandLockPreset.OFF -> false
                    }
                }
                .sortedWith(
                    compareByDescending<IslandNotification> { it.isCall }
                        .thenByDescending { it.postTime },
                )
                .let { list ->
                    if (!settings.groupNotifications) {
                        list
                    } else {
                        // Regroupement par app : la plus récente représente
                        // le groupe, la bulle permet de basculer (cycle).
                        list.sortedByDescending { it.postTime }
                            .distinctBy { it.packageName }
                    }
                }
                .forEach { notification ->
                    result.add(
                        IslandContent(
                            id = "notif:${notification.key}",
                            kind = if (notification.isCall) {
                                IslandKind.CALL
                            } else {
                                IslandKind.NOTIFICATION
                            },
                            glyph = when {
                                notification.isCall -> "call"
                                notification.isNavigation -> "navigation"
                                notification.progress != null -> "download"
                                else -> "mail"
                            },
                            title = notification.title.ifBlank { notification.appLabel },
                            subtitle = listOf(
                                notification.appLabel,
                                notification.text,
                                notification.progress?.let {
                                    "${(it * 100).toInt()} %"
                                }.orEmpty(),
                            ).filter { it.isNotBlank() }
                                .distinct()
                                .joinToString(" — "),
                            compactRight = when {
                                notification.isCall -> formatDuration(
                                    max(0L, now - notification.postTime),
                                )
                                notification.progress != null ->
                                    "${(notification.progress * 100).toInt()} %"
                                else -> {
                                    val groupCount = IslandRuntime.notifications
                                        .count { it.packageName == notification.packageName }
                                    if (settings.groupNotifications && groupCount > 1) {
                                        "×$groupCount"
                                    } else {
                                        notification.appLabel.take(12)
                                    }
                                }
                            },
                            controls = buildList {
                                add(IslandControl.NOTIFICATION_OPEN)
                                if (notification.replyAction != null) {
                                    add(IslandControl.NOTIFICATION_REPLY)
                                }
                                val plainActions = notification.actions
                                    .filter { !it.isReply }
                                if (plainActions.isNotEmpty()) {
                                    add(IslandControl.NOTIFICATION_ACTION_1)
                                }
                                if (plainActions.size > 1) {
                                    add(IslandControl.NOTIFICATION_ACTION_2)
                                }
                                add(IslandControl.NOTIFICATION_DISMISS)
                            }.take(4),
                            compactWidthDp = 210f,
                            bitmap = notification.icon,
                            progress = notification.progress,
                            notificationKey = notification.key,
                            packageName = notification.packageName,
                        ),
                    )
                }
        }
        if (settings.mediaModule) {
            val media = IslandRuntime.media
            if (media != null && media.packageName != foregroundPackage) {
                val progress = if (media.durationMs > 0L) {
                    (media.positionMs.toFloat() / media.durationMs).coerceIn(0f, 1f)
                } else {
                    null
                }
                result.add(
                    IslandContent(
                        id = "media:${media.packageName}",
                        kind = IslandKind.MEDIA,
                        glyph = if (media.isPlaying) "music" else "pause",
                        title = media.title,
                        subtitle = media.artist.ifBlank { "Média" },
                        compactRight = if (media.isPlaying) "music" else "pause",
                        controls = buildList {
                            add(IslandControl.MEDIA_PREVIOUS)
                            add(IslandControl.MEDIA_PLAY_PAUSE)
                            add(IslandControl.MEDIA_NEXT)
                            if (settings.audioOutputModule) {
                                add(IslandControl.AUDIO_OUTPUT)
                            }
                        },
                        compactWidthDp = 210f,
                        bitmap = media.artwork,
                        progress = progress,
                        packageName = media.packageName,
                    ),
                )
            }
        }
        if (settings.networkSpeedModule &&
            (downloadRateBps + uploadRateBps) >=
            settings.networkThresholdKbps * 1024f
        ) {
            result.add(
                IslandContent(
                    "network", IslandKind.NETWORK, "network",
                    "Desc. ${formatRate(downloadRateBps)}",
                    "Mont. ${formatRate(uploadRateBps)} · vitesse réseau locale",
                    "Desc. ${formatRate(downloadRateBps)}",
                    emptyList(), 216f,
                ),
            )
        }
        if (settings.bluetoothBatteryModule) {
            bluetoothBatteryPercent?.let { level ->
                result.add(
                    IslandContent(
                        "bluetooth-battery", IslandKind.BLUETOOTH, "headphones",
                        "Écouteurs $level %", "Batterie Bluetooth",
                        "$level %", emptyList(), 178f,
                        progress = level / 100f,
                    ),
                )
            }
        }
        if (settings.batteryModule && settings.idleShowBattery && batteryCharging) {
            result.add(
                IslandContent(
                    "charging", IslandKind.CHARGING, "flash",
                    "Charge ${batteryPercent?.let { "$it %" } ?: ""}".trim(),
                    "Batterie en charge",
                    batteryPercent?.let { "$it %" } ?: "flash",
                    emptyList(), 164f,
                    progress = batteryPercent?.div(100f),
                ),
            )
        }
        if (settings.torchModule && TorchController.isOn) {
            result.add(
                IslandContent(
                    "torch", IslandKind.TORCH, "flash", "Lampe allumée",
                    "Touchez le bouton pour éteindre", "ON",
                    buildList {
                        add(IslandControl.TORCH_TOGGLE)
                        if (settings.torchStrengthEnabled) {
                            add(IslandControl.TORCH_LEVEL_DOWN)
                            add(IslandControl.TORCH_LEVEL_UP)
                        }
                    }, 172f,
                ),
            )
        }
        // Repos discret par défaut : l'heure et la batterie sont déjà dans
        // la barre de statut, l'île ne les duplique que si l'utilisateur
        // choisit un widget de repos (ou la rotation, comme Smart Island).
        val clock = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(now))
        val date = SimpleDateFormat("EEE d MMM", Locale.FRANCE).format(Date(now))
        val nextAlarm = runCatching {
            context.getSystemService(AlarmManager::class.java)
                ?.nextAlarmClock?.triggerTime
        }.getOrNull()
        val dndActive = runCatching {
            val manager = context.getSystemService(NotificationManager::class.java)
            manager != null && manager.currentInterruptionFilter !=
                NotificationManager.INTERRUPTION_FILTER_ALL
        }.getOrDefault(false)
        fun idleContent(widget: IslandIdleWidget): IslandContent = when (widget) {
            IslandIdleWidget.MINIMAL -> IslandContent(
                "idle", IslandKind.IDLE, "orbit", "", "Orbit Touch", "",
                emptyList(), 92f,
            )
            IslandIdleWidget.CLOCK -> IslandContent(
                "idle", IslandKind.IDLE, "timer", clock, "Horloge", clock,
                emptyList(), 148f,
            )
            IslandIdleWidget.BATTERY -> IslandContent(
                "idle", IslandKind.IDLE, "battery",
                batteryPercent?.let { "$it %" } ?: "—",
                if (batteryCharging) "En charge" else "Batterie",
                batteryPercent?.let { "$it %" } ?: "—",
                emptyList(), 148f, progress = batteryPercent?.div(100f),
            )
            IslandIdleWidget.DATE -> IslandContent(
                "idle", IslandKind.IDLE, "date", date, "Date", date,
                emptyList(), 168f,
            )
            IslandIdleWidget.NEXT_ALARM -> IslandContent(
                "idle", IslandKind.IDLE, "alarm",
                nextAlarm?.let {
                    SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(it))
                } ?: "—",
                "Prochaine alarme",
                nextAlarm?.let {
                    SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(it))
                } ?: "—",
                emptyList(), 156f,
            )
            IslandIdleWidget.NETWORK -> IslandContent(
                "idle", IslandKind.IDLE, "network",
                "Desc. ${formatRate(downloadRateBps)}", "Vitesse réseau",
                "Desc. ${formatRate(downloadRateBps)}", emptyList(), 190f,
            )
            IslandIdleWidget.UNREAD -> IslandContent(
                "idle", IslandKind.IDLE, "mail",
                "${IslandRuntime.notifications.size}",
                "Notifications non lues",
                "${IslandRuntime.notifications.size}", emptyList(), 132f,
            )
            IslandIdleWidget.DO_NOT_DISTURB -> IslandContent(
                "idle", IslandKind.IDLE, "dnd",
                if (dndActive) "Activé" else "Désactivé",
                "Ne pas déranger",
                if (dndActive) "ON" else "OFF", emptyList(), 150f,
            )
            IslandIdleWidget.ROTATING -> idleContent(IslandIdleWidget.MINIMAL)
        }
        val rotationWidgets = settings.idleWidgetOrder.filter { widget ->
            when (widget) {
                IslandIdleWidget.CLOCK -> settings.idleShowClock
                IslandIdleWidget.BATTERY -> settings.idleShowBattery
                IslandIdleWidget.NETWORK -> settings.networkSpeedModule
                else -> true
            }
        }.ifEmpty { listOf(IslandIdleWidget.MINIMAL) }
        val orderedWidgets = settings.idlePinnedWidget?.let { pinned ->
            listOf(pinned) + rotationWidgets.filter { it != pinned }
        } ?: rotationWidgets
        val idleWidget = when (settings.idleWidget) {
            IslandIdleWidget.ROTATING -> orderedWidgets[
                ((now / (settings.idleRotateSeconds * 1000f).toLong()
                    .coerceAtLeast(1000L)) % orderedWidgets.size).toInt()
            ]
            IslandIdleWidget.CLOCK ->
                if (settings.idleShowClock) IslandIdleWidget.CLOCK
                else IslandIdleWidget.MINIMAL
            IslandIdleWidget.BATTERY ->
                if (settings.idleShowBattery) IslandIdleWidget.BATTERY
                else IslandIdleWidget.MINIMAL
            else -> settings.idleWidget
        }
        val idle = idleContent(idleWidget)
        result.add(idle)
        return result
    }

    private fun currentContent(): IslandContent {
        val all = activities()
        val current = all.firstOrNull { it.id == selectedActivityId } ?: all.first()
        lastContentPackage = current.packageName
        return current
    }

    private fun secondaryContent(): IslandContent? {
        val all = activities().filter { it.kind != IslandKind.IDLE }
        if (all.size < 2) return null
        val current = currentContent()
        return all.firstOrNull { it.id != current.id }
    }

    private fun cycleActivity(delta: Int) {
        val all = activities().filter { it.kind != IslandKind.IDLE }
        if (all.size < 2) return
        val currentIndex = all.indexOfFirst { it.id == currentContent().id }
            .coerceAtLeast(0)
        val nextIndex = (currentIndex + delta).mod(all.size)
        selectedActivityId = all[nextIndex].id
        bannerUntilMs = 0L
        relayout(animate = true)
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = max(0L, (ms + 999L) / 1000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.FRANCE, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.FRANCE, "%02d:%02d", minutes, seconds)
        }
    }

    private fun expandedControls(content: IslandContent): List<IslandControl> {
        if (quickLauncher) {
            return buildList {
                add(IslandControl.TORCH_TOGGLE)
                add(IslandControl.TIMER_START)
                if (settings.audioOutputModule) add(IslandControl.AUDIO_OUTPUT)
                add(IslandControl.OPEN_SETTINGS)
            }
        }
        // Boutons strictement contextuels : une carte notification ne
        // montre que ses propres actions, jamais la torche ni les réglages.
        return content.controls.distinct().take(4)
    }

    private fun controlLabel(
        content: IslandContent,
        control: IslandControl,
    ): String {
        if (control == IslandControl.AUDIO_OUTPUT) {
            return "Sortie : ${audioRouteLabel()}"
        }
        if (control == IslandControl.TORCH_LEVEL_DOWN ||
            control == IslandControl.TORCH_LEVEL_UP
        ) {
            val percent = TorchController.strengthPercent
                ?: settings.torchStrengthPercent.toInt()
            return "${control.label} $percent %"
        }
        if (control != IslandControl.NOTIFICATION_ACTION_1 &&
            control != IslandControl.NOTIFICATION_ACTION_2
        ) {
            return control.label
        }
        val notification = IslandRuntime.notifications.firstOrNull {
            it.key == content.notificationKey
        }
        val plainActions = notification?.actions?.filter { !it.isReply }.orEmpty()
        val index = if (control == IslandControl.NOTIFICATION_ACTION_1) 0 else 1
        return plainActions.getOrNull(index)?.title?.take(18) ?: control.label
    }

    private fun executeControl(control: IslandControl) {
        val content = currentContent()
        when (control) {
            IslandControl.TIMER_PAUSE_RESUME -> {
                val now = System.currentTimeMillis()
                val updated = if (settings.timerRunning) {
                    settings.copy(
                        timerRunning = false,
                        timerRemainingMs = max(0L, settings.timerEndEpochMs - now),
                        timerEndEpochMs = 0L,
                    )
                } else {
                    settings.copy(
                        timerRunning = true,
                        timerEndEpochMs = now + settings.timerRemainingMs,
                        timerRemainingMs = 0L,
                    )
                }
                settings = updated
                onSettingsChanged(updated)
            }
            IslandControl.TIMER_START -> {
                val now = System.currentTimeMillis()
                val updated = if (settings.timerRemainingNow(now) != null &&
                    !settings.timerRunning
                ) {
                    settings.copy(
                        timerRunning = true,
                        timerEndEpochMs = now + settings.timerRemainingMs,
                        timerRemainingMs = 0L,
                    )
                } else {
                    settings.copy(
                        timerRunning = true,
                        timerEndEpochMs = now +
                            (settings.timerDurationMinutes * 60_000f).toLong(),
                        timerRemainingMs = 0L,
                    )
                }
                settings = updated
                quickLauncher = false
                selectedActivityId = "timer"
                onSettingsChanged(updated)
            }
            IslandControl.TIMER_RESET -> {
                val updated = settings.copy(
                    timerRunning = false,
                    timerEndEpochMs = 0L,
                    timerRemainingMs = 0L,
                )
                settings = updated
                selectedActivityId = null
                onSettingsChanged(updated)
            }
            IslandControl.NOTIFICATION_OPEN -> {
                val notification = IslandRuntime.notifications.firstOrNull {
                    it.key == content.notificationKey
                }
                runCatching { notification?.contentIntent?.send() }
                expanded = false
                selectedActivityId = null
            }
            IslandControl.NOTIFICATION_REPLY -> {
                content.notificationKey?.let { key ->
                    runCatching {
                        context.startActivity(
                            Intent(context, IslandReplyActivity::class.java)
                                .putExtra(IslandReplyActivity.EXTRA_KEY, key)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                expanded = false
            }
            IslandControl.NOTIFICATION_ACTION_1,
            IslandControl.NOTIFICATION_ACTION_2 -> {
                val notification = IslandRuntime.notifications.firstOrNull {
                    it.key == content.notificationKey
                }
                val plainActions = notification?.actions
                    ?.filter { !it.isReply }.orEmpty()
                val wanted = if (control == IslandControl.NOTIFICATION_ACTION_1) {
                    plainActions.getOrNull(0)
                } else {
                    plainActions.getOrNull(1)
                }
                val index = notification?.actions?.indexOf(wanted) ?: -1
                if (content.notificationKey != null && index >= 0) {
                    IslandRuntime.sendNotificationAction(
                        content.notificationKey, index,
                    )
                }
                expanded = false
            }
            IslandControl.NOTIFICATION_DISMISS -> {
                content.notificationKey?.let { IslandRuntime.dismissNotification(it) }
                selectedActivityId = null
            }
            IslandControl.MEDIA_PREVIOUS -> IslandRuntime.mediaPrevious()
            IslandControl.MEDIA_PLAY_PAUSE -> IslandRuntime.mediaPlayPause()
            IslandControl.MEDIA_NEXT -> IslandRuntime.mediaNext()
            IslandControl.TORCH_TOGGLE -> TorchController.toggle(
                context,
                if (settings.torchStrengthEnabled) {
                    settings.torchStrengthPercent
                } else {
                    null
                },
            )
            IslandControl.TORCH_LEVEL_DOWN, IslandControl.TORCH_LEVEL_UP -> {
                val delta = if (control == IslandControl.TORCH_LEVEL_UP) 10f else -10f
                val updated = settings.copy(
                    torchStrengthPercent = (settings.torchStrengthPercent + delta)
                        .coerceIn(1f, 100f),
                )
                settings = updated
                onSettingsChanged(updated)
                if (TorchController.isOn) {
                    TorchController.setStrength(
                        context, updated.torchStrengthPercent,
                    )
                }
            }
            IslandControl.AUDIO_OUTPUT -> openAudioOutputSelector()
            IslandControl.OPEN_SETTINGS -> {
                expanded = false
                quickLauncher = false
                onOpenSettings()
            }
        }
        relayout(animate = true)
    }

    /** Sortie audio courante, lue localement sans permission. */
    private fun audioRouteLabel(): String {
        val manager = context.getSystemService(AudioManager::class.java)
            ?: return "Haut-parleur"
        val types = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
        }.getOrDefault(emptyList())
        return when {
            types.any {
                it == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER
            } -> "Bluetooth"
            types.any {
                it == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
            } -> "Casque"
            else -> "Haut-parleur"
        }
    }

    /**
     * Sélecteur de sortie audio : panneau système de sortie média quand
     * il existe, sinon réglages du son. Android ne laisse pas une app
     * tierce rerouter le média des autres apps sans permission système.
     */
    private fun openAudioOutputSelector() {
        val panel = Intent("android.settings.panel.action.MEDIA_OUTPUT")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val opened = runCatching { context.startActivity(panel) }.isSuccess
        if (!opened) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        expanded = false
        quickLauncher = false
    }

    private fun resolveAccent(): Int {
        if (settings.accentByAppEnabled) {
            val byApp = settings.accentByApp[foregroundPackage]
                ?: settings.accentByApp[lastContentPackage]
            if (byApp != null && byApp != 0L) return byApp.toInt()
        }
        if (settings.accentArgb != 0L) return settings.accentArgb.toInt()
        if (settings.useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return runCatching {
                context.getColor(android.R.color.system_accent1_500)
            }.getOrDefault(accentColor)
        }
        return accentColor
    }

    private inner class IslandView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
        }
        private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        private var controlRects: List<Pair<RectF, IslandControl>> = emptyList()
        private var pressedControl: IslandControl? = null
        private var downX = 0f
        private var downY = 0f
        private var downTime = 0L
        private var longPressed = false
        private val longPressRunnable = Runnable {
            longPressed = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            when (settings.longPressAction) {
                IslandLongPressAction.SETTINGS -> onOpenSettings()
                IslandLongPressAction.QUICK_LAUNCHER -> {
                    quickLauncher = true
                    expanded = true
                    relayout(animate = true)
                }
            }
        }

        init {
            contentDescription = "Smart Island"
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
        }

        override fun onDetachedFromWindow() {
            handler.removeCallbacks(longPressRunnable)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 2 || height <= 2) return
            val content = currentContent()
            val split = splitPair()
            val secondary = if (split == null && !expanded && !isBanner()) {
                secondaryContent()
            } else {
                null
            }
            val scale = effectiveScale()
            val bubbleWidth = if (secondary != null) 52f * density * scale else 0f
            val bubbleLeft = settings.bubbleSide == IslandBubbleSide.LEFT &&
                secondary != null
            val mainRect = if (bubbleLeft) {
                RectF(
                    bubbleWidth + 3f * density, 3f * density,
                    width - 3f * density, height - 3f * density,
                )
            } else {
                RectF(
                    3f * density, 3f * density,
                    width - bubbleWidth - 3f * density, height - 3f * density,
                )
            }
            drawIslandBackground(canvas, mainRect, expanded || isBanner())
            val alpha = (contentAlpha * dimFactor() * 255).toInt()
                .coerceIn(0, 255)
            canvas.save()
            canvas.translate(0f, contentSlideDp * density)
            when {
                expanded -> drawExpanded(canvas, mainRect, content, scale, alpha)
                isBanner() -> drawBanner(canvas, mainRect, content, scale, alpha)
                split != null -> drawSplit(canvas, mainRect, split, scale, alpha)
                else -> drawCompact(canvas, mainRect, content, scale, alpha)
            }
            canvas.restore()
            drawChargeRing(canvas, mainRect, scale)
            if (secondary != null) {
                val bubbleRect = if (bubbleLeft) {
                    RectF(
                        3f * density,
                        height / 2f - 21f * density * scale,
                        bubbleWidth - 6f * density * scale,
                        height / 2f + 21f * density * scale,
                    )
                } else {
                    RectF(
                        width - bubbleWidth + 6f * density * scale,
                        height / 2f - 21f * density * scale,
                        width - 3f * density,
                        height / 2f + 21f * density * scale,
                    )
                }
                drawIslandBackground(canvas, bubbleRect, expanded = false)
                drawActivityIcon(
                    canvas, secondary,
                    bubbleRect.centerX(), bubbleRect.centerY(),
                    12f * density * scale, alpha,
                )
            }
            if (settings.privacyDots && (cameraInUse || micInUse)) {
                var dotX = mainRect.right - 10f * density
                if (cameraInUse) {
                    fillPaint.shader = null
                    fillPaint.color = Color.rgb(52, 199, 89)
                    fillPaint.alpha = 255
                    canvas.drawCircle(dotX, mainRect.top + 8f * density, 3.5f * density, fillPaint)
                    dotX -= 11f * density
                }
                if (micInUse) {
                    fillPaint.shader = null
                    fillPaint.color = Color.rgb(255, 149, 0)
                    fillPaint.alpha = 255
                    canvas.drawCircle(dotX, mainRect.top + 8f * density, 3.5f * density, fillPaint)
                }
            }
            contentDescription = "Smart Island : ${content.title}"
        }

        private fun drawIslandBackground(canvas: Canvas, rect: RectF, expanded: Boolean) {
            val scale = effectiveScale()
            val radius = min(
                settings.cornerRadiusDp * density * scale,
                rect.height() / 2f,
            ).coerceAtLeast(6f * density)
            val customBg = if (settings.backgroundArgb != 0L) {
                settings.backgroundArgb.toInt()
            } else {
                null
            }
            val glow = if (settings.glowArgb != 0L) {
                settings.glowArgb.toInt()
            } else {
                resolveAccent()
            }
            val opacityAlpha =
                (settings.opacityPercent / 100f * dimFactor() * 255).toInt()
                    .coerceIn(0, 255)
            when (settings.backgroundStyle) {
                IslandBackgroundStyle.OLED_BLACK -> {
                    // Noir complet uni : aucun dégradé, aucune bordure sauf
                    // halo explicitement activé. Se fond dans le poinçon.
                    fillPaint.shader = null
                    fillPaint.color = customBg ?: Color.BLACK
                    fillPaint.alpha = opacityAlpha
                    canvas.drawRoundRect(rect, radius, radius, fillPaint)
                }
                IslandBackgroundStyle.TINTED -> {
                    val base = customBg ?: blend(Color.BLACK, resolveAccent(), 0.22f)
                    fillPaint.shader = null
                    fillPaint.color = Color.BLACK
                    fillPaint.alpha = 60
                    canvas.drawRoundRect(
                        RectF(rect.left, rect.top + 3f * density, rect.right, rect.bottom + 3f * density),
                        radius, radius, fillPaint,
                    )
                    fillPaint.color = base
                    fillPaint.alpha = opacityAlpha
                    canvas.drawRoundRect(rect, radius, radius, fillPaint)
                }
                IslandBackgroundStyle.GRADIENT -> {
                    val base = customBg ?: Color.rgb(9, 9, 14)
                    fillPaint.shader = null
                    fillPaint.color = Color.BLACK
                    fillPaint.alpha = 70
                    canvas.drawRoundRect(
                        RectF(rect.left, rect.top + 3f * density, rect.right, rect.bottom + 3f * density),
                        radius, radius, fillPaint,
                    )
                    fillPaint.shader = LinearGradient(
                        rect.left, rect.top, rect.right, rect.bottom,
                        blend(base, Color.WHITE, 0.14f), base, Shader.TileMode.CLAMP,
                    )
                    fillPaint.alpha = opacityAlpha
                    canvas.drawRoundRect(rect, radius, radius, fillPaint)
                    fillPaint.shader = null
                }
            }
            fillPaint.alpha = 255
            if (settings.glowEnabled) {
                strokePaint.color = glow
                strokePaint.alpha = 110
                strokePaint.strokeWidth = 1.2f * density
                canvas.drawRoundRect(rect, radius, radius, strokePaint)
            }
        }

        private fun blend(color: Int, other: Int, fraction: Float): Int {
            fun channel(shift: Int): Int {
                val a = (color shr shift) and 0xFF
                val b = (other shr shift) and 0xFF
                return (a + (b - a) * fraction).toInt().coerceIn(0, 255)
            }
            return Color.rgb(channel(16), channel(8), channel(0))
        }

        private fun textColor(): Int =
            if (settings.textArgb != 0L) settings.textArgb.toInt() else Color.WHITE

        private fun drawActivityIcon(
            canvas: Canvas,
            content: IslandContent,
            centerX: Float,
            centerY: Float,
            radius: Float,
            alpha: Int,
        ) {
            val bitmap = content.bitmap
            if (bitmap != null && !bitmap.isRecycled) {
                val rect = RectF(
                    centerX - radius, centerY - radius,
                    centerX + radius, centerY + radius,
                )
                val path = Path().apply {
                    addRoundRect(rect, radius * 0.55f, radius * 0.55f, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(path)
                bitmapPaint.alpha = alpha
                canvas.drawBitmap(bitmap, null, rect, bitmapPaint)
                canvas.restore()
                return
            }
            // Animation d'événement système : halo pulsant + glyphe qui
            // grandit légèrement, façon Smart Island, sans spam visuel.
            if (content.kind == IslandKind.SYSTEM) {
                val phase = (System.currentTimeMillis() % 900L) / 900f
                val pulse = sin(phase * Math.PI).toFloat()
                strokePaint.color = resolveAccent()
                strokePaint.alpha = (alpha * (0.25f + 0.55f * pulse)).toInt()
                strokePaint.strokeWidth = 2f * density
                canvas.drawCircle(
                    centerX, centerY,
                    radius + (2f + 5f * pulse) * density, strokePaint,
                )
            }
            // Icône sobre façon Smart Island : pas de gros disque coloré,
            // juste le glyphe en accent sur un fond à peine visible.
            fillPaint.shader = null
            fillPaint.color = Color.WHITE
            fillPaint.alpha = (alpha * 0.10f).toInt()
            canvas.drawCircle(centerX, centerY, radius, fillPaint)
            val iconScale = if (content.kind == IslandKind.SYSTEM) {
                1f + 0.12f * sin(
                    (System.currentTimeMillis() % 900L) / 900f * Math.PI,
                ).toFloat()
            } else {
                1f
            }
            drawOrbitIcon(
                canvas, content.glyph, centerX, centerY,
                radius * 1.55f * iconScale, resolveAccent(), alpha,
            )
            // Anneau de progression fin autour de l'icône.
            val progress = content.progress
            if (progress != null && content.kind != IslandKind.MEDIA) {
                strokePaint.color = Color.WHITE
                strokePaint.alpha = (alpha * 0.16f).toInt()
                strokePaint.strokeWidth = 1.6f * density
                strokePaint.strokeCap = Paint.Cap.ROUND
                val arcRect = RectF(
                    centerX - radius - 2.5f * density, centerY - radius - 2.5f * density,
                    centerX + radius + 2.5f * density, centerY + radius + 2.5f * density,
                )
                canvas.drawArc(arcRect, 0f, 360f, false, strokePaint)
                strokePaint.color = resolveAccent()
                strokePaint.alpha = alpha
                canvas.drawArc(arcRect, -90f, 360f * progress, false, strokePaint)
            }
            fillPaint.alpha = 255
        }

        /** Rect du poinçon en coordonnées locales de la vue, ou null. */
        private fun localCutoutRect(): RectF? {
            val screenRect = cutoutRectScreen ?: return null
            val layoutParams = params ?: return null
            if (!settings.alignCamera) return null
            val local = RectF(
                (screenRect.left - layoutParams.x).toFloat(),
                (screenRect.top - layoutParams.y).toFloat(),
                (screenRect.right - layoutParams.x).toFloat(),
                (screenRect.bottom - layoutParams.y).toFloat(),
            )
            return if (local.right > 0f && local.left < width) local else null
        }

        /** Pilule divisée : deux activités côte à côte, séparateur fin. */
        private fun drawSplit(
            canvas: Canvas,
            rect: RectF,
            pair: Pair<IslandContent, IslandContent>,
            scale: Float,
            alpha: Int,
        ) {
            controlRects = emptyList()
            val midX = rect.centerX()
            strokePaint.color = Color.WHITE
            strokePaint.alpha = (alpha * 0.18f).toInt()
            strokePaint.strokeWidth = 1f * density
            canvas.drawLine(
                midX, rect.top + 8f * density * scale,
                midX, rect.bottom - 8f * density * scale, strokePaint,
            )
            drawSplitHalf(
                canvas, RectF(rect.left, rect.top, midX, rect.bottom),
                pair.first, scale, alpha,
            )
            drawSplitHalf(
                canvas, RectF(midX, rect.top, rect.right, rect.bottom),
                pair.second, scale, alpha,
            )
        }

        private fun drawSplitHalf(
            canvas: Canvas,
            half: RectF,
            content: IslandContent,
            scale: Float,
            alpha: Int,
        ) {
            val iconRadius = 10f * density * scale
            val iconX = half.left + 10f * density * scale + iconRadius
            drawActivityIcon(canvas, content, iconX, half.centerY(), iconRadius, alpha)
            val textLeft = iconX + iconRadius + 7f * density * scale
            titlePaint.color = textColor()
            titlePaint.alpha = alpha
            titlePaint.textSize = 13f * density * scale
            titlePaint.isFakeBoldText = true
            val label = when {
                content.kind == IslandKind.MEDIA -> content.title
                content.compactRight.isNotBlank() &&
                    content.kind != IslandKind.NOTIFICATION -> content.compactRight
                else -> content.title
            }
            drawEllipsized(
                canvas, label, textLeft,
                half.centerY() -
                    (titlePaint.descent() + titlePaint.ascent()) / 2f,
                half.right - textLeft - 8f * density * scale, titlePaint,
            )
            titlePaint.isFakeBoldText = false
        }

        /**
         * Anneau périmétrique de charge : suit le contour de la pilule,
         * s'estompe à partir du seuil réglé et reste plein mais discret
         * à 100 %. Uniquement en charge, hors carte déployée.
         */
        private fun drawChargeRing(canvas: Canvas, rect: RectF, scale: Float) {
            if (!settings.chargeRingEnabled || expanded || !batteryCharging) return
            val percent = batteryPercent ?: return
            val thickness = settings.chargeRingThicknessDp * density * scale
            val inset = thickness / 2f + 1f * density
            val ringRect = RectF(
                rect.left + inset, rect.top + inset,
                rect.right - inset, rect.bottom - inset,
            )
            val radius = min(
                settings.cornerRadiusDp * density * scale, ringRect.height() / 2f,
            ).coerceAtLeast(6f * density)
            val path = Path().apply {
                addRoundRect(ringRect, radius, radius, Path.Direction.CW)
            }
            val measure = PathMeasure(path, false)
            val length = measure.length
            if (length <= 0f) return
            val fadeStart = settings.chargeRingFadePercent.coerceIn(10f, 100f)
            val fade = when {
                percent <= fadeStart -> 1f
                percent >= 100 -> 0.25f
                else -> 1f - 0.75f * (percent - fadeStart) / (100f - fadeStart)
            }
            strokePaint.color = if (settings.chargeRingColorArgb != 0L) {
                settings.chargeRingColorArgb.toInt()
            } else {
                resolveAccent()
            }
            strokePaint.alpha = (255 * fade * dimFactor()).toInt().coerceIn(0, 255)
            strokePaint.strokeWidth = thickness
            strokePaint.strokeCap = Paint.Cap.ROUND
            val segment = Path()
            // Départ en haut au centre, sens horaire.
            measure.getSegment(
                length * 0.25f,
                min(length, length * 0.25f + length * percent / 100f),
                segment, true,
            )
            canvas.drawPath(segment, strokePaint)
            if (percent > 75) {
                val rest = Path()
                measure.getSegment(
                    0f, length * (percent - 75) / 100f, rest, true,
                )
                canvas.drawPath(rest, strokePaint)
            }
        }

        private fun drawCompact(
            canvas: Canvas,
            rect: RectF,
            content: IslandContent,
            scale: Float,
            alpha: Int,
        ) {
            controlRects = emptyList()
            val cutout = localCutoutRect()
            val minimalIdle = content.kind == IslandKind.IDLE &&
                settings.idleWidget == IslandIdleWidget.MINIMAL
            if (cutout != null && cutout.left > rect.left && cutout.right < rect.right) {
                // Mise en page autour du trou : icône à gauche du poinçon,
                // valeur ou onde à droite. Rien ne passe sous la caméra.
                val leftZone = RectF(rect.left, rect.top, cutout.left - 4f * density, rect.bottom)
                val rightZone = RectF(cutout.right + 4f * density, rect.top, rect.right, rect.bottom)
                if (!minimalIdle) {
                    val iconRadius = min(11f * density * scale, leftZone.width() / 2f - 4f * density)
                        .coerceAtLeast(6f * density)
                    drawActivityIcon(
                        canvas, content, leftZone.centerX(), rect.centerY(), iconRadius, alpha,
                    )
                    drawCompactRight(canvas, rightZone, rect, content, scale, alpha)
                }
                return
            }
            if (minimalIdle) {
                drawActivityIcon(
                    canvas, content, rect.centerX(), rect.centerY(),
                    9f * density * scale, alpha,
                )
                return
            }
            val iconRadius = 11f * density * scale
            val iconX = rect.left + 12f * density * scale + iconRadius
            drawActivityIcon(canvas, content, iconX, rect.centerY(), iconRadius, alpha)
            titlePaint.color = textColor()
            titlePaint.alpha = alpha
            titlePaint.textSize = 14f * density * scale
            titlePaint.isFakeBoldText = true
            subtitlePaint.color = resolveAccent()
            subtitlePaint.alpha = alpha
            subtitlePaint.textSize = 13f * density * scale
            subtitlePaint.isFakeBoldText = true
            val rightWidth = if (content.kind == IslandKind.MEDIA) {
                44f * density * scale
            } else {
                subtitlePaint.measureText(content.compactRight) + 8f * density * scale
            }
            val textLeft = iconX + iconRadius + 9f * density * scale
            val textRight = rect.right - rightWidth - 8f * density * scale
            val baseline = rect.centerY() -
                (titlePaint.descent() + titlePaint.ascent()) / 2f
            // Au repos, le titre est la valeur elle-même : pas de doublon.
            if (content.kind != IslandKind.IDLE) {
                drawEllipsized(
                    canvas, content.title, textLeft, baseline,
                    textRight - textLeft, titlePaint,
                )
            }
            drawCompactRight(
                canvas,
                RectF(rect.right - rightWidth - 8f * density * scale, rect.top, rect.right, rect.bottom),
                rect, content, scale, alpha,
            )
        }

        private fun drawCompactRight(
            canvas: Canvas,
            zone: RectF,
            rect: RectF,
            content: IslandContent,
            scale: Float,
            alpha: Int,
        ) {
            if (content.kind == IslandKind.MEDIA) {
                val waveWidth = min(34f * density * scale, zone.width() - 12f * density)
                if (waveWidth > 10f * density) {
                    drawWave(
                        canvas, zone.centerX() - waveWidth / 2f, rect.centerY(),
                        waveWidth, IslandRuntime.media?.isPlaying == true, alpha,
                    )
                }
                return
            }
            val text = content.compactRight
            if (text.isEmpty()) return
            subtitlePaint.color = if (content.kind == IslandKind.IDLE) {
                textColor()
            } else {
                resolveAccent()
            }
            subtitlePaint.alpha = alpha
            subtitlePaint.textSize = 13.5f * density * scale
            subtitlePaint.isFakeBoldText = true
            val baseline = rect.centerY() -
                (subtitlePaint.descent() + subtitlePaint.ascent()) / 2f
            val textWidth = subtitlePaint.measureText(text)
            val x = if (textWidth <= zone.width() - 16f * density) {
                zone.centerX() - textWidth / 2f
            } else {
                zone.left + 6f * density
            }
            drawEllipsized(canvas, text, x, baseline, zone.width() - 10f * density, subtitlePaint)
        }

        private fun drawBanner(
            canvas: Canvas,
            rect: RectF,
            content: IslandContent,
            scale: Float,
            alpha: Int,
        ) {
            controlRects = emptyList()
            val iconRadius = 20f * density * scale
            val iconX = rect.left + 14f * density * scale + iconRadius
            drawActivityIcon(canvas, content, iconX, rect.centerY(), iconRadius, alpha)
            val textLeft = iconX + iconRadius + 12f * density * scale
            val textRight = rect.right - 14f * density * scale
            titlePaint.color = textColor()
            titlePaint.alpha = alpha
            titlePaint.textSize = 16f * density * scale
            titlePaint.isFakeBoldText = true
            subtitlePaint.color = blend(textColor(), Color.BLACK, 0.35f)
            subtitlePaint.alpha = alpha
            subtitlePaint.textSize = 13f * density * scale
            subtitlePaint.isFakeBoldText = false
            drawEllipsized(
                canvas, content.title, textLeft,
                rect.centerY() - 4f * density * scale,
                textRight - textLeft, titlePaint,
            )
            drawEllipsized(
                canvas, content.subtitle, textLeft,
                rect.centerY() + 17f * density * scale,
                textRight - textLeft, subtitlePaint,
            )
        }

        private fun drawExpanded(
            canvas: Canvas,
            rect: RectF,
            content: IslandContent,
            scale: Float,
            alpha: Int,
        ) {
            val shown = if (quickLauncher) {
                content.copy(
                    title = "Lanceur rapide",
                    subtitle = "Torche, minuteur ou réglages de l'île",
                    glyph = "orbit",
                    bitmap = null,
                )
            } else {
                content
            }
            // Grille propre : icône à gauche, titre (2 lignes max) et
            // sous-titre à droite, progression puis rangée d'actions en
            // dessous, sans aucun chevauchement.
            val pad = 16f * density * scale
            val iconRadius = 22f * density * scale
            val iconX = rect.left + pad + iconRadius
            val iconY = rect.top + pad + iconRadius
            drawActivityIcon(canvas, shown, iconX, iconY, iconRadius, alpha)
            val textLeft = iconX + iconRadius + 12f * density * scale
            val textRight = rect.right - pad
            titlePaint.color = textColor()
            titlePaint.alpha = alpha
            titlePaint.textSize = 17f * density * scale
            titlePaint.isFakeBoldText = true
            subtitlePaint.color = blend(textColor(), Color.BLACK, 0.30f)
            subtitlePaint.alpha = alpha
            subtitlePaint.textSize = 13.5f * density * scale
            subtitlePaint.isFakeBoldText = false
            var cursorY = rect.top + pad + titlePaint.textSize
            val titleLines = drawWrapped(
                canvas, shown.title, textLeft, cursorY,
                textRight - textLeft, titlePaint, maxLines = 2,
            )
            cursorY += titleLines * titlePaint.textSize * 1.22f + 4f * density * scale
            if (shown.subtitle.isNotBlank()) {
                val subtitleLines = drawWrapped(
                    canvas, shown.subtitle, textLeft, cursorY,
                    textRight - textLeft, subtitlePaint, maxLines = 2,
                )
                cursorY += subtitleLines * subtitlePaint.textSize * 1.25f
            }
            val controls = expandedControls(content)
            val controlHeight = 40f * density * scale
            val controlsTop = rect.bottom - controlHeight - 14f * density * scale
            // Progression entre le texte et les actions, jamais dessous.
            val progress = shown.progress
            if (progress != null && !quickLauncher) {
                val barLeft = rect.left + pad
                val barRight = rect.right - pad
                val barY = min(
                    controlsTop - 14f * density * scale,
                    max(cursorY + 10f * density * scale, rect.top + 92f * density * scale),
                )
                strokePaint.color = Color.WHITE
                strokePaint.alpha = (alpha * 0.18f).toInt()
                strokePaint.strokeWidth = 3.5f * density * scale
                strokePaint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(barLeft, barY, barRight, barY, strokePaint)
                strokePaint.color = resolveAccent()
                strokePaint.alpha = alpha
                canvas.drawLine(
                    barLeft, barY,
                    barLeft + (barRight - barLeft) * progress, barY, strokePaint,
                )
                if (shown.kind == IslandKind.MEDIA &&
                    IslandRuntime.media?.isPlaying == true
                ) {
                    drawWave(
                        canvas, rect.right - 58f * density * scale,
                        rect.top + 22f * density * scale,
                        36f * density * scale, playing = true, alpha = alpha,
                    )
                }
            }
            controlRects = computeControlRects(rect, controls, scale)
            controlRects.forEach { (controlRect, control) ->
                val pressed = pressedControl == control
                val primary = control == IslandControl.NOTIFICATION_OPEN ||
                    control == IslandControl.MEDIA_PLAY_PAUSE ||
                    control == IslandControl.TIMER_START
                fillPaint.shader = null
                fillPaint.color = if (primary) resolveAccent() else Color.WHITE
                fillPaint.alpha = (alpha * when {
                    pressed -> 0.42f
                    primary -> 0.92f
                    else -> 0.13f
                }).toInt()
                canvas.drawRoundRect(
                    controlRect, controlRect.height() / 2f,
                    controlRect.height() / 2f, fillPaint,
                )
                glyphPaint.color = if (primary) Color.WHITE else textColor()
                glyphPaint.alpha = alpha
                glyphPaint.textSize = 14f * density * scale
                glyphPaint.isFakeBoldText = true
                val label = controlLabel(content, control)
                val labelWidth = glyphPaint.measureText(label)
                val iconSize = 17f * density * scale
                val totalWidth = iconSize + 6f * density + labelWidth
                drawOrbitIcon(
                    canvas, control.glyph,
                    controlRect.centerX() - totalWidth / 2f + iconSize / 2f,
                    controlRect.centerY(), iconSize,
                    if (primary) Color.WHITE else textColor(), alpha,
                )
                drawCenteredText(
                    canvas, label,
                    controlRect.centerX() - totalWidth / 2f + iconSize +
                        6f * density + labelWidth / 2f,
                    controlRect.centerY(), glyphPaint,
                )
                glyphPaint.isFakeBoldText = false
            }
            fillPaint.alpha = 255
        }

        private fun drawWave(
            canvas: Canvas,
            left: Float,
            centerY: Float,
            widthPx: Float,
            playing: Boolean,
            alpha: Int,
        ) {
            strokePaint.color = resolveAccent()
            strokePaint.alpha = alpha
            strokePaint.strokeWidth = 3f * density
            strokePaint.strokeCap = Paint.Cap.ROUND
            val bars = 5
            val gap = widthPx / bars
            val phase = System.currentTimeMillis() / 180.0
            for (index in 0 until bars) {
                val height = if (playing) {
                    (5f + 7f * abs(sin(phase + index * 1.1))).toFloat() * density
                } else {
                    4f * density
                }
                val x = left + gap * index + gap / 2f
                canvas.drawLine(x, centerY - height / 2, x, centerY + height / 2, strokePaint)
            }
        }

        private fun computeControlRects(
            rect: RectF,
            controls: List<IslandControl>,
            scale: Float,
        ): List<Pair<RectF, IslandControl>> {
            if (controls.isEmpty()) return emptyList()
            val height = 40f * density * scale
            val gap = 10f * density * scale
            val pad = 16f * density * scale
            glyphPaint.textSize = 14f * density * scale
            glyphPaint.isFakeBoldText = true
            val naturalWidths = controls.map { control ->
                (glyphPaint.measureText(
                    controlLabel(currentContent(), control),
                ) +
                    30f * density * scale)
                    .coerceAtLeast(76f * density * scale)
            }
            glyphPaint.isFakeBoldText = false
            val available = rect.width() - pad * 2f - gap * (controls.size - 1)
            val totalNatural = naturalWidths.sum()
            val widths = if (totalNatural <= available) {
                naturalWidths
            } else {
                naturalWidths.map { it * available / totalNatural }
            }
            var left = rect.centerX() - (widths.sum() + gap * (controls.size - 1)) / 2f
            val top = rect.bottom - height - 14f * density * scale
            return controls.mapIndexed { index, control ->
                val controlRect = RectF(left, top, left + widths[index], top + height)
                left += widths[index] + gap
                controlRect to control
            }
        }

        private fun drawCenteredText(
            canvas: Canvas,
            text: String,
            centerX: Float,
            centerY: Float,
            paint: Paint,
        ) {
            val baseline = centerY - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(text, centerX, baseline, paint)
        }

        private fun drawEllipsized(
            canvas: Canvas,
            text: String,
            x: Float,
            baseline: Float,
            maxWidth: Float,
            paint: Paint,
        ) {
            if (maxWidth <= 0f || text.isEmpty()) return
            val count = paint.breakText(text, true, maxWidth, null)
            val shown = if (count < text.length) {
                text.take(max(0, count - 1)).trimEnd() + "…"
            } else {
                text
            }
            canvas.drawText(shown, x, baseline, paint)
        }

        /** Dessine au plus [maxLines] lignes et retourne le nombre utilisé. */
        private fun drawWrapped(
            canvas: Canvas,
            text: String,
            x: Float,
            firstBaseline: Float,
            maxWidth: Float,
            paint: Paint,
            maxLines: Int,
        ): Int {
            var remaining = text.trim()
            if (remaining.isEmpty() || maxWidth <= 0f) return 0
            var baseline = firstBaseline
            var line = 0
            while (remaining.isNotEmpty() && line < maxLines) {
                val count = paint.breakText(remaining, true, maxWidth, null)
                if (count >= remaining.length) {
                    canvas.drawText(remaining, x, baseline, paint)
                    return line + 1
                }
                var cut = remaining.lastIndexOf(' ', count)
                if (cut <= 0) cut = count
                val isLast = line == maxLines - 1
                val shown = if (isLast) {
                    val head = remaining.take(cut).trimEnd()
                    if (paint.measureText(head + "…") <= maxWidth) {
                        head + "…"
                    } else {
                        head.dropLast(1).trimEnd() + "…"
                    }
                } else {
                    remaining.take(cut).trimEnd()
                }
                canvas.drawText(shown, x, baseline, paint)
                remaining = remaining.drop(cut).trimStart()
                baseline += paint.textSize * 1.25f
                line++
            }
            return line
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                    pressedControl = controlRects.firstOrNull {
                        it.first.contains(event.x, event.y)
                    }?.second
                    if (pressedControl != null) invalidate()
                    downTime = event.eventTime
                    longPressed = false
                    handler.postDelayed(longPressRunnable, 480L)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (hypot(event.x - downX, event.y - downY) > 18f * density) {
                        handler.removeCallbacks(longPressRunnable)
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    handler.removeCallbacks(longPressRunnable)
                    pressedControl = null
                    invalidate()
                    if (longPressed) return true
                    val dx = event.x - downX
                    val dy = event.y - downY
                    val distance = hypot(dx, dy)
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (distance > settings.gestureSensitivityDp * density) {
                        handleSwipe(dx, dy)
                        return true
                    }
                    val split = splitPair()
                    if (!expanded && split != null) {
                        selectedActivityId = if (event.x < width / 2f) {
                            split.first.id
                        } else {
                            split.second.id
                        }
                        bannerUntilMs = 0L
                        expanded = true
                        relayout(animate = true)
                        return true
                    }
                    if (expanded) {
                        val hit = controlRects.firstOrNull { (rect, _) ->
                            rect.contains(event.x, event.y)
                        }
                        if (hit != null) {
                            executeControl(hit.second)
                            return true
                        }
                        expanded = false
                        quickLauncher = false
                    } else {
                        bannerUntilMs = 0L
                        expanded = true
                    }
                    relayout(animate = true)
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun handleSwipe(dx: Float, dy: Float) {
            val content = currentContent()
            if (settings.splitPill && settings.splitSwipe && !expanded &&
                abs(dx) > abs(dy)
            ) {
                cycleActivity(if (dx < 0) +1 else -1)
                return
            }
            val action = when {
                dy < 0 && abs(dy) >= abs(dx) -> settings.swipeUpAction
                dy > 0 && abs(dy) >= abs(dx) -> settings.swipeDownAction
                dx < 0 -> settings.swipeLeftAction
                else -> settings.swipeRightAction
            }
            if (settings.hapticStrength > 0f) {
                performHapticFeedback(HapticFeedbackConstants.CONFIRM)
            }
            when (action) {
                IslandSwipeAction.NEXT -> {
                    if (expanded && content.kind == IslandKind.MEDIA) {
                        IslandRuntime.mediaNext()
                    } else {
                        cycleActivity(+1)
                        return
                    }
                }
                IslandSwipeAction.PREVIOUS -> {
                    if (expanded && content.kind == IslandKind.MEDIA) {
                        IslandRuntime.mediaPrevious()
                    } else {
                        cycleActivity(-1)
                        return
                    }
                }
                IslandSwipeAction.EXPAND -> {
                    expanded = true
                    bannerUntilMs = 0L
                }
                IslandSwipeAction.DISMISS -> {
                    if (content.kind == IslandKind.NOTIFICATION &&
                        content.notificationKey != null
                    ) {
                        IslandRuntime.dismissNotification(content.notificationKey)
                        selectedActivityId = null
                    } else {
                        expanded = false
                        quickLauncher = false
                        hiddenUntilMs = System.currentTimeMillis() + 30_000L
                    }
                }
                IslandSwipeAction.QUICK_LAUNCH -> {
                    quickLauncher = true
                    expanded = true
                }
                IslandSwipeAction.NONE -> Unit
            }
            relayout(animate = true)
        }
    }
}
