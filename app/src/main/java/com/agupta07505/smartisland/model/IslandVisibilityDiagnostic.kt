/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.model

/**
 * BUG-091 (île ne s'affiche plus) : dernier état de visibilité connu,
 * pour le rapport diagnostic. Valeurs et compteurs seulement, aucun
 * titre ni texte de notification. Écrit aux seuls changements d'état,
 * lu à la génération du rapport : aucun sondage, aucun coût au repos.
 */
object IslandVisibilityDiagnostic {
    @Volatile var snapshot: String = "inconnu (service île pas encore relié)"
        private set

    @Volatile var lastToggle: String = "aucune bascule enregistrée"
        private set

    @Volatile var lastRecovery: String = "aucune réactivation enregistrée"
        private set

    @Volatile var windowState: String = "fenêtre inconnue"
        private set

    fun update(value: String) {
        snapshot = value
    }

    fun recordToggle(value: String) {
        lastToggle = value
    }

    fun recordRecovery(value: String) {
        lastRecovery = value
    }

    fun recordWindow(value: String) {
        windowState = value
    }

    fun reportLine(): String =
        "islandVisibility=[$snapshot] lastPillToggle=[$lastToggle] " +
            "lastIslandRecovery=[$lastRecovery] islandWindow=[$windowState]"
}

/** Résultat d'un appui long de bascule pilule/widgets/notifications. */
enum class PillToggleOutcome {
    /** Widgets au repos affichés, notifications rangées : les révéler. */
    RevealStoredCards,

    /** Cartes actives affichées : masquer la pilule active, widgets à la place. */
    HideActivePill,

    /** Pilule masquée : la rétablir. */
    RestorePill,

    /** Widgets affichés, aucune notification rangée : rester, ne jamais disparaître. */
    StayOnWidgets
}

object PillToggleRules {
    /**
     * BUG-091 : basculer depuis les widgets au repos ne doit jamais
     * faire disparaître l'île. Avant, l'appui long posait
     * pillHidden=true alors qu'aucune carte n'était visible : le
     * contenu (widgets compris) était suspendu et seule une cible
     * tactile invisible restait, sans appui long de retour.
     */
    fun decide(
        pillHidden: Boolean,
        visibleCards: Int,
        hasStoredCards: Boolean
    ): PillToggleOutcome = when {
        pillHidden -> PillToggleOutcome.RestorePill
        visibleCards > 0 -> PillToggleOutcome.HideActivePill
        hasStoredCards -> PillToggleOutcome.RevealStoredCards
        else -> PillToggleOutcome.StayOnWidgets
    }
}
