/*
 * Orbit Touch — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.util.TorchController

/**
 * Exécute les actions des gestes de bord (catalogue Orbit 0.9.0, partie
 * réintégrée). Actions globales d'accessibilité + intents ; aucune
 * lecture du contenu de l'écran. Jamais d'échec silencieux : un toast
 * explique quand une action est impossible.
 */
class EdgeGestureExecutor(
    private val service: AccessibilityService,
    private val previousPackageProvider: () -> String? = { null }
) {

    fun execute(choice: GestureActionChoice) {
        when (choice.action) {
            GestureAction.NONE -> Unit
            GestureAction.BACK ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            GestureAction.HOME ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            GestureAction.RECENTS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            GestureAction.NOTIFICATIONS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            GestureAction.QUICK_SETTINGS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            GestureAction.SPLIT_SCREEN ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            GestureAction.SCREENSHOT ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            GestureAction.LOCK_SCREEN ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            GestureAction.POWER_MENU ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            GestureAction.FLASHLIGHT -> TorchController.powerTap()
            GestureAction.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            GestureAction.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            GestureAction.MEDIA_PLAY_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            GestureAction.MEDIA_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            GestureAction.MEDIA_PREVIOUS -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            GestureAction.OPEN_APP -> openApp(choice.target)
            GestureAction.PREVIOUS_APP -> openPreviousApp()
            GestureAction.OPEN_FILE -> openFile(choice)
            GestureAction.ROTATION_AUTO -> toggleRotation()
            GestureAction.DO_NOT_DISTURB -> toggleDoNotDisturb()
            GestureAction.OPEN_SETTING -> openSetting(choice.target)
            GestureAction.INPUT_METHOD -> showInputMethodPicker()
            // Non encore réintégrés (widgets, macros, presse-papiers,
            // profils, sous-menus, minuteur express) : l'import les a
            // déjà remplacés par « Aucune », ceci est un filet de sécurité.
            else -> toast(service.getString(R.string.gesture_action_unavailable))
        }
    }

    private fun openApp(packageName: String) {
        if (packageName.isBlank()) return
        val intent = service.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            toast(service.getString(R.string.gesture_app_not_found))
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_app_not_found)) }
    }

    private fun openPreviousApp() {
        val previous = previousPackageProvider()
        if (previous.isNullOrBlank() || previous == service.packageName) {
            toast(service.getString(R.string.gesture_no_previous_app))
            return
        }
        val intent = service.packageManager.getLaunchIntentForPackage(previous)
        if (intent == null) {
            toast(service.getString(R.string.gesture_app_not_found))
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_app_not_found)) }
    }

    private fun openFile(choice: GestureActionChoice) {
        val uri = runCatching { Uri.parse(choice.target) }.getOrNull()
        if (uri == null || choice.target.isBlank()) {
            toast(service.getString(R.string.gesture_no_file))
            return
        }
        val type = runCatching { service.contentResolver.getType(uri) }.getOrNull()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, type ?: "*/*")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_file_unavailable)) }
    }

    private fun toggleRotation() {
        if (!Settings.System.canWrite(service)) {
            openWriteSettings()
            return
        }
        runCatching {
            val current = Settings.System.getInt(
                service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
            )
            val next = if (current == 1) 0 else 1
            Settings.System.putInt(
                service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next
            )
            toast(
                service.getString(
                    if (next == 1) R.string.gesture_rotation_on
                    else R.string.gesture_rotation_off
                )
            )
        }.onFailure { toast(service.getString(R.string.gesture_action_unavailable)) }
    }

    private fun toggleDoNotDisturb() {
        val manager = service.getSystemService(NotificationManager::class.java)
        if (manager == null || !manager.isNotificationPolicyAccessGranted) {
            runCatching {
                service.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            toast(service.getString(R.string.gesture_dnd_needs_access))
            return
        }
        runCatching {
            val active = manager.currentInterruptionFilter !=
                NotificationManager.INTERRUPTION_FILTER_ALL
            manager.setInterruptionFilter(
                if (active) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                }
            )
            toast(
                service.getString(
                    if (active) R.string.gesture_dnd_off else R.string.gesture_dnd_on
                )
            )
        }.onFailure { toast(service.getString(R.string.gesture_action_unavailable)) }
    }

    private fun openSetting(key: String) {
        val action = when (key) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "input" -> Settings.ACTION_INPUT_METHOD_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        runCatching {
            service.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                service.startActivity(
                    Intent(Settings.ACTION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private fun showInputMethodPicker() {
        val manager = service.getSystemService(InputMethodManager::class.java)
        val shown = runCatching {
            manager?.showInputMethodPicker()
            true
        }.getOrDefault(false)
        if (!shown) {
            toast(service.getString(R.string.gesture_input_picker_blocked))
            openSetting("input")
        }
    }

    private fun openWriteSettings() {
        runCatching {
            service.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${service.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        toast(service.getString(R.string.gesture_write_settings_needed))
    }

    private fun toast(message: String) {
        Toast.makeText(service, message, Toast.LENGTH_SHORT).show()
    }

    private fun adjustVolume(direction: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
    }

    private fun mediaKey(keyCode: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
