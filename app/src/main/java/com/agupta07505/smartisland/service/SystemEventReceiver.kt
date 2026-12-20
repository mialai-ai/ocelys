/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.annotation.SuppressLint
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandEvent
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.IslandTimings
import com.agupta07505.smartisland.model.OcelysIslandRules
import com.agupta07505.smartisland.util.postSystemEvent
import com.agupta07505.smartisland.util.quietly
import com.agupta07505.smartisland.util.runCatchingLogged

private const val TAG = "SystemEventReceiver"

class SystemEventReceiver(
    private val notificationRepository: INotificationRepository,
    private val settingsProvider: () -> SmartIslandSettings = { SmartIslandSettings.Default },
    private val isBatteryCardExpanded: () -> Boolean = { false }
) : BroadcastReceiver() {

    private var lastBatteryPct: Int = -1
    private var lastBatteryTitle: String? = null
    /** 0 none, 1 low (20% or below), 2 critical (below 10%): each tier is announced once. */
    private var lastLowTier: Int = 0
    private var isCurrentlyCharging: Boolean = false
    private var chargeAlertAnnounced: Boolean = false
    // DEMANDE-010 : état de l'avertissement batterie chaude.
    private var hotAnnounced: Boolean = false
    private var hotSampleSeen: Boolean = false
    private var hotLastAlertMs: Long = 0L
    private var chargingKnown: Boolean = false
    private var unpluggedCardUntil: Long = 0L
    private var pluggedInCardUntil: Long = 0L
    private var powerEventGen = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeBluetoothAddress: String? = null
    private var lastBluetoothAddress: String? = null
    private var lastBluetoothConnectedTime: Long = 0L

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
    }

    /** 1.8.0 : le récepteur est désenregistré écran éteint ; à
     *  l'allumage, l'alerte chaleur reportée (DEMANDE-010) est
     *  réévaluée explicitement, sans attendre un broadcast. */
    fun onScreenOn(context: Context) {
        runCatchingLogged(TAG, "Screen-on battery recheck failed") {
            evaluateBatteryHot(context, getBatteryIntent(context, null))
        }
    }

    /**
     * Batterie (chemins chauds) : quand seuls le branchement ou
     * l'économiseur sont écoutés, ACTION_BATTERY_CHANGED n'est plus
     * enregistré et son sticky n'est plus livré à l'enregistrement.
     * Cette lecture unique du sticky adopte l'état initial comme le
     * faisait cette livraison (charge en cours connue avant le
     * premier événement, carte initiale éventuelle), sans réveil
     * à chaque pour cent ensuite. La fermeture de la carte
     * « branché » relit déjà le sticky à la demande
     * (updateBatteryIsland avec intent null).
     */
    fun adoptInitialBatteryState(context: Context) {
        if (!settingsProvider().enabled) return
        runCatchingLogged(TAG, "Initial battery state adoption failed") {
            val sticky = getBatteryIntent(context, null)
                ?: return@runCatchingLogged
            val charging = isCharging(sticky)
            chargingKnown = true
            isCurrentlyCharging = charging
            if (charging) {
                updateBatteryIsland(context, sticky, autoExpand = false)
            } else {
                updateBatteryState(context, sticky, autoExpand = false)
            }
        }
    }

    private fun postUnlessExpanded(delayMs: Long, action: () -> Unit) {
        mainHandler.postDelayed(object : Runnable {
            override fun run() {
                if (isBatteryCardExpanded()) mainHandler.postDelayed(this, EXPANDED_RECHECK_MS) else action()
            }
        }, delayMs)
    }

    companion object {
        private const val BLUETOOTH_DEBOUNCE_MS = 30_000L
        private const val EXPANDED_RECHECK_MS = 500L
        private const val UNPLUGGED_DISPLAY_MS = IslandTimings.UNPLUGGED_CARD_MS
        private const val PLUGGED_IN_DISPLAY_MS = IslandTimings.PLUGGED_IN_CARD_MS
    }

    override fun onReceive(context: Context, intent: Intent) {
        // BUG-062 : île coupée = aucun travail, même si un broadcast
        // déjà en vol arrive après le désenregistrement.
        if (!settingsProvider().enabled) return
        runCatchingLogged(TAG, "Broadcast callback failed") {
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val deviceName = try {
                        device?.name?.takeIf { it.isNotBlank() }
                            ?: context.getString(R.string.bluetooth_device_fallback)
                    } catch (e: SecurityException) {
                        context.getString(R.string.bluetooth_device_fallback)
                    }

                    // Smartwatches, trackers and peripherals must not hijack the island with connection alerts
                    if (isIgnoredBluetoothDevice(device, deviceName)) {
                        return@runCatchingLogged
                    }

                    val address = device?.address
                    val now = System.currentTimeMillis()

                    // Debounce, a device active or reconnected within the window does not auto-expand (no popup loops)
                    val isRecentReconnection = address != null &&
                        address == lastBluetoothAddress &&
                        lastBluetoothConnectedTime > 0L &&
                        (now - lastBluetoothConnectedTime < BLUETOOTH_DEBOUNCE_MS)
                    val autoExpand = !isRecentReconnection

                    activeBluetoothAddress = address
                    lastBluetoothAddress = address
                    lastBluetoothConnectedTime = now

                    var batteryLevel = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (batteryLevel !in 0..100) {
                        batteryLevel = quietly(-1) {
                            val method = device?.javaClass?.getMethod("getBatteryLevel")
                            (method?.invoke(device) as? Int) ?: -1
                        }
                    }
                    val statusText = if (batteryLevel in 0..100) {
                        context.getString(R.string.bluetooth_connected_battery, batteryLevel)
                    } else {
                        context.getString(R.string.bluetooth_connected_status)
                    }
                    notificationRepository.postSystemEvent(
                        IslandNotification(
                            key = "system_bluetooth",
                            packageName = "com.android.bluetooth",
                            appName = "Bluetooth",
                            title = deviceName,
                            text = statusText,
                            mode = IslandMode.Bluetooth,
                            progress = if (batteryLevel in 0..100) batteryLevel else 0,
                            progressMax = 100,
                            timeMillis = System.currentTimeMillis()
                        ),
                        IslandEvent.BLUETOOTH.id,
                        settingsProvider(),
                        wantsExpand = autoExpand
                    )
                }
                "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED" -> {
                    val batteryLevel = intent.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1)
                    if (batteryLevel in 0..100) {
                        val existing = notificationRepository.notifications.value.find { it.key == "system_bluetooth" }
                        if (existing != null) {
                            notificationRepository.postNotification(
                                existing.copy(
                                    text = context.getString(
                                        R.string.bluetooth_connected_battery, batteryLevel
                                    ),
                                    progress = batteryLevel,
                                    progressMax = 100
                                ),
                                autoExpand = false
                            )
                        }
                    }
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val disconnectedDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val disconnectedAddress = disconnectedDevice?.address

                    // Only when the disconnected device is the active one (or unknown), a smartwatch must not remove
                    // the card while earbuds are connected
                    if (activeBluetoothAddress == null || disconnectedAddress == null
                        || disconnectedAddress == activeBluetoothAddress) {
                        val wasActive = activeBluetoothAddress != null
                        activeBluetoothAddress = null
                        if (wasActive && !isIgnoredBluetoothDevice(
                                disconnectedDevice,
                                runCatching { disconnectedDevice?.name }.getOrNull().orEmpty()
                            )
                        ) {
                            // BUG-003 : carte de déconnexion dédiée, optionnelle
                            // via l'événement bluetooth_disconnected.
                            val deviceName = try {
                                disconnectedDevice?.name?.takeIf { it.isNotBlank() }
                                    ?: context.getString(R.string.bluetooth_device_fallback)
                            } catch (e: SecurityException) {
                                context.getString(R.string.bluetooth_device_fallback)
                            }
                            notificationRepository.postSystemEvent(
                                IslandNotification(
                                    key = "system_bluetooth",
                                    packageName = "com.android.bluetooth",
                                    appName = "Bluetooth",
                                    title = deviceName,
                                    text = context.getString(
                                        R.string.bluetooth_disconnected_status
                                    ),
                                    category = "bluetooth_disconnected",
                                    mode = IslandMode.Bluetooth,
                                    timeMillis = System.currentTimeMillis()
                                ),
                                IslandEvent.BLUETOOTH_DISCONNECTED.id,
                                settingsProvider(),
                                wantsExpand = false
                            )
                        } else {
                            notificationRepository.removeNotification("system_bluetooth")
                        }
                    }
                }
                Intent.ACTION_SCREEN_ON -> {
                    evaluateBatteryHot(context, getBatteryIntent(context, null))
                }
                Intent.ACTION_POWER_CONNECTED -> {
                    // ACTION_BATTERY_CHANGED may already have announced this plug-in
                    val alreadyAnnounced = chargingKnown && isCurrentlyCharging
                    chargingKnown = true
                    isCurrentlyCharging = true
                    if (!alreadyAnnounced) {
                        updateBatteryIsland(context, intent, autoExpand = true, event = "plugged_in")
                    }
                }
                Intent.ACTION_POWER_DISCONNECTED -> {
                    chargingKnown = true
                    isCurrentlyCharging = false
                    postUnplugged(context, intent)
                }
                Intent.ACTION_BATTERY_LOW -> {
                    updateBatteryState(context, intent, autoExpand = true)
                }
                Intent.ACTION_BATTERY_OKAY -> {
                    updateBatteryState(context, intent, autoExpand = false)
                }
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    val isPowerSave = powerManager?.isPowerSaveMode == true
                    updateBatteryState(context, intent, autoExpand = isPowerSave)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    evaluateBatteryHot(context, intent)
                    val charging = isCharging(intent)
                    if (!chargingKnown) {
                        // Sticky broadcast, adopt the current state silently, not as a new plug-in or unplug
                        chargingKnown = true
                        isCurrentlyCharging = charging
                        if (charging) {
                            updateBatteryIsland(context, intent, autoExpand = false)
                        } else {
                            updateBatteryState(context, intent, autoExpand = false)
                        }
                    } else if (charging != isCurrentlyCharging) {
                        isCurrentlyCharging = charging
                        if (charging) {
                            updateBatteryIsland(context, intent, autoExpand = true, event = "plugged_in")
                        } else {
                            postUnplugged(context, intent)
                        }
                    } else if (charging) {
                        updateBatteryIsland(context, intent, autoExpand = false)
                    } else {
                        updateBatteryState(context, intent, autoExpand = false)
                    }
                }
            }
        }
    }

    private fun isCharging(intent: Intent): Boolean {
        // A charger counts even when the status says NOT_CHARGING (charge limit or heat protection)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
        if (plugged > 0) return true
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return status == BatteryManager.BATTERY_STATUS_CHARGING ||
               status == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun getBatteryIntent(context: Context, batteryIntent: Intent?): Intent? {
        return batteryIntent?.takeIf { it.hasExtra(BatteryManager.EXTRA_LEVEL) }
            ?: runCatchingLogged(TAG, "registerReceiver BATTERY_CHANGED failed") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                    Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }
        }
    }

    private fun postUnplugged(context: Context, intent: Intent?) {
        val intentToUse = getBatteryIntent(context, intent)
        val level = intentToUse?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intentToUse?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: 100
        val pct = if (scale > 0 && level >= 0) (level * 100 / scale.toFloat()).toInt().coerceIn(0, 100) else 0
        val gen = ++powerEventGen
        unpluggedCardUntil = System.currentTimeMillis() + UNPLUGGED_DISPLAY_MS
        pluggedInCardUntil = 0L
        lastBatteryPct = -1
        lastBatteryTitle = null
        lastLowTier = 0
        notificationRepository.postSystemEvent(
            IslandNotification(
                key = "system_battery",
                packageName = "com.android.systemui",
                appName = "System",
                title = "Unplugged",
                text = "$pct%",
                category = "battery_plugged_out",
                mode = IslandMode.Battery,
                timeMillis = System.currentTimeMillis()
            ),
            IslandEvent.PLUGGED_OUT.id,
            settingsProvider(),
            wantsExpand = true
        )
        postUnlessExpanded(UNPLUGGED_DISPLAY_MS + 100L) {
            if (gen == powerEventGen && !isCurrentlyCharging) updateBatteryState(context, null, autoExpand = false)
        }
    }

    private fun scheduleWarningRemoval(category: String, key: String = "system_battery") {
        postUnlessExpanded(settingsProvider().batteryWarningMs.toLong()) {
            val card = notificationRepository.notifications.value.firstOrNull { it.key == key }
            if (card?.category == category) notificationRepository.removeNotification(key)
        }
    }

    /**
     * DEMANDE-010 : avertissement batterie chaude, même style que
     * l'avertissement batterie faible mais carte séparée. Alimenté
     * uniquement par les événements batterie du système (aucun sondage,
     * aucune permission), une fois par dépassement (hystérésis et délai
     * minimal dans [OcelysIslandRules.hotBatteryDecision]).
     */
    private fun evaluateBatteryHot(context: Context, batteryIntent: Intent?) {
        val tempTenths = batteryIntent
            ?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?: Int.MIN_VALUE
        if (tempTenths == Int.MIN_VALUE) return
        val extras = settingsProvider().ocelysExtras()
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val now = System.currentTimeMillis()
        val decision = OcelysIslandRules.hotBatteryDecision(
            enabled = extras.batteryHotAlertEnabled,
            thresholdCelsius = extras.batteryHotAlertCelsius,
            tempTenthsC = tempTenths,
            announced = hotAnnounced,
            lastAlertMs = hotLastAlertMs,
            nowMs = now,
            screenInteractive = powerManager?.isInteractive != false,
            firstSample = !hotSampleSeen
        )
        if (tempTenths in 1..1000) hotSampleSeen = true
        hotAnnounced = decision.announced
        if (!decision.alert) return
        hotLastAlertMs = now
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: 100
        val pct = if (scale > 0 && level >= 0) {
            (level * 100 / scale.toFloat()).toInt().coerceIn(0, 100)
        } else 0
        notificationRepository.postSystemEvent(
            IslandNotification(
                key = "system_battery_hot",
                packageName = "com.android.systemui",
                appName = "System",
                title = context.getString(
                    R.string.battery_hot_card_title,
                    OcelysIslandRules.formatTenthsCelsius(tempTenths)
                ),
                text = "$pct%",
                category = "battery_hot",
                mode = IslandMode.Battery,
                timeMillis = now
            ),
            IslandEvent.BATTERY_HOT.id,
            settingsProvider(),
            wantsExpand = true
        )
        scheduleWarningRemoval("battery_hot", key = "system_battery_hot")
    }

    private fun updateBatteryState(context: Context, intent: Intent?, autoExpand: Boolean) {
        if (System.currentTimeMillis() < unpluggedCardUntil) return
        val intentToUse = getBatteryIntent(context, intent)
        val level = intentToUse?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 0
        val scale = intentToUse?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: 100
        val batteryPct = if (scale > 0 && level >= 0) (level * 100 / scale.toFloat()).toInt().coerceIn(0, 100) else 20

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = powerManager?.isPowerSaveMode == true
        // Idée 17 : seuil bas personnalisé (0 = seuil système de 20 %).
        val lowThreshold = settingsProvider().ocelysExtras().lowBatteryAlertPercent
            .takeIf { it > 0 } ?: 20
        val isLowBattery = batteryPct <= lowThreshold ||
            intent?.action == Intent.ACTION_BATTERY_LOW

        if (isCurrentlyCharging) {
            updateBatteryIsland(context, intentToUse, autoExpand)
            return
        }

        if (isPowerSave) {
            val title = "Battery Saver ON"
            // Announced once per state, not again for every percent after
            if (!autoExpand && title == lastBatteryTitle) return
            lastBatteryPct = batteryPct
            lastBatteryTitle = title
            scheduleWarningRemoval("battery_saver")

            notificationRepository.postSystemEvent(
                IslandNotification(
                    key = "system_battery",
                    packageName = "com.android.systemui",
                    appName = "System",
                    title = title,
                    text = "$batteryPct%",
                    category = "battery_saver",
                    mode = IslandMode.Battery,
                    timeMillis = System.currentTimeMillis()
                ),
                IslandEvent.BATTERY_SAVER.id,
                settingsProvider(),
                wantsExpand = autoExpand
            )
        } else if (isLowBattery) {
            val title = "Low Battery"
            val tier = if (batteryPct < 10) 2 else 1
            val reachedCritical = tier > lastLowTier && tier == 2 && lastBatteryTitle == title
            if (!autoExpand && title == lastBatteryTitle && tier <= lastLowTier) return
            lastBatteryPct = batteryPct
            lastBatteryTitle = title
            lastLowTier = tier
            scheduleWarningRemoval("battery_low")

            notificationRepository.postSystemEvent(
                IslandNotification(
                    key = "system_battery",
                    packageName = "com.android.systemui",
                    appName = "System",
                    title = title,
                    text = "$batteryPct%",
                    category = "battery_low",
                    mode = IslandMode.Battery,
                    timeMillis = System.currentTimeMillis()
                ),
                IslandEvent.LOW_BATTERY.id,
                settingsProvider(),
                wantsExpand = autoExpand || reachedCritical
            )
        } else {
            // the held timer clears it after the island closes
            if (isBatteryCardExpanded()) return
            lastBatteryPct = -1
            lastBatteryTitle = null
            lastLowTier = 0
            notificationRepository.removeNotification("system_battery")
        }
    }

    private fun updateBatteryIsland(context: Context, batteryIntent: Intent?, autoExpand: Boolean,
            event: String? = null) {
        if (event != "plugged_in" && System.currentTimeMillis() < pluggedInCardUntil) return
        val intentToUse = getBatteryIntent(context, batteryIntent)
        val level = intentToUse?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 0
        val scale = intentToUse?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: 100
        if (level < 0 || scale <= 0) return
        val batteryPct = (level * 100 / scale.toFloat()).toInt().coerceIn(0, 100)
        val status = intentToUse?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1

        val isFull = status == BatteryManager.BATTERY_STATUS_FULL
        val isPlugEvent = event == "plugged_in" && !isFull
        if (!isFull && !isPlugEvent) {
            // Idée 17 : alerte au seuil de charge choisi, une seule fois.
            val chargeAlert = settingsProvider().ocelysExtras().chargeAlertPercent
            if (chargeAlert in 1..99 && batteryPct >= chargeAlert &&
                !chargeAlertAnnounced
            ) {
                chargeAlertAnnounced = true
                notificationRepository.postSystemEvent(
                    IslandNotification(
                        key = "system_battery",
                        packageName = "com.android.systemui",
                        appName = "System",
                        title = "Charge $chargeAlert % atteinte",
                        text = "$batteryPct%",
                        category = "battery_plugged_in",
                        mode = IslandMode.Battery,
                        timeMillis = System.currentTimeMillis()
                    ),
                    IslandEvent.PLUGGED_IN.id,
                    settingsProvider(),
                    wantsExpand = true
                )
                scheduleWarningRemoval("battery_plugged_in")
                return
            }
            if (chargeAlert in 1..99 && batteryPct < chargeAlert) {
                chargeAlertAnnounced = false
            }
            // Charging, not full, no plug event: no card
            // Clears the brief plugged-in card once over, unless it is open in the expanded island (the held timer
            // clears it after)
            if (isBatteryCardExpanded()) return
            lastBatteryPct = -1
            lastBatteryTitle = null
            lastLowTier = 0
            notificationRepository.removeNotification("system_battery")
            return
        }
        val title = if (isFull) "Fully Charged" else "Plugged in"
        val category = if (isFull) "battery_full" else "battery_plugged_in"
        val cooldownEvent = if (isFull) IslandEvent.FULLY_CHARGED else IslandEvent.PLUGGED_IN

        if (!autoExpand && batteryPct == lastBatteryPct && title == lastBatteryTitle) return
        lastBatteryPct = batteryPct
        lastBatteryTitle = title
        if (isFull) scheduleWarningRemoval("battery_full")

        notificationRepository.postSystemEvent(
            IslandNotification(
                key = "system_battery",
                packageName = "com.android.systemui",
                appName = "System",
                title = title,
                text = "$batteryPct%",
                category = category,
                mode = IslandMode.Battery,
                icon = null,
                timeMillis = System.currentTimeMillis()
            ),
            cooldownEvent.id,
            settingsProvider(),
            wantsExpand = autoExpand
        )

        if (isPlugEvent) {
            val gen = ++powerEventGen
            pluggedInCardUntil = System.currentTimeMillis() + PLUGGED_IN_DISPLAY_MS
            postUnlessExpanded(PLUGGED_IN_DISPLAY_MS + 100L) {
                // Still on the charger: the brief card is over, clear it (or show "fully charged")
                if (gen == powerEventGen && isCurrentlyCharging) {
                    pluggedInCardUntil = 0L
                    lastBatteryPct = -1
                    lastBatteryTitle = null
                    lastLowTier = 0
                    updateBatteryIsland(context, null, autoExpand = false)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun isIgnoredBluetoothDevice(device: BluetoothDevice?, deviceName: String): Boolean {
        if (device == null) return false

        val bluetoothClass = try {
            device.bluetoothClass
        } catch (e: Exception) {
            // Without the Bluetooth permission this throws SecurityException; any failure just means no class
            null
        }
        val majorClass = bluetoothClass?.majorDeviceClass
        val deviceClass = bluetoothClass?.deviceClass

        // Earbuds, headphones, car audio, speakers, headsets are allowed.
        if (majorClass == BluetoothClass.Device.Major.AUDIO_VIDEO) {
            return false
        }

        // Wearables, health sensors and peripherals (mice, keyboards, controllers) are filtered out
        if (majorClass == BluetoothClass.Device.Major.WEARABLE ||
            majorClass == BluetoothClass.Device.Major.HEALTH ||
            majorClass == BluetoothClass.Device.Major.PERIPHERAL
        ) {
            return true
        }

        if (deviceClass == BluetoothClass.Device.WEARABLE_WRIST_WATCH ||
            deviceClass == BluetoothClass.Device.WEARABLE_PAGER ||
            deviceClass == BluetoothClass.Device.WEARABLE_JACKET ||
            deviceClass == BluetoothClass.Device.WEARABLE_HELMET ||
            deviceClass == BluetoothClass.Device.WEARABLE_GLASSES
        ) {
            return true
        }

        // name heuristics for smartwatches, fitness bands and trackers
        val lowerName = deviceName.lowercase()
        val wearableKeywords = listOf(
            "watch", "smartwatch", "wear os", "fitbit", "garmin", "amazfit",
            "whoop", "oura", "smart band", "smartband", "mi band", "miband",
            "honor band", "huawei band", "galaxy fit", "band"
        )
        if (wearableKeywords.any { lowerName.contains(it) }) {
            return true
        }

        val peripheralKeywords = listOf("mouse", "keyboard", "trackpad", "gamepad", "controller", "stylus", "s pen")
        if (peripheralKeywords.any { lowerName.contains(it) }) {
            return true
        }

        return false
    }
}
