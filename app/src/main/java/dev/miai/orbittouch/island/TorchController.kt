// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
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

    /** Niveau d'intensité courant en pourcentage, si le matériel le dit. */
    @Volatile
    var strengthPercent: Int? = null
        private set

    /** Intensité réglable supportée (Android 13+ et matériel compatible). */
    @Volatile
    var strengthSupported: Boolean = false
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

                    // Android 13+ ; méthode absente des anciennes versions,
                    // simplement jamais appelée par le système dans ce cas.
                    override fun onTorchStrengthLevelChanged(id: String, newLevel: Int) {
                        if (cameraId == null || id == cameraId) {
                            strengthPercent = levelToPercent(context, id, newLevel)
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

    fun toggle(context: Context, strengthPercentWanted: Float? = null) {
        ensureRegistered(context)
        val id = findCameraId(context) ?: return
        val target = !isOn
        if (target && strengthPercentWanted != null) {
            if (applyStrength(context, id, strengthPercentWanted)) return
        }
        runCatching { manager(context).setTorchMode(id, target) }
            .onSuccess {
                isOn = target
                notifyListeners()
            }
    }

    /**
     * Allume ou ajuste la torche au niveau demandé (Android 13+,
     * turnOnTorchWithStrengthLevel). Repli propre : false si le matériel
     * ou la version ne le permet pas, l'appelant bascule en mode simple.
     */
    fun setStrength(context: Context, percent: Float): Boolean {
        ensureRegistered(context)
        val id = findCameraId(context) ?: return false
        return applyStrength(context, id, percent)
    }

    private fun maxLevel(context: Context, id: String): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return 1
        return runCatching {
            manager(context).getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL) ?: 1
        }.getOrDefault(1)
    }

    private fun levelToPercent(context: Context, id: String, level: Int): Int? {
        val max = maxLevel(context, id)
        if (max <= 1) return null
        return ((level - 1) * 100f / (max - 1)).toInt().coerceIn(0, 100)
    }

    private fun applyStrength(context: Context, id: String, percent: Float): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val max = maxLevel(context, id)
        strengthSupported = max > 1
        if (max <= 1) return false
        val level = (1 + (percent.coerceIn(0f, 100f) / 100f) * (max - 1))
            .toInt().coerceIn(1, max)
        return runCatching {
            manager(context).turnOnTorchWithStrengthLevel(id, level)
        }.onSuccess {
            isOn = true
            strengthPercent = percent.toInt().coerceIn(0, 100)
            notifyListeners()
        }.isSuccess
    }

    /** À appeler quand l'île s'affiche pour suivre l'état système. */
    fun observe(context: Context) {
        ensureRegistered(context)
        val id = findCameraId(context) ?: return
        strengthSupported = maxLevel(context, id) > 1
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                strengthPercent = levelToPercent(
                    context, id, manager(context).getTorchStrengthLevel(id),
                )
            }
        }
    }
}
