/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Fenêtre du filtre d'écran (#13) : voile plein écran statique,
 * inspiré du mode Android « Encore moins lumineux ».
 *
 * Sécurité tactile (BUG-005, tactile totalement bloqué) : c'est la
 * seule fenêtre plein écran d'Ocelys, donc les garde-fous sont
 * maximaux et permanents — FLAG_NOT_TOUCHABLE (aucun toucher capté,
 * jamais, aucun mode déplacement), FLAG_NOT_FOCUSABLE,
 * FLAG_NOT_TOUCH_MODAL. La vue n'a aucun écouteur tactile. Même si
 * elle restait attachée par erreur, elle ne peut bloquer ni le
 * tactile ni le focus ; l'intensité plafonnée (80 %) garde l'écran
 * lisible pour l'éteindre depuis les réglages.
 *
 * Batterie : vue Android simple (pas de Compose), couleur unie,
 * aucun minuteur, aucune animation, aucun redessin tant que les
 * réglages ne changent pas. Retrait par l'hôte : désactivation,
 * écran éteint/AOD, arrêt d'urgence Haut-Bas-Haut-Bas, arrêt ou
 * déliaison du service, et avant une capture épinglée (le voile ne
 * doit pas teinter la capture). Aucune permission nouvelle :
 * TYPE_ACCESSIBILITY_OVERLAY comme les autres surfaces, pas de
 * SYSTEM_ALERT_WINDOW supplémentaire.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.agupta07505.smartisland.model.ScreenFilterSettings
import com.agupta07505.smartisland.util.runCatchingLogged

class ScreenFilterOverlayController(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var view: View? = null
    private var params: WindowManager.LayoutParams? = null
    private var lastKey: List<Any?>? = null

    /**
     * Aligne le voile sur les réglages. Appelé par l'hôte à chaque
     * reconstruction ; si rien n'a changé et que la fenêtre est
     * attachée, on ne touche à rien (aucun redessin).
     */
    fun update(settings: ScreenFilterSettings) {
        if (!settings.showing) {
            removeAll()
            return
        }
        val metrics = context.resources.displayMetrics
        val key = listOf<Any?>(
            settings.argb(), metrics.widthPixels, metrics.heightPixels
        )
        if (key == lastKey && view?.parent != null) return
        lastKey = key
        val veil = view ?: View(context).also { view = it }
        veil.setBackgroundColor(settings.argb())
        val layout = params ?: WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Jamais tactile, jamais focalisable : le voile est
            // traversant en permanence, sans exception.
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).also { params = it }
        layout.gravity = Gravity.TOP or Gravity.START
        layout.x = 0
        layout.y = 0
        if (veil.parent == null) {
            runCatchingLogged(TAG, "Screen filter addView failed") {
                windowManager.addView(veil, layout)
            }
        } else {
            runCatchingLogged(TAG, "Screen filter updateView failed") {
                windowManager.updateViewLayout(veil, layout)
            }
        }
    }

    /** Retire le voile immédiatement (urgence, écran éteint, arrêt). */
    fun removeAll() {
        lastKey = null
        val veil = view ?: return
        if (veil.parent != null) {
            runCatchingLogged(TAG, "Screen filter removeView failed") {
                windowManager.removeView(veil)
            }
        }
    }

    /**
     * Oublie la signature : la prochaine mise à jour réattache le
     * voile même si les réglages n'ont pas changé (rotation,
     * reconnexion du service, réactivation après urgence).
     */
    fun invalidate() {
        lastKey = null
    }

    private companion object {
        const val TAG = "ScreenFilterOverlay"
    }
}
