/*
 * Orbit Touch — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import com.agupta07505.smartisland.model.EdgeGestureSettings
import com.agupta07505.smartisland.model.IslandEvent
import org.json.JSONObject
import kotlin.math.ceil

/**
 * Importeur de migration des sauvegardes Orbit Touch 0.9.0 (schéma 1).
 *
 * Détection de format : une sauvegarde Orbit 0.9.0 porte `"app":
 * "orbit-touch"` (ou, pour les très anciennes, les sections
 * appearance/gestures/floating/island sans section `settings`). Tout le
 * reste suit le chemin Smart Island d'origine inchangé
 * ([SmartIslandSettings.fromJson]) : la reprise d'une sauvegarde Smart
 * Island d'origine, déjà testée, n'est pas touchée.
 *
 * Fusion, pas remplacement : seuls les champs présents dans le fichier et
 * ayant un équivalent dans la refonte sont appliqués par-dessus les
 * réglages actuels, gestes de bord inclus (repris tels quels, actions
 * non encore réintégrées remplacées par « Aucune » et signalées). Le
 * reste (boutons/barres, arc/dock, zones libres, widgets, macros,
 * profils, extras Aura sans équivalent) est ignoré proprement et listé
 * dans le résumé. Lecture tolérante : champs manquants/inconnus ignorés, valeurs
 * bornées, aucun crash sur un fichier partiel. Manuel uniquement.
 */
object OrbitBackupMigration {

    const val ORBIT_APP_ID = "orbit-touch"
    const val SUPPORTED_SCHEMA = 1

    /** Catégories du résumé, mappées vers des chaînes EN/FR dans l'UI. */
    enum class Category {
        APPEARANCE, ISLAND, COLORS, IDLE, MODULES, EVENTS, INTERACTIONS,
        LANDSCAPE, LOCK, EXCLUDED_APPS, HISTORY,
        EDGE_GESTURES, FLOATING, ARC_DOCK, PHASE6, AURA,
        NOTIF_ALLOWLIST, MISC
    }

    sealed interface Result {
        /** Pas une sauvegarde Orbit 0.9.0 : suivre le chemin Smart Island. */
        data object NotOrbit : Result

        /** Schéma plus récent que celui compris ici : refus propre. */
        data class TooNew(val schema: Int) : Result

        data class Migrated(
            val settings: SmartIslandSettings,
            val appVersion: String?,
            val applied: List<Category>,
            val ignored: List<Category>,
            /** Gestes de bord repris de la sauvegarde, null si absents. */
            val gestures: EdgeGestureSettings? = null
        ) : Result
    }

    fun isOrbitBackup(json: String): Boolean = parseRoot(json)?.let { isOrbitRoot(it) } == true

    private fun parseRoot(json: String): JSONObject? =
        runCatching { JSONObject(json) }.getOrNull()

    private fun isOrbitRoot(root: JSONObject): Boolean {
        if (root.optString("app", "") == ORBIT_APP_ID) return true
        // Très anciennes sauvegardes sans marqueur : sections Orbit et pas
        // de section `settings` (format Smart Island).
        if (root.has("settings")) return false
        return root.has("island") &&
            (root.has("gestures") || root.has("floating") || root.has("appearance"))
    }

