/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Favoris et actions récentes du catalogue mutualisé (1.0.0-refonte.6),
 * partagés par tous les sélecteurs d'actions. Petites
 * SharedPreferences dédiées, exposées en StateFlow comme EdgeGestureStore.
 */

package com.agupta07505.smartisland.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ActionCatalogStore {

    private const val PREFS = "ocelys_action_catalog"
    private const val KEY_FAVORITES = "favorite_ids"
    private const val KEY_RECENTS = "recent_ids"
    private const val MAX_RECENTS = 8

    data class State(
        val favorites: Set<String> = emptySet(),
        val recents: List<String> = emptyList()
    )

    private val state = MutableStateFlow(State())
    val catalogState: StateFlow<State> = state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context): State {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    val prefs = context.applicationContext
                        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    state.value = State(
                        favorites = prefs.getStringSet(KEY_FAVORITES, emptySet())
                            ?.toSet() ?: emptySet(),
                        recents = prefs.getString(KEY_RECENTS, "")
                            ?.split("\n")?.filter { it.isNotBlank() } ?: emptyList()
                    )
                    loaded = true
                }
            }
        }
        return state.value
    }

    fun toggleFavorite(context: Context, id: String) {
        load(context)
        val favorites = state.value.favorites.toMutableSet()
        if (!favorites.add(id)) favorites.remove(id)
        state.value = state.value.copy(favorites = favorites)
        prefs(context).edit().putStringSet(KEY_FAVORITES, favorites).apply()
    }

    fun recordRecent(context: Context, id: String) {
        load(context)
        val recents = (listOf(id) + state.value.recents.filter { it != id })
            .take(MAX_RECENTS)
        state.value = state.value.copy(recents = recents)
        prefs(context).edit().putString(KEY_RECENTS, recents.joinToString("\n")).apply()
    }

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
