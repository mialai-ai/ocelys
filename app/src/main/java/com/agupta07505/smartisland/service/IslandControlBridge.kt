/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-043 (panneau bas de contrôle de l'île aux pouces) : pont
 * entre le panneau (service, vues Android) et le ViewModel de
 * l'île, même patron que UtilityBridge. Le service d'overlay
 * enregistre les actions quand le ViewModel est prêt et les retire
 * à la destruction/déliaison ; le panneau ne voit qu'un instantané
 * borné et des actions explicites, jamais l'état interne complet.
 */

package com.agupta07505.smartisland.service

import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.replyTarget

/** Instantané affiché par le panneau bas, relu à chaque action. */
data class IslandControlState(
    val cards: List<IslandNotification> = emptyList(),
    val selectedIndex: Int = 0
) {
    val current: IslandNotification?
        get() = cards.getOrNull(selectedIndex.coerceIn(0, (cards.size - 1).coerceAtLeast(0)))
    val canReply: Boolean
        get() = current?.actionIntents?.replyTarget() != null
}

object IslandControlBridge {
    @Volatile var state: (() -> IslandControlState)? = null
    /** Ouvre l'île développée (cartes rangées révélées) si possible. */
    @Volatile var openIsland: (() -> Boolean)? = null
    @Volatile var next: (() -> Boolean)? = null
    @Volatile var previous: (() -> Boolean)? = null
    /** Ignore la carte courante ; l'île reste ouverte s'il en reste. */
    @Volatile var dismissCurrent: (() -> Unit)? = null
    @Volatile var openCurrent: (() -> Unit)? = null
    /** Ouvre la boîte de réponse de l'île pour la carte courante. */
    @Volatile var replyCurrent: (() -> Boolean)? = null
    /** DEMANDE-006 : tant que le panneau est ouvert, l'île ne se
     *  referme pas toute seule (compte à rebours retenu). */
    @Volatile var holdIsland: ((Boolean) -> Unit)? = null

    fun clear() {
        state = null
        openIsland = null
        next = null
        previous = null
        dismissCurrent = null
        openCurrent = null
        replyCurrent = null
        holdIsland = null
    }
}
