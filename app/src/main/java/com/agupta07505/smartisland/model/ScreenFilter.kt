/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Filtre d'écran (#13), inspiré du mode Android « Encore moins
 * lumineux » : un voile coloré translucide par-dessus l'affichage,
 * pour descendre sous la luminosité minimale du système le soir.
 * Deux interrupteurs distincts, comme la caféine : l'opt-in de la
 * fonctionnalité ([ScreenFilterSettings.enabled], désactivé par
 * défaut) et l'état courant du voile ([ScreenFilterSettings.active]).
 * L'action du catalogue ne bascule que l'état courant, et seulement
 * si l'opt-in est accordé : un geste assigné par erreur ne peut pas
 * activer la fonctionnalité tout seul.
 *
 * Garde-fous tactiles (BUG-005, tactile totalement bloqué) : la
 * fenêtre est plein écran mais FLAG_NOT_TOUCHABLE en permanence —
 * aucun toucher ne peut être capté, ni par erreur ni en mode
 * déplacement (il n'y en a pas). Intensité plafonnée à
 * [ScreenFilterSettings.MAX_INTENSITY_PERCENT] : même au maximum,
 * l'écran reste lisible et les réglages restent utilisables pour
 * éteindre le voile. Arrêt d'urgence Haut-Bas-Haut-Bas, écran
 * éteint/AOD et arrêt du service retirent la fenêtre (voir l'hôte).
 * Batterie : vue statique, aucun minuteur, aucune animation,
 * aucun capteur, aucune permission nouvelle.
 */

package com.agupta07505.smartisland.model

import org.json.JSONObject

/** Teinte du voile. Noir = « encore moins lumineux » pur. */
enum class ScreenFilterTint(val red: Int, val green: Int, val blue: Int) {
    /** Voile noir : baisse de luminosité sans changer les couleurs. */
    Black(0, 0, 0),
    /** Voile ambré chaud : réduit le bleu le soir. */
    Amber(255, 140, 0),
    /** Voile rouge sombre : lecture de nuit, préserve la vision nocturne. */
    NightRed(160, 0, 0)
}

data class ScreenFilterSettings(
    /** Opt-in de la fonctionnalité : désactivé par défaut. */
    val enabled: Boolean = false,
    /** Voile actuellement affiché (seulement si [enabled]). */
    val active: Boolean = false,
    /** Opacité du voile en pour cent, bornée à la lecture et à l'affichage. */
    val intensityPercent: Float = DEFAULT_INTENSITY_PERCENT,
    val tint: ScreenFilterTint = ScreenFilterTint.Black
) {
    /** Vrai seulement si le voile doit être à l'écran. */
    val showing: Boolean get() = enabled && active

    /** Alpha 0-255 du voile, plafonné : jamais d'écran noir illisible. */
    fun alpha(): Int {
        val percent = intensityPercent
            .takeIf { it.isFinite() }
            ?.coerceIn(MIN_INTENSITY_PERCENT, MAX_INTENSITY_PERCENT)
            ?: DEFAULT_INTENSITY_PERCENT
        return (percent * 255f / 100f).toInt().coerceIn(0, 255)
    }

    /** Couleur ARGB complète du voile (alpha + teinte). */
    fun argb(): Int =
        (alpha() shl 24) or (tint.red shl 16) or (tint.green shl 8) or tint.blue

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("active", active)
        put("intensityPercent", intensityPercent.toDouble())
        put("tint", tint.name)
    }

    companion object {
        val Default = ScreenFilterSettings()
        const val MIN_INTENSITY_PERCENT = 5f
        const val MAX_INTENSITY_PERCENT = 80f
        const val DEFAULT_INTENSITY_PERCENT = 40f

        fun fromJson(json: JSONObject?): ScreenFilterSettings {
            if (json == null) return Default
            val rawIntensity = when (val raw = json.opt("intensityPercent")) {
                is Number -> raw.toFloat()
                is String -> raw.toFloatOrNull()
                else -> null
            }
            return ScreenFilterSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                active = json.opt("active") as? Boolean ?: false,
                intensityPercent = rawIntensity
                    ?.takeIf { it.isFinite() }
                    ?.coerceIn(MIN_INTENSITY_PERCENT, MAX_INTENSITY_PERCENT)
                    ?: DEFAULT_INTENSITY_PERCENT,
                tint = ScreenFilterTint.entries.firstOrNull {
                    it.name == json.optString("tint", "")
                } ?: ScreenFilterTint.Black
            )
        }
    }
}
