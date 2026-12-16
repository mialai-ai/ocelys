/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License.
 */
package com.agupta07505.smartisland.data

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * BUG-005 : arrêt d'urgence des overlays (Volume haut + Volume bas
 * maintenus). Persistant : les overlays restent coupés jusqu'à
 * réactivation manuelle depuis l'application.
 */
object EmergencyStop {
    const val ACTION_REACTIVATE = "dev.miai.orbittouch.REACTIVATE_OVERLAYS"
    private const val PREFS = "ocelys_emergency"
    private const val KEY = "stopped"
    private val _stopped = MutableStateFlow(false)
    val stopped: StateFlow<Boolean> = _stopped
    @Volatile private var loaded = false

    fun isStopped(context: Context): Boolean {
        if (!loaded) {
            _stopped.value = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY, false)
            loaded = true
        }
        return _stopped.value
    }

    fun setStopped(context: Context, value: Boolean) {
        loaded = true
        _stopped.value = value
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY, value).apply()
    }

    fun requestReactivate(context: Context) {
        setStopped(context, false)
        context.sendBroadcast(
            Intent(ACTION_REACTIVATE).setPackage(context.packageName)
        )
    }
}
