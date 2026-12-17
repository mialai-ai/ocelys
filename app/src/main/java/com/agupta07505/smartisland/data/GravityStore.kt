/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.GravitySettings
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance gravité/animations : JSON tolérant dans des
 * SharedPreferences dédiées, exposé en [StateFlow] (même principe
 * que les épingles). Export/import inclus dans la sauvegarde.
 */
object GravityStore {

    private const val PREFS = "ocelys_gravity"
    private const val KEY_JSON = "gravity_json"

    private val state = MutableStateFlow(GravitySettings.Default)
    val settings: StateFlow<GravitySettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): GravitySettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { GravitySettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: GravitySettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }
}
