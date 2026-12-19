/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Libellés traduits des événements de l'île (BUG-002) : les noms du
 * modèle restent en anglais en interne, l'affichage passe par les
 * ressources (français traduit, autres locales en repli anglais).
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.IslandEvent

internal fun islandEventLabelRes(event: IslandEvent): Int = when (event) {
    IslandEvent.PLUGGED_IN -> R.string.event_label_battery_plugged_in
    IslandEvent.PLUGGED_OUT -> R.string.event_label_battery_plugged_out
    IslandEvent.FULLY_CHARGED -> R.string.event_label_battery_full
    IslandEvent.LOW_BATTERY -> R.string.event_label_battery_low
    IslandEvent.BATTERY_HOT -> R.string.event_label_battery_hot
    IslandEvent.BATTERY_SAVER -> R.string.event_label_battery_saver
    IslandEvent.WIFI -> R.string.event_label_wifi
    IslandEvent.VPN -> R.string.event_label_vpn
    IslandEvent.WIFI_DISCONNECTED -> R.string.event_label_wifi_disconnected
    IslandEvent.VPN_DISCONNECTED -> R.string.event_label_vpn_disconnected
    IslandEvent.BLUETOOTH -> R.string.event_label_bluetooth
    IslandEvent.BLUETOOTH_DISCONNECTED -> R.string.event_label_bluetooth_disconnected
    IslandEvent.USB_CONNECTED -> R.string.event_label_usb_connected
    IslandEvent.USB_DISCONNECTED -> R.string.event_label_usb_disconnected
    IslandEvent.HEADPHONES_CONNECTED -> R.string.event_label_headphones_connected
    IslandEvent.HEADPHONES_DISCONNECTED -> R.string.event_label_headphones_disconnected
    IslandEvent.HOTSPOT -> R.string.event_label_hotspot
    IslandEvent.AIRPLANE_MODE -> R.string.event_label_airplane_mode
    IslandEvent.RING -> R.string.event_label_ring_mode
    IslandEvent.VIBRATE -> R.string.event_label_vibrate_mode
    IslandEvent.SILENT -> R.string.event_label_silent_mode
    IslandEvent.DND -> R.string.event_label_dnd
    IslandEvent.MODE -> R.string.event_label_mode
    IslandEvent.VOLUME -> R.string.event_label_volume
    IslandEvent.CALL -> R.string.event_label_call
    IslandEvent.CALL_ENDED -> R.string.event_label_call_ended
    IslandEvent.MUSIC -> R.string.event_label_music
    IslandEvent.NOTIFICATION -> R.string.event_label_notification
    IslandEvent.NAVIGATION -> R.string.event_label_navigation
    IslandEvent.LIVE_ACTIVITY -> R.string.event_label_live_activity
    IslandEvent.DOWNLOAD -> R.string.event_label_download
    IslandEvent.UPLOAD -> R.string.event_label_upload
    IslandEvent.BACKUP -> R.string.event_label_backup
    IslandEvent.FILE_COPY_MOVE -> R.string.event_label_file_copy_move
    IslandEvent.FILE_DELETE -> R.string.event_label_file_delete
    IslandEvent.APP_INSTALL -> R.string.event_label_app_install
    IslandEvent.FLASHLIGHT -> R.string.event_label_flashlight
    IslandEvent.SCREEN_RECORDING -> R.string.event_label_screen_recording
    IslandEvent.AUDIO_RECORDING -> R.string.event_label_audio_recording
    IslandEvent.TIMER -> R.string.event_label_timer
    IslandEvent.TIMER_FINISHED -> R.string.event_label_timer_finished
    IslandEvent.STOPWATCH -> R.string.event_label_stopwatch
    IslandEvent.FACE_UNLOCK -> R.string.event_label_face_unlock
}

