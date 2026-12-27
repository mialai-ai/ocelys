/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Catalogue d'actions mutualisé (1.0.0-refonte.6) : un seul catalogue
 * partagé par les gestes de bord, les balayages de l'île et les futurs
 * éléments (boutons/barres, arc, dock). Les noms d'actions gestes restent
 * ceux de la 0.9.0 pour la compatibilité des sauvegardes.
 */

package com.agupta07505.smartisland.model

/** Catégories du catalogue, dans l'ordre d'affichage du sélecteur. */
enum class ActionCategory {
    Navigation,
    System,
    Media,
    Open,
    Tools,
    Island
}

/**
 * Origine d'une action du catalogue. [Macro] et [Clipboard] sont des
 * emplacements d'architecture prévus (macros et presse-papiers pas encore
 * réintégrés) : aucune entrée ne les utilise pour l'instant, donc aucune
 * UI vide n'en découle.
 */
enum class ActionKind {
    Gesture,
    IslandSwipe,
    Macro,
    Clipboard,
    Element
}

/** Une entrée du catalogue : soit une action de geste, soit un balayage d'île. */
data class ActionCatalogEntry(
    val id: String,
    val kind: ActionKind,
    val category: ActionCategory,
    val gestureAction: GestureAction? = null,
    val swipeAction: SwipeAction? = null
)

object ActionCatalog {

    private fun gesture(action: GestureAction, category: ActionCategory) =
        ActionCatalogEntry(
            id = "gesture:${action.name}",
            kind = ActionKind.Gesture,
            category = category,
            gestureAction = action
        )

    private fun swipe(action: SwipeAction) =
        ActionCatalogEntry(
            id = "swipe:${action.name}",
            kind = ActionKind.IslandSwipe,
            category = ActionCategory.Island,
            swipeAction = action
        )

