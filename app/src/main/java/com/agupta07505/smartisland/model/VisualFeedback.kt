/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Retour visuel au choix (idée 36) : un style commun optionnel pour
 * les gestes de bord, les éléments flottants, les gestes deux doigts
 * et l'île, en réutilisant les styles existants (pilule classique,
 * anneau halo, points rebond, aucun) plus l'onde. Réglage global +
 * exceptions par famille, par zone/élément (existantes) et par
 * surface deux doigts.
 *
 * Migration sans perte : tant qu'aucun style commun n'a été choisi
 * ([globalStyle] null), chaque famille garde exactement son réglage
 * d'avant — animation des gestes de bord, animation des éléments,
 * style de la surface hôte pour le deux doigts, aucun retour pour
 * l'île. Choisir un style commun l'applique partout où il n'y a pas
 * d'exception ; les exceptions existantes (zone, élément) restent
 * prioritaires et ne sont jamais écrasées.
 */

package com.agupta07505.smartisland.model

import org.json.JSONObject

/** Familles de surfaces qui partagent le retour visuel. */
enum class FeedbackFamily { Edge, Elements, TwoFinger, Island }

data class VisualFeedbackSettings(
    /** Style commun choisi ; null = pas encore choisi (réglages par famille). */
    val globalStyle: GestureAnimation? = null,
    /** Exceptions par famille (nom FeedbackFamily -> nom GestureAnimation). */
    val familyOverrides: Map<String, String> = emptyMap(),
    /**
     * Exceptions deux doigts par surface (clé TwoFingerSurfaceKey ->
     * nom GestureAnimation). Prime sur l'exception de famille.
     */
    val twoFingerSurfaceOverrides: Map<String, String> = emptyMap()
) {
    fun familyOverride(family: FeedbackFamily): GestureAnimation? =
        GestureAnimation.entries.firstOrNull {
            it.name == familyOverrides[family.name]
        }

    fun twoFingerSurfaceOverride(surfaceKey: String): GestureAnimation? =
        GestureAnimation.entries.firstOrNull {
            it.name == twoFingerSurfaceOverrides[surfaceKey]
        }

    /**
     * Style effectif : exception précise (zone, élément, surface deux
     * doigts), sinon exception de famille, sinon style commun, sinon
     * le réglage historique de la famille ([legacy]).
     */
    fun resolve(
        family: FeedbackFamily,
        legacy: GestureAnimation,
        specific: GestureAnimation? = null
    ): GestureAnimation =
        specific ?: familyOverride(family) ?: globalStyle ?: legacy

    fun withGlobalStyle(style: GestureAnimation?): VisualFeedbackSettings =
        copy(globalStyle = style)

    fun withFamilyOverride(
        family: FeedbackFamily,
        style: GestureAnimation?
    ): VisualFeedbackSettings = copy(
        familyOverrides = if (style == null) {
            familyOverrides - family.name
        } else {
            familyOverrides + (family.name to style.name)
        }
    )

    fun withTwoFingerSurfaceOverride(
        surfaceKey: String,
        style: GestureAnimation?
    ): VisualFeedbackSettings = copy(
        twoFingerSurfaceOverrides = if (style == null) {
            twoFingerSurfaceOverrides - surfaceKey
        } else {
            twoFingerSurfaceOverrides + (surfaceKey to style.name)
        }
    )

    fun toJson(): JSONObject = JSONObject().apply {
        globalStyle?.let { put("globalStyle", it.name) }
        put("familyOverrides", JSONObject().apply {
            familyOverrides.forEach { (family, style) -> put(family, style) }
        })
        put("twoFingerSurfaceOverrides", JSONObject().apply {
            twoFingerSurfaceOverrides.entries
                .filter { TwoFingerSurfaceKey.isValid(it.key) }
                .take(MAX_SURFACE_OVERRIDES)
                .forEach { (surface, style) -> put(surface, style) }
        })
    }

    companion object {
        val Default = VisualFeedbackSettings()
        const val MAX_SURFACE_OVERRIDES = 64

        /** Lecture tolérante : clés et styles inconnus ignorés, borné. */
        fun fromJson(json: JSONObject?): VisualFeedbackSettings {
            if (json == null) return Default
            val validStyles = GestureAnimation.entries.map { it.name }.toSet()
            fun styleMap(
                key: String,
                validKeys: (String) -> Boolean
            ): Map<String, String> {
                val obj = json.optJSONObject(key) ?: return emptyMap()
                return obj.keys().asSequence()
                    .filter { validKeys(it) }
                    .take(MAX_SURFACE_OVERRIDES)
                    .mapNotNull { entryKey ->
                        val value = obj.optString(entryKey, "")
                        if (value in validStyles) entryKey to value else null
                    }
                    .toMap()
            }
            return VisualFeedbackSettings(
                globalStyle = GestureAnimation.entries.firstOrNull {
                    it.name == json.optString("globalStyle", "")
                },
                familyOverrides = styleMap("familyOverrides") { key ->
                    FeedbackFamily.entries.any { it.name == key }
                },
                twoFingerSurfaceOverrides = styleMap(
                    "twoFingerSurfaceOverrides"
                ) { TwoFingerSurfaceKey.isValid(it) }
            )
        }
    }
}
