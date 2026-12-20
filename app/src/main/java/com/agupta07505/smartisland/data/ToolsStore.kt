/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/** Persistance des outils (macros, presse-papiers, profils, panneaux, caféine). */
object ToolsStore {

    private const val PREFS = "ocelys_tools"
    private const val KEY_JSON = "tools_json"

    private val state = MutableStateFlow(ToolsSettings.Default)
    val settings: StateFlow<ToolsSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): ToolsSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { ToolsSettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    /**
     * Lecture ciblée du seul interrupteur du panneau Breezy, pour le
     * récepteur météo : si les réglages sont déjà en mémoire, aucun
     * accès disque ; sinon, on ne lit que cette clé du JSON stocké,
     * sans construire tout [ToolsSettings] (macros, presse-papiers,
     * profils…). Même sémantique que [load] : clé absente, d'un autre
     * type ou JSON illisible = faux, comme le défaut. Ne marque pas
     * les réglages comme chargés : le premier vrai [load] relira tout.
     */
    fun breezyPanelEnabled(context: Context): Boolean {
        if (loaded) return state.value.breezyPanelEnabled
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
        if (raw.isNullOrBlank()) return false
        return quietly {
            JSONObject(raw).opt("breezyPanelEnabled") as? Boolean
        } ?: false
    }

    fun save(context: Context, settings: ToolsSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }
}
