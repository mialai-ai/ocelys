/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Idée 58 (1.9.0) : masquage intelligent par contexte. Décision pure,
 * événementielle : aucun sondage, aucun minuteur. Les signaux viennent
 * des flux déjà présents (premier plan, plein écran, clavier,
 * orientation, verrouillage) et de la catégorie Android de l'app au
 * premier plan, lue seulement quand elle change et seulement si un
 * contexte jeu/vidéo est coché. Désactivé par défaut.
 */

package com.agupta07505.smartisland.model

/** Contexte qui peut déclencher le masquage. */
enum class ContextHideContext {
    Fullscreen,
    Keyboard,
    Landscape,
    Locked,
    ChosenApps,
    Game,
    Video
}

/** Surface Ocelys pouvant être masquée par contexte. */
enum class ContextHideSurface {
    Island,
    Gestures,
    Elements,
    Panels,
    StatsStrip
}

/** Catégorie Android de l'app au premier plan, réduite à l'utile. */
enum class ForegroundAppKind { Other, Game, Video }

object ContextHideRules {

    /**
     * Surfaces à masquer maintenant. Vide si la fonction est coupée,
     * si aucune surface n'est choisie, ou si l'app au premier plan est
     * dans les exceptions (l'exception par application explicite garde
     * le dernier mot, comme la personnalisation par app).
     * Jeu/vidéo : catégorie déclarée par l'app elle-même, souvent
     * absente ; le plein écran reste le signal le plus fiable.
     */
    fun hiddenSurfaces(
        extras: OcelysIslandExtras,
        foregroundPackage: String?,
        foregroundKind: ForegroundAppKind,
        fullscreen: Boolean,
        keyboardOpen: Boolean,
        landscape: Boolean,
        locked: Boolean
    ): Set<ContextHideSurface> {
        if (!extras.contextHideEnabled) return emptySet()
        if (extras.contextHideSurfaces.isEmpty()) return emptySet()
        if (!foregroundPackage.isNullOrBlank() &&
            foregroundPackage in extras.contextHideExemptPackages
        ) {
            return emptySet()
        }
        val active = activeContexts(
            extras, foregroundPackage, foregroundKind,
            fullscreen, keyboardOpen, landscape, locked
        )
        return if (active.isNotEmpty()) extras.contextHideSurfaces else emptySet()
    }

    /**
     * BUG-091 (île ne s'affiche plus) : contextes réellement actifs
     * maintenant, pour nommer la raison du masquage dans le
     * diagnostic au lieu de deviner entre plein écran et jeu.
     * Vide si la fonction est coupée, sans surface, ou app exceptée.
     */
    fun activeContexts(
        extras: OcelysIslandExtras,
        foregroundPackage: String?,
        foregroundKind: ForegroundAppKind,
        fullscreen: Boolean,
        keyboardOpen: Boolean,
        landscape: Boolean,
        locked: Boolean
    ): Set<ContextHideContext> {
        if (!extras.contextHideEnabled) return emptySet()
        if (extras.contextHideSurfaces.isEmpty()) return emptySet()
        if (!foregroundPackage.isNullOrBlank() &&
            foregroundPackage in extras.contextHideExemptPackages
        ) {
            return emptySet()
        }
        return extras.contextHideContexts.filter { context ->
            when (context) {
                ContextHideContext.Fullscreen -> fullscreen
                ContextHideContext.Keyboard -> keyboardOpen
                ContextHideContext.Landscape -> landscape
                ContextHideContext.Locked -> locked
                ContextHideContext.ChosenApps ->
                    !foregroundPackage.isNullOrBlank() &&
                        foregroundPackage in extras.contextHidePackages
                ContextHideContext.Game -> foregroundKind == ForegroundAppKind.Game
                ContextHideContext.Video -> foregroundKind == ForegroundAppKind.Video
            }
        }.toSet()
    }

    /** Libellé français court d'un contexte, pour le diagnostic. */
    fun label(context: ContextHideContext): String = when (context) {
        ContextHideContext.Fullscreen -> "plein écran"
        ContextHideContext.Keyboard -> "clavier"
        ContextHideContext.Landscape -> "paysage"
        ContextHideContext.Locked -> "verrouillé"
        ContextHideContext.ChosenApps -> "application choisie"
        ContextHideContext.Game -> "jeu"
        ContextHideContext.Video -> "vidéo"
    }

    /** Le détecteur plein écran doit-il tourner pour la seule idée 58 ? */
    fun wantsFullscreenSignal(extras: OcelysIslandExtras): Boolean =
        extras.contextHideEnabled &&
            ContextHideContext.Fullscreen in extras.contextHideContexts &&
            extras.contextHideSurfaces.isNotEmpty()

    /** La catégorie de l'app doit-elle être lue au changement d'app ? */
    fun wantsAppKind(extras: OcelysIslandExtras): Boolean =
        extras.contextHideEnabled &&
            extras.contextHideSurfaces.isNotEmpty() &&
            (ContextHideContext.Game in extras.contextHideContexts ||
                ContextHideContext.Video in extras.contextHideContexts)
}
