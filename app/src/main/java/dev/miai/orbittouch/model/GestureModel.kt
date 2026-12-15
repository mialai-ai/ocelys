// Attention : Code généré par IA
package dev.miai.orbittouch.model

/** Bord de l'écran portant une zone de geste. */
enum class Edge { LEFT, RIGHT, BOTTOM, TOP }

/** Déclencheur tactile d'une zone. */
enum class Trigger { SWIPE, TAP, LONG_PRESS }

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
}

/** Une action choisie, avec le paquet cible quand il s'agit d'ouvrir une app. */
data class ActionChoice(
    val action: GestureAction = GestureAction.NONE,
    val packageName: String = "",
) {
    fun encode(): String = "${action.name}|$packageName"

    companion object {
        fun decode(raw: String?): ActionChoice {
            if (raw.isNullOrBlank()) return ActionChoice()
            val parts = raw.split("|", limit = 2)
            val action = runCatching { GestureAction.valueOf(parts[0]) }
                .getOrDefault(GestureAction.NONE)
            return ActionChoice(action, parts.getOrElse(1) { "" })
        }
    }
}

/** Réglages d'une zone : un segment d'un bord, trois déclencheurs. */
data class ZoneSettings(
    val edge: Edge,
    val segment: Int,
    val enabled: Boolean = true,
    val swipe: ActionChoice = ActionChoice(),
    val tap: ActionChoice = ActionChoice(),
    val longPress: ActionChoice = ActionChoice(),
) {
    val key: String get() = "${edge.name}_$segment"

    fun choiceFor(trigger: Trigger): ActionChoice = when (trigger) {
        Trigger.SWIPE -> swipe
        Trigger.TAP -> tap
        Trigger.LONG_PRESS -> longPress
    }

    fun withChoice(trigger: Trigger, choice: ActionChoice): ZoneSettings = when (trigger) {
        Trigger.SWIPE -> copy(swipe = choice)
        Trigger.TAP -> copy(tap = choice)
        Trigger.LONG_PRESS -> copy(longPress = choice)
    }
}

/** Réglages globaux des gestes et des 12 zones (4 bords × 3 segments). */
data class GestureSettings(
    val enabled: Boolean = false,
    val thicknessDp: Float = 18f,
    val segmentLengthPercent: Float = 90f,
    val thresholdDp: Float = 56f,
    val vibration: Boolean = true,
    val visualFeedback: Boolean = true,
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
