// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper

/**
 * État et bascule de la lampe torche, partagés entre l'action « Lampe
 * torche » des gestes/boutons et le module torche de la Smart Island.
 * L'état réel est suivi via le callback système, donc une bascule faite
 * depuis les réglages rapides Android est aussi reflétée dans l'île.
 */
object TorchController {

    @Volatile
    var isOn: Boolean = false
        private set

    private var cameraId: String? = null
    private var registered = false
    private val listeners = mutableSetOf<() -> Unit>()

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyListeners() {
        listeners.toList().forEach { runCatching { it() } }
    }

    private fun manager(context: Context): CameraManager =
        context.applicationContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private fun ensureRegistered(context: Context) {
        if (registered) return
        registered = true
        runCatching {
            manager(context).registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(id: String, enabled: Boolean) {
                        if (cameraId == null || id == cameraId) {
                            isOn = enabled
                            notifyListeners()
                        }
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
    }

    private fun findCameraId(context: Context): String? {
        cameraId?.let { return it }
        val manager = manager(context)
        val found = runCatching {
            manager.cameraIdList.firstOrNull { id ->
                val characteristics = manager.getCameraCharacteristics(id)
                characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    characteristics.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
        cameraId = found
        return found
    }

    fun toggle(context: Context) {
        ensureRegistered(context)
        val id = findCameraId(context) ?: return
        val target = !isOn
        runCatching { manager(context).setTorchMode(id, target) }
            .onSuccess {
                isOn = target
                notifyListeners()
            }
    }

    /** À appeler quand l'île s'affiche pour suivre l'état système. */
    fun observe(context: Context) {
        ensureRegistered(context)
        findCameraId(context)
    }
}
