/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Épingles (1.2.0, phase 2) : épingler du contenu réel sans aucune
 * autorisation en plus. Pas de MediaProjection, pas de capture d'image :
 * la capture d'une zone d'écran exigerait soit un consentement système
 * nouveau (MediaProjection), soit d'activer canTakeScreenshot, une
 * capacité sensible nouvelle du service d'accessibilité. Ni l'un ni
 * l'autre n'est fait ici. Le contenu vient de sources déjà accordées :
 * texte visible ou sélectionné lu dans les nœuds d'accessibilité
 * (canRetrieveWindowContent déjà actif pour l'île), presse-papiers lu
 * depuis le panneau focalisé, notes et tâches Ocelys, texte libre, lien.
 *
 * Tout est optionnel et désactivé par défaut. Plafonds : 24 épingles
 * conservées, 6 flottantes visibles en même temps (chaque fenêtre est
 * bornée à sa surface, voir service/PinsOverlay.kt). L'export de
 * sauvegarde ne contient jamais le contenu des épingles (voir
 * [PinsSettings.toBackupJson]) : seulement l'interrupteur.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Origine d'une épingle, affichée telle quelle (transparence). */
enum class PinSource { ScreenText, Selection, Clipboard, Note, Task, Manual, Link }

data class PinItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val text: String = "",
    val source: PinSource = PinSource.Manual,
    /** Paquet de l'app d'origine si connu (texte d'écran), sinon vide. */
    val sourcePackage: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
    /** Position du centre, en pour cent de l'écran. */
    val xPercent: Float = 78f,
    val yPercent: Float = 30f,
    /** Réduite en icône discrète (miniature), ou déployée en carte. */
    val collapsed: Boolean = false,
    /** Affichée en flottant ; sinon seulement dans la liste. */
    val floating: Boolean = true
) {
    val isLink: Boolean
        get() = text.trim().let {
            it.startsWith("https://", ignoreCase = true) ||
                it.startsWith("http://", ignoreCase = true)
        } && !text.trim().contains(' ') && !text.trim().contains('\n')

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("text", text)
        put("source", source.name)
        put("sourcePackage", sourcePackage)
        put("createdAtMs", createdAtMs)
        put("xPercent", xPercent.toDouble())
        put("yPercent", yPercent.toDouble())
        put("collapsed", collapsed)
        put("floating", floating)
    }

    companion object {
        const val MAX_TEXT = 4_000

        fun fromJson(json: JSONObject?): PinItem? {
            if (json == null) return null
            val text = json.optString("text", "").take(MAX_TEXT)
            if (text.isBlank()) return null
            fun percent(key: String, default: Float): Float {
                val raw = (json.opt(key) as? Number)?.toFloat() ?: default
                return if (raw.isFinite()) raw.coerceIn(0f, 100f) else default
            }
            return PinItem(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                title = json.optString("title", "").take(120),
                text = text,
                source = PinSource.entries.firstOrNull {
                    it.name == json.optString("source", "")
                } ?: PinSource.Manual,
                sourcePackage = json.optString("sourcePackage", "").take(200),
                createdAtMs = json.optLong("createdAtMs", 0L),
                xPercent = percent("xPercent", 78f),
                yPercent = percent("yPercent", 30f),
                collapsed = json.opt("collapsed") as? Boolean ?: false,
                floating = json.opt("floating") as? Boolean ?: true
            )
        }

        /** Titre par défaut : première ligne, bornée. */
        fun titleFrom(text: String): String =
            text.lineSequence().firstOrNull().orEmpty().trim().take(60)
    }
}

data class PinsSettings(
    /** Interrupteur général : désactivé par défaut, épingles conservées si éteint. */
    val enabled: Boolean = false,
    val pins: List<PinItem> = emptyList()
) {
    val floatingPins: List<PinItem>
        get() = if (!enabled) emptyList()
        else pins.filter { it.floating }.take(MAX_FLOATING)

    /**
     * Ajoute une épingle en tête. Au-delà de [MAX_PINS], les plus
     * anciennes non flottantes partent d'abord ; si tout flotte, la plus
     * ancienne part. Jamais d'échec silencieux côté appelant : il
     * compare les tailles s'il veut prévenir.
     */
    fun withPin(pin: PinItem): PinsSettings {
        var next = listOf(pin) + pins.filterNot { it.id == pin.id }
        // Plafond flottant : la nouvelle épingle peut flotter, les
        // flottantes au-delà du plafond repassent en liste seulement.
        var floatingSeen = 0
        next = next.map { item ->
            if (!item.floating) item else {
                floatingSeen++
                if (floatingSeen > MAX_FLOATING) item.copy(floating = false) else item
            }
        }
        if (next.size > MAX_PINS) {
            val overflow = next.size - MAX_PINS
            val dropIds = (next.asReversed().filter { !it.floating } +
                next.asReversed().filter { it.floating })
                .take(overflow).map { it.id }.toSet()
            next = next.filterNot { it.id in dropIds }
        }
        return copy(pins = next)
    }

    fun withUpdated(pin: PinItem): PinsSettings =
        copy(pins = pins.map { if (it.id == pin.id) pin else it })

    fun without(id: String): PinsSettings =
        copy(pins = pins.filterNot { it.id == id })

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("pins", JSONArray().apply { pins.forEach { put(it.toJson()) } })
    }

    /**
     * Export de sauvegarde : aucun contenu d'épingle (texte, titre,
     * origine) ne quitte l'appareil par défaut. Seul l'interrupteur
     * voyage ; à l'import, les épingles locales sont préservées.
     */
    fun toBackupJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("pinsExcluded", true)
    }

    companion object {
        val Default = PinsSettings()
        const val MAX_PINS = 24
        const val MAX_FLOATING = 6

        fun fromJson(json: JSONObject?): PinsSettings {
            if (json == null) return Default
            val array = json.optJSONArray("pins")
            val pins = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_PINS))
                    .mapNotNull { PinItem.fromJson(array.optJSONObject(it)) }
                    .distinctBy { it.id }
            return PinsSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                pins = pins
            )
        }

        /** Import de sauvegarde : interrupteur seulement, épingles locales gardées. */
        fun fromBackupJson(json: JSONObject?, current: PinsSettings): PinsSettings {
            if (json == null) return current
            // Une sauvegarde complète (pins présents) n'est acceptée que si
            // elle vient d'un export qui les contenait explicitement ;
            // notre export ne les contient jamais.
            val array = json.optJSONArray("pins")
            if (array != null && json.opt("pinsExcluded") != true) {
                return fromJson(json)
            }
            return current.copy(
                enabled = json.opt("enabled") as? Boolean ?: current.enabled
            )
        }
    }
}
