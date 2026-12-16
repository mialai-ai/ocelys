/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.ElementsSettings
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance des éléments flottants, sur le même principe que les gestes
 * de bord : JSON tolérant dans des SharedPreferences dédiées, exposé en
 * [StateFlow] pour l'écran de réglages et le service d'accessibilité
 * (même processus, aucun polling).
 */
object ElementsStore {

    private const val PREFS = "ocelys_elements"
    private const val KEY_JSON = "elements_json"

    private val state = MutableStateFlow(ElementsSettings.Default)
    val settings: StateFlow<ElementsSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): ElementsSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { ElementsSettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: ElementsSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }
}
