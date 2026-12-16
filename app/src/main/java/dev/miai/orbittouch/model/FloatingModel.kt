// Attention : Code généré par IA
package dev.miai.orbittouch.model

import java.net.URLDecoder
import java.net.URLEncoder
import org.json.JSONObject

/** Type d'élément flottant (0.8.0) : l'arc et le dock sont des types de boutons. */
enum class FloatingItemType(val label: String) {
    BUTTON("Bouton"),
    BAR("Barre"),
    ARC("Menu en arc"),
    DOCK("Dock escamotable"),
}

/** Forme d'un élément flottant. */
enum class FloatingShape(val label: String) {
    CIRCLE("Cercle"),
    ROUNDED_SQUARE("Carré arrondi"),
    PILL_HORIZONTAL("Pilule horizontale"),
    BAR_VERTICAL("Barre verticale"),
}

/** Icône intégrée d'un élément flottant (glyphe dessiné en Canvas). */
enum class FloatingIcon(val label: String, val glyph: String) {
    ORBIT("Orbite", ""),
    HOME("Accueil", ""),
    BACK("Retour", ""),
    GRID("Applications", ""),
    BELL("Notifications", ""),
    FLASHLIGHT("Lampe", ""),
    PLAY("Lecture", ""),
    PLUS("Plus", ""),
    STAR("Étoile", ""),
    LOCK("Verrouiller", ""),
}

/**
 * Ancien mode exclusif de masquage (avant la 0.4.0), conservé uniquement
 * pour migrer les réglages existants vers les deux interrupteurs
 * indépendants [FloatingItem.autoHideFade] et [FloatingItem.autoHideEdge],
 * qui peuvent désormais être actifs en même temps.
 */
enum class AutoHide(val label: String) {
    NONE("Aucun"),
    FADE("Semi-transparent"),
    EDGE("Replié au bord"),
}

/** Disposition des entrées du menu d'un élément flottant. */
enum class MenuLayout(val label: String) {
    RADIAL("Radial"),
    GRID("Grille"),
    LIST("Liste"),
}

/** Déclencheur qui ouvre le menu plutôt qu'une action directe. */
enum class MenuTrigger(val label: String) {
    NONE("Aucun menu"),
    TAP("Au tap"),
    LONG_PRESS("À l'appui long"),
    SWIPE_LONG("Au glissement long (distance)"),
    SWIPE_HOLD("Au glissé long (temps)"),
    SWIPE_LEFT("Vers la gauche"),
    SWIPE_RIGHT("Vers la droite"),
    SWIPE_UP("Vers le haut"),
    SWIPE_DOWN("Vers le bas"),
}

/**
 * Un bouton ou une barre flottante.
 * La position est en pourcentage de l'espace libre de l'écran
 * (0 = bord gauche/haut, 100 = bord droit/bas), pour rester valable
 * après une rotation ou un changement de résolution.
 * [colorArgb] à 0 signifie « couleur d'accent de l'app ».
 */
