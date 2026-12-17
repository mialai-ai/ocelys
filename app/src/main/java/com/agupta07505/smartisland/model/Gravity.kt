/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gravité et animations (1.3.0) : les éléments flottants et les
 * épingles tombent, rebondissent, puis reviennent se ranger à leur
 * place. Tout est optionnel et désactivé par défaut, y compris la
 * détection de secousse (capteur seulement si elle est activée).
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
     * Détection de secousse (opt-in séparé, désactivée par défaut) :
     * l'accéléromètre n'écoute que si ceci ET [enabled] sont actifs,
     * à basse fréquence, et s'arrête dès que l'un des deux s'éteint.
     * Sans elle, l'effet se déclenche par l'action dédiée (démo,
     * geste, élément, macro) sans aucun capteur.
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
                shakeEnabled = json.opt("shakeEnabled") as? Boolean ?: false,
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