    /** Toutes les actions réellement exécutables aujourd'hui. */
    val entries: List<ActionCatalogEntry> = listOf(
        gesture(GestureAction.NONE, ActionCategory.Navigation),
        gesture(GestureAction.BACK, ActionCategory.Navigation),
        gesture(GestureAction.HOME, ActionCategory.Navigation),
        gesture(GestureAction.RECENTS, ActionCategory.Navigation),
        gesture(GestureAction.PREVIOUS_APP, ActionCategory.Navigation),
        gesture(GestureAction.SPLIT_SCREEN, ActionCategory.Navigation),
        gesture(GestureAction.NOTIFICATIONS, ActionCategory.System),
        gesture(GestureAction.QUICK_SETTINGS, ActionCategory.System),
        gesture(GestureAction.SCREENSHOT, ActionCategory.System),
        gesture(GestureAction.LOCK_SCREEN, ActionCategory.System),
        gesture(GestureAction.POWER_MENU, ActionCategory.System),
        gesture(GestureAction.FLASHLIGHT, ActionCategory.System),
        gesture(GestureAction.ROTATION_AUTO, ActionCategory.System),
        gesture(GestureAction.DO_NOT_DISTURB, ActionCategory.System),
        gesture(GestureAction.INPUT_METHOD, ActionCategory.System),
        gesture(GestureAction.VOLUME_UP, ActionCategory.Media),
        gesture(GestureAction.VOLUME_DOWN, ActionCategory.Media),
        gesture(GestureAction.MEDIA_PLAY_PAUSE, ActionCategory.Media),
        gesture(GestureAction.MEDIA_NEXT, ActionCategory.Media),
        gesture(GestureAction.MEDIA_PREVIOUS, ActionCategory.Media),
        gesture(GestureAction.OPEN_APP, ActionCategory.Open),
        gesture(GestureAction.OPEN_APP_FLOATING, ActionCategory.Open),
        gesture(GestureAction.OPEN_SPLIT_PAIR, ActionCategory.Open),
        gesture(GestureAction.OPEN_FILE, ActionCategory.Open),
        gesture(GestureAction.OPEN_WEBSITE, ActionCategory.Open),
        gesture(GestureAction.OPEN_FOLDER, ActionCategory.Open),
        gesture(GestureAction.OPEN_SETTING, ActionCategory.Open),
        gesture(GestureAction.RUN_MACRO, ActionCategory.Tools),
        gesture(GestureAction.STOP_MACRO, ActionCategory.Tools),
        gesture(GestureAction.CLIPBOARD_PANEL, ActionCategory.Tools),
        gesture(GestureAction.PASTE_TEXT, ActionCategory.Tools),
        gesture(GestureAction.TASKS_PANEL, ActionCategory.Tools),
        gesture(GestureAction.NOTES_PANEL, ActionCategory.Tools),
        gesture(GestureAction.VOLUME_PANEL, ActionCategory.Tools),
        gesture(GestureAction.BRIGHTNESS_PANEL, ActionCategory.Tools),
        gesture(GestureAction.AGENDA_PANEL, ActionCategory.Tools),
        // DEMANDE-009 : RECENTS_PANEL n'est plus proposé, c'est un
        // alias historique de APP_DRAWER_PANEL (panneau Applications
        // unique). Les gestes/macros déjà réglés dessus restent
        // lisibles et ouvrent le même panneau ; seul le catalogue
        // ne le montre plus en double (même principe que BUG-031).
        gesture(GestureAction.BREEZY_PANEL, ActionCategory.Tools),
        gesture(GestureAction.SWITCH_PROFILE, ActionCategory.Tools),
        gesture(GestureAction.CAFFEINE, ActionCategory.Tools),
        gesture(GestureAction.PINS_PANEL, ActionCategory.Tools),
        gesture(GestureAction.PIN_SCREEN_TEXT, ActionCategory.Tools),
        gesture(GestureAction.COPY_SCREEN_TEXT, ActionCategory.Tools),
        gesture(GestureAction.REMINDER_PANEL, ActionCategory.Tools),
        gesture(GestureAction.HISTORY_PANEL, ActionCategory.Tools),
        gesture(GestureAction.ISLAND_CONTROL_PANEL, ActionCategory.Island),
        gesture(GestureAction.APP_DRAWER_PANEL, ActionCategory.Tools),
        gesture(GestureAction.RECORD_SEQUENCE, ActionCategory.Tools),
        gesture(GestureAction.RUN_SEQUENCE, ActionCategory.Tools),
        gesture(GestureAction.ONE_HAND_TOGGLE, ActionCategory.Tools),
        gesture(GestureAction.GRAVITY_TRIGGER, ActionCategory.Tools),
        gesture(GestureAction.INTERNAL_SHORTCUTS_PANEL, ActionCategory.Open),
        gesture(GestureAction.UTILITY_TOOLS_PANEL, ActionCategory.Tools),
        gesture(GestureAction.OCR_SCREEN, ActionCategory.Tools),
        gesture(GestureAction.SCROLL_PANEL, ActionCategory.Tools),
        gesture(GestureAction.PAUSE_GESTURES_10S, ActionCategory.Tools),
        gesture(GestureAction.GESTURE_MEMO_PANEL, ActionCategory.Tools),
        gesture(GestureAction.SCREEN_FILTER_TOGGLE, ActionCategory.Tools),
        gesture(GestureAction.SCREEN_RECORD_SYSTEM, ActionCategory.System),
        gesture(GestureAction.STEP_COUNTER_PANEL, ActionCategory.Tools)
    ) + SwipeAction.entries
        // BUG-031 : NextPrevious est l'ancien nom de NextNotification
        // (même titre, même description, même effet) — le garder dans
        // le catalogue affichait deux fois « Notification suivante ».
        // L'alias reste lisible dans les réglages déjà enregistrés,
        // il n'est simplement plus proposé.
        .filter { it != SwipeAction.NextPrevious }
        .map(::swipe)

    fun byId(id: String): ActionCatalogEntry? = entries.firstOrNull { it.id == id }

    fun idOf(action: GestureAction): String = "gesture:${action.name}"

    fun idOf(action: SwipeAction): String = "swipe:${action.name}"
}
