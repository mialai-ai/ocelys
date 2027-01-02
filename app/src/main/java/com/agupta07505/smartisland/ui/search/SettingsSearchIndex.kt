/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.search

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.ui.graphics.vector.ImageVector
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.NoCutoutPrompt
import com.agupta07505.smartisland.model.IslandEvent
import com.agupta07505.smartisland.ui.FeatureDetailSection
import com.agupta07505.smartisland.ui.StudioTab
import com.agupta07505.smartisland.ui.sections.eventSearchKey
import com.agupta07505.smartisland.ui.sections.iconFor

internal sealed interface SearchTarget {
    data class Tab(val tab: StudioTab, val landscape: Boolean? = null) : SearchTarget

    data class Detail(val section: FeatureDetailSection) : SearchTarget
}

internal data class SettingsSearchEntry(
    val item: SearchableSetting,
    val target: SearchTarget,
    val rowKey: String?,
    val icon: ImageVector
)

private class SearchIndexBuilder(val str: (Int) -> String) {
    val home = str(R.string.tab_studio)
    val layout = str(R.string.tab_position)
    val settingsTab = str(R.string.tab_settings)

    val notifScreen = str(R.string.card_notifications_privacy_title)
    val timingScreen = str(R.string.card_timing_title)
    val idleScreen = str(R.string.idle_widgets_title)
    val colorScreen = str(R.string.card_color_studio_title)
    val gestureScreen = str(R.string.card_gestures_guide_title)
    val shortcutScreen = str(R.string.card_app_shortcuts_title)
    val historyScreen = str(R.string.card_notification_history_title)
    val backupScreen = str(R.string.card_backup_restore_title)
    val permScreen = str(R.string.card_permissions_setup_title)
    val diagScreen = "Diagnostic log"
    val aboutScreen = str(R.string.card_about_title)
    val out = ArrayList<SettingsSearchEntry>(96)

    fun add(
        id: String,
        title: String,
        target: SearchTarget,
        screen: String,
        icon: ImageVector,
        subtitle: String = "",
        keywords: List<String> = emptyList(),
        rowKey: String? = null,
        searchPriority: Int = 0
    ) {
        out += SettingsSearchEntry(
            item = SearchableSetting(id, title, subtitle, keywords, screen, searchPriority),
            target = target,
            rowKey = rowKey,
            icon = icon
        )
    }

    fun detail(section: FeatureDetailSection) = SearchTarget.Detail(section)
}

internal fun buildSettingsSearchIndex(
    showDemoSection: Boolean = false,
    str: (Int) -> String
): List<SettingsSearchEntry> {
    val index = SearchIndexBuilder(str)
    index.addEventEntries()
    index.addLayoutEntries()
    index.addThemeEntry()
    index.addNotificationRuleEntries()
    index.addIdleWidgetEntries()
    index.addAppsEntries()
    index.addTimingEntries()
    index.addColorEntries()
    index.addGestureEntries()
    index.addShortcutEntries()
    index.addHistoryEntries()
    index.addBackupEntries()
    index.addPermissionEntries()
    index.addScreenEntries()
    index.addOcelysEntries()
    index.addDemoEntry() // démos toujours accessibles (refonte.8)
    index.addBottomNavEntry()
    return index.out
}

private fun SearchIndexBuilder.addBottomNavEntry() {
    add(
        "settings.bottom_nav",
        str(R.string.bottom_nav_title),
        detail(FeatureDetailSection.BottomNav),
        settingsTab,
        Icons.Rounded.Tune,
        str(R.string.card_bottom_nav_desc),
        listOf(
            "barre du bas", "barre de navigation", "onglets",
            "navigation", "bottom bar", "tabs", "personnaliser"
        )
    )
}

private fun SearchIndexBuilder.addEventEntries() {
    IslandEvent.entries.forEach { event ->
        add(
            id = "event.${event.id}",
            title = event.label,
            target = SearchTarget.Tab(StudioTab.Studio),
            screen = home,
            icon = iconFor(event),
            keywords = listOf(event.shortLabel, event.group, "event", "switch", "toggle", "show"),
            rowKey = eventSearchKey(event)
        )
    }
}

private fun SearchIndexBuilder.addLayoutEntries() {
    add(
        "layout.anim_portrait", str(R.string.anim_speed_title_portrait), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.anim_speed_desc),
        listOf("animation", "speed", "relaxed", "snappy", "spring", "smooth", "fast", "slow"), "layout.anim_speed"
    )
    add(
        "layout.anim_landscape", str(R.string.anim_speed_title_landscape), SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, str(R.string.anim_speed_desc),
        listOf("animation", "speed", "relaxed", "snappy", "spring", "smooth", "fast", "slow"), "layout.anim_speed"
    )
    add(
        "layout.merge_portrait", str(R.string.merge_style_title_portrait), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.merge_style_desc),
        listOf("merge", "bubble", "slide", "secondary", "round cutout", "animation", "liquid"), "layout.merge_style"
    )
    add(
        "layout.merge_landscape", str(R.string.merge_style_title_landscape), SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, str(R.string.merge_style_desc),
        listOf("merge", "bubble", "slide", "secondary", "round cutout", "animation", "liquid"), "layout.merge_style"
    )
    add(
        "layout.idle_widgets", str(R.string.idle_widgets_title), SearchTarget.Tab(StudioTab.Position),
        layout, Icons.Rounded.Tune, str(R.string.idle_widgets_desc),
        listOf("widget", "weather", "clock", "time", "date", "temperature", "alarm", "battery", "speed", "idle", "empty", "cutout"),
        "layout.idle_widgets"
    )
    add(
        NoCutoutPrompt.ROW_KEY, str(R.string.cutout_style_title), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.camera_cutout_summary),
        listOf(
            "camera", "cutout", "hole", "punch hole", "detect", "left", "center", "right", "teardrop", "waterdrop",
            "notch"
        ),
        NoCutoutPrompt.ROW_KEY
    )
    add(
        "layout.notch_mode", str(R.string.notch_mode_card_title), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.notch_mode_card_desc), listOf("notch", "iphone", "cutout", "pill")
    )
    add(
        "layout.circle_position", str(R.string.circle_position_card_title), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.circle_position_card_desc),
        listOf("secondary", "companion", "left", "right", "cutout")
    )
    add(
        "layout.exclude_portrait", str(R.string.land_exempt_dialog_portrait), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, str(R.string.pos_exclude_apps_summary),
        listOf("exclude", "exempt", "hide", "disable", "ignore", "app", "block", "inactive", "portrait"),
        "layout.exclude_portrait"
    )
    add(
        "layout.exclude_landscape", str(R.string.land_exempt_dialog_landscape), SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, "",
        listOf("exclude", "exempt", "hide", "disable", "ignore", "app", "block", "landscape"),
        "layout.exclude_landscape"
    )
    add(
        "layout.size_position", str(R.string.precision_tuning_title), SearchTarget.Tab(StudioTab.Position, false),
        layout, Icons.Rounded.Tune, "",
        listOf("width", "height", "offset", "corner", "radius", "size", "position", "move", "pill", "portrait")
    )
    add(
        "layout.show_landscape", str(R.string.toggle_show_in_landscape_title),
            SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, str(R.string.toggle_show_in_landscape_desc),
        listOf("landscape", "rotate", "horizontal", "rotation", "hide"), "layout.show_landscape"
    )
    add(
        "layout.edge_inset", str(R.string.landscape_edge_inset_title), SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, str(R.string.landscape_edge_inset_desc),
        listOf("edge", "inset", "margin", "corner", "side", "distance", "landscape", "circle", "bar"), "layout.edge_inset"
    )
    add(
        "layout.landscape", str(R.string.tab_position), SearchTarget.Tab(StudioTab.Position, true),
        layout, Icons.Rounded.Tune, "",
        listOf("landscape", "camera", "circle", "corner bar", "inset", "rotate", "rotation", "horizontal", "width", "height", "size", "cutout with content")
    )
}

