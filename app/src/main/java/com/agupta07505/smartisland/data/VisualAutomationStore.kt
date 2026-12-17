/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.VisualAutomationSettings
import com.agupta07505.smartisland.model.VisualLogEntry
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance de l'automatisation visuelle, même principe que les
 * épingles : JSON tolérant dans des SharedPreferences dédiées, exposé
 * en [StateFlow] pour l'écran de réglages et le moteur (même
 * processus, aucun polling). Règles et journal restent locaux ; seul
 * l'export manuel de sauvegarde emporte les règles, jamais le journal.
 */
object VisualAutomationStore {

    private const val PREFS = "ocelys_visual_automation"
    private const val KEY_JSON = "visual_automation_json"

    private val state = MutableStateFlow(VisualAutomationSettings.Default)
    val settings: StateFlow<VisualAutomationSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): VisualAutomationSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        quietly { VisualAutomationSettings.fromJson(JSONObject(raw)) }
                            ?.let { state.value = it }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: VisualAutomationSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
    }

    /** Ajoute une entrée au journal sans écraser un réglage concurrent. */
    fun appendLog(context: Context, entry: VisualLogEntry) {
        synchronized(this) {
            save(context, load(context).withLog(entry))
        }
    }
}
