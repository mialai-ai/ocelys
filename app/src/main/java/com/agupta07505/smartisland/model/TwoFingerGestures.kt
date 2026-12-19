/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gestes à deux doigts sur les surfaces Ocelys (idée 34) : glissé
 * deux doigts dans quatre directions et appui bref deux doigts,
 * uniquement sur les fenêtres bornées existantes (zones de bord et
 * éléments flottants, poignée d'arc et dock compris). Tout est
 * optionnel et désactivé par défaut : sans l'interrupteur, le
 * second doigt est ignoré exactement comme avant. Réglage global
 * + exceptions par surface ; une exception « Aucune » désactive le
 * geste sur cette surface. Format JSON propre à Ocelys, tolérant
 * et borné, inclus dans l'export/import des outils.
 */

package com.agupta07505.smartisland.model

import org.json.JSONObject

/** Gestes deux doigts reconnus. Directions à l'écran, pas au bord. */
enum class TwoFingerGesture {
    SwipeUp, SwipeDown, SwipeLeft, SwipeRight, Tap
}

/**
 * Clés de surface stables : `edge:<BORD>:<segment>` pour une zone
 * de bord, `element:<id>` pour un élément flottant.
 */
object TwoFingerSurfaceKey {
    fun edge(zone: GestureZone): String =
        "edge:${zone.edge.name}:${zone.segment}"

    fun element(elementId: String): String = "element:$elementId"

    fun isValid(key: String): Boolean {
        val parts = key.split(":")
        return when (parts.firstOrNull()) {
            "edge" -> parts.size == 3 &&
                GestureEdge.entries.any { it.name == parts[1] } &&
                parts[2].toIntOrNull() in 0..2
            "element" -> parts.size == 2 && parts[1].isNotBlank() &&
                parts[1].length <= 64
            else -> false
        }
    }
}

/**
 * Choix deux doigts relus en tolérant : gestes inconnus ignorés,
 * actions non supportées ou d'enregistrement/rejeu de séquence
 * écartées (comme les gestes composés). Un choix « Aucune » est
 * conservé : en exception, il signifie « désactivé ici ».
 */
internal fun sanitizeTwoFingerChoices(
    raw: Map<String, GestureActionChoice>
): Map<String, GestureActionChoice> =
    TwoFingerGesture.entries.mapNotNull { gesture ->
        val choice = raw[gesture.name] ?: return@mapNotNull null
        val action = choice.action
        if (!action.supported ||
            action == GestureAction.RECORD_SEQUENCE ||
            action == GestureAction.RUN_SEQUENCE
        ) {
            null
        } else {
            gesture.name to choice
        }
    }.toMap()

internal fun twoFingerChoicesToJson(
    choices: Map<String, GestureActionChoice>
): JSONObject = JSONObject().apply {
    sanitizeTwoFingerChoices(choices).forEach { (gesture, choice) ->
        put(gesture, choice.toJson())
    }
}

internal fun twoFingerChoicesFromJson(
    json: JSONObject?
): Map<String, GestureActionChoice> {
    if (json == null) return emptyMap()
    val raw = TwoFingerGesture.entries.mapNotNull { gesture ->
        val choiceJson = json.optJSONObject(gesture.name)
            ?: return@mapNotNull null
        gesture.name to GestureActionChoice.fromJson(choiceJson)
    }.toMap()
    return sanitizeTwoFingerChoices(raw)
}