    fun migrate(json: String, current: SmartIslandSettings): Result {
        val root = parseRoot(json) ?: return Result.NotOrbit
        if (!isOrbitRoot(root)) return Result.NotOrbit

        val schema = if (root.has("schemaVersion")) root.optInt("schemaVersion", -1) else 1
        if (schema > SUPPORTED_SCHEMA) return Result.TooNew(schema)
        if (schema < 1) return Result.NotOrbit

        val applied = linkedSetOf<Category>()
        val ignored = linkedSetOf<Category>()
        var s = current
        val disabled = current.disabledEvents.toMutableSet()

        fun setEvent(id: String, enabled: Boolean) {
            if (enabled) disabled.remove(id) else disabled.add(id)
        }

        // ---- Apparence -------------------------------------------------
        val appearance = root.optJSONObject("appearance")
        if (appearance != null) {
            var touched = false
            appearance.colorOrNull("accentArgb")?.let {
                s = s.copy(accentColor = it); touched = true
            }
            appearance.boolOrNull("useMaterialYou")?.let {
                s = s.copy(materialYou = it); touched = true
            }
            if (appearance.has("cornerRadius")) ignored += Category.MISC
            if (touched) applied += Category.APPEARANCE
        }

        // ---- Île --------------------------------------------------------
        val island = root.optJSONObject("island")
        if (island != null) {
            var islandTouched = false
            island.boolOrNull("enabled")?.let { s = s.copy(enabled = it); islandTouched = true }
            island.floatOrNull("sizePercent")?.let { percent ->
                val scale = (percent.coerceIn(70f, 140f)) / 100f
                s = s.copy(
                    width = (112f * scale).coerceIn(
                        SmartIslandSettings.MIN_WIDTH, SmartIslandSettings.MAX_WIDTH
                    ),
                    height = (34f * scale).coerceIn(
                        SmartIslandSettings.MIN_HEIGHT, SmartIslandSettings.MAX_HEIGHT
                    )
                )
                islandTouched = true
            }
            island.floatOrNull("offsetYDp")?.let {
                s = s.copy(
                    yOffset = it.coerceIn(
                        SmartIslandSettings.MIN_Y_OFFSET, SmartIslandSettings.MAX_Y_OFFSET
                    )
                )
                islandTouched = true
            }
            // Position horizontale en % de l'espace libre (50 = centre) :
            // conversion approximative en décalage dp depuis le centre.
            island.floatOrNull("positionXPercent")?.let { percent ->
                if (island.boolOrNull("alignCamera") != true) {
                    s = s.copy(
                        xOffset = ((percent.coerceIn(0f, 100f) - 50f) * 3f).coerceIn(
                            SmartIslandSettings.MIN_X_OFFSET, SmartIslandSettings.MAX_X_OFFSET
                        )
                    )
                } else {
                    s = s.copy(xOffset = 0f, cameraCutoutStyle = SmartIslandSettings.CUTOUT_STYLE_AUTO)
                }
                islandTouched = true
            }
            island.floatOrNull("opacityPercent")?.let {
                s = s.copy(
                    opacity = (it.coerceIn(30f, 100f) / 100f).coerceIn(
                        SmartIslandSettings.MIN_OPACITY, SmartIslandSettings.MAX_OPACITY
                    )
                )
                islandTouched = true
            }
            when (island.optString("preset", "")) {
                "CORNER" -> { s = s.copy(circlePosition = SmartIslandSettings.CIRCLE_POSITION_LEFT); islandTouched = true }
                "COMPACT" -> {
                    if (!island.has("sizePercent")) {
                        s = s.copy(width = 96f, height = 30f); islandTouched = true
                    }
                }
                "WIDE" -> {
                    if (!island.has("sizePercent")) {
                        s = s.copy(width = 148f, height = 38f); islandTouched = true
                    }
                }
                // CAMERA / CUSTOM : la position ci-dessus suffit.
            }
            if (islandTouched) applied += Category.ISLAND

            // Couleurs / style de fond / vitesse d'animation
            var colorsTouched = false
            val background = island.colorOrNull("backgroundArgb")
            when (island.optString("backgroundStyle", "")) {
                "OLED_BLACK" -> {
                    // Noir OLED complet, sans dégradé : préservé tel quel.
                    s = s.copy(oledBlack = true, pillColor = 0xFF000000L, expandedGradientEnabled = false)
                    colorsTouched = true
                }
                "GRADIENT" -> {
                    s = s.copy(
                        oledBlack = false,
                        expandedGradientEnabled = true,
                        expandedGradientColor = island.colorOrNull("glowArgb")
                            ?: island.colorOrNull("accentArgb") ?: s.expandedGradientColor
                    )
                    background?.let { s = s.copy(pillColor = it) }
                    colorsTouched = true
                }
                "TINTED" -> {
                    s = s.copy(oledBlack = false)
                    background?.let { s = s.copy(pillColor = it) }
                    colorsTouched = true
                }
                else -> background?.let {
                    if (!s.oledBlack) s = s.copy(pillColor = it)
                    colorsTouched = true
                }
            }
            island.colorOrNull("accentArgb")?.let { s = s.copy(accentColor = it); colorsTouched = true }
            island.boolOrNull("useMaterialYou")?.let { s = s.copy(materialYou = it); colorsTouched = true }
            island.boolOrNull("glowEnabled")?.let {
                s = s.copy(enableShadow = it); colorsTouched = true
            }
            island.floatOrNull("animationSpeedPercent")?.let { percent ->
                val id = when {
                    percent >= 115f -> "snappy"
                    percent <= 85f -> "relaxed"
                    else -> "normal"
                }
                s = s.copy(animSpeedPortrait = id, animSpeedLandscape = id)
                colorsTouched = true
            }
            if (colorsTouched) applied += Category.COLORS
            if (island.has("textArgb") || island.has("glowArgb") ||
                island.has("longPressAction") || island.has("timerDurationMinutes")
            ) ignored += Category.MISC

            // Modules
            var modulesTouched = false
            island.boolOrNull("batteryModule")?.let {
                s = s.copy(enableBatteryMode = it); modulesTouched = true
            }
            island.boolOrNull("torchModule")?.let {
                setEvent(IslandEvent.FLASHLIGHT.id, it); modulesTouched = true
            }
            island.boolOrNull("timerModule")?.let {
                setEvent(IslandEvent.TIMER.id, it)
                setEvent(IslandEvent.TIMER_FINISHED.id, it)
                modulesTouched = true
            }
            island.boolOrNull("mediaModule")?.let {
                setEvent(IslandEvent.MUSIC.id, it); modulesTouched = true
            }
            island.boolOrNull("notificationsModule")?.let {
                s = s.copy(notificationsEnabled = it); modulesTouched = true
            }
            if (modulesTouched) applied += Category.MODULES

            // Événements système
            val systemEvents = island.boolOrNull("systemEventsModule")
            if (systemEvents != null) {
                fun category(key: String, vararg ids: String) {
                    val on = systemEvents && (island.boolOrNull(key) ?: true)
                    ids.forEach { setEvent(it, on) }
                }
                category("systemEventAirplane", IslandEvent.AIRPLANE_MODE.id)
                category("systemEventWifi", IslandEvent.WIFI.id, IslandEvent.WIFI_DISCONNECTED.id)
                category("systemEventBluetooth", IslandEvent.BLUETOOTH.id,
                    IslandEvent.HEADPHONES_CONNECTED.id, IslandEvent.HEADPHONES_DISCONNECTED.id)
                category("systemEventAudio", IslandEvent.RING.id,
                    IslandEvent.VIBRATE.id, IslandEvent.SILENT.id)
                category("systemEventBattery", IslandEvent.PLUGGED_IN.id,
                    IslandEvent.PLUGGED_OUT.id, IslandEvent.FULLY_CHARGED.id,
                    IslandEvent.LOW_BATTERY.id)
                // mobileData / rotation : pas d'événement équivalent.
                applied += Category.EVENTS
            }

            // Paysage distinct
            if (island.boolOrNull("separateLandscape") == true) {
                s = s.copy(showInLandscape = true)
                island.floatOrNull("landscapeSizePercent")?.let { percent ->
                    val scale = percent.coerceIn(60f, 140f) / 100f
                    s = s.copy(
                        landscapeWidth = (112f * scale).coerceIn(
                            SmartIslandSettings.MIN_WIDTH, SmartIslandSettings.MAX_WIDTH
                        ),
                        landscapeHeight = (34f * scale).coerceIn(
                            SmartIslandSettings.MIN_HEIGHT, SmartIslandSettings.MAX_HEIGHT
                        )
                    )
                }
                island.floatOrNull("landscapeOffsetYDp")?.let {
                    s = s.copy(landscapeYOffset = it.coerceIn(0f, SmartIslandSettings.MAX_LANDSCAPE_Y_OFFSET))
                }
                island.floatOrNull("landscapePositionXPercent")?.let { percent ->
                    s = s.copy(
                        landscapeXOffset = ((percent.coerceIn(0f, 100f) - 50f) * 3f)
                            .coerceIn(-SmartIslandSettings.MAX_LANDSCAPE_X_OFFSET,
                                SmartIslandSettings.MAX_LANDSCAPE_X_OFFSET)
                    )
                }
                applied += Category.LANDSCAPE
            }

            // Liste d'applications autorisées (notifications) : logique
            // inverse dans la refonte, non convertible sans la liste des
            // applications installées.
            val allowList = island.optJSONArray("notificationPackages")
            if (allowList != null && allowList.length() > 0) ignored += Category.NOTIF_ALLOWLIST

            // ---- Clone Smart Island (0.8.0) ----
            val clone = island.optJSONObject("clone")
            if (clone != null) {
                var interactions = false
                clone.floatOrNull("cornerRadiusDp")?.let {
                    s = s.copy(
                        cornerRadius = it.coerceIn(
                            SmartIslandSettings.MIN_CORNER_RADIUS,
                            SmartIslandSettings.MAX_CORNER_RADIUS
                        )
                    )
                    interactions = true
                }
                when (clone.optString("bubbleSide", "")) {
                    "LEFT" -> { s = s.copy(circlePosition = SmartIslandSettings.CIRCLE_POSITION_LEFT); interactions = true }
                    "RIGHT" -> { s = s.copy(circlePosition = SmartIslandSettings.CIRCLE_POSITION_RIGHT); interactions = true }
                }
                clone.boolOrNull("notchDocked")?.let {
                    s = s.copy(enableNotchMode = it); interactions = true
                }
                clone.floatOrNull("gestureSensitivityDp")?.let { dp ->
                    s = s.copy(
                        gestureSensitivity = when {
                            dp <= 20f -> "high"
                            dp >= 40f -> "low"
                            else -> "normal"
                        }
                    )
                    interactions = true
                }
                clone.floatOrNull("hapticStrength")?.let { strength ->
                    s = s.copy(
                        hapticStrength = when {
                            strength <= 0f -> "off"
                            strength < 35f -> "light"
                            strength > 75f -> "strong"
                            else -> "normal"
                        }
                    )
                    interactions = true
                }
                fun swipeAction(key: String): String? = when (clone.optString(key, "")) {
                    "NEXT" -> "NextEvent"
                    "PREVIOUS" -> "PreviousEvent"
                    "EXPAND" -> "Expand"
                    "DISMISS" -> "DismissCurrent"
                    "QUICK_LAUNCH", "NONE" -> "None"
                    else -> null
                }
                swipeAction("swipeLeftAction")?.let { s = s.copy(pillSwipeLeftAction = it); interactions = true }
                swipeAction("swipeRightAction")?.let { s = s.copy(pillSwipeRightAction = it); interactions = true }
                swipeAction("swipeUpAction")?.let { s = s.copy(pillSwipeUpAction = it); interactions = true }
                swipeAction("swipeDownAction")?.let { s = s.copy(pillSwipeDownAction = it); interactions = true }
                if (interactions) {
                    s = s.copy(enablePillSwipeActions = true)
                    applied += Category.INTERACTIONS
                }

                // Widgets au repos : ordre + épinglé + rotation
                val order = clone.optJSONArray("idleWidgetOrder")
                val mappedOrder = mutableListOf<String>()
                if (order != null) {
                    for (i in 0 until order.length()) {
                        idleWidgetId(order.optString(i, ""))?.let {
                            if (it !in mappedOrder) mappedOrder += it
                        }
                    }
                }
                val idleWidget = island.optString("idleWidget", "")
                val idleIds = when (idleWidget) {
                    "MINIMAL" -> emptyList()
                    "ROTATING" -> mappedOrder
                    "" -> mappedOrder
                    else -> listOfNotNull(idleWidgetId(idleWidget))
                }.toMutableList()
                if (island.boolOrNull("idleShowClock") == true && "clock" !in idleIds &&
                    idleWidget != "MINIMAL"
                ) idleIds.add(0, "clock")
                if (island.boolOrNull("idleShowBattery") == true && "battery" !in idleIds &&
                    idleWidget != "MINIMAL"
                ) idleIds += "battery"
                if (island.boolOrNull("networkSpeedModule") == true && "speed" !in idleIds) {
                    idleIds += "speed"
                }
                if (idleWidget.isNotEmpty() || mappedOrder.isNotEmpty() || idleIds.isNotEmpty()) {
                    s = s.copy(
                        idleWidgetsEnabled = idleIds.isNotEmpty(),
                        idleWidgetIds = idleIds.joinToString(",").ifEmpty { s.idleWidgetIds },
                        idleWidgetPinnedFirst = idleWidgetId(
                            clone.optString("idlePinnedWidget", "")
                        ) ?: s.idleWidgetPinnedFirst
                    )
                    clone.floatOrNull("idleRotateSeconds")?.let {
                        s = s.copy(idleWidgetCycleSeconds = it.toInt().coerceIn(3, 60))
                    }
                    clone.floatOrNull("networkThresholdKbps")?.let {
                        s = s.copy(netSpeedThresholdKbps = it.toInt().coerceAtLeast(0))
                    }
                    applied += Category.IDLE
                }

                // Écran verrouillé
                when (clone.optString("lockPreset", "")) {
                    "ALL" -> {
                        s = s.copy(showOnLockScreen = true, hideAllOnLockScreen = false,
                            hideOnLockScreenEvents = emptySet())
                        applied += Category.LOCK
                    }
                    "OFF" -> {
                        s = s.copy(showOnLockScreen = false, hideAllOnLockScreen = true)
                        applied += Category.LOCK
                    }
                    "MESSAGES" -> {
                        s = s.copy(
                            showOnLockScreen = true, hideAllOnLockScreen = false,
                            hideOnLockScreenEvents = IslandEvent.entries
                                .filter { it.canHideOnLockScreen && it != IslandEvent.NOTIFICATION }
                                .map { it.id }.toSet()
                        )
                        applied += Category.LOCK
                    }
                    "CALLS" -> {
                        s = s.copy(
                            showOnLockScreen = true, hideAllOnLockScreen = false,
                            hideOnLockScreenEvents = IslandEvent.entries
                                .filter { it.canHideOnLockScreen }
                                .map { it.id }.toSet()
                        )
                        applied += Category.LOCK
                    }
                }

                // Applications exclues de l'île
                val excluded = packageSet(clone.optJSONArray("excludedPackages"))
                if (excluded.isNotEmpty()) {
                    s = s.copy(islandExemptApps = s.islandExemptApps + excluded)
                    applied += Category.EXCLUDED_APPS
                }

                // Historique + délai anti-répétition
                var history = false
                clone.boolOrNull("historyEnabled")?.let {
                    s = s.copy(enableNotificationHistory = it); history = true
                }
                clone.floatOrNull("notificationCooldownSeconds")?.let { seconds ->
                    s = if (seconds > 0f) {
                        s.copy(
                            enableNotificationCooldown = true,
                            notificationCooldownDurationMinutes =
                                ceil(seconds / 60f).toInt().coerceAtLeast(1)
                        )
                    } else {
                        s.copy(enableNotificationCooldown = false)
                    }
                    history = true
                }
                if (history) applied += Category.HISTORY

                // Événements système du clone
                var cloneEvents = false
                fun cloneEvent(key: String, vararg ids: String) {
                    clone.boolOrNull(key)?.let { on ->
                        ids.forEach { setEvent(it, on) }; cloneEvents = true
                    }
                }
                cloneEvent("systemEventVpn", IslandEvent.VPN.id, IslandEvent.VPN_DISCONNECTED.id)
                cloneEvent("systemEventUsb", IslandEvent.USB_CONNECTED.id, IslandEvent.USB_DISCONNECTED.id)
                cloneEvent("systemEventHotspot", IslandEvent.HOTSPOT.id)
                cloneEvent("systemEventRecording", IslandEvent.SCREEN_RECORDING.id,
                    IslandEvent.AUDIO_RECORDING.id)
                cloneEvent("systemEventBatterySaver", IslandEvent.BATTERY_SAVER.id)
                if (cloneEvents) applied += Category.EVENTS
            } else if (island.has("idleWidget")) {
                // Ancienne sauvegarde sans section clone : widget au repos seul.
                val id = idleWidgetId(island.optString("idleWidget", ""))
                if (island.optString("idleWidget", "") == "MINIMAL") {
                    s = s.copy(idleWidgetsEnabled = false)
                    applied += Category.IDLE
                } else if (id != null) {
                    s = s.copy(idleWidgetsEnabled = true, idleWidgetIds = id)
                    applied += Category.IDLE
                }
            }

            // ---- Aura Island (0.9.0) ----
            val aura = island.optJSONObject("aura")
            if (aura != null) {
                var auraApplied = false
                aura.boolOrNull("hideFullscreen")?.let {
                    s = s.copy(hideInFullscreen = it); auraApplied = true
                }
                if (aura.boolOrNull("hideLocked") == true) {
                    s = s.copy(hideAllOnLockScreen = true)
                    applied += Category.LOCK
                    auraApplied = true
                }
                aura.boolOrNull("bluetoothBatteryModule")?.let {
                    s = s.copy(showBluetoothBattery = it); auraApplied = true
                }
                if (auraApplied) applied += Category.MODULES
                val auraIgnoredKeys = listOf(
                    "splitPill", "hideLandscape", "hideInGames", "accentByAppEnabled",
                    "audioOutputModule", "torchStrengthEnabled", "chargeRingEnabled",
                    "burnInEnabled"
                )
                if (auraIgnoredKeys.any { aura.boolOrNull(it) == true } ||
                    (aura.optJSONObject("accentByApp")?.length() ?: 0) > 0
                ) ignored += Category.AURA
            }
        }

        // ---- Gestes de bord : repris tels quels ------------------------
        var migratedGestures: EdgeGestureSettings? = null
        val gesturesJson = root.optJSONObject("gestures")
        if (gesturesJson != null) {
            val parsed = EdgeGestureSettings.fromJson(gesturesJson)
            if (parsed.zones.any { it.hasUnsupportedAction() }) {
                ignored += Category.MISC
            }
            migratedGestures = parsed.copy(
                zones = parsed.zones.map { it.withoutUnsupported() }
            )
            applied += Category.EDGE_GESTURES
        }

        // ---- Sections non encore réintégrées ---------------------------
        val floating = root.optJSONObject("floating")
        if (floating != null &&
            ((floating.optJSONArray("items")?.length() ?: 0) > 0 ||
                floating.boolOrNull("enabled") == true)
        ) ignored += Category.FLOATING
        if (root.has("arcDock")) ignored += Category.ARC_DOCK
        val phase6 = root.optJSONObject("phase6")
        if (phase6 != null) {
            val excluded = packageSet(phase6.optJSONArray("excludedPackages"))
            if (excluded.isNotEmpty()) {
                s = s.copy(islandExemptApps = s.islandExemptApps + excluded)
                applied += Category.EXCLUDED_APPS
            }
            ignored += Category.PHASE6
        }

        s = s.copy(disabledEvents = disabled)
        return Result.Migrated(
            settings = s,
            appVersion = root.optString("appVersion", "").ifBlank { null },
            applied = applied.toList(),
            ignored = ignored.toList(),
            gestures = migratedGestures
        )
    }