private fun SearchIndexBuilder.addDemoEntry() {
    add(
        "demo", str(R.string.detail_title_demos), detail(FeatureDetailSection.Demos),
        str(R.string.detail_title_demos),
        Icons.Rounded.FlashOn, str(R.string.home_demos_desc),
        listOf("sample", "test", "preview", "show card", "try", "demo", "demonstration", "exemple", "essayer")
    )
}

private fun SearchIndexBuilder.addThemeEntry() {
    add(
        "settings.theme", "Theme", detail(FeatureDetailSection.Appearance), settingsTab,
        Icons.Rounded.Settings, str(R.string.theme_oled_options_desc),
        listOf("dark", "light", "system", "mode", "night", "appearance", "oled", "black", "noir")
    )
}

private fun SearchIndexBuilder.addNotificationRuleEntries() {
    val np = detail(FeatureDetailSection.NotificationRules)
    fun npToggle(
        key: String,
        title: Int,
        desc: Int,
        keywords: List<String>,
        searchPriority: Int = 0
    ) = add(
        "np.$key", str(title), np, notifScreen, Icons.Rounded.Notifications, str(desc), keywords,
        "np.$key", searchPriority
    )

    npToggle(
        "show_lock_screen", R.string.toggle_show_lock_screen_title, R.string.toggle_show_lock_screen_desc,
        listOf("lock screen", "lockscreen", "keyguard", "privacy")
    )
    npToggle(
        "notifications_enabled", R.string.toggle_notifications_enabled_title,
            R.string.toggle_notifications_enabled_desc,
        listOf("notifications", "master", "universal", "all notifications", "turn off", "mute")
    )
    add(
        "np.lock_screen_preset", str(R.string.lock_screen_preset_title), np, notifScreen,
        Icons.Rounded.Notifications, str(R.string.lock_screen_preset_desc),
        listOf("lock screen", "lockscreen", "preset", "messages only", "calls only", "show all", "nothing"),
        rowKey = "np.lock_screen_preset"
    )
    npToggle(
        "hide_all_lock_screen", R.string.toggle_hide_all_lock_screen_title, R.string.toggle_hide_all_lock_screen_desc,
        listOf("lock screen", "lockscreen", "keyguard", "hide", "pill", "events", "all")
    )
    add(
        "np.hide_events_lock_screen", str(R.string.lock_screen_per_event_title), np, notifScreen,
        Icons.Rounded.Notifications, str(R.string.lock_screen_per_event_desc),
        listOf("lock screen", "lockscreen", "keyguard", "hide", "per event", "pill"),
        rowKey = "np.hide_events_lock_screen"
    )
    add(
        "np.privacy_level", str(R.string.privacy_level_title), np, notifScreen, Icons.Rounded.Notifications, "",
        listOf("lock screen", "content", "hide text", "private", "sensitive")
    )
    add(
        "np.live_events_foreground", str(R.string.toggle_live_events_foreground_title), np, notifScreen,
        Icons.Rounded.OpenInFull, str(R.string.toggle_live_events_foreground_desc),
        listOf("foreground", "app open", "music", "navigation", "recording", "download", "upload", "install",
            "hotspot", "live activity", "per event", "hide"),
        rowKey = "np.live_events_foreground"
    )
    npToggle(
        "hide_in_fullscreen", R.string.toggle_hide_in_fullscreen_title, R.string.toggle_hide_in_fullscreen_desc,
        listOf("fullscreen", "full screen", "video", "game", "immersive", "status bar", "hide", "landscape", "camera")
    )
    npToggle(
        "hide_in_shade", R.string.toggle_hide_in_shade_title, R.string.toggle_hide_in_shade_desc,
        listOf("shade", "notification shade", "quick settings", "panel", "pull down", "hide", "status bar")
    )
    npToggle(
        "transfer_speed", R.string.toggle_transfer_speed_title, R.string.toggle_transfer_speed_desc,
        listOf("download", "upload", "traffic", "estimate", "speed")
    )
    npToggle(
        "auto_expand", R.string.toggle_auto_expand_title, R.string.toggle_auto_expand_desc,
        listOf("expand", "open", "automatically", "new notification")
    )
    npToggle(
        "expand_during_dnd", R.string.toggle_expand_during_dnd_title, R.string.toggle_expand_during_dnd_desc,
        listOf("dnd", "do not disturb", "silent", "priority", "focus", "quiet"),
        searchPriority = 1
    )
    npToggle(
        "quick_actions", R.string.toggle_quick_actions_title, R.string.toggle_quick_actions_desc,
        listOf("buttons", "reply", "actions", "inline")
    )
    npToggle(
        "mirror_only", R.string.toggle_mirror_only_title, R.string.toggle_mirror_only_desc,
        listOf("shade", "status bar", "remove", "hide notification", "drawer")
    )
    npToggle(
        "hide_when_idle", R.string.toggle_auto_hide_idle_title, R.string.toggle_auto_hide_idle_desc,
        listOf("hide", "idle", "pill", "inactive", "clean", "minimal")
    )
    npToggle(
        "bluetooth_battery", R.string.toggle_bluetooth_battery_title, R.string.toggle_bluetooth_battery_desc,
        listOf("earbuds", "headphones", "airpods", "bluetooth", "battery level")
    )
    npToggle(
        "enable_cooldown", R.string.toggle_enable_cooldown_title, R.string.toggle_enable_cooldown_desc,
        listOf("spam", "cooldown", "noisy", "rate limit", "anti-spam", "duplicate", "pause", "delay", "rapid")
    )
    add(
        "np.cooldown_section", str(R.string.notification_cooldown_title), np, notifScreen,
        Icons.Rounded.Notifications, str(R.string.notification_cooldown_desc),
        listOf("cooldown", "threshold", "excluded apps", "spam", "system events", "battery", "wifi", "bluetooth", "pause", "delay")
    )
    add(
        "np.oem_rules", str(R.string.oem_rules_title), np, notifScreen, Icons.Rounded.Notifications, "",
        listOf("xiaomi", "samsung", "oneplus", "huawei", "autostart", "background", "device", "oem", "brand", "battery manager")
    )
}

