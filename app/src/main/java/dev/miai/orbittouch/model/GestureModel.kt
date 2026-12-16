// Attention : Code généré par IA
package dev.miai.orbittouch.model

import java.net.URLDecoder
import java.net.URLEncoder

/** Bord de l'écran portant une zone de geste. */
enum class Edge { LEFT, RIGHT, BOTTOM, TOP }

/** Déclencheur tactile d'une zone ou d'un élément flottant. */
enum class Trigger(val label: String) {
    SWIPE("Glisser"),
    SWIPE_LONG("Glissement long (distance)"),
    SWIPE_HOLD("Glissé long (temps)"),
    SWIPE_LEFT("Vers la gauche"),
    SWIPE_RIGHT("Vers la droite"),
    SWIPE_UP("Vers le haut"),
    SWIPE_DOWN("Vers le bas"),
    TAP("Tap"),
    DOUBLE_TAP("Double tap"),
    LONG_PRESS("Appui long"),
}

/** Animation affichée uniquement au moment de l'activation. */
enum class ActivationAnimation(val label: String) {
    NONE("Aucune"),
    CLASSIC("Classique"),
    HALO("Halo"),
    BOUNCE("Rebond"),
}

/** Action assignable à un déclencheur. */
enum class GestureAction(val label: String) {
    NONE("Aucune"),
    BACK("Retour"),
    HOME("Accueil"),
    RECENTS("Applications récentes"),
    NOTIFICATIONS("Volet de notifications"),
    QUICK_SETTINGS("Réglages rapides"),
    SPLIT_SCREEN("Écran partagé"),
    SCREENSHOT("Capture d'écran"),
    LOCK_SCREEN("Verrouiller l'écran"),
    POWER_MENU("Menu d'alimentation"),
    FLASHLIGHT("Lampe torche"),
    VOLUME_UP("Volume +"),
    VOLUME_DOWN("Volume -"),
    MEDIA_PLAY_PAUSE("Lecture / pause"),
    MEDIA_NEXT("Piste suivante"),
    MEDIA_PREVIOUS("Piste précédente"),
    OPEN_APP("Ouvrir une application"),
    PREVIOUS_APP("Application précédente"),
    OPEN_FILE("Raccourci vers un fichier"),
    // 0.6.0 : widgets, macros, presse-papiers et actions rapides.
    // La cible est dans ActionChoice.packageName, le libellé dans label.
    TOGGLE_WIDGET("Afficher / masquer un widget"),
    VOLUME_PANEL("Curseur de volume"),
    BRIGHTNESS_PANEL("Curseur de luminosité"),
    RUN_MACRO("Lancer une macro"),
    PASTE_TEXT("Coller un texte enregistré"),
    CLIPBOARD_PANEL("Presse-papiers"),
    ROTATION_AUTO("Rotation automatique"),
    DO_NOT_DISTURB("Ne pas déranger"),
    TIMER_EXPRESS("Minuteur express"),
    OPEN_SETTING("Ouvrir un réglage précis"),
    SWITCH_PROFILE("Basculer de profil"),
    SUBMENU("Sous-menu"),
    INPUT_METHOD("Changer de mode de saisie"),
}

/**
 * Une action choisie. [packageName] contient la cible : nom de paquet pour
 * OPEN_APP, URI de document (content://) pour OPEN_FILE. [label] garde le
 * nom affichable du fichier choisi, pour les réglages.
 */
data class ActionChoice(
    val action: GestureAction = GestureAction.NONE,
    val packageName: String = "",
    val label: String = "",
) {
    fun encode(): String =
        "${action.name}|${encodeText(packageName)}|${encodeText(label)}"

    companion object {
        private fun encodeText(text: String): String =
            URLEncoder.encode(text, "UTF-8")

        private fun decodeText(text: String): String =
            runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)

        fun decode(raw: String?): ActionChoice {
            if (raw.isNullOrBlank()) return ActionChoice()
            val parts = raw.split("|", limit = 3)
            val action = runCatching { GestureAction.valueOf(parts[0]) }
                .getOrDefault(GestureAction.NONE)
            return ActionChoice(
                action = action,
                packageName = decodeText(parts.getOrElse(1) { "" }),
                label = decodeText(parts.getOrElse(2) { "" }),
            )
        }
    }
}

