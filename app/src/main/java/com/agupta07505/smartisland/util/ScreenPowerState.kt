/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * État réel de l'écran (batterie, 1.11.5) : « tout stopper écran
 * éteint » vaut aussi pour le mode « toujours afficher » (AOD).
 * En AOD, l'affichage est en DOZE/DOZE_SUSPEND et l'appareil n'est
 * pas interactif, mais certains constructeurs n'envoient pas
 * toujours ACTION_SCREEN_OFF au moment attendu. On croise donc
 * trois signaux, sans aucun sondage :
 *  - PowerManager.isInteractive (faux en veille et en AOD) ;
 *  - l'état de l'affichage principal (STATE_ON seulement = allumé,
 *    DOZE/DOZE_SUSPEND/OFF = éteint pour nous) ;
 *  - les broadcasts SCREEN_ON/SCREEN_OFF/USER_PRESENT et le
 *    DisplayListener, en ceinture-bretelles, pour réagir vite
 *    dans les deux sens (arrêt immédiat, reprise immédiate au
 *    déverrouillage sans attendre un événement d'une autre app).
 */

package com.agupta07505.smartisland.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import androidx.core.content.ContextCompat

object ScreenPowerState {

    /**
     * Vrai seulement si l'écran est réellement allumé et interactif.
     * Écran de verrouillage allumé = vrai (reprise avant déverrouillage,
     * pour un redémarrage très rapide). AOD/doze = faux.
     */
    fun isInteractiveDisplay(context: Context): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (power?.isInteractive != true) return false
        val displayManager =
            context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
            ?: return true
        return display.state == Display.STATE_ON
    }
}

/**
 * Écoute les bascules d'écran sans sondage et ne signale que les
 * vrais changements d'état interactif (dédupliqués). Le rappel est
 * invoqué sur le fil principal.
 */
class ScreenPowerWatcher(
    private val context: Context,
    private val onChange: (interactive: Boolean) -> Unit
) {
    // BUG-070 (crash à la création du service overlay) : aucun appel
    // au contexte ici. Un service Android n'est attaché qu'après son
    // constructeur ; getSystemService avant onCreate plante. L'état
    // réel est lu dans start(), jamais à la construction.
    @Volatile
    var interactive: Boolean = true
        private set

    private var registered = false
    private val handler = Handler(Looper.getMainLooper())

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            // USER_PRESENT : déverrouillage, l'écran est allumé ; on
            // revérifie quand même l'état réel avant de reprendre.
            refresh()
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) refresh()
        }
    }

    fun start() {
        if (registered) return
        registered = true
        interactive = ScreenPowerState.isInteractiveDisplay(context)
        runCatchingLogged(TAG, "Screen watcher receiver failed") {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            ContextCompat.registerReceiver(
                context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        runCatchingLogged(TAG, "Screen watcher display listener failed") {
            val displayManager =
                context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            displayManager?.registerDisplayListener(displayListener, handler)
        }
    }

    fun stop() {
        if (!registered) return
        registered = false
        runCatchingLogged(TAG, "Screen watcher unregister failed") {
            context.unregisterReceiver(receiver)
        }
        runCatchingLogged(TAG, "Screen watcher display unregister failed") {
            val displayManager =
                context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            displayManager?.unregisterDisplayListener(displayListener)
        }
    }

    /** Revérifie l'état réel ; signale seulement si ça a changé. */
    fun refresh() {
        val now = ScreenPowerState.isInteractiveDisplay(context)
        if (now == interactive) return
        interactive = now
        onChange(now)
    }

    private companion object {
        const val TAG = "ScreenPowerWatcher"
    }
}
