// Attention : Code généré par IA
package dev.miai.orbittouch.gestures

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.view.KeyEvent
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.GestureAction

/**
 * Exécute les actions des gestes. Les actions globales passent par le
 * service d'accessibilité ; aucune ne lit le contenu de l'écran.
 */
class ActionExecutor(private val service: AccessibilityService) {

    private var torchOn = false
    private var torchCameraId: String? = null

    fun execute(choice: ActionChoice) {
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
            GestureAction.FLASHLIGHT -> toggleTorch()
            GestureAction.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            GestureAction.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            GestureAction.MEDIA_PLAY_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            GestureAction.MEDIA_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            GestureAction.MEDIA_PREVIOUS -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            GestureAction.OPEN_APP -> openApp(choice.packageName)
        }
    }

    private fun openApp(packageName: String) {
        if (packageName.isBlank()) return
        val intent = service.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
    }

    private fun adjustVolume(direction: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI,
        )
    }

    private fun mediaKey(keyCode: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun toggleTorch() {
        val cameraManager =
            service.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val cameraId = torchCameraId ?: cameraManager.cameraIdList.firstOrNull { id ->
            val characteristics = cameraManager.getCameraCharacteristics(id)
            characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                characteristics.get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        } ?: cameraManager.cameraIdList.firstOrNull()
        if (cameraId == null) return
        torchCameraId = cameraId
        torchOn = !torchOn
        runCatching { cameraManager.setTorchMode(cameraId, torchOn) }
            .onFailure { torchOn = !torchOn }
    }
}
