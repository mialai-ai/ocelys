// Attention : Code généré par IA
package dev.miai.orbittouch.data

import android.content.Context
import android.content.SharedPreferences
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.IslandBackgroundStyle
import dev.miai.orbittouch.model.IslandIdleWidget
import dev.miai.orbittouch.model.IslandLongPressAction
import dev.miai.orbittouch.model.IslandPreset
import dev.miai.orbittouch.model.IslandSettings
import dev.miai.orbittouch.model.ArcDockSettings
import dev.miai.orbittouch.model.Phase6Settings
import org.json.JSONObject
import dev.miai.orbittouch.model.FloatingItem
import dev.miai.orbittouch.model.FloatingItemType
import dev.miai.orbittouch.model.FloatingSettings
import dev.miai.orbittouch.model.GestureSettings
import dev.miai.orbittouch.model.ZoneSettings

/**
 * Stockage local des réglages (SharedPreferences, aucune dépendance).
 * Le service d'accessibilité écoute les changements pour appliquer
 * les réglages en direct, sans redémarrage.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadGestures(): GestureSettings {
        val defaults = GestureSettings()
        return defaults.copy(
            enabled = prefs.getBoolean(KEY_GESTURES_ENABLED, defaults.enabled),
            thicknessDp = prefs.getFloat(KEY_THICKNESS, defaults.thicknessDp),
            segmentLengthPercent = prefs.getFloat(KEY_SEGMENT_LENGTH, defaults.segmentLengthPercent),
            thresholdDp = prefs.getFloat(KEY_THRESHOLD, defaults.thresholdDp),
            longSwipeThresholdDp = prefs.getFloat(
                KEY_LONG_SWIPE_THRESHOLD, defaults.longSwipeThresholdDp,
            ),
            longPressMs = prefs.getFloat(KEY_LONG_PRESS_MS, defaults.longPressMs),
            swipeHoldMs = prefs.getFloat(KEY_SWIPE_HOLD_MS, defaults.swipeHoldMs),
            vibration = prefs.getBoolean(KEY_VIBRATION, defaults.vibration),
            visualFeedback = prefs.getBoolean(KEY_VISUAL_FEEDBACK, defaults.visualFeedback),
            activationAnimation = loadAnimation(
                KEY_GESTURES_ANIMATION,
                prefs.getBoolean(KEY_VISUAL_FEEDBACK, defaults.visualFeedback),
            ),
            showZones = prefs.getBoolean(KEY_SHOW_ZONES, defaults.showZones),
            edgeInsetDp = prefs.getFloat(KEY_EDGE_INSET, defaults.edgeInsetDp),
            offsetXDp = prefs.getFloat(KEY_OFFSET_X, defaults.offsetXDp),
            offsetYDp = prefs.getFloat(KEY_OFFSET_Y, defaults.offsetYDp),
            activeInApp = prefs.getBoolean(KEY_ACTIVE_IN_APP, defaults.activeInApp),
            zones = defaults.zones.map { zone -> loadZone(zone) },
        )
    }

    private fun loadZone(default: ZoneSettings): ZoneSettings = default.copy(
        enabled = prefs.getBoolean("zone_${default.key}_enabled", default.enabled),
        swipe = ActionChoice.decode(
            prefs.getString("zone_${default.key}_swipe", null) ?: default.swipe.encode(),
        ),
        swipeLong = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_long", null)),
        swipeHold = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_hold", null)),
        swipeLeft = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_left", null)),
        swipeRight = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_right", null)),
        swipeUp = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_up", null)),
        swipeDown = ActionChoice.decode(prefs.getString("zone_${default.key}_swipe_down", null)),
        tap = ActionChoice.decode(
            prefs.getString("zone_${default.key}_tap", null) ?: default.tap.encode(),
        ),
        longPress = ActionChoice.decode(
            prefs.getString("zone_${default.key}_long", null) ?: default.longPress.encode(),
        ),
    )

    fun saveGestures(settings: GestureSettings) {
        prefs.edit().apply {
            putBoolean(KEY_GESTURES_ENABLED, settings.enabled)
            putFloat(KEY_THICKNESS, settings.thicknessDp)
            putFloat(KEY_SEGMENT_LENGTH, settings.segmentLengthPercent)
            putFloat(KEY_THRESHOLD, settings.thresholdDp)
            putFloat(KEY_LONG_SWIPE_THRESHOLD, settings.longSwipeThresholdDp)
            putFloat(KEY_LONG_PRESS_MS, settings.longPressMs)
            putFloat(KEY_SWIPE_HOLD_MS, settings.swipeHoldMs)
            putBoolean(KEY_VIBRATION, settings.vibration)
            putBoolean(KEY_VISUAL_FEEDBACK, settings.visualFeedback)
            putString(KEY_GESTURES_ANIMATION, settings.activationAnimation.name)
            putBoolean(KEY_SHOW_ZONES, settings.showZones)
            putFloat(KEY_EDGE_INSET, settings.edgeInsetDp)
            putFloat(KEY_OFFSET_X, settings.offsetXDp)
            putFloat(KEY_OFFSET_Y, settings.offsetYDp)
            putBoolean(KEY_ACTIVE_IN_APP, settings.activeInApp)
            settings.zones.forEach { zone ->
                putBoolean("zone_${zone.key}_enabled", zone.enabled)
                putString("zone_${zone.key}_swipe", zone.swipe.encode())
                putString("zone_${zone.key}_swipe_long", zone.swipeLong.encode())
                putString("zone_${zone.key}_swipe_hold", zone.swipeHold.encode())
                putString("zone_${zone.key}_swipe_left", zone.swipeLeft.encode())
                putString("zone_${zone.key}_swipe_right", zone.swipeRight.encode())
                putString("zone_${zone.key}_swipe_up", zone.swipeUp.encode())
                putString("zone_${zone.key}_swipe_down", zone.swipeDown.encode())
                putString("zone_${zone.key}_tap", zone.tap.encode())
                putString("zone_${zone.key}_long", zone.longPress.encode())
            }
            apply()
        }
    }

    fun loadFloating(): FloatingSettings {
        val defaults = FloatingSettings()
        val rawItems = prefs.getString(KEY_FLOATING_ITEMS, null)
        val items = if (rawItems == null) {
            defaults.items
        } else {
            rawItems.lines().mapNotNull { FloatingItem.decode(it) }
        }
        val loaded = defaults.copy(
            enabled = prefs.getBoolean(KEY_FLOATING_ENABLED, defaults.enabled),
            activeInApp = prefs.getBoolean(KEY_FLOATING_ACTIVE_IN_APP, defaults.activeInApp),
            longPressMs = prefs.getFloat(KEY_FLOATING_LONG_PRESS_MS, defaults.longPressMs),
            longSwipeThresholdDp = prefs.getFloat(
                KEY_FLOATING_LONG_SWIPE_THRESHOLD, defaults.longSwipeThresholdDp,
            ),
            swipeHoldMs = prefs.getFloat(KEY_FLOATING_SWIPE_HOLD_MS, defaults.swipeHoldMs),
            visualFeedback = prefs.getBoolean(
                KEY_FLOATING_VISUAL_FEEDBACK, defaults.visualFeedback,
            ),
            activationAnimation = loadAnimation(
                KEY_FLOATING_ANIMATION,
                prefs.getBoolean(KEY_FLOATING_VISUAL_FEEDBACK, defaults.visualFeedback),
            ),
            items = items,
        )
        // Migration 0.8.0 : l'arc et le dock, autrefois section séparée,
        // deviennent des éléments de la liste des boutons, sans perte.
        if (!prefs.getBoolean(KEY_ARC_DOCK_MIGRATED, false)) {
            val legacyRaw = prefs.getString(KEY_ARC_DOCK, null)
            if (legacyRaw != null) {
                val legacy = loadArcDock()
                var migratedItems = loaded.items
                if (migratedItems.none { it.type == FloatingItemType.ARC }) {
                    migratedItems = migratedItems +
                        FloatingItem.arcItem("arc_migre", legacy.arc)
                }
                if (migratedItems.none { it.type == FloatingItemType.DOCK }) {
                    migratedItems = migratedItems +
                        FloatingItem.dockItem("dock_migre", legacy.dock)
                }
                val migrated = loaded.copy(
                    enabled = loaded.enabled || legacy.arc.enabled || legacy.dock.enabled,
                    items = migratedItems,
                )
                saveFloating(migrated)
                prefs.edit().putBoolean(KEY_ARC_DOCK_MIGRATED, true).apply()
                return migrated
            }
            prefs.edit().putBoolean(KEY_ARC_DOCK_MIGRATED, true).apply()
        }
        return loaded
    }

    fun saveFloating(settings: FloatingSettings) {
        prefs.edit().apply {
            putBoolean(KEY_FLOATING_ENABLED, settings.enabled)
            putBoolean(KEY_FLOATING_ACTIVE_IN_APP, settings.activeInApp)
            putFloat(KEY_FLOATING_LONG_PRESS_MS, settings.longPressMs)
            putFloat(KEY_FLOATING_LONG_SWIPE_THRESHOLD, settings.longSwipeThresholdDp)
            putFloat(KEY_FLOATING_SWIPE_HOLD_MS, settings.swipeHoldMs)
            putBoolean(KEY_FLOATING_VISUAL_FEEDBACK, settings.visualFeedback)
            putString(KEY_FLOATING_ANIMATION, settings.activationAnimation.name)
            putString(
                KEY_FLOATING_ITEMS,
                settings.items.joinToString("\n") { it.encode() },
            )
            apply()
        }
    }

    /** Position mise à jour après un déplacement au doigt sur l'overlay. */
    fun saveFloatingPosition(itemId: String, xPercent: Float, yPercent: Float) {
        val settings = loadFloating()
        val updated = settings.items.map { item ->
            if (item.id == itemId) {
                item.copy(positionXPercent = xPercent, positionYPercent = yPercent)
            } else {
                item
            }
        }
        saveFloating(settings.copy(items = updated))
    }

    /**
     * Animation d'activation. Migration : sans la clé 0.4.0, l'ancien
     * interrupteur « Retour visuel » décide (activé = halo, coupé = aucune).
     */
    private fun loadAnimation(key: String, legacyVisualFeedback: Boolean): ActivationAnimation {
        val raw = prefs.getString(key, null)
        if (raw != null) {
            return runCatching { ActivationAnimation.valueOf(raw) }
                .getOrDefault(ActivationAnimation.HALO)
        }
        return if (legacyVisualFeedback) {
            ActivationAnimation.HALO
        } else {
            ActivationAnimation.NONE
        }
    }

    fun loadIsland(): IslandSettings {
        val defaults = IslandSettings()
        return defaults.copy(
            enabled = prefs.getBoolean(KEY_ISLAND_ENABLED, defaults.enabled),
            activeInApp = prefs.getBoolean(KEY_ISLAND_ACTIVE_IN_APP, defaults.activeInApp),
            positionXPercent = prefs.getFloat(KEY_ISLAND_X, defaults.positionXPercent),
            offsetYDp = prefs.getFloat(KEY_ISLAND_OFFSET_Y, defaults.offsetYDp),
            sizePercent = prefs.getFloat(KEY_ISLAND_SIZE, defaults.sizePercent),
            opacityPercent = prefs.getFloat(KEY_ISLAND_OPACITY, defaults.opacityPercent),
            alignCamera = prefs.getBoolean(KEY_ISLAND_ALIGN_CAMERA, defaults.alignCamera),
            preset = runCatching {
                IslandPreset.valueOf(prefs.getString(KEY_ISLAND_PRESET, defaults.preset.name)!!)
            }.getOrDefault(defaults.preset),
            backgroundArgb = prefs.getLong(KEY_ISLAND_BG, defaults.backgroundArgb),
            textArgb = prefs.getLong(KEY_ISLAND_TEXT, defaults.textArgb),
            accentArgb = prefs.getLong(KEY_ISLAND_ACCENT, defaults.accentArgb),
            glowArgb = prefs.getLong(KEY_ISLAND_GLOW, defaults.glowArgb),
            backgroundStyle = runCatching {
                IslandBackgroundStyle.valueOf(
                    prefs.getString(KEY_ISLAND_BG_STYLE, defaults.backgroundStyle.name)!!,
                )
            }.getOrDefault(defaults.backgroundStyle),
            glowEnabled = prefs.getBoolean(KEY_ISLAND_GLOW_ENABLED, defaults.glowEnabled),
            idleWidget = runCatching {
                IslandIdleWidget.valueOf(
                    prefs.getString(KEY_ISLAND_IDLE_WIDGET, defaults.idleWidget.name)!!,
                )
            }.getOrDefault(defaults.idleWidget),
            useMaterialYou = prefs.getBoolean(KEY_ISLAND_MATERIAL_YOU, defaults.useMaterialYou),
            animationSpeedPercent = prefs.getFloat(
                KEY_ISLAND_ANIMATION_SPEED, defaults.animationSpeedPercent,
            ),
            longPressAction = runCatching {
                IslandLongPressAction.valueOf(
                    prefs.getString(KEY_ISLAND_LONG_PRESS, defaults.longPressAction.name)!!,
                )
            }.getOrDefault(defaults.longPressAction),
            separateLandscape = prefs.getBoolean(
                KEY_ISLAND_SEPARATE_LANDSCAPE, defaults.separateLandscape,
            ),
            landscapePositionXPercent = prefs.getFloat(
                KEY_ISLAND_LANDSCAPE_X, defaults.landscapePositionXPercent,
            ),
            landscapeOffsetYDp = prefs.getFloat(
                KEY_ISLAND_LANDSCAPE_Y, defaults.landscapeOffsetYDp,
            ),
            landscapeSizePercent = prefs.getFloat(
                KEY_ISLAND_LANDSCAPE_SIZE, defaults.landscapeSizePercent,
            ),
            idleShowClock = prefs.getBoolean(KEY_ISLAND_IDLE_CLOCK, defaults.idleShowClock),
            idleShowBattery = prefs.getBoolean(KEY_ISLAND_IDLE_BATTERY, defaults.idleShowBattery),
            batteryModule = prefs.getBoolean(KEY_ISLAND_BATTERY, defaults.batteryModule),
            torchModule = prefs.getBoolean(KEY_ISLAND_TORCH, defaults.torchModule),
            timerModule = prefs.getBoolean(KEY_ISLAND_TIMER, defaults.timerModule),
            mediaModule = prefs.getBoolean(KEY_ISLAND_MEDIA, defaults.mediaModule),
            notificationsModule = prefs.getBoolean(
                KEY_ISLAND_NOTIFICATIONS, defaults.notificationsModule,
            ),
            networkSpeedModule = prefs.getBoolean(
                KEY_ISLAND_NETWORK, defaults.networkSpeedModule,
            ),
            systemEventsModule = prefs.getBoolean(
                KEY_ISLAND_SYSTEM_EVENTS, defaults.systemEventsModule,
            ),
            systemEventAirplane = prefs.getBoolean("island_event_airplane", defaults.systemEventAirplane),
            systemEventWifi = prefs.getBoolean("island_event_wifi", defaults.systemEventWifi),
            systemEventMobileData = prefs.getBoolean("island_event_mobile", defaults.systemEventMobileData),
            systemEventBluetooth = prefs.getBoolean("island_event_bluetooth", defaults.systemEventBluetooth),
            systemEventAudio = prefs.getBoolean("island_event_audio", defaults.systemEventAudio),
            systemEventBattery = prefs.getBoolean("island_event_battery", defaults.systemEventBattery),
            systemEventRotation = prefs.getBoolean("island_event_rotation", defaults.systemEventRotation),
            notificationPackages = prefs.getString(KEY_ISLAND_NOTIF_PACKAGES, "")
                ?.split(",")?.filter { it.isNotBlank() }?.toSet() ?: emptySet(),
            timerDurationMinutes = prefs.getFloat(
                KEY_ISLAND_TIMER_MINUTES, defaults.timerDurationMinutes,
            ),
            timerRunning = prefs.getBoolean(KEY_ISLAND_TIMER_RUNNING, defaults.timerRunning),
            timerEndEpochMs = prefs.getLong(KEY_ISLAND_TIMER_END, defaults.timerEndEpochMs),
            timerRemainingMs = prefs.getLong(
                KEY_ISLAND_TIMER_REMAINING, defaults.timerRemainingMs,
            ),
        ).withCloneJson(
            prefs.getString("island_clone_json", null)?.let {
                runCatching { org.json.JSONObject(it) }.getOrNull()
            },
        ).withAuraJson(
            prefs.getString("island_aura_json", null)?.let {
                runCatching { org.json.JSONObject(it) }.getOrNull()
            },
        )
    }

    fun saveIsland(settings: IslandSettings) {
        prefs.edit().apply {
            putBoolean(KEY_ISLAND_ENABLED, settings.enabled)
            putBoolean(KEY_ISLAND_ACTIVE_IN_APP, settings.activeInApp)
            putFloat(KEY_ISLAND_X, settings.positionXPercent)
            putFloat(KEY_ISLAND_OFFSET_Y, settings.offsetYDp)
            putFloat(KEY_ISLAND_SIZE, settings.sizePercent)
            putFloat(KEY_ISLAND_OPACITY, settings.opacityPercent)
            putBoolean(KEY_ISLAND_ALIGN_CAMERA, settings.alignCamera)
            putString(KEY_ISLAND_PRESET, settings.preset.name)
            putLong(KEY_ISLAND_BG, settings.backgroundArgb)
            putLong(KEY_ISLAND_TEXT, settings.textArgb)
            putLong(KEY_ISLAND_ACCENT, settings.accentArgb)
            putLong(KEY_ISLAND_GLOW, settings.glowArgb)
            putString(KEY_ISLAND_BG_STYLE, settings.backgroundStyle.name)
            putBoolean(KEY_ISLAND_GLOW_ENABLED, settings.glowEnabled)
            putString(KEY_ISLAND_IDLE_WIDGET, settings.idleWidget.name)
            putBoolean(KEY_ISLAND_MATERIAL_YOU, settings.useMaterialYou)
            putFloat(KEY_ISLAND_ANIMATION_SPEED, settings.animationSpeedPercent)
            putString(KEY_ISLAND_LONG_PRESS, settings.longPressAction.name)
            putBoolean(KEY_ISLAND_SEPARATE_LANDSCAPE, settings.separateLandscape)
            putFloat(KEY_ISLAND_LANDSCAPE_X, settings.landscapePositionXPercent)
            putFloat(KEY_ISLAND_LANDSCAPE_Y, settings.landscapeOffsetYDp)
            putFloat(KEY_ISLAND_LANDSCAPE_SIZE, settings.landscapeSizePercent)
            putBoolean(KEY_ISLAND_IDLE_CLOCK, settings.idleShowClock)
            putBoolean(KEY_ISLAND_IDLE_BATTERY, settings.idleShowBattery)
            putBoolean(KEY_ISLAND_BATTERY, settings.batteryModule)
            putBoolean(KEY_ISLAND_TORCH, settings.torchModule)
            putBoolean(KEY_ISLAND_TIMER, settings.timerModule)
            putBoolean(KEY_ISLAND_MEDIA, settings.mediaModule)
            putBoolean(KEY_ISLAND_NOTIFICATIONS, settings.notificationsModule)
            putBoolean(KEY_ISLAND_NETWORK, settings.networkSpeedModule)
            putBoolean(KEY_ISLAND_SYSTEM_EVENTS, settings.systemEventsModule)
            putBoolean("island_event_airplane", settings.systemEventAirplane)
            putBoolean("island_event_wifi", settings.systemEventWifi)
            putBoolean("island_event_mobile", settings.systemEventMobileData)
            putBoolean("island_event_bluetooth", settings.systemEventBluetooth)
            putBoolean("island_event_audio", settings.systemEventAudio)
            putBoolean("island_event_battery", settings.systemEventBattery)
            putBoolean("island_event_rotation", settings.systemEventRotation)
            putString(
                KEY_ISLAND_NOTIF_PACKAGES,
                settings.notificationPackages.sorted().joinToString(","),
            )
            putFloat(KEY_ISLAND_TIMER_MINUTES, settings.timerDurationMinutes)
            putBoolean(KEY_ISLAND_TIMER_RUNNING, settings.timerRunning)
            putLong(KEY_ISLAND_TIMER_END, settings.timerEndEpochMs)
            putLong(KEY_ISLAND_TIMER_REMAINING, settings.timerRemainingMs)
            putString("island_clone_json", settings.cloneJson().toString())
            putString("island_aura_json", settings.auraJson().toString())
            apply()
        }
    }

    fun loadPhase6(): Phase6Settings {
        val raw = prefs.getString(KEY_PHASE6, null) ?: return Phase6Settings()
        return runCatching { Phase6Settings.fromJson(JSONObject(raw)) }
            .getOrDefault(Phase6Settings())
    }

    fun savePhase6(settings: Phase6Settings) {
        prefs.edit().putString(KEY_PHASE6, settings.toJson().toString()).apply()
    }

    fun loadArcDock(): ArcDockSettings {
        val raw = prefs.getString(KEY_ARC_DOCK, null) ?: return ArcDockSettings()
        return runCatching { ArcDockSettings.fromJson(JSONObject(raw)) }
            .getOrDefault(ArcDockSettings())
    }

    fun saveArcDock(settings: ArcDockSettings) {
        prefs.edit().putString(KEY_ARC_DOCK, settings.toJson().toString()).apply()
    }

    fun loadAccentColor(defaultArgb: Long): Long = prefs.getLong(KEY_ACCENT, defaultArgb)

    fun saveAccentColor(argb: Long) {
        prefs.edit().putLong(KEY_ACCENT, argb).apply()
    }

    fun loadUseMaterialYou(): Boolean = prefs.getBoolean(KEY_MATERIAL_YOU, false)

    fun saveUseMaterialYou(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MATERIAL_YOU, enabled).apply()
    }

    fun loadCornerRadius(default: Float): Float = prefs.getFloat(KEY_CORNER_RADIUS, default)

    fun saveCornerRadius(radius: Float) {
        prefs.edit().putFloat(KEY_CORNER_RADIUS, radius).apply()
    }

    fun loadFeatureEnabled(name: String, default: Boolean): Boolean =
        prefs.getBoolean("feature_$name", default)

    fun saveFeatureEnabled(name: String, enabled: Boolean) {
        prefs.edit().putBoolean("feature_$name", enabled).apply()
    }

    fun addListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun removeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        private const val PREFS_NAME = "orbit_touch_settings"
        private const val KEY_GESTURES_ENABLED = "gestures_enabled"
        private const val KEY_THICKNESS = "gestures_thickness_dp"
        private const val KEY_SEGMENT_LENGTH = "gestures_segment_length_percent"
        private const val KEY_THRESHOLD = "gestures_threshold_dp"
        private const val KEY_LONG_SWIPE_THRESHOLD = "gestures_long_swipe_threshold_dp"
        private const val KEY_LONG_PRESS_MS = "gestures_long_press_ms"
        private const val KEY_SWIPE_HOLD_MS = "gestures_swipe_hold_ms"
        private const val KEY_VIBRATION = "gestures_vibration"
        private const val KEY_VISUAL_FEEDBACK = "gestures_visual_feedback"
        private const val KEY_SHOW_ZONES = "gestures_show_zones"
        private const val KEY_EDGE_INSET = "gestures_edge_inset_dp"
        private const val KEY_OFFSET_X = "gestures_offset_x_dp"
        private const val KEY_OFFSET_Y = "gestures_offset_y_dp"
        private const val KEY_ACTIVE_IN_APP = "gestures_active_in_app"
        private const val KEY_FLOATING_ENABLED = "floating_enabled"
        private const val KEY_FLOATING_ACTIVE_IN_APP = "floating_active_in_app"
        private const val KEY_FLOATING_ITEMS = "floating_items_v1"
        private const val KEY_ARC_DOCK_MIGRATED = "arc_dock_migrated_to_buttons_v1"
        private const val KEY_FLOATING_LONG_PRESS_MS = "floating_long_press_ms"
        private const val KEY_FLOATING_LONG_SWIPE_THRESHOLD = "floating_long_swipe_threshold_dp"
        private const val KEY_FLOATING_SWIPE_HOLD_MS = "floating_swipe_hold_ms"
        private const val KEY_FLOATING_VISUAL_FEEDBACK = "floating_visual_feedback"
        private const val KEY_GESTURES_ANIMATION = "gestures_activation_animation"
        private const val KEY_FLOATING_ANIMATION = "floating_activation_animation"
        private const val KEY_ISLAND_ENABLED = "island_enabled"
        private const val KEY_ISLAND_ACTIVE_IN_APP = "island_active_in_app"
        private const val KEY_ISLAND_X = "island_position_x_percent"
        private const val KEY_ISLAND_OFFSET_Y = "island_offset_y_dp"
        private const val KEY_ISLAND_SIZE = "island_size_percent"
        private const val KEY_ISLAND_OPACITY = "island_opacity_percent"
        private const val KEY_ISLAND_ALIGN_CAMERA = "island_align_camera"
        private const val KEY_ISLAND_PRESET = "island_preset"
        private const val KEY_ISLAND_BG = "island_background_argb"
        private const val KEY_ISLAND_TEXT = "island_text_argb"
        private const val KEY_ISLAND_ACCENT = "island_accent_argb"
        private const val KEY_ISLAND_GLOW = "island_glow_argb"
        private const val KEY_ISLAND_BG_STYLE = "island_background_style"
        private const val KEY_ISLAND_GLOW_ENABLED = "island_glow_enabled"
        private const val KEY_ISLAND_IDLE_WIDGET = "island_idle_widget"
        private const val KEY_ISLAND_MATERIAL_YOU = "island_material_you"
        private const val KEY_ISLAND_ANIMATION_SPEED = "island_animation_speed_percent"
        private const val KEY_ISLAND_LONG_PRESS = "island_long_press_action"
        private const val KEY_ISLAND_SEPARATE_LANDSCAPE = "island_separate_landscape"
        private const val KEY_ISLAND_LANDSCAPE_X = "island_landscape_x_percent"
        private const val KEY_ISLAND_LANDSCAPE_Y = "island_landscape_offset_y_dp"
        private const val KEY_ISLAND_LANDSCAPE_SIZE = "island_landscape_size_percent"
        private const val KEY_ISLAND_BATTERY = "island_module_battery"
        private const val KEY_ISLAND_TORCH = "island_module_torch"
        private const val KEY_ISLAND_TIMER = "island_module_timer"
        private const val KEY_ISLAND_MEDIA = "island_module_media"
        private const val KEY_ISLAND_NOTIFICATIONS = "island_module_notifications"
        private const val KEY_ISLAND_NOTIF_PACKAGES = "island_notification_packages"
        private const val KEY_ISLAND_TIMER_MINUTES = "island_timer_minutes"
        private const val KEY_ISLAND_TIMER_RUNNING = "island_timer_running"
        private const val KEY_ISLAND_TIMER_END = "island_timer_end_epoch_ms"
        private const val KEY_ISLAND_TIMER_REMAINING = "island_timer_remaining_ms"
        private const val KEY_ISLAND_IDLE_CLOCK = "island_idle_show_clock"
        private const val KEY_ISLAND_IDLE_BATTERY = "island_idle_show_battery"
        private const val KEY_ISLAND_NETWORK = "island_module_network_speed"
        private const val KEY_ISLAND_SYSTEM_EVENTS = "island_module_system_events"
        private const val KEY_PHASE6 = "phase6_settings_json"
        private const val KEY_ARC_DOCK = "arc_dock_settings_json"
        private const val KEY_ACCENT = "appearance_accent_argb"
        private const val KEY_MATERIAL_YOU = "appearance_material_you"
        private const val KEY_CORNER_RADIUS = "appearance_corner_radius"
    }
}
