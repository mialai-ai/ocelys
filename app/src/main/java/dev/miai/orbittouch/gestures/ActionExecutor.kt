// Attention : Code généré par IA
package dev.miai.orbittouch.gestures

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.view.KeyEvent
import android.widget.Toast
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.GestureAction

/**
 * Exécute les actions des gestes. Les actions globales passent par le
 * service d'accessibilité ; aucune ne lit le contenu de l'écran.
 */
class ActionExecutor(
    private val service: AccessibilityService,
    private val previousPackageProvider: () -> String? = { null },
) {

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
            GestureAction.PREVIOUS_APP -> openPreviousApp()
            GestureAction.OPEN_FILE -> openFile(choice)
        }
    }

    private fun openApp(packageName: String) {
        if (packageName.isBlank()) return
        val intent = service.packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
    }

    /**
     * Application précédente : déduite des seuls changements de fenêtre
     * reçus par le service (aucune lecture de contenu). Si aucune
     * application précédente n'est encore connue, on le dit à l'utilisateur
     * plutôt que de ne rien faire en silence.
     */
    private fun openPreviousApp() {
        val previous = previousPackageProvider()
        if (previous.isNullOrBlank() || previous == service.packageName) {
            toast("Aucune application précédente connue pour le moment")
            return
        }
        val intent = service.packageManager.getLaunchIntentForPackage(previous)
        if (intent == null) {
            toast("Application précédente introuvable")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
            .onFailure { toast("Impossible d'ouvrir l'application précédente") }
    }

    /**
     * Raccourci vers un fichier choisi via le sélecteur système. L'URI
     * persistante a été accordée au moment du choix ; si le fichier a été
     * déplacé, supprimé ou si l'accès a été révoqué, on prévient proprement.
     */
    private fun openFile(choice: ActionChoice) {
        val uri = runCatching { Uri.parse(choice.packageName) }.getOrNull()
        if (uri == null || choice.packageName.isBlank()) {
            toast("Aucun fichier associé à ce raccourci")
            return
        }
        val type = runCatching { service.contentResolver.getType(uri) }.getOrNull()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, type ?: "*/*")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        runCatching { service.startActivity(intent) }
            .onFailure {
                toast("Fichier inaccessible : il a peut-être été déplacé ou supprimé")
            }
    }

    private fun toast(message: String) {
        Toast.makeText(service, message, Toast.LENGTH_SHORT).show()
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