private fun SearchIndexBuilder.addIdleWidgetEntries() {
    val idle = detail(FeatureDetailSection.IdleWidgets)
    add(
        "idle.screen", idleScreen, idle, idleScreen, Icons.Rounded.Timer, str(R.string.idle_widgets_desc),
        listOf("widget", "idle", "cutout", "weather", "date", "battery", "alarm", "speed", "hour tick"), "idle.screen"
    )
    add(
        "idle.enable", str(R.string.idle_widgets_enable), idle, idleScreen, Icons.Rounded.Timer,
            str(R.string.idle_widgets_desc),
        listOf("off", "disable", "portrait", "landscape", "switch"), "idle.enable"
    )
    add(
        "idle.off_tap", str(R.string.idle_off_after_tap_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_off_after_tap_desc), listOf("tap", "close", "camera cutout", "hide", "off"), "idle.off_tap"
    )
    add(
        "idle.off_stored", str(R.string.idle_off_when_stored_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_off_when_stored_desc), listOf("stored", "notification", "hide", "off"), "idle.off_stored"
    )
    add(
        "idle.switch_to_notifications", str(R.string.idle_switch_to_notifications_title), idle, idleScreen,
        Icons.Rounded.Timer, str(R.string.idle_switch_to_notifications_desc),
        listOf("notification", "nouvelle", "widget", "repos", "basculer", "mode"), "idle.switch_to_notifications"
    )
    add(
        "idle.off_long_press", str(R.string.idle_off_after_long_press_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_off_after_long_press_desc), listOf("long press", "hide", "pill", "off"), "idle.off_long_press"
    )
    add(
        "idle.select", str(R.string.idle_select_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_select_desc),
            listOf("select", "choose", "pick", "all", "widgets", "order", "reorder", "drag", "pin", "first", "musique", "music", "milieu"), "idle.select"
    )
    add(
        "idle.tick_timer", str(R.string.idle_tick_timer_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_tick_timer_desc), listOf("tick", "glyph", "timer", "slider", "seconds"), "idle.tick_timer"
    )
    add(
        "idle.beat_only_change", str(R.string.idle_beat_only_change_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_beat_only_change_desc),
            listOf("beat", "tick", "glyph", "change", "changed", "still", "quiet", "calm"), "idle.beat_only_change"
    )
    add(
        "idle.schedule", str(R.string.idle_sched_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_sched_intro),
            listOf("schedule", "work", "hours", "night", "charging", "rotate", "widgets"), "idle.schedule"
    )
    add(
        "idle.units", str(R.string.idle_units_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_units_note),
            listOf("celsius", "fahrenheit", "temperature", "unit", "wind", "kmh", "mph", "knots", "metric", "imperial"), "idle.units"
    )
    add(
        "idle.weather", str(R.string.weather_cfg_title), detail(FeatureDetailSection.WeatherSettings), idleScreen,
            Icons.Rounded.Timer,
        str(R.string.weather_cfg_intro), listOf(
            "weather", "location", "city", "manual", "refresh", "interval", "provider", "weather provider",
            "api", "key", "gps", "battery", "network", "pill", "feels like", "condition", "humidity", "uv",
            "sunrise", "sunset", "air quality", "rain", "forecast", "hourly", "animated", "icon",
            "battery saver", "notable", "only when", "hide at night", "night", "hot", "cold", "threshold",
            "severe", "alert", "storm", "smart"
        ), "idle.weather"
    )
    add(
        "idle.calendar", str(R.string.cal_cfg_title), detail(FeatureDetailSection.CalendarSettings), idleScreen,
            Icons.Rounded.Timer,
        str(R.string.cal_cfg_intro),
            listOf("calendar", "event", "next event", "meeting", "standup", "agenda", "date", "window", "permission"), "idle.calendar"
    )
    add(
        "idle.netspeed", str(R.string.net_cfg_title), detail(FeatureDetailSection.NetSpeedSettings), idleScreen,
            Icons.Rounded.Timer,
        str(R.string.net_cfg_intro), listOf(
            "network", "net", "speed", "download", "upload", "threshold", "kb/s", "mb/s", "busy", "arrow",
            "only when", "off", "wifi", "wi-fi", "mobile data", "data saver", "daily", "usage",
            "connection"
        ), "idle.netspeed"
    )
    add(
        "idle.battery_only_charging", str(R.string.idle_battery_only_charging_title), idle, idleScreen,
            Icons.Rounded.Timer,
        str(R.string.idle_battery_only_charging_desc),
            listOf("battery", "charging", "plugged", "only", "percentage", "till", "run out", "drain"), "idle.battery_only_charging"
    )
    add(
        "idle.led_tick", str(R.string.led_tick_switch_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.led_tick_switch_desc),
            listOf("led", "tick", "footsteps", "dots", "pattern", "pace", "font", "animation"), "idle.led_tick"
    )
    add(
        "idle.switch_timer", str(R.string.idle_switch_timer_title), idle, idleScreen, Icons.Rounded.Timer,
        str(R.string.idle_switch_timer_desc),
            listOf("switch", "rotate", "auto", "timer", "slider", "seconds"), "idle.switch_timer"
    )
}

