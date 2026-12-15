// Attention : Code généré par IA
package dev.miai.orbittouch.data

import android.content.Context
import android.content.SharedPreferences
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.IslandSettings
import dev.miai.orbittouch.model.FloatingItem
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
        return defaults.copy(
            enabled = prefs.getBoolean(KEY_FLOATING_ENABLED, defaults.enabled),
            activeInApp = prefs.getBoolean(KEY_FLOATING_ACTIVE_IN_APP, defaults.activeInApp),
            longPressMs = prefs.getFloat(KEY_FLOATING_LONG_PRESS_MS, defaults.longPressMs),
            longSwipeThresholdDp = prefs.getFloat(
                KEY_FLOATING_LONG_SWIPE_THRESHOLD, defaults.longSwipeThresholdDp,
            ),
            visualFeedback = prefs.getBoolean(
                KEY_FLOATING_VISUAL_FEEDBACK, defaults.visualFeedback,
            ),
            activationAnimation = loadAnimation(
                KEY_FLOATING_ANIMATION,
                prefs.getBoolean(KEY_FLOATING_VISUAL_FEEDBACK, defaults.visualFeedback),
            ),
            items = items,
        )
    }

    fun saveFloating(settings: FloatingSettings) {
        prefs.edit().apply {
            putBoolean(KEY_FLOATING_ENABLED, settings.enabled)
            putBoolean(KEY_FLOATING_ACTIVE_IN_APP, settings.activeInApp)
            putFloat(KEY_FLOATING_LONG_PRESS_MS, settings.longPressMs)
            putFloat(KEY_FLOATING_LONG_SWIPE_THRESHOLD, settings.longSwipeThresholdDp)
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
            batteryModule = prefs.getBoolean(KEY_ISLAND_BATTERY, defaults.batteryModule),
            torchModule = prefs.getBoolean(KEY_ISLAND_TORCH, defaults.torchModule),
            timerModule = prefs.getBoolean(KEY_ISLAND_TIMER, defaults.timerModule),
            mediaModule = prefs.getBoolean(KEY_ISLAND_MEDIA, defaults.mediaModule),
            notificationsModule = prefs.getBoolean(
                KEY_ISLAND_NOTIFICATIONS, defaults.notificationsModule,
            ),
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
            putBoolean(KEY_ISLAND_BATTERY, settings.batteryModule)
            putBoolean(KEY_ISLAND_TORCH, settings.torchModule)
            putBoolean(KEY_ISLAND_TIMER, settings.timerModule)
            putBoolean(KEY_ISLAND_MEDIA, settings.mediaModule)
            putBoolean(KEY_ISLAND_NOTIFICATIONS, settings.notificationsModule)
            putString(
                KEY_ISLAND_NOTIF_PACKAGES,
                settings.notificationPackages.sorted().joinToString(","),
            )
            putFloat(KEY_ISLAND_TIMER_MINUTES, settings.timerDurationMinutes)
            putBoolean(KEY_ISLAND_TIMER_RUNNING, settings.timerRunning)
            putLong(KEY_ISLAND_TIMER_END, settings.timerEndEpochMs)
            putLong(KEY_ISLAND_TIMER_REMAINING, settings.timerRemainingMs)
            apply()
        }
    }

    fun loadAccentColor(defaultArgb: Long): Long = prefs.getLong(KEY_ACCENT, defaultArgb)

    fun saveAccentColor(argb: Long) {
        prefs.edit().putLong(KEY_ACCENT, argb).apply()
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
        private const val KEY_FLOATING_LONG_PRESS_MS = "floating_long_press_ms"
        private const val KEY_FLOATING_LONG_SWIPE_THRESHOLD = "floating_long_swipe_threshold_dp"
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
        private const val KEY_ACCENT = "appearance_accent_argb"
        private const val KEY_CORNER_RADIUS = "appearance_corner_radius"
    }
}
