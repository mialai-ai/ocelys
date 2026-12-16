/*
 * Orbit Touch — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.EdgeGestureSettings
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance des gestes de bord, séparée des réglages de l'île pour ne
 * rien risquer sur le chemin testé : un JSON tolérant (format 0.9.0) dans
 * des SharedPreferences dédiées, exposé en [StateFlow] pour l'écran de
 * réglages et le service d'accessibilité (même processus, aucun polling).
 */
object EdgeGestureStore {

    private const val PREFS = "orbit_edge_gestures"
    private const val KEY_JSON = "gestures_json"

    private val state = MutableStateFlow(EdgeGestureSettings.Default)
    val settings: StateFlow<EdgeGestureSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): EdgeGestureSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { EdgeGestureSettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: EdgeGestureSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }
}
