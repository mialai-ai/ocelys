/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-011 : fine bande flottante de statistiques locales
 * (température batterie, niveau, RAM, stockage, CPU si lisible).
 * Optionnelle et désactivée par défaut ; contenu, position et
 * opacité (exception du global des panneaux) personnalisables.
 * DEMANDE-016 : affichage en ligne ou en colonne, déplacement au
 * double clic sur la bande, position libre mémorisée par
 * application au premier plan (repli : position globale).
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

/** Sens d'affichage des statistiques (DEMANDE-016). */
enum class StatsStripOrientation { Row, Column }

/** Ancrage fenêtre résolu, sans type Android (testable en JVM). */
enum class StatsStripAnchor {
    TopStart, TopCenter, TopEnd,
    BottomStart, BottomCenter, BottomEnd
}

/** Position fenêtre effective : ancrage + décalages en pixels. */
data class StatsStripLayout(
    val anchor: StatsStripAnchor,
    val xPx: Int,
    val yPx: Int
)

/** Position libre : bord gauche/haut en pourcentage d'écran (0 à 100). */
data class StatsStripPosition(val xPercent: Float, val yPercent: Float) {

    /**
     * Issue #42 : abscisse du bord gauche de la bande.
     * Le pourcentage vise le bord gauche sur la largeur d'écran
     * (0 = collé à gauche, 100 = collé à droite), borné pour que
     * la bande reste entièrement visible. Avant, le pourcentage
     * visait le trajet possible (écran moins largeur du texte) :
     * chaque changement de largeur du texte (segment CPU qui
     * apparaît, valeur qui s'allonge) déplaçait la bande, d'où une
     * position apparemment aléatoire. Ici le bord gauche ne bouge
     * plus quand le texte change, sauf collage au bord droit.
     */
    fun leftPx(screenWidthPx: Int, bandWidthPx: Int): Int =
        anchoredPx(xPercent, screenWidthPx, bandWidthPx)

    /** Ordonnée du bord haut, même règle que [leftPx]. */
    fun topPx(screenHeightPx: Int, bandHeightPx: Int): Int =
        anchoredPx(yPercent, screenHeightPx, bandHeightPx)

