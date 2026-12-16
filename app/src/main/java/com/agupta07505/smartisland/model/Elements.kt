/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Emplacement d'architecture « Éléments » (1.0.0-refonte.6) : boutons et
 * barres flottants, menu en arc et dock reviendront comme types
 * d'éléments (comme en 0.8.0), chacun assignable via le catalogue
 * d'actions mutualisé. Aucun contenu réel n'existe encore : pas d'écran,
 * pas de menu vide, pas de bouton mort. Même principe pour les profils
 * dans Sauvegarde : l'emplacement est prévu, l'UI viendra avec la fonction.
 */

package com.agupta07505.smartisland.model

/** Types d'éléments flottants prévus, désactivés par défaut le jour venu. */
enum class ElementType {
    FloatingButton,
    FloatingBar,
    ArcMenu,
    Dock
}

/** Définition d'un élément : un type et une action du catalogue partagé. */
data class ElementDefinition(
    val type: ElementType,
    val enabled: Boolean = false,
    val choice: GestureActionChoice = GestureActionChoice()
)
