/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gravité et animations (1.3.0) : les éléments flottants et les
 * épingles tombent, rebondissent, puis reviennent se ranger à leur
 * place. Tout est optionnel et désactivé par défaut, y compris la
 * secousse par accéléromètre a été retirée en 1.11.5 (batterie).
 * Modèle global + exceptions : un style global, et pour chaque
 * famille (éléments, épingles) soit « comme le global », soit un
 * style propre. Les animations réduites du système sont respectées :
 * si le système les coupe, l'effet ne joue pas.
 */

package com.agupta07505.smartisland.model

import org.json.JSONObject

/** Styles de chute : doux, rebondissant, ou joueur (avec rotation). */
enum class GravityStyle { Gentle, Bounce, Playful }

data class GravitySettings(
    /** Interrupteur général : désactivé par défaut. */
    val enabled: Boolean = false,
    /**
     * Retiré en 1.11.5 (batterie) : la détection de secousse par
     * accéléromètre n'existe plus. Champ conservé pour relire les
     * anciens réglages sans crash ; toujours faux, jamais écouté.
     * L'effet se déclenche par l'action dédiée (démo, geste,
     * élément, macro), sans aucun capteur.
     */
    val shakeEnabled: Boolean = false,
    /** Style global. */
    val style: GravityStyle = GravityStyle.Bounce,
    /** Exception éléments ; null = comme le global. */
    val elementsStyleOverride: GravityStyle? = null,
    /** Exception épingles ; null = comme le global. */
    val pinsStyleOverride: GravityStyle? = null,
    /** Familles concernées, désactivables séparément. */
    val applyToElements: Boolean = true,
    val applyToPins: Boolean = true,
    /** Intensité globale de la chute, en pour cent. */
    val intensityPercent: Float = 100f
) {
    val elementsStyle: GravityStyle get() = elementsStyleOverride ?: style
    val pinsStyle: GravityStyle get() = pinsStyleOverride ?: style

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("shakeEnabled", shakeEnabled)
        put("style", style.name)
        elementsStyleOverride?.let { put("elementsStyleOverride", it.name) }
        pinsStyleOverride?.let { put("pinsStyleOverride", it.name) }
        put("applyToElements", applyToElements)
        put("applyToPins", applyToPins)
        put("intensityPercent", intensityPercent.toDouble())
    }

    companion object {
        val Default = GravitySettings()

        fun fromJson(json: JSONObject?): GravitySettings {
            if (json == null) return Default
            fun style(key: String): GravityStyle? =
                GravityStyle.entries.firstOrNull { it.name == json.optString(key, "") }
            val intensity = (json.opt("intensityPercent") as? Number)?.toFloat()
            return GravitySettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                // Ancien réglage secousse : ignoré proprement (retiré en 1.11.5).
                shakeEnabled = false,
                style = style("style") ?: GravityStyle.Bounce,
                elementsStyleOverride = style("elementsStyleOverride"),
                pinsStyleOverride = style("pinsStyleOverride"),
                applyToElements = json.opt("applyToElements") as? Boolean ?: true,
                applyToPins = json.opt("applyToPins") as? Boolean ?: true,
                intensityPercent = if (intensity != null && intensity.isFinite()) {
                    intensity.coerceIn(40f, 180f)
                } else 100f
            )
        }
    }
}