private fun SearchIndexBuilder.addAppsEntries() {
    val appsScreen = str(R.string.card_apps_title)
    val apps = detail(FeatureDetailSection.Apps)
    add(
        "apps.screen", appsScreen, apps, appsScreen, Icons.Rounded.Notifications, str(R.string.card_apps_subtitle),
        listOf(
            "per app", "mute", "sound", "exclude", "expanded card", "auto-expand", "block", "apps", "rules",
            "bell", "speaker", "customized", "lock screen", "cooldown", "select", "reset"
        )
    )
}

private fun SearchIndexBuilder.addTimingEntries() {
    val timing = detail(FeatureDetailSection.Timing)
    add(
        "timing.screen", timingScreen, timing, timingScreen, Icons.Rounded.Timer, str(R.string.timing_intro),
        listOf("time", "duration", "seconds", "delay", "timers")
    )
    add(
        "timing.idle", str(R.string.timing_idle_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_idle_hint), listOf("idle", "timeout", "away", "put away"), "timing.idle"
    )
    add(
        "timing.autohide", str(R.string.timing_autohide_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_autohide_hint),
            listOf("hide", "idle", "inactive", "timeout", "pill", "auto-hide", "never"), "timing.autohide"
    )
    add(
        "timing.notif_auto_clear", str(R.string.timing_notif_auto_clear_label), timing, timingScreen,
            Icons.Rounded.Timer,
        str(R.string.timing_notif_auto_clear_hint),
        listOf("auto clear", "clear", "remove", "dismiss", "notification", "timeout", "pill", "seconds"),
        "timing.notif_auto_clear"
    )
    add(
        "timing.pulse", str(R.string.timing_pulse_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_pulse_hint), listOf("pulse", "speed", "slower", "faster", "length", "duration", "hold"), "timing.pulse"
    )
    add(
        "timing.battery", str(R.string.timing_battery_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_battery_hint), listOf("low battery", "warning", "length", "duration"), "timing.battery"
    )
    add(
        "timing.transfer", str(R.string.timing_transfer_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_transfer_hint),
            listOf("download", "stuck", "expire", "transfer", "upload", "card stays"), "timing.transfer"
    )
    add(
        "timing.merge", str(R.string.timing_merge_label), timing, timingScreen, Icons.Rounded.Timer,
        str(R.string.timing_merge_hint), listOf("merge", "secondary", "second bubble", "round cutout", "delay"), "timing.merge"
    )
}

private fun SearchIndexBuilder.addColorEntries() {
    val color = detail(FeatureDetailSection.ColorStudio)
    add(
        "color.screen", colorScreen, color, colorScreen, Icons.Rounded.Palette, str(R.string.card_color_studio_desc),
        listOf("colour", "theme", "gradient", "rgb", "hex", "background", "accent")
    )
    add(
        "color.opacity", str(R.string.opacity_card_title), color, colorScreen, Icons.Rounded.Palette,
        str(R.string.opacity_card_desc), listOf("transparency", "translucent", "alpha", "glass", "see through")
    )
    add(
        "color.expanded_style", str(R.string.expanded_style_card_title), color, colorScreen, Icons.Rounded.Palette,
        "", listOf("card", "style", "expanded", "look")
    )
    add(
        "color.blur", str(R.string.toggle_expanded_blur_title), color, colorScreen, Icons.Rounded.Palette,
        str(R.string.toggle_expanded_blur_desc),
            listOf("blur", "backdrop", "artwork", "album", "live", "frosted", "glass", "behind", "card", "off")
    )
    add(
        "color.media_look", str(R.string.media_look_title), color, colorScreen, Icons.Rounded.Palette,
        str(R.string.media_look_desc), listOf("media", "music", "player", "blur", "opacity", "artwork", "album")
    )
    add(
        "color.expanded_theme", str(R.string.expanded_theme_title), color, colorScreen, Icons.Rounded.Palette,
        str(R.string.expanded_theme_desc),
            listOf("light", "dark", "system", "theme", "mode", "expanded", "card", "white")
    )
    add(
        "color.gradient", str(R.string.toggle_expanded_gradient_title), color, colorScreen, Icons.Rounded.Palette,
        "", listOf("gradient", "colour", "fade")
    )
    add(
        "color.pill_icon_size", str(R.string.pill_icon_size_card_title), color, colorScreen, Icons.Rounded.Palette,
        str(R.string.pill_icon_size_card_desc),
        listOf("pill", "icon", "size", "glyph", "scale", "bigger", "smaller")
    )
}