data class FloatingItem(
    val id: String,
    val name: String = "Bouton",
    val enabled: Boolean = true,
    val shape: FloatingShape = FloatingShape.CIRCLE,
    val icon: FloatingIcon = FloatingIcon.ORBIT,
    val sizeDp: Float = 56f,
    val opacityPercent: Float = 92f,
    val colorArgb: Long = 0L,
    val positionXPercent: Float = 92f,
    val positionYPercent: Float = 55f,
    val tap: ActionChoice = ActionChoice(),
    val longPress: ActionChoice = ActionChoice(),
    val swipeLong: ActionChoice = ActionChoice(),
    val swipeHold: ActionChoice = ActionChoice(),
    val swipeLeft: ActionChoice = ActionChoice(),
    val swipeRight: ActionChoice = ActionChoice(),
    val swipeUp: ActionChoice = ActionChoice(),
    val swipeDown: ActionChoice = ActionChoice(),
    // Dimensions explicites ; 0 = déduites de la forme et de sizeDp
    // (migration des réglages 0.3.0, qui n'avaient qu'une taille).
    val customWidthDp: Float = 0f,
    val customHeightDp: Float = 0f,
    val draggable: Boolean = true,
    val autoHide: AutoHide = AutoHide.NONE,
    // Masquage automatique : deux effets indépendants, combinables.
    val autoHideFade: Boolean = false,
    val autoHideEdge: Boolean = false,
    val autoHideDelaySec: Float = 4f,
    val autoHideOpacityPercent: Float = 30f,
    val menuTrigger: MenuTrigger = MenuTrigger.NONE,
    val menuLayout: MenuLayout = MenuLayout.RADIAL,
    val menuActions: List<ActionChoice> = emptyList(),
    /** Second niveau du menu, ouvert par une entrée « Sous-menu ». */
    val submenuActions: List<ActionChoice> = emptyList(),
    /** Type d'élément ; arc et dock portent leurs réglages propres. */
    val type: FloatingItemType = FloatingItemType.BUTTON,
    val arc: ArcMenuSettings = ArcMenuSettings(),
    val dock: DockSettings = DockSettings(),
) {
    val widthDp: Float
        get() = if (customWidthDp > 0f) customWidthDp else when (shape) {
            FloatingShape.PILL_HORIZONTAL -> sizeDp * 2.2f
            FloatingShape.BAR_VERTICAL -> sizeDp * 0.72f
            else -> sizeDp
        }

    val heightDp: Float
        get() = if (customHeightDp > 0f) customHeightDp else when (shape) {
            FloatingShape.PILL_HORIZONTAL -> sizeDp * 0.72f
            FloatingShape.BAR_VERTICAL -> sizeDp * 2.2f
            else -> sizeDp
        }

    fun choiceFor(trigger: Trigger): ActionChoice = when (trigger) {
        Trigger.TAP -> tap
        Trigger.DOUBLE_TAP -> ActionChoice()
        Trigger.LONG_PRESS -> longPress
        Trigger.SWIPE_LONG -> swipeLong
        Trigger.SWIPE_HOLD -> swipeHold
        Trigger.SWIPE_LEFT -> swipeLeft
        Trigger.SWIPE_RIGHT -> swipeRight
        Trigger.SWIPE_UP -> swipeUp
        Trigger.SWIPE_DOWN -> swipeDown
        Trigger.SWIPE -> ActionChoice()
    }

    fun withChoice(trigger: Trigger, choice: ActionChoice): FloatingItem = when (trigger) {
        Trigger.TAP -> copy(tap = choice)
        Trigger.DOUBLE_TAP -> this
        Trigger.LONG_PRESS -> copy(longPress = choice)
        Trigger.SWIPE_LONG -> copy(swipeLong = choice)
        Trigger.SWIPE_HOLD -> copy(swipeHold = choice)
        Trigger.SWIPE_LEFT -> copy(swipeLeft = choice)
        Trigger.SWIPE_RIGHT -> copy(swipeRight = choice)
        Trigger.SWIPE_UP -> copy(swipeUp = choice)
        Trigger.SWIPE_DOWN -> copy(swipeDown = choice)
        Trigger.SWIPE -> this
    }

    /**
     * Sérialisation compacte versionnée (v2), champs séparés par « ; ».
     * Les champs v2 sont ajoutés en fin de ligne : une ligne v1 (0.3.0)
     * se décode avec les valeurs par défaut pour les nouveaux champs.
     * Les textes libres sont encodés en URL pour ne jamais casser le format.
     */
    fun encode(): String = listOf(
        "v2",
        id,
        encodeText(name),
        enabled.toString(),
        shape.name,
        icon.name,
        sizeDp.toString(),
        opacityPercent.toString(),
        colorArgb.toString(),
        positionXPercent.toString(),
        positionYPercent.toString(),
        encodeChoice(tap),
        encodeChoice(longPress),
        draggable.toString(),
        // Champ historique : dérivé des deux interrupteurs pour qu'un
        // retour à une ancienne version garde un masquage approchant.
        when {
            autoHideEdge -> AutoHide.EDGE.name
            autoHideFade -> AutoHide.FADE.name
            else -> AutoHide.NONE.name
        },
        menuTrigger.name,
        menuLayout.name,
        menuActions.take(MAX_MENU_ACTIONS).joinToString(",") { encodeChoice(it) },
        customWidthDp.toString(),
        customHeightDp.toString(),
        encodeChoice(swipeLong),
        encodeChoice(swipeLeft),
        encodeChoice(swipeRight),
        encodeChoice(swipeUp),
        encodeChoice(swipeDown),
        // v3 (0.4.0) : masquage combinable, ajoutés en fin de ligne.
        autoHideFade.toString(),
        autoHideEdge.toString(),
        autoHideDelaySec.toString(),
        autoHideOpacityPercent.toString(),
        // v4 (0.5.0) : glissé long en temps, ajouté en fin de ligne.
        encodeChoice(swipeHold),
        // v5 (0.6.0) : sous-menu, ajouté en fin de ligne.
        submenuActions.take(MAX_MENU_ACTIONS).joinToString(",") { encodeChoice(it) },
        // v6 (0.8.0) : type bouton/barre/arc/dock + réglages arc/dock.
        type.name,
        encodeText(
            ArcDockSettings(arc = arc.copy(enabled = enabled), dock = dock)
                .toJson().optJSONObject("arc")?.toString().orEmpty(),
        ),
        encodeText(
            ArcDockSettings(arc = arc, dock = dock.copy(enabled = enabled))
                .toJson().optJSONObject("dock")?.toString().orEmpty(),
        ),
    ).joinToString(";")

    companion object {
        const val MAX_MENU_ACTIONS = 6

        fun arcItem(id: String, arc: ArcMenuSettings): FloatingItem = FloatingItem(
            id = id, name = "Menu en arc", enabled = arc.enabled,
            type = FloatingItemType.ARC, arc = arc,
            colorArgb = arc.colorArgb, opacityPercent = arc.opacityPercent,
            positionYPercent = arc.positionYPercent,
        )

        fun dockItem(id: String, dock: DockSettings): FloatingItem = FloatingItem(
            id = id, name = "Dock escamotable", enabled = dock.enabled,
            type = FloatingItemType.DOCK, dock = dock,
            colorArgb = dock.colorArgb, opacityPercent = dock.opacityPercent,
            positionYPercent = dock.positionYPercent,
        )

        private fun encodeText(text: String): String =
            URLEncoder.encode(text, "UTF-8")

        private fun decodeText(text: String): String =
            runCatching { URLDecoder.decode(text, "UTF-8") }.getOrDefault(text)

        // Le choix entier est encodé en URL : ni « ; » ni « , » ni « | »
        // d'une URI de fichier ne peuvent casser le format. Le décodage
        // accepte aussi l'ancien format v1 « ACTION|paquet ».
        private fun encodeChoice(choice: ActionChoice): String =
            encodeText(choice.encode())

        private fun decodeChoice(raw: String): ActionChoice =
            ActionChoice.decode(decodeText(raw))

        /** Décodage tolérant : tout champ manquant ou illisible prend sa valeur par défaut. */
        fun decode(raw: String): FloatingItem? {
            val fields = raw.split(";")
            if (fields.size < 2 || fields[1].isBlank()) return null
            val defaults = FloatingItem(id = fields[1])
            fun field(index: Int): String = fields.getOrElse(index) { "" }
            val decodedShape = runCatching { FloatingShape.valueOf(field(4)) }
                .getOrDefault(defaults.shape)
            val decodedType = runCatching { FloatingItemType.valueOf(field(31)) }
                .getOrDefault(
                    if (decodedShape == FloatingShape.BAR_VERTICAL ||
                        decodedShape == FloatingShape.PILL_HORIZONTAL
                    ) {
                        FloatingItemType.BAR
                    } else {
                        FloatingItemType.BUTTON
                    },
                )
            val arcJson = runCatching {
                JSONObject(decodeText(field(32)))
            }.getOrNull()
            val dockJson = runCatching {
                JSONObject(decodeText(field(33)))
            }.getOrNull()
            val decodedArcDock = ArcDockSettings.fromJson(
                JSONObject().apply {
                    if (arcJson != null) put("arc", arcJson)
                    if (dockJson != null) put("dock", dockJson)
                },
            )
            return defaults.copy(
                name = decodeText(field(2)).ifBlank { defaults.name },
                enabled = field(3).toBooleanStrictOrNull() ?: defaults.enabled,
                shape = decodedShape,
                icon = runCatching { FloatingIcon.valueOf(field(5)) }
                    .getOrDefault(defaults.icon),
                sizeDp = field(6).toFloatOrNull()?.coerceIn(32f, 120f) ?: defaults.sizeDp,
                opacityPercent = field(7).toFloatOrNull()?.coerceIn(10f, 100f)
                    ?: defaults.opacityPercent,
                colorArgb = field(8).toLongOrNull() ?: defaults.colorArgb,
                positionXPercent = field(9).toFloatOrNull()?.coerceIn(0f, 100f)
                    ?: defaults.positionXPercent,
                positionYPercent = field(10).toFloatOrNull()?.coerceIn(0f, 100f)
                    ?: defaults.positionYPercent,
                tap = decodeChoice(field(11)),
                longPress = decodeChoice(field(12)),
                draggable = field(13).toBooleanStrictOrNull() ?: defaults.draggable,
                autoHide = runCatching { AutoHide.valueOf(field(14)) }
                    .getOrDefault(defaults.autoHide),
                menuTrigger = runCatching { MenuTrigger.valueOf(field(15)) }
                    .getOrDefault(defaults.menuTrigger),
                menuLayout = runCatching { MenuLayout.valueOf(field(16)) }
                    .getOrDefault(defaults.menuLayout),
                menuActions = field(17).split(",")
                    .filter { it.isNotBlank() }
                    .take(MAX_MENU_ACTIONS)
                    .map { decodeChoice(it) },
                customWidthDp = field(18).toFloatOrNull()?.coerceIn(0f, 260f) ?: 0f,
                customHeightDp = field(19).toFloatOrNull()?.coerceIn(0f, 260f) ?: 0f,
                swipeLong = decodeChoice(field(20)),
                swipeLeft = decodeChoice(field(21)),
                swipeRight = decodeChoice(field(22)),
                swipeUp = decodeChoice(field(23)),
                swipeDown = decodeChoice(field(24)),
                // Migration : sans les champs v3, l'ancien mode exclusif
                // active l'interrupteur correspondant.
                autoHideFade = field(25).toBooleanStrictOrNull()
                    ?: (runCatching { AutoHide.valueOf(field(14)) }
                        .getOrDefault(AutoHide.NONE) == AutoHide.FADE),
                autoHideEdge = field(26).toBooleanStrictOrNull()
                    ?: (runCatching { AutoHide.valueOf(field(14)) }
                        .getOrDefault(AutoHide.NONE) == AutoHide.EDGE),
                autoHideDelaySec = field(27).toFloatOrNull()?.coerceIn(1f, 30f) ?: 4f,
                autoHideOpacityPercent = field(28).toFloatOrNull()
                    ?.coerceIn(5f, 90f) ?: 30f,
                swipeHold = decodeChoice(field(29)),
                submenuActions = field(30).split(",")
                    .filter { it.isNotBlank() }
                    .take(MAX_MENU_ACTIONS)
                    .map { decodeChoice(it) },
                type = decodedType,
                arc = decodedArcDock.arc,
                dock = decodedArcDock.dock,
            )
        }
    }
}

/** Réglages globaux des éléments flottants. Désactivés par défaut. */
data class FloatingSettings(
    val enabled: Boolean = false,
    val activeInApp: Boolean = false,
    val longPressMs: Float = 450f,
    val longSwipeThresholdDp: Float = 120f,
    val swipeHoldMs: Float = 650f,
    val visualFeedback: Boolean = true,
    val activationAnimation: ActivationAnimation = ActivationAnimation.HALO,
    val items: List<FloatingItem> = listOf(defaultItem()),
) {
    fun withItem(updated: FloatingItem): FloatingSettings =
        copy(items = items.map { if (it.id == updated.id) updated else it })

    companion object {
        fun defaultItem(): FloatingItem = FloatingItem(
            id = "exemple",
            name = "Menu rapide",
            menuTrigger = MenuTrigger.TAP,
            menuLayout = MenuLayout.RADIAL,
            menuActions = listOf(
                ActionChoice(GestureAction.BACK),
                ActionChoice(GestureAction.HOME),
                ActionChoice(GestureAction.RECENTS),
                ActionChoice(GestureAction.NOTIFICATIONS),
            ),
        )
    }
}