internal fun islandEventShortLabelRes(event: IslandEvent): Int = when (event) {
    IslandEvent.PLUGGED_IN -> R.string.event_short_battery_plugged_in
    IslandEvent.PLUGGED_OUT -> R.string.event_short_battery_plugged_out
    IslandEvent.FULLY_CHARGED -> R.string.event_short_battery_full
    IslandEvent.LOW_BATTERY -> R.string.event_short_battery_low
    IslandEvent.BATTERY_HOT -> R.string.event_short_battery_hot
    IslandEvent.BATTERY_SAVER -> R.string.event_short_battery_saver
    IslandEvent.WIFI -> R.string.event_short_wifi
    IslandEvent.VPN -> R.string.event_short_vpn
    IslandEvent.WIFI_DISCONNECTED -> R.string.event_short_wifi_disconnected
    IslandEvent.VPN_DISCONNECTED -> R.string.event_short_vpn_disconnected
    IslandEvent.BLUETOOTH -> R.string.event_short_bluetooth
    IslandEvent.BLUETOOTH_DISCONNECTED -> R.string.event_short_bluetooth_disconnected
    IslandEvent.USB_CONNECTED -> R.string.event_short_usb_connected
    IslandEvent.USB_DISCONNECTED -> R.string.event_short_usb_disconnected
    IslandEvent.HEADPHONES_CONNECTED -> R.string.event_short_headphones_connected
    IslandEvent.HEADPHONES_DISCONNECTED -> R.string.event_short_headphones_disconnected
    IslandEvent.HOTSPOT -> R.string.event_short_hotspot
    IslandEvent.AIRPLANE_MODE -> R.string.event_short_airplane_mode
    IslandEvent.RING -> R.string.event_short_ring_mode
    IslandEvent.VIBRATE -> R.string.event_short_vibrate_mode
    IslandEvent.SILENT -> R.string.event_short_silent_mode
    IslandEvent.DND -> R.string.event_short_dnd
    IslandEvent.MODE -> R.string.event_short_mode
    IslandEvent.VOLUME -> R.string.event_short_volume
    IslandEvent.CALL -> R.string.event_short_call
    IslandEvent.CALL_ENDED -> R.string.event_short_call_ended
    IslandEvent.MUSIC -> R.string.event_short_music
    IslandEvent.NOTIFICATION -> R.string.event_short_notification
    IslandEvent.NAVIGATION -> R.string.event_short_navigation
    IslandEvent.LIVE_ACTIVITY -> R.string.event_short_live_activity
    IslandEvent.DOWNLOAD -> R.string.event_short_download
    IslandEvent.UPLOAD -> R.string.event_short_upload
    IslandEvent.BACKUP -> R.string.event_short_backup
    IslandEvent.FILE_COPY_MOVE -> R.string.event_short_file_copy_move
    IslandEvent.FILE_DELETE -> R.string.event_short_file_delete
    IslandEvent.APP_INSTALL -> R.string.event_short_app_install
    IslandEvent.FLASHLIGHT -> R.string.event_short_flashlight
    IslandEvent.SCREEN_RECORDING -> R.string.event_short_screen_recording
    IslandEvent.AUDIO_RECORDING -> R.string.event_short_audio_recording
    IslandEvent.TIMER -> R.string.event_short_timer
    IslandEvent.TIMER_FINISHED -> R.string.event_short_timer_finished
    IslandEvent.STOPWATCH -> R.string.event_short_stopwatch
    IslandEvent.FACE_UNLOCK -> R.string.event_short_face_unlock
}

@Composable
internal fun islandEventLabel(event: IslandEvent): String =
    stringResource(islandEventLabelRes(event))

@Composable
internal fun islandEventShortLabel(event: IslandEvent): String =
    stringResource(islandEventShortLabelRes(event))

@Composable
internal fun islandEventGroupLabel(group: String): String = stringResource(
    when (group) {
        "Power" -> R.string.demo_group_power
        "Connectivity" -> R.string.demo_group_connectivity
        "Modes" -> R.string.demo_group_modes
        else -> R.string.demo_group_activities
    }
)