private fun SearchIndexBuilder.addGestureEntries() {
    val gestures = detail(FeatureDetailSection.GesturesGuide)
    val vibrations = detail(FeatureDetailSection.Vibrations)
    add(
        "gestures.screen", gestureScreen, gestures, gestureScreen, Icons.Rounded.Gesture,
        str(R.string.card_gestures_guide_desc),
            listOf("swipe", "tap", "long press", "hold", "touch", "guide", "tour", "tutorial", "how to", "new user", "gestures list")
    )
    add(
        "gestures.sensitivity", str(R.string.gesture_sensitivity_title), gestures, gestureScreen, Icons.Rounded.Gesture,
        str(R.string.gesture_sensitivity_desc),
        listOf("sensitivity", "sensitive", "threshold", "accidental", "wrong gesture", "swipe distance", "high", "low"),
        "gestures.sensitivity"
    )
    add(
        "gestures.haptics", str(R.string.haptics_title), vibrations, str(R.string.vibrations_menu_title), Icons.Rounded.Gesture,
        str(R.string.haptics_desc),
        listOf("haptic", "vibration", "vibrate", "buzz", "feedback", "strength"), "gestures.haptics"
    )
    add(
        "gestures.haptics.dnd", str(R.string.haptics_dnd_title), vibrations, str(R.string.vibrations_menu_title), Icons.Rounded.Gesture,
        str(R.string.haptics_dnd_desc),
        listOf("ne pas déranger", "ne pas deranger", "dnd", "do not disturb", "vibration", "pas de vibration", "no vibration", "désactiver les vibrations"), "gestures.haptics.dnd"
    )
    add(
        "gestures.haptics.silent", str(R.string.haptics_silent_title), vibrations, str(R.string.vibrations_menu_title), Icons.Rounded.Gesture,
        str(R.string.haptics_silent_desc),
        listOf("silencieux", "silent", "vibration", "pas de vibration", "no vibration", "mode sonore", "ringer", "désactiver les vibrations"), "gestures.haptics.silent"
    )
    add(
        "vibrations.menu", str(R.string.vibrations_menu_title), vibrations,
        str(R.string.vibrations_menu_title), Icons.Rounded.Vibration,
        str(R.string.vibrations_menu_desc),
        listOf("vibrations", "vibration", "haptique", "haptic", "buzz", "motifs", "patterns")
    )
    add(
        "vibrations.edge", str(R.string.gestures_vibration), vibrations,
        str(R.string.vibrations_menu_title), Icons.Rounded.Vibration,
        str(R.string.gestures_vibration_desc),
        listOf("vibration", "gestes de bord", "edge gestures"), "vibrations.edge"
    )
    add(
        "vibrations.elements", str(R.string.elements_vibration), vibrations,
        str(R.string.vibrations_menu_title), Icons.Rounded.Vibration,
        "",
        listOf("vibration", "elements", "flottants"), "vibrations.elements"
    )
    add(
        "gestures.floating_window", str(R.string.floating_window_title), gestures, gestureScreen, Icons.Rounded.Gesture,
        str(R.string.floating_window_desc),
        listOf("floating", "window", "freeform", "lmo", "pill", "handle", "pull down", "swipe down"), "gestures.floating_window"
    )
    add(
        "gestures.long_press", str(R.string.long_press_card_title), gestures, gestureScreen, Icons.Rounded.Gesture,
        str(R.string.long_press_card_desc), listOf("hold", "hide pill", "press")
    )
    add(
        "gestures.pill_swipe", str(R.string.pill_swipe_customization_title), gestures, gestureScreen,
        Icons.Rounded.Gesture, "", listOf("collapsed", "small pill", "swipe left", "swipe right", "swipe up", "swipe down", "pill")
    )
    add(
        "gestures.expanded_swipe", str(R.string.expanded_swipe_customization_title), gestures, gestureScreen,
        Icons.Rounded.Gesture, "", listOf("expanded", "swipe", "pager", "dismiss all", "floating window")
    )
}

private fun SearchIndexBuilder.addShortcutEntries() {
    val shortcuts = detail(FeatureDetailSection.AppShortcuts)
    add(
        "shortcuts.screen", shortcutScreen, shortcuts, shortcutScreen, Icons.Rounded.Apps,
        str(R.string.card_app_shortcuts_desc), listOf("launcher", "quick launch", "pinned", "apps")
    )
    add(
        "shortcuts.enable", str(R.string.toggle_enable_shortcuts_title), shortcuts, shortcutScreen, Icons.Rounded.Apps,
        "", listOf("launcher", "quick launch", "enable")
    )
    add(
        "shortcuts.recent", str(R.string.toggle_recent_apps_title), shortcuts, shortcutScreen, Icons.Rounded.Apps,
        "", listOf("recent", "recents", "history", "recently used", "swipe")
    )
    add(
        "shortcuts.pinned", str(R.string.pinned_apps_title), shortcuts, shortcutScreen, Icons.Rounded.Apps,
        "", listOf("favourite", "favorite", "pin", "apps")
    )
}

private fun SearchIndexBuilder.addHistoryEntries() {
    val history = detail(FeatureDetailSection.NotificationHistory)
    add(
        "history.screen", historyScreen, history, historyScreen, Icons.Rounded.History,
        str(R.string.card_notification_history_desc), listOf("log", "past", "saved", "browse", "delete")
    )
    add(
        "history.enable", str(R.string.toggle_enable_history_title), history, historyScreen, Icons.Rounded.History,
        "", listOf("log", "record", "save", "enable")
    )
    add(
        "history.retention", str(R.string.retention_title), history, historyScreen, Icons.Rounded.History,
        "", listOf("auto clean", "auto delete", "retention", "keep", "days", "delete old", "clear")
    )
}

private fun SearchIndexBuilder.addBackupEntries() {
    val backup = detail(FeatureDetailSection.BackupRestore)
    add(
        "backup.export", str(R.string.backup_export_card_title), backup, backupScreen,
            Icons.Rounded.SettingsBackupRestore,
        str(R.string.backup_export_card_desc), listOf("json", "save", "export", "file", "copy settings")
    )
    add(
        "backup.restore", str(R.string.backup_restore_card_title), backup, backupScreen,
            Icons.Rounded.SettingsBackupRestore,
        str(R.string.backup_restore_card_desc), listOf("json", "import", "load", "file")
    )
    add(
        "backup.reset", str(R.string.backup_reset_card_title), backup, backupScreen,
            Icons.Rounded.SettingsBackupRestore,
        str(R.string.backup_reset_card_desc), listOf("factory", "default", "clear", "wipe", "restore defaults")
    )
}

private fun SearchIndexBuilder.addPermissionEntries() {
    val perms = detail(FeatureDetailSection.PermissionsCenter)
    add(
        "perm.screen", permScreen, perms, permScreen, Icons.Rounded.Shield, str(R.string.card_permissions_setup_desc),
        listOf("access", "grant", "setup", "overlay", "allow")
    )
    add(
        "perm.accessibility", str(R.string.perm_accessibility_title), perms, permScreen, Icons.Rounded.Shield,
        "", listOf("overlay", "service", "enable", "grant")
    )
    add(
        "perm.notification", str(R.string.perm_notification_title), perms, permScreen, Icons.Rounded.Shield,
        "", listOf("listener", "access", "enable", "grant")
    )
    add(
        "perm.battery", str(R.string.perm_battery_title), perms, permScreen, Icons.Rounded.Shield,
        "", listOf("optimisation", "optimization", "background", "restrict", "unrestricted", "doze")
    )
}

