/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-011 : fine bande flottante de statistiques locales
 * (température batterie, niveau, RAM, stockage, CPU si lisible).
 * Optionnelle et désactivée par défaut ; contenu, position et
 * opacité (exception du global des panneaux) personnalisables.
 * Aucune permission nouvelle, aucune donnée ne quitte le téléphone :
 * les valeurs sont lues localement et jamais conservées.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject

/** Statistique affichable dans la bande ; l'ordre est celui d'affichage. */
enum class StatsStripItem {
    BatteryTemperature,
    BatteryLevel,
    Ram,
    Storage,
    Cpu
}

/** Bord d'ancrage de la bande. */
enum class StatsStripEdge { Top, Bottom }

/** Alignement horizontal de la bande. */
enum class StatsStripAlignment { Start, Center, End }

data class StatsStripSettings(
    /** Interrupteur maître : désactivée par défaut, rien d'imposé. */
    val enabled: Boolean = false,
    /** Contenu choisi ; au moins un élément reste toujours coché. */
    val items: List<StatsStripItem> = listOf(
        StatsStripItem.BatteryTemperature,
        StatsStripItem.Ram
    ),
    val edge: StatsStripEdge = StatsStripEdge.Bottom,
    val alignment: StatsStripAlignment = StatsStripAlignment.Center,
    /** Écart au bord choisi, en dp (0 à 240). */
    val edgeOffsetDp: Float = 12f,
    /** Écart au bord latéral pour les alignements gauche/droite, en dp. */
    val sideOffsetDp: Float = 8f,
    /** Taille du texte, en sp (9 à 16) : la bande reste très fine. */
    val textSizeSp: Float = 11f,
    /**
     * Rythme de rafraîchissement en secondes (2, 5, 10 ou 30).
     * Le minuteur ne tourne que bande visible et écran allumé.
     */
    val refreshSeconds: Float = 5f,
    /**
     * Position libre au doigt, en pourcentage du trajet possible
     * (0 = bord gauche/haut, 100 = bord droit/bas). -1 = pas de
     * position libre : le bord, l'alignement et les écarts
     * ci-dessus s'appliquent. Le pourcentage survit à la rotation
     * et au changement de largeur du texte.
     */
    val freeXPercent: Float = -1f,
    val freeYPercent: Float = -1f
) {
    /** Vrai si Miai a posé la bande au doigt. */
    val hasFreePosition: Boolean
        get() = freeXPercent in 0f..100f && freeYPercent in 0f..100f

    /** Revient au bord/alignement/écarts choisis. */
    fun withoutFreePosition(): StatsStripSettings =
        copy(freeXPercent = -1f, freeYPercent = -1f)

    /** Contenu effectif, dans l'ordre fixe d'affichage, jamais vide. */
    val effectiveItems: List<StatsStripItem>
        get() = StatsStripItem.entries.filter { it in items }
            .ifEmpty { listOf(StatsStripItem.BatteryTemperature) }

    /** Coche/décoche un élément ; le dernier coché ne peut pas partir. */
    fun withItem(item: StatsStripItem, shown: Boolean): StatsStripSettings {
        val next = if (shown) {
            (items + item).distinct()
        } else {
            items - item
        }
        return if (next.isEmpty()) this else copy(items = next)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("items", JSONArray().apply {
            effectiveItems.forEach { put(it.name) }
        })
        put("edge", edge.name)
        put("alignment", alignment.name)
        put("edgeOffsetDp", edgeOffsetDp.toDouble())
        put("sideOffsetDp", sideOffsetDp.toDouble())
        put("textSizeSp", textSizeSp.toDouble())
        put("refreshSeconds", refreshSeconds.toDouble())
        put("freeXPercent", freeXPercent.toDouble())
        put("freeYPercent", freeYPercent.toDouble())
    }

    companion object {
        val Default = StatsStripSettings()

        /** Rythmes proposés, du plus vif au plus économe. */
        val REFRESH_CHOICES = listOf(2f, 5f, 10f, 30f)

        /** Lecture tolérante et bornée : inconnu ignoré, valeurs clampées. */
        fun fromJson(json: JSONObject?): StatsStripSettings {
            if (json == null) return Default
            val array = json.optJSONArray("items")
            val items = if (array == null) {
                Default.items
            } else {
                (0 until minOf(array.length(), StatsStripItem.entries.size))
                    .mapNotNull { index ->
                        StatsStripItem.entries.firstOrNull {
                            it.name == array.optString(index, "")
                        }
                    }
                    .distinct()
                    .ifEmpty { Default.items }
            }
            fun floatOr(key: String, default: Float, min: Float, max: Float): Float {
                val value = (json.opt(key) as? Number)?.toFloat() ?: return default
                return if (value.isFinite()) value.coerceIn(min, max) else default
            }
            return StatsStripSettings(
                enabled = json.opt("enabled") as? Boolean ?: false,
                items = items,
                edge = StatsStripEdge.entries.firstOrNull {
                    it.name == json.optString("edge", "")
                } ?: StatsStripEdge.Bottom,
                alignment = StatsStripAlignment.entries.firstOrNull {
                    it.name == json.optString("alignment", "")
                } ?: StatsStripAlignment.Center,
                edgeOffsetDp = floatOr("edgeOffsetDp", 12f, 0f, 240f),
                sideOffsetDp = floatOr("sideOffsetDp", 8f, 0f, 120f),
                textSizeSp = floatOr("textSizeSp", 11f, 9f, 16f),
                refreshSeconds = REFRESH_CHOICES.minByOrNull { choice ->
                    kotlin.math.abs(choice - floatOr("refreshSeconds", 5f, 2f, 30f))
                } ?: 5f,
                freeXPercent = floatOr("freeXPercent", -1f, -1f, 100f),
                freeYPercent = floatOr("freeYPercent", -1f, -1f, 100f)
            )
        }
    }
}
