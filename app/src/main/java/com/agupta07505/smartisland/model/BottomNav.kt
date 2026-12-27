/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Issue #52 : choix des onglets de la barre de navigation du bas,
 * parmi tous les menus de l'application (onglets racine et écrans
 * de détail), comme l'option Démo actuelle mais généralisée.
 * Logique pure, sans Android : le catalogue (libellés, icônes,
 * destinations) vit côté interface, ici seulement les identifiants
 * stables et les garde-fous.
 *
 * Garde-fous, pour ne jamais casser la navigation ni perdre les
 * réglages : entre [MIN_ITEMS] et [MAX_ITEMS] onglets, et au moins
 * un onglet « ancre » (Accueil ou Paramètres) toujours présent —
 * c'est par eux que ce menu de personnalisation reste retrouvable.
 * L'ordre d'affichage est celui du catalogue, pas l'ordre de
 * cochage : aucun réordonnancement à entretenir.
 *
 * Chaîne vide = jamais personnalisé : la barre historique
 * (Accueil, Démo si l'option démo est active, Paramètres) est
 * strictement préservée, y compris pour les sauvegardes anciennes
 * qui ne connaissent pas ce réglage.
 */

package com.agupta07505.smartisland.model

object BottomNav {

    const val MIN_ITEMS = 2
    const val MAX_ITEMS = 5

    /** Onglets racine, identifiants persistés, ne pas renommer. */
    const val TAB_STUDIO = "tab:Studio"
    const val TAB_POSITION = "tab:Position"
    const val TAB_DEMO = "tab:Demo"
    const val TAB_SETTINGS = "tab:Settings"

    /** Préfixe des écrans de détail : « detail:<nom de section> ». */
    const val DETAIL_PREFIX = "detail:"

    fun detailId(sectionName: String): String = DETAIL_PREFIX + sectionName

    /** Ancres : au moins une doit rester dans la barre. */
    val ANCHORS: Set<String> = setOf(TAB_STUDIO, TAB_SETTINGS)

    /** Barre historique, selon l'option démo existante. */
    fun legacyItems(showDemoSection: Boolean): List<String> =
        if (showDemoSection) {
            listOf(TAB_STUDIO, TAB_DEMO, TAB_SETTINGS)
        } else {
            listOf(TAB_STUDIO, TAB_SETTINGS)
        }

    /**
     * Lecture tolérante d'une liste stockée/importée : identifiants
     * inconnus écartés, doublons retirés, ordre du catalogue
     * appliqué, plafond [MAX_ITEMS]. Une liste vide, trop courte
     * ou sans ancre retombe sur la barre historique plutôt que de
     * laisser une barre inutilisable.
     */
    fun sanitize(
        stored: String?,
        catalogIds: List<String>,
        showDemoSection: Boolean
    ): List<String> {
        if (stored.isNullOrBlank()) return legacyItems(showDemoSection)
        val wanted = stored.split(',').map { it.trim() }.toSet()
        val items = catalogIds.filter { it in wanted }.take(MAX_ITEMS)
        if (items.size < MIN_ITEMS || items.none { it in ANCHORS }) {
            return legacyItems(showDemoSection)
        }
        return items
    }

    /** Vrai si l'utilisateur a personnalisé sa barre. */
    fun isCustomized(stored: String?): Boolean = !stored.isNullOrBlank()

    fun encode(items: List<String>): String = items.joinToString(",")

    /**
     * Coche/décoche un onglet en respectant les garde-fous.
     * Retourne la nouvelle liste (ordre du catalogue), ou null si
     * le changement est refusé : dépasser [MAX_ITEMS], descendre
     * sous [MIN_ITEMS], retirer la dernière ancre, ou identifiant
     * hors catalogue. L'interface explique le refus, rien ne
     * change en silence.
     */
    fun toggle(
        current: List<String>,
        id: String,
        catalogIds: List<String>
    ): List<String>? {
        if (id !in catalogIds) return null
        val next = if (id in current) {
            if (current.size <= MIN_ITEMS) return null
            val remaining = current - id
            if (remaining.none { it in ANCHORS }) return null
            remaining
        } else {
            if (current.size >= MAX_ITEMS) return null
            current + id
        }
        return catalogIds.filter { it in next }
    }

    /** Pourquoi un cochage/décochage serait refusé, pour l'interface. */
    enum class Refusal { Unknown, TooMany, TooFew, LastAnchor }

    fun refusalFor(
        current: List<String>,
        id: String,
        catalogIds: List<String>
    ): Refusal? {
        if (id !in catalogIds) return Refusal.Unknown
        return if (id in current) {
            when {
                current.size <= MIN_ITEMS -> Refusal.TooFew
                (current - id).none { it in ANCHORS } -> Refusal.LastAnchor
                else -> null
            }
        } else {
            if (current.size >= MAX_ITEMS) Refusal.TooMany else null
        }
    }
}