private fun SearchIndexBuilder.addScreenEntries() {
    add(
        "faceid.screen", "Face ID settings", detail(FeatureDetailSection.FaceIdSettings), home, Icons.Rounded.Face,
        "Animation style and fingerprint animation",
        listOf("face id", "face unlock", "animation", "style", "expanded", "mix", "cutout", "app lock", "app face id", "scan", "fingerprint")
    )

    add(
        "statusbar.screen", "Status bar", detail(FeatureDetailSection.StatusBarHide), settingsTab,
            Icons.Rounded.VisibilityOff,
        "Hiding status bar icons is not available in Ocelys",
        listOf("status bar", "hide", "immersive", "clock", "battery", "icons", "notification icons", "system icons",
            "wifi", "bluetooth", "cleanbar", "restore", "reboot", "persistent",
            "dynamic", "beta", "temporary", "auto restore")
    )

    add(
        "diag.screen", diagScreen, detail(FeatureDetailSection.Diagnostics), diagScreen, Icons.Rounded.BugReport,
        "Record what the island does, to find problems",
        listOf("log", "debug", "bug", "report", "export", "record", "crash", "developer", "trace")
    )

    add(
        "about.screen", aboutScreen, detail(FeatureDetailSection.About), aboutScreen, Icons.Rounded.Info,
        str(R.string.card_about_subtitle),
        listOf("creator", "author", "original", "github", "link", "credits", "licence", "license", "gpl", "version", "animesh gupta")
    )

    val updatesScreen = str(R.string.card_updates_downloads_title)
    add(
        "updates.screen", updatesScreen, detail(FeatureDetailSection.UpdatesAndDownloads), updatesScreen,
            Icons.Rounded.Download,
        str(R.string.card_updates_downloads_desc),
        listOf("version", "github", "credits")
    )

    val supportScreen = str(R.string.card_support_requests_title)
    add(
        "support.screen", supportScreen, detail(FeatureDetailSection.SupportCommunity), supportScreen,
            Icons.Rounded.People,
        str(R.string.card_support_requests_desc),
        listOf("support", "telegram", "community", "bug", "issue", "feedback", "feature request", "contact")
    )

    val devScreen = str(R.string.card_developer_options_title)
    add(
        "dev.screen", devScreen, detail(FeatureDetailSection.Diagnostics), devScreen, Icons.Rounded.Code,
        str(R.string.card_developer_options_desc),
        listOf("developer", "debug", "dev", "logs", "options", "mock", "test")
    )
    // Diagnostic batterie : trouvable directement, ancré sur sa carte
    // (options de développement, après le mode éco).
    add(
        BATTERY_DIAGNOSTIC_SEARCH_ID, "Rapport diagnostic batterie",
        detail(FeatureDetailSection.Diagnostics), devScreen, Icons.Rounded.Bolt,
        "Mesurer la consommation et le temps CPU pour comparer avant/après",
        BATTERY_DIAGNOSTIC_KEYWORDS, BATTERY_DIAGNOSTIC_ROW_KEY
    )
}

internal const val BATTERY_DIAGNOSTIC_SEARCH_ID = "dev.battery_diagnostic"
internal const val BATTERY_DIAGNOSTIC_ROW_KEY = "dev.battery_diagnostic"
internal val BATTERY_DIAGNOSTIC_KEYWORDS = listOf(
    "diagnostic batterie", "consommation", "decharge", "cpu", "batterie",
    "rapport", "energie", "autonomie", "processeur", "reveils", "dessins",
    "fenetres", "bug-020"
)

/**
 * Ocelys (1.0.0-refonte.6) : grandes sections de l'accueil, curseurs des
 * gestes de bord (ancrés sur l'écran Gestes) et catalogue d'actions.
 */
