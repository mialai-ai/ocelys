/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import com.agupta07505.smartisland.model.PinsSettings
import com.agupta07505.smartisland.util.AppLogRecorder
import com.agupta07505.smartisland.util.quietly
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Persistance des épingles, même principe que les exceptions par
 * application : JSON tolérant dans des SharedPreferences dédiées,
 * exposé en [StateFlow] pour l'écran de réglages, le panneau et les
 * fenêtres flottantes (même processus, aucun polling). Le contenu des
 * épingles reste local : jamais exporté par la sauvegarde par défaut,
 * jamais envoyé (aucun réseau dans l'app).
 */
object PinsStore {

    private const val PREFS = "ocelys_pins"
    private const val KEY_JSON = "pins_json"
    private const val TAG = "PinsStore"

    private val state = MutableStateFlow(PinsSettings.Default)
    val settings: StateFlow<PinsSettings> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): PinsSettings {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val raw = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                        .getString(KEY_JSON, null)
                    if (!raw.isNullOrBlank()) {
                        val parsed = quietly { PinsSettings.fromJson(JSONObject(raw)) }
                        if (parsed != null) {
                            state.value = parsed
                            // Images orphelines (anciennes épingles retirées,
                            // suppression interrompue) : nettoyées localement.
                            // Audit : seulement après une lecture réussie — avec
                            // un JSON illisible la liste serait vide et prunerait
                            // toutes les images des épingles existantes.
                            PinImages.prune(
                                context,
                                parsed.pins.map { it.imageFile }.toSet()
                            )
                        } else {
                            AppLogRecorder.e(TAG, "pins json unreadable, images preserved")
                        }
                    }
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun save(context: Context, settings: PinsSettings) {
        load(context)
        state.value = settings
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, settings.toJson().toString())
            .apply()
        PinImages.prune(context, settings.pins.map { it.imageFile }.toSet())
    }
}