/** Réglages d'une zone : un segment d'un bord et ses déclencheurs. */
data class ZoneSettings(
    val edge: Edge,
    val segment: Int,
    val enabled: Boolean = true,
    val swipe: ActionChoice = ActionChoice(),
    val swipeLong: ActionChoice = ActionChoice(),
    val swipeHold: ActionChoice = ActionChoice(),
    val swipeLeft: ActionChoice = ActionChoice(),
    val swipeRight: ActionChoice = ActionChoice(),
    val swipeUp: ActionChoice = ActionChoice(),
    val swipeDown: ActionChoice = ActionChoice(),
    val tap: ActionChoice = ActionChoice(),
    val longPress: ActionChoice = ActionChoice(),
) {
    val key: String get() = "${edge.name}_$segment"

    fun choiceFor(trigger: Trigger): ActionChoice = when (trigger) {
        Trigger.SWIPE -> swipe
        Trigger.SWIPE_LONG -> swipeLong
        Trigger.SWIPE_HOLD -> swipeHold
        Trigger.SWIPE_LEFT -> swipeLeft
        Trigger.SWIPE_RIGHT -> swipeRight
        Trigger.SWIPE_UP -> swipeUp
        Trigger.SWIPE_DOWN -> swipeDown
        Trigger.TAP -> tap
        Trigger.DOUBLE_TAP -> ActionChoice()
        Trigger.LONG_PRESS -> longPress
    }

    fun withChoice(trigger: Trigger, choice: ActionChoice): ZoneSettings = when (trigger) {
        Trigger.SWIPE -> copy(swipe = choice)
        Trigger.SWIPE_LONG -> copy(swipeLong = choice)
        Trigger.SWIPE_HOLD -> copy(swipeHold = choice)
        Trigger.SWIPE_LEFT -> copy(swipeLeft = choice)
        Trigger.SWIPE_RIGHT -> copy(swipeRight = choice)
        Trigger.SWIPE_UP -> copy(swipeUp = choice)
        Trigger.SWIPE_DOWN -> copy(swipeDown = choice)
        Trigger.TAP -> copy(tap = choice)
        Trigger.DOUBLE_TAP -> this
        Trigger.LONG_PRESS -> copy(longPress = choice)
    }

    fun hasAnyAction(): Boolean = Trigger.entries.any {
        choiceFor(it).action != GestureAction.NONE
    }
}

/** Réglages globaux des gestes et des 12 zones (4 bords × 3 segments). */
data class GestureSettings(
    val enabled: Boolean = false,
    val thicknessDp: Float = 18f,
    val segmentLengthPercent: Float = 90f,
    val thresholdDp: Float = 56f,
    val longSwipeThresholdDp: Float = 140f,
    val longPressMs: Float = 450f,
    /** Durée de maintien après le glissement pour SWIPE_HOLD. */
    val swipeHoldMs: Float = 650f,
    val vibration: Boolean = true,
    val visualFeedback: Boolean = true,
    val activationAnimation: ActivationAnimation = ActivationAnimation.HALO,
    val showZones: Boolean = false,
    val edgeInsetDp: Float = 0f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    val activeInApp: Boolean = false,
    val zones: List<ZoneSettings> = defaultZones(),
) {
    fun zone(edge: Edge, segment: Int): ZoneSettings =
        zones.first { it.edge == edge && it.segment == segment }

    fun withZone(updated: ZoneSettings): GestureSettings =
        copy(zones = zones.map { if (it.key == updated.key) updated else it })

    companion object {
        fun defaultZones(): List<ZoneSettings> {
            val defaults = mapOf(
                (Edge.LEFT to 1) to GestureAction.BACK,
                (Edge.RIGHT to 1) to GestureAction.BACK,
                (Edge.BOTTOM to 1) to GestureAction.HOME,
                (Edge.BOTTOM to 0) to GestureAction.RECENTS,
                (Edge.BOTTOM to 2) to GestureAction.NOTIFICATIONS,
            )
            return Edge.entries.flatMap { edge ->
                (0..2).map { segment ->
                    ZoneSettings(
                        edge = edge,
                        segment = segment,
                        swipe = ActionChoice(defaults[edge to segment] ?: GestureAction.NONE),
                    )
                }
            }
        }
    }
}