private fun SearchIndexBuilder.addOcelysEntries() {
    val gesturesScreen = str(R.string.home_gestures_title)
    val actionsScreen = str(R.string.home_actions_title)
    add(
        "home.island", str(R.string.home_island_title),
        detail(FeatureDetailSection.Island), home, Icons.Rounded.FlashOn,
        str(R.string.home_island_desc),
        listOf("ile", "island", "events", "layout", "position", "disposition")
    )
    add(
        "home.island_extras", str(R.string.extras_title),
        detail(FeatureDetailSection.IslandExtras), home, Icons.Rounded.FlashOn,
        str(R.string.extras_desc),
        listOf(
            "aura", "pilule divisee", "accent par application", "jeux",
            "ne pas deranger", "anneau de charge", "anti-marquage", "oled",
            "note epinglee", "soleil", "lever", "coucher", "seuil batterie",
            "vitesse lecture", "reporter notification", "mode discret",
            "priorite activites", "objectif", "compte a rebours", "breezy", "meteo", "tasks.org", "taches", "masquage intelligent", "contexte", "plein ecran", "clavier", "paysage", "verrouille"
        )
    )
    add(
        "home.emergency_demo", str(R.string.emergency_title),
        detail(FeatureDetailSection.Demos), home, Icons.Rounded.Shield,
        str(R.string.emergency_desc),
        listOf(
            "urgence", "arret", "volume haut bas", "sequence", "diagnostic",
            "touches physiques", "overlays coupes", "tactile bloque"
        )
    )
    add(
        "home.gestures", gesturesScreen,
        detail(FeatureDetailSection.EdgeGestures), gesturesScreen, Icons.Rounded.Gesture,
        str(R.string.home_gestures_desc),
        listOf("gestes", "bord", "edge", "zones", "declencheurs", "triggers", "curseurs", "sliders")
    )
    add(
        "home.actions", actionsScreen,
        detail(FeatureDetailSection.Demos), str(R.string.detail_title_demos), Icons.Rounded.Bolt,
        str(R.string.home_actions_desc),
        listOf("actions", "catalogue", "bibliotheque", "favoris", "favorites", "recents")
    )
    add(
        "home.elements", str(R.string.home_elements_title),
        detail(FeatureDetailSection.Elements), str(R.string.home_elements_title),
        Icons.Rounded.Layers, str(R.string.home_elements_desc),
        listOf("elements", "boutons", "buttons", "barres", "bars", "arc", "dock", "flottants", "floating", "menu")
    )
    add(
        "elements.enable", str(R.string.elements_enable),
        detail(FeatureDetailSection.Elements), str(R.string.home_elements_title),
        Icons.Rounded.Layers, str(R.string.elements_enable_desc),
        listOf("elements", "afficher", "show", "flottants", "floating"), "elements.enable"
    )
    add(
        "home.tools", str(R.string.home_tools_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.home_tools_desc),
        listOf("macros", "presse-papiers", "clipboard", "profils", "profiles", "panneaux", "panels", "cafeine", "caffeine", "taches", "tasks", "notes", "agenda")
    )
    add(
        "tools.macros", str(R.string.tools_macros_title),
        detail(FeatureDetailSection.VisualAutomation),
        str(R.string.home_visual_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_macros_desc),
        listOf("macro", "sequence", "delai", "delay", "etapes", "steps"), "tools.macros"
    )
    add(
        "tools.clipboard", str(R.string.tools_clipboard_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_clipboard_desc),
        listOf("presse-papiers", "clipboard", "historique", "history", "coller", "paste"), "tools.clipboard"
    )
    add(
        "tools.copyScreenText", str(R.string.copy_screen_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.copy_screen_desc),
        listOf("copier", "copy", "texte ecran", "screen text", "copier texte"), "tools.copyScreenText"
    )
    add(
        "tools.oneHand", str(R.string.one_hand_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.TouchApp, str(R.string.one_hand_desc),
        listOf("une main", "one hand", "pointeur", "pointer", "curseur", "cursor", "pave", "trackpad", "pouce", "thumb"), "tools.oneHand"
    )
    add(
        "tools.scrollPanel", str(R.string.scroll_panel_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.TouchApp, str(R.string.scroll_panel_desc),
        listOf("defilement", "scroll", "scrollbar", "barre de defilement", "curseur", "rail", "halo"), "tools.scrollPanel"
    )
    add(
        "tools.profiles", str(R.string.tools_profiles_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_profiles_desc),
        listOf("profil", "profile", "priorite", "priority", "horaire", "schedule"), "tools.profiles"
    )
    add(
        "tools.panels", str(R.string.tools_panels_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_panels_desc),
        listOf("panneau", "panel", "taches", "tasks", "notes", "volume", "luminosite", "brightness", "agenda", "prochains evenements", "recents", "applications recentes", "favorites", "favoris", "pense-bete", "pense bete", "rappel", "historique des notifications", "breezy", "meteo", "tasks.org", "opacite", "oled"), "tools.panels"
    )
    add(
        "tools.caffeine", str(R.string.tools_caffeine_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_caffeine_desc),
        listOf("cafeine", "caffeine", "ecran allume", "keep screen on"), "tools.caffeine"
    )
    add(
        "tools.screenFilter", str(R.string.screen_filter_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.VisibilityOff, str(R.string.screen_filter_desc),
        listOf("filtre ecran", "screen filter", "encore moins lumineux", "extra dim", "luminosite", "brightness", "nuit", "night", "voile", "ambre", "amber"), "tools.screenFilter"
    )
    add(
        "tools.stepCounter", str(R.string.step_counter_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.VisibilityOff, str(R.string.step_counter_desc),
        listOf("compteur de pas", "pas", "podometre", "pedometer", "step counter", "objectif pas", "activite physique"), "tools.stepCounter"
    )
    add(
        "tools.lyrics", str(R.string.lyrics_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.VisibilityOff, str(R.string.lyrics_desc),
        listOf("paroles", "lyrics", "lrc", "paroles defilantes", "mp3", "uslt", "sylt"), "tools.lyrics"
    )
    add(
        "tools.compound", str(R.string.compound_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.Gesture, str(R.string.compound_desc),
        listOf("gestes composes", "compound", "enchainement", "sequence de gestes", "aller retour", "crochet"), "tools.compound"
    )
    add(
        "tools.twoFinger", str(R.string.two_finger_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.Gesture, str(R.string.two_finger_desc),
        listOf("deux doigts", "two finger", "glisse deux doigts", "appui deux doigts", "multitouch", "multi touch"), "tools.twoFinger"
    )
    add(
        "tools.visualFeedback", str(R.string.visual_feedback_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.Gesture, str(R.string.visual_feedback_desc),
        listOf("retour visuel", "visual feedback", "pilule", "halo", "anneau", "onde", "points rebond", "animation activation"), "tools.visualFeedback"
    )
    add(
        "tools.haptics", str(R.string.haptic_patterns_title),
        detail(FeatureDetailSection.Vibrations), str(R.string.vibrations_menu_title),
        Icons.Rounded.GraphicEq, str(R.string.haptic_patterns_desc),
        listOf("motifs haptiques", "haptic patterns", "vibration", "double tic", "intensite"), "tools.haptics"
    )
    add(
        "tools.appDrawer", str(R.string.app_drawer_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.Apps, str(R.string.app_drawer_desc),
        listOf("tiroir", "applications", "app drawer", "lanceur", "recherche applications", "favoris", "recentes", "applications recentes"), "tools.appDrawer"
    )
    add(
        "tools.customIcons", str(R.string.custom_icons_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.Apps, str(R.string.custom_icons_desc),
        listOf("icones personnalisees", "custom icons", "cuscon", "pack icones", "icon pack", "icone application"), "tools.customIcons"
    )
    add(
        "tools.statsStrip", str(R.string.stats_strip_title),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.stats_strip_desc),
        listOf("statistiques", "stats", "bande", "temperature batterie", "battery temperature", "ram", "memoire", "memory", "stockage", "storage", "cpu", "processeur", "flottant", "floating", "deplacer", "déplacer", "position libre", "au doigt", "double clic", "double tap", "colonne", "column", "position par application", "per app position"), "tools.statsStrip"
    )
    add(
        "home.app_profiles", str(R.string.detail_title_app_profiles),
        detail(FeatureDetailSection.Apps), str(R.string.card_apps_title),
        Icons.Rounded.Apps, str(R.string.home_app_profiles_desc),
        listOf("par application", "per app", "exception", "premier plan", "foreground", "application", "app", "exclusion", "profils par app")
    )
    add(
        "home.pins", str(R.string.pins_title),
        detail(FeatureDetailSection.Pins), str(R.string.home_pins_title),
        Icons.Rounded.PushPin, str(R.string.home_pins_desc),
        listOf("epingles", "pins", "epingler", "pin", "flottant", "floating", "capture ecran", "screenshot", "miniature", "thumbnail")
    )
    add(
        "home.gravity", str(R.string.gravity_title),
        detail(FeatureDetailSection.Gravity), str(R.string.home_gravity_title),
        Icons.Rounded.AutoAwesome, str(R.string.home_gravity_desc),
        listOf("gravite", "gravity", "animations", "secouer", "shake", "rebond", "bounce", "tomber", "fall")
    )
    add(
        "home.visual_automation", str(R.string.visual_title),
        detail(FeatureDetailSection.VisualAutomation), str(R.string.home_visual_title),
        Icons.Rounded.Visibility, str(R.string.home_visual_desc),
        listOf("automatisation visuelle", "visual automation", "quand je vois", "bouton", "regle", "rule", "appuie", "click", "declencheur", "trigger", "enregistrer des clics", "sequence", "macro", "rejouer")
    )
    add(
        "tools.islandControl", str(R.string.tools_panel_island_control),
        detail(FeatureDetailSection.Tools), str(R.string.home_tools_title),
        Icons.Rounded.PlaylistPlay, str(R.string.tools_panel_island_control_desc),
        listOf("panneau bas", "controle ile", "pouces", "notification suivante", "repondre", "ignorer"), "tools.islandControl"
    )
    add(
        "visual.recorder", str(R.string.recorder_title),
        detail(FeatureDetailSection.VisualAutomation), str(R.string.home_visual_title),
        Icons.Rounded.Visibility, str(R.string.recorder_desc),
        listOf("enregistrer", "sequence", "clics", "rejouer", "macro"), "visual.recorder"
    )
    add(
        "home.appearance", str(R.string.home_appearance_title),
        detail(FeatureDetailSection.Appearance), settingsTab, Icons.Rounded.Palette,
        str(R.string.home_appearance_desc),
        listOf("apparence", "appearance", "theme", "couleurs", "colors", "oled", "police", "font")
    )
    add(
        "home.permissions", str(R.string.home_permissions_title),
        detail(FeatureDetailSection.PermissionsCenter), settingsTab, Icons.Rounded.Shield,
        str(R.string.home_permissions_desc),
        listOf("autorisations", "permissions", "accessibilite", "accessibility")
    )
    add(
        "home.backup", str(R.string.home_backup_title),
        detail(FeatureDetailSection.BackupRestore), settingsTab,
        Icons.Rounded.SettingsBackupRestore, str(R.string.home_backup_desc),
        listOf("sauvegarde", "backup", "export", "import", "json")
    )
    add(
        "home.about", str(R.string.home_about_title),
        detail(FeatureDetailSection.About), settingsTab, Icons.Rounded.Info,
        str(R.string.home_about_desc),
        listOf("a propos", "about", "version", "credits", "ocelys")
    )

    // Chaque curseur des gestes, retrouvable par son nom, ancré sur l'écran
    val edge = detail(FeatureDetailSection.EdgeGestures)
    val sliders = listOf(
        Triple("edge.thickness", R.string.gesture_slider_thickness, "epaisseur thickness zones"),
        Triple("edge.segment_length", R.string.gesture_slider_segment_length, "longueur segments length"),
        Triple("edge.edge_inset", R.string.gesture_slider_edge_inset, "distance au bord inset"),
        Triple("edge.offset_x", R.string.gesture_slider_offset_x, "decalage horizontal offset x"),
        Triple("edge.offset_y", R.string.gesture_slider_offset_y, "decalage vertical offset y"),
        Triple(
            "edge.top_corner_exclusion", R.string.gesture_slider_top_corner_exclusion,
            "coin haut exclusion trois points menu corner"
        ),
        Triple("edge.threshold", R.string.gesture_slider_threshold, "distance declenchement threshold"),
        Triple(
            "edge.long_threshold", R.string.gesture_slider_long_threshold,
            "glissement long distance long swipe"
        ),
        Triple(
            "edge.swipe_hold", R.string.gesture_slider_swipe_hold,
            "glisse long temps duree hold duration"
        ),
        Triple(
            "edge.long_press", R.string.gesture_slider_long_press,
            "appui long duree long press duration"
        )
    )
    sliders.forEach { (key, titleRes, keywords) ->
        add(
            key, str(titleRes), edge, gesturesScreen, Icons.Rounded.Gesture,
            str(R.string.gestures_sensitivity_title),
            listOf("gestes", "curseur", "slider", "sensibilite") + keywords.split(" "),
            key
        )
    }
    add(
        "edge.vibration", str(R.string.gestures_vibration),
        detail(FeatureDetailSection.Vibrations), str(R.string.vibrations_menu_title),
        Icons.Rounded.Gesture, str(R.string.gestures_feedback_title),
        listOf("vibration", "haptique", "retour", "feedback")
    )
    add(
        "edge.animation", str(R.string.gestures_animation_title), edge, gesturesScreen,
        Icons.Rounded.Gesture, str(R.string.gestures_feedback_title),
        listOf("animation", "activation", "halo", "rebond", "bounce")
    )
    add(
        "edge.preview", str(R.string.gestures_preview), edge, gesturesScreen,
        Icons.Rounded.Gesture, str(R.string.gestures_feedback_title),
        listOf(
            "apercu", "preview", "exploration", "icone", "texte",
            "relachement", "annulation", "bulle", "memo", "ubiquitouch"
        ),
        "edge.preview"
    )
    add(
        "edge.gestureMemo", str(R.string.gesture_memo_title), edge,
        gesturesScreen, Icons.Rounded.Gesture,
        str(R.string.gesture_memo_desc),
        listOf(
            "memo", "mes gestes", "liste des gestes", "ubiquitouch",
            "quel geste", "rappel gestes"
        ),
        "edge.gestureMemo"
    )

    // Actions du catalogue mutualisé, retrouvables par leur nom
    val actionLabels = listOf(
        R.string.gesture_action_back, R.string.gesture_action_home,
        R.string.gesture_action_recents, R.string.gesture_action_notifications,
        R.string.gesture_action_quick_settings, R.string.gesture_action_split_screen,
        R.string.gesture_action_screenshot, R.string.gesture_action_lock_screen,
        R.string.gesture_action_power_menu, R.string.gesture_action_flashlight,
        R.string.gesture_action_volume_up, R.string.gesture_action_volume_down,
        R.string.gesture_action_media_play_pause, R.string.gesture_action_media_next,
        R.string.gesture_action_media_previous, R.string.gesture_action_open_app,
        R.string.gesture_action_previous_app, R.string.gesture_action_open_file,
        R.string.gesture_action_open_folder,
        R.string.gesture_action_rotation_auto, R.string.gesture_action_do_not_disturb,
        R.string.gesture_action_open_setting, R.string.gesture_action_input_method,
        R.string.gesture_action_open_website,
        R.string.gesture_action_gesture_memo_panel
    )
    actionLabels.forEachIndexed { index, labelRes ->
        add(
            "action.$index", str(labelRes),
            detail(FeatureDetailSection.Demos), str(R.string.detail_title_demos), Icons.Rounded.Bolt,
            str(R.string.home_actions_desc),
            listOf("action", "geste", "gesture", "catalogue")
        )
    }
}
