/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.content.Context
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.IslandEvent
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.ConnectivityEventMonitor
import com.agupta07505.smartisland.util.DeviceStateEventMonitor
import com.agupta07505.smartisland.util.HotspotStateMonitor
import com.agupta07505.smartisland.util.TransferSpeedMonitor
import com.agupta07505.smartisland.util.VolumeEventMonitor
import com.agupta07505.smartisland.util.WiredDeviceEventMonitor
import com.agupta07505.smartisland.util.runSuspendCatchingLogged
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 1.8.0 (quiescence écran allumé, BUG-020/059) : chaque moniteur
 * n'est armé que si l'île est activée ET qu'au moins un de ses
 * événements est activé. Avant, les six moniteurs démarraient tous
 * écran allumé, événements désactivés compris (récepteurs,
 * observateurs, sondages pour des cartes qui ne pouvaient pas
 * paraître). L'armement suit les réglages en direct : activer un
 * événement démarre son moniteur, le désactiver l'arrête.
 *
 * Batterie (chemins chauds) : île masquée par le contexte
 * (exemption Off), seuls les sondages sont coupés — transfert par
 * débit arrêté, point d'accès en pause (état hotspotOn préservé).
 * Les récepteurs ponctuels restent armés : ils ne coûtent qu'à
 * l'événement et l'état reste juste à la réapparition, où les
 * sondages repartent immédiatement.
 */
internal class OverlayEventMonitors(
    private val context: Context,
    private val scope: CoroutineScope,
    private val repository: INotificationRepository,
    private val settings: () -> SmartIslandSettings,
    private val settingsFlow: StateFlow<SmartIslandSettings>,
    private val shadeOpen: StateFlow<Boolean>,
    private val islandVisibleFlow: Flow<Boolean>,
    private val islandVisibleNow: () -> Boolean,
    private val isVolumeCardExpanded: () -> Boolean = { false }
) {
    private var connectivity: ConnectivityEventMonitor? = null
    private var wiredDevice: WiredDeviceEventMonitor? = null
    private var deviceState: DeviceStateEventMonitor? = null
    private var hotspot: HotspotStateMonitor? = null
    private var transferSpeed: TransferSpeedMonitor? = null
    private var volume: VolumeEventMonitor? = null
    private var armJob: Job? = null
    @Volatile private var stopped = false
    @Volatile private var islandVisible = true

    fun start() {
        stopped = false
        reconcile(settings(), islandVisibleNow())
        armJob?.cancel()
        armJob = scope.launch {
            runSuspendCatchingLogged(TAG, "Monitor arming collector failed") {
                combine(
                    settingsFlow.map { s -> armedSet(s) },
                    islandVisibleFlow.distinctUntilChanged()
                ) { armed, visible -> armed to visible }
                    .distinctUntilChanged()
                    .collect { (_, visible) ->
                        if (!stopped) reconcile(settings(), visible)
                    }
            }
        }
    }

    /** Quels moniteurs doivent vivre pour ces réglages. */
    private fun armedSet(s: SmartIslandSettings): List<Boolean> {
        if (!s.enabled) return List(6) { false }
        fun any(vararg events: IslandEvent) = events.any { s.isEventEnabled(it.id) }
        return listOf(
            any(IslandEvent.WIFI, IslandEvent.WIFI_DISCONNECTED,
                IslandEvent.VPN, IslandEvent.VPN_DISCONNECTED),
            any(IslandEvent.HOTSPOT),
            any(IslandEvent.USB_CONNECTED, IslandEvent.USB_DISCONNECTED,
                IslandEvent.HEADPHONES_CONNECTED, IslandEvent.HEADPHONES_DISCONNECTED),
            any(IslandEvent.AIRPLANE_MODE, IslandEvent.RING, IslandEvent.VIBRATE,
                IslandEvent.SILENT, IslandEvent.DND, IslandEvent.MODE),
            any(IslandEvent.VOLUME),
            s.detectTransfersBySpeed &&
                any(IslandEvent.DOWNLOAD, IslandEvent.UPLOAD)
        )
    }

    private fun reconcile(s: SmartIslandSettings, visible: Boolean) {
        islandVisible = visible
        val armed = armedSet(s)
        if (armed[0] && connectivity == null) {
            BatteryDiagnostics.onMonitorWakeup()
            connectivity = ConnectivityEventMonitor(
                context = context, scope = scope, repository = repository,
                settingsProvider = settings, shadeOpen = shadeOpen
            ).also { it.start() }
        } else if (!armed[0]) {
            connectivity?.stop(); connectivity = null
        }
        if (armed[1]) {
            if (hotspot == null) {
                BatteryDiagnostics.onMonitorWakeup()
                hotspot = HotspotStateMonitor(
                    context = context, scope = scope, repository = repository,
                    settingsProvider = settings
                ).also { it.start() }
            }
            // Masquée : pause qui préserve hotspotOn ; visible :
            // reprise immédiate avec revérification de l'état.
            if (visible) hotspot?.resume() else hotspot?.pause()
        } else {
            hotspot?.stop(); hotspot = null
        }
        if (armed[2] && wiredDevice == null) {
            BatteryDiagnostics.onMonitorWakeup()
            wiredDevice = WiredDeviceEventMonitor(
                context = context, scope = scope, repository = repository,
                settingsProvider = settings
            ).also { it.start() }
        } else if (!armed[2]) {
            wiredDevice?.stop(); wiredDevice = null
        }
        if (armed[3] && deviceState == null) {
            BatteryDiagnostics.onMonitorWakeup()
            deviceState = DeviceStateEventMonitor(
                context = context, scope = scope, repository = repository,
                settingsProvider = settings, shadeOpen = shadeOpen
            ).also { it.start() }
        } else if (!armed[3]) {
            deviceState?.stop(); deviceState = null
        }
        if (armed[4] && volume == null) {
            BatteryDiagnostics.onMonitorWakeup()
            volume = VolumeEventMonitor(
                context = context, scope = scope, repository = repository,
                settingsProvider = settings, shadeOpen = shadeOpen,
                isVolumeCardExpanded = isVolumeCardExpanded
            ).also { it.start() }
        } else if (!armed[4]) {
            volume?.stop(); volume = null
        }
        if (armed[5]) {
            if (transferSpeed == null) {
                BatteryDiagnostics.onMonitorWakeup()
                transferSpeed = TransferSpeedMonitor(
                    context = context, scope = scope, repository = repository,
                    enabled = {
                        val current = settings()
                        islandVisible && current.enabled &&
                            current.detectTransfersBySpeed &&
                            (current.isEventEnabled(IslandEvent.DOWNLOAD.id) ||
                                current.isEventEnabled(IslandEvent.UPLOAD.id))
                    }
                )
            }
            // Masquée : échantillonnage arrêté (carte estimée
            // retirée, elle serait périmée) ; visible : repart
            // immédiatement. Instance conservée entre les deux.
            if (visible) transferSpeed?.start() else transferSpeed?.stop()
        } else {
            transferSpeed?.stop(); transferSpeed = null
        }
    }

    fun onVolumeKeyPressed(keyCode: Int) {
        volume?.onVolumeKeyPressed(keyCode)
    }

    fun stop() {
        stopped = true
        armJob?.cancel()
        armJob = null
        connectivity?.stop(); connectivity = null
        wiredDevice?.stop(); wiredDevice = null
        deviceState?.stop(); deviceState = null
        hotspot?.stop(); hotspot = null
        transferSpeed?.stop(); transferSpeed = null
        volume?.stop(); volume = null
    }

    private companion object {
        const val TAG = "OverlayEventMonitors"
    }
}