    companion object {
        private fun anchoredPx(percent: Float, screenPx: Int, bandPx: Int): Int {
            val max = (screenPx - bandPx).coerceAtLeast(0)
            if (percent >= 100f) return max
            if (percent <= 0f) return 0
            return (screenPx * percent / 100f).toInt().coerceIn(0, max)
        }

        /**
         * Pourcentage à mémoriser pour un bord posé à [edgePx] :
         * inverse de [leftPx]/[topPx], avec collage franc aux deux
         * bords (0 et 100) pour survivre aux changements de taille.
         */
        fun percentFor(edgePx: Int, screenPx: Int, bandPx: Int): Float {
            if (screenPx <= 0) return 0f
            val max = (screenPx - bandPx).coerceAtLeast(0)
            return when {
                edgePx <= 0 -> 0f
                edgePx >= max -> 100f
                else -> (edgePx * 100f / screenPx).coerceIn(0f, 100f)
            }
        }
    }
}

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
     * Position libre au doigt, en pourcentage d'écran du bord
     * gauche/haut (0 = collé au bord de départ, 100 = collé au
     * bord opposé, voir StatsStripPosition.leftPx). -1 = pas de
     * position libre : le bord, l'alignement et les écarts
     * ci-dessus s'appliquent. Le pourcentage survit à la rotation
     * et au changement de largeur du texte.
     */
    val freeXPercent: Float = -1f,
    val freeYPercent: Float = -1f,
    /** Ligne (défaut historique) ou colonne (DEMANDE-016). */
    val orientation: StatsStripOrientation = StatsStripOrientation.Row,
    /**
     * Double clic sur la bande pour la déplacer (DEMANDE-016).
     * Une fenêtre traversante ne reçoit aucun toucher : activer
     * ceci rend la seule surface de la bande tactile (bornée,
     * non focalisable), un appui simple dessus est alors capté.
     * Désactivé = bande entièrement traversante comme avant,
     * déplacement seulement par le bouton des réglages.
     */
    val doubleTapMove: Boolean = true,
    /**
     * Position libre mémorisée par application au premier plan
     * (DEMANDE-016). Sans position propre, l'application utilise
     * la position globale ci-dessus ; déplacer dans une
     * application ne déplace donc pas la bande dans les autres.
     */
    val perAppPosition: Boolean = true,
    /** Positions par paquet, bornées (voir MAX_APP_POSITIONS). */
    val appPositions: Map<String, StatsStripPosition> = emptyMap()
) {
    /** Vrai si Miai a posé la bande au doigt. */
    val hasFreePosition: Boolean
        get() = freeXPercent in 0f..100f && freeYPercent in 0f..100f

    /** Revient au bord/alignement/écarts choisis. */
    fun withoutFreePosition(): StatsStripSettings =
        copy(freeXPercent = -1f, freeYPercent = -1f)

    /**
     * Position libre effective pour [packageName] : celle de
     * l'application si le mode par application est actif et
     * qu'elle en a une, sinon la position globale, sinon null
     * (bord/alignement/écarts).
     */
    fun positionFor(packageName: String?): StatsStripPosition? {
        // BUG-088 : même validation qu'à l'enregistrement. Un
        // paquet null/« null »/SystemUI/clavier hérité d'un ancien
        // réglage ne doit jamais capter la position d'une vraie
        // application ; repli global ou bord/alignement.
        if (perAppPosition && isValidPackage(packageName)) {
            appPositions[packageName]?.let { return it }
        }
        return if (hasFreePosition) {
            StatsStripPosition(freeXPercent, freeYPercent)
        } else {
            null
        }
    }

    /**
     * BUG-088 : résolution complète réglage -> fenêtre, pure et
     * testée. Position libre de l'application (ou globale) en
     * ancrage haut/gauche ; sinon bord + alignement + écarts.
     * Le contrôleur n'a plus qu'à appliquer ce résultat, et le
     * réapplique tel quel si la fenêtre a dérivé ou si un
     * déplacement précédent n'a pas été pris par le système.
     */
    fun layoutFor(
        packageName: String?,
        screenWidthPx: Int,
        screenHeightPx: Int,
        bandWidthPx: Int,
        bandHeightPx: Int,
        edgeOffsetPx: Int,
        sideOffsetPx: Int
    ): StatsStripLayout {
        positionFor(packageName)?.let { free ->
            return StatsStripLayout(
                anchor = StatsStripAnchor.TopStart,
                xPx = free.leftPx(screenWidthPx, bandWidthPx),
                yPx = free.topPx(screenHeightPx, bandHeightPx)
            )
        }
        val anchor = when (edge to alignment) {
            StatsStripEdge.Top to StatsStripAlignment.Start ->
                StatsStripAnchor.TopStart
            StatsStripEdge.Top to StatsStripAlignment.Center ->
                StatsStripAnchor.TopCenter
            StatsStripEdge.Top to StatsStripAlignment.End ->
                StatsStripAnchor.TopEnd
            StatsStripEdge.Bottom to StatsStripAlignment.Start ->
                StatsStripAnchor.BottomStart
            StatsStripEdge.Bottom to StatsStripAlignment.End ->
                StatsStripAnchor.BottomEnd
            else -> StatsStripAnchor.BottomCenter
        }
        return StatsStripLayout(
            anchor = anchor,
            xPx = if (alignment == StatsStripAlignment.Center) {
                0
            } else {
                sideOffsetPx
            },
            yPx = edgeOffsetPx
        )
    }

    /** Mémorise une position posée au doigt, bornée et plafonnée. */
    fun withMovedPosition(
        packageName: String?,
        xPercent: Float,
        yPercent: Float
    ): StatsStripSettings {
        val position = StatsStripPosition(
            xPercent.coerceIn(0f, 100f),
            yPercent.coerceIn(0f, 100f)
        )
        return if (perAppPosition && isValidPackage(packageName)) {
            val next = LinkedHashMap(appPositions)
            next.remove(packageName)
            next[packageName!!] = position
            while (next.size > MAX_APP_POSITIONS) {
                next.remove(next.keys.first())
            }
            copy(appPositions = next)
        } else {
            copy(
                freeXPercent = position.xPercent,
                freeYPercent = position.yPercent
            )
        }
    }

    /**
     * Réinitialise la position personnalisée d'UNE application
     * (demande Miai 2026-12-27) : elle repasse à la position
     * globale ou au bord/alignement, les autres applications et
     * la position globale sont intactes. Export/import suit
     * automatiquement (la carte appPositions est la source).
     */
    fun withoutAppPosition(packageName: String): StatsStripSettings =
        if (packageName in appPositions) {
            copy(appPositions = appPositions - packageName)
        } else {
            this
        }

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
        put("orientation", orientation.name)
        put("doubleTapMove", doubleTapMove)
        put("perAppPosition", perAppPosition)
        put("appPositions", JSONObject().apply {
            appPositions.entries.take(MAX_APP_POSITIONS).forEach { (pkg, pos) ->
                put(pkg, JSONArray().apply {
                    put(pos.xPercent.toDouble())
                    put(pos.yPercent.toDouble())
                })
            }
        })
    }

    companion object {
        val Default = StatsStripSettings()

        /** Plafond de positions par application conservées. */
        const val MAX_APP_POSITIONS = 64

        /** Nom de paquet plausible, borné (import tolérant). */
        fun isValidPackage(packageName: String?): Boolean =
            !packageName.isNullOrBlank() && packageName != "null" &&
                packageName != "com.android.systemui" &&
                '.' in packageName && packageName.length <= 255 &&
                packageName.all { it.isLetterOrDigit() || it == '.' || it == '_' }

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
                freeYPercent = floatOr("freeYPercent", -1f, -1f, 100f),
                orientation = StatsStripOrientation.entries.firstOrNull {
                    it.name == json.optString("orientation", "")
                } ?: StatsStripOrientation.Row,
                // Absent des anciennes sauvegardes : la demande de
                // Miai (DEMANDE-016) vaut activation, désactivable.
                doubleTapMove = json.opt("doubleTapMove") as? Boolean ?: true,
                perAppPosition = json.opt("perAppPosition") as? Boolean ?: true,
                appPositions = parseAppPositions(json.optJSONObject("appPositions"))
            )
        }

        /** Lecture tolérante : paquets invalides et valeurs hors
         * bornes écartés ou clampés, plafond respecté. */
        private fun parseAppPositions(
            json: JSONObject?
        ): Map<String, StatsStripPosition> {
            if (json == null) return emptyMap()
            val result = LinkedHashMap<String, StatsStripPosition>()
            val keys = json.keys()
            while (keys.hasNext() && result.size < MAX_APP_POSITIONS) {
                val pkg = keys.next()
                if (!isValidPackage(pkg)) continue
                val array = json.optJSONArray(pkg) ?: continue
                val x = (array.opt(0) as? Number)?.toFloat() ?: continue
                val y = (array.opt(1) as? Number)?.toFloat() ?: continue
                if (!x.isFinite() || !y.isFinite()) continue
                result[pkg] = StatsStripPosition(
                    x.coerceIn(0f, 100f),
                    y.coerceIn(0f, 100f)
                )
            }
            return result
        }
    }
}