    private fun idleWidgetId(orbitName: String): String? = when (orbitName) {
        "CLOCK" -> "clock"
        "BATTERY" -> "battery"
        "DATE" -> "date"
        "NEXT_ALARM" -> "alarm"
        "NETWORK" -> "speed"
        "UNREAD" -> "notifications"
        "DO_NOT_DISTURB" -> "modes"
        else -> null
    }

    private fun packageSet(array: org.json.JSONArray?): Set<String> {
        if (array == null) return emptySet()
        val out = linkedSetOf<String>()
        for (i in 0 until minOf(array.length(), 2000)) {
            val value = array.optString(i, "")
            if (value.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) out += value
        }
        return out
    }

    private fun JSONObject.boolOrNull(key: String): Boolean? =
        opt(key) as? Boolean

    private fun JSONObject.floatOrNull(key: String): Float? {
        val value = when (val raw = opt(key)) {
            is Number -> raw.toFloat()
            is String -> raw.toFloatOrNull()
            else -> null
        }
        return value?.takeIf { it.isFinite() }
    }

    /** Couleur ARGB ; 0 = valeur par défaut Orbit 0.9.0, donc ignorée. */
    private fun JSONObject.colorOrNull(key: String): Long? {
        val raw = opt(key) ?: return null
        val value = when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull()
            else -> null
        } ?: return null
        if (value == 0L) return null
        val argb = value and 0xFFFFFFFFL
        return if (argb and 0xFF000000L == 0L) argb or 0xFF000000L else argb
    }
}
