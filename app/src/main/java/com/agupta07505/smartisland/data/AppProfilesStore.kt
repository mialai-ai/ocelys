/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.AppProfilesSettings
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance des exceptions par application, sur le même principe que
 * les gestes/éléments/outils : JSON tolérant dans des
 * SharedPreferences dédiées, exposé en [StateFlow] pour l'écran de
 * réglages et les services (même processus, aucun polling). Le service
 * applique donc un changement dès l'enregistrement, sans redémarrage.
 */
object AppProfilesStore {

    private const val PREFS = "ocelys_app_profiles"
    private const val KEY_JSON = "app_profiles_json"

    private val state = MutableStateFlow(AppProfilesSettings.Default)
    val settings: StateFlow<AppProfilesSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): AppProfilesSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { AppProfilesSettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: AppProfilesSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }
}

/**
 * Application au premier plan, telle que le service d'accessibilité
 * existant la détecte déjà pour l'île (événements de fenêtre). Partagée
 * en mémoire pour les lecteurs qui n'ont pas ce suivi : décision
 * d'ouverture en grand du service de notifications, panneaux.
 * Aucun usage-stats, aucune permission nouvelle, rien n'est conservé
 * sur disque.
 */
object ForegroundPackageStore {
    private val state = MutableStateFlow<String?>(null)
    val packageName: StateFlow<String?> = state.asStateFlow()

    fun update(packageName: String?) {
        if (state.value != packageName) state.value = packageName
    }
}
