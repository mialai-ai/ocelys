/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Éléments flottants (1.0.0-refonte.9, idées 1 et 2) : boutons et barres
 * flottants, menu en arc et dock escamotable comme types d'éléments,
 * plusieurs exemplaires possibles, tout désactivé par défaut. Chaque
 * déclencheur et chaque entrée de menu utilise le catalogue d'actions
 * mutualisé ([GestureActionChoice]). Format JSON propre à Ocelys,
 * tolérant à la lecture, borné partout.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * DEMANDE-024 : deux familles seulement. Les anciens types proches
 * sont des modes de ces familles, pas des types séparés :
 * bouton/barre/bulle orbitale = élément libre ; menu en arc/dock =
 * poignée de bord. Les anciens noms JSON sont migrés à la lecture.
 */
enum class ElementType { FloatingButton, EdgeHandle }

/** Présentation d'un élément libre : compacte ou barre avec libellé. */
enum class ElementDisplayMode { Button, Bar }

/** Interaction d'un élément libre : déclencheurs ou bulle orbitale. */
enum class ElementInteractionMode { Standard, Orbit }

/** Mode d'une poignée de bord : glisser en arc ou dock en grille. */
enum class ElementHandleMode { Arc, Dock }

/** Préréglages proposés à l'ajout, avec description dans l'interface. */
enum class ElementPreset { Button, Bar, EdgeHandle, OrbitBubble }

enum class ElementShape { Circle, Rounded, Pill, Square }

enum class ElementMenuStyle { None, Radial, Grid, List }

/**
 * Déclencheur qui ouvre le menu d'un bouton/barre (reste BUG-006,
 * fonctionnalités boutons d'avant). Auto = comportement historique
 * (appui si aucune action, sinon appui long).
 */
enum class ElementMenuTrigger {
    Auto, Tap, DoubleTap, LongPress,
    SwipeUp, SwipeDown, SwipeLeft, SwipeRight,
    SwipeLong, SwipeHold
}

enum class ElementEdge { Left, Right }

/** Icônes vectorielles proposées pour les éléments. */
enum class ElementIcon {
    Bolt, Home, Apps, Flashlight, Volume, Play, Back, Notifications,
    Settings, Star, Camera, Lock
}

/** Une entrée de menu, avec un sous-menu optionnel à un niveau. */
data class ElementMenuEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "",
    val choice: GestureActionChoice = GestureActionChoice(),
    /**
     * Icône seule comme libellé visible. Le texte [label] reste
     * conservé et sert de description accessible ; s'il est vide,
     * le libellé de l'action prend ce rôle.
     */
    val iconOnlyLabel: Boolean = false,
    val labelIcon: ElementIcon = ElementIcon.Bolt,
    val labelIconPackPackage: String = "",
    val labelIconDrawableName: String = "",
    val children: List<ElementMenuEntry> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        if (label.isNotBlank()) put("label", label)
        put("choice", choice.toJson())
        if (iconOnlyLabel) put("iconOnlyLabel", true)
        if (iconOnlyLabel || labelIcon != ElementIcon.Bolt) {
            put("labelIcon", labelIcon.name)
        }
        if (labelIconPackPackage.isNotBlank() &&
            labelIconDrawableName.isNotBlank()
        ) {
            put("labelIconPackPackage", labelIconPackPackage)
            put("labelIconDrawableName", labelIconDrawableName)
        }
        if (children.isNotEmpty()) {
            put("children", JSONArray().apply { children.forEach { put(it.toJson()) } })
        }
    }

    companion object {
        fun fromJson(json: JSONObject?, depth: Int = 0): ElementMenuEntry? {
            if (json == null) return null
            val children = if (depth >= 1) emptyList() else {
                val array = json.optJSONArray("children")
                if (array == null) emptyList() else (0 until minOf(array.length(), 12))
                    .mapNotNull { fromJson(array.optJSONObject(it), depth + 1) }
            }
            return ElementMenuEntry(
                id = json.optString("id", "").take(64).ifBlank { UUID.randomUUID().toString() },
                label = json.optString("label", "").take(80),
                choice = GestureActionChoice.fromJson(json.optJSONObject("choice"))
                    .let { if (it.action.supported) it else GestureActionChoice() },
                // Absent des anciennes sauvegardes : libellé texte,
                // exactement comme avant.
                iconOnlyLabel = json.boolOr("iconOnlyLabel", false),
                labelIcon = ElementIcon.entries.firstOrNull {
                    it.name == json.optString("labelIcon", "")
                } ?: ElementIcon.Bolt,
                labelIconPackPackage = json
                    .optString("labelIconPackPackage", "").trim().take(200)
                    .takeIf { CustomIconChoice.isValidPackageName(it) } ?: "",
                labelIconDrawableName = json
                    .optString("labelIconDrawableName", "").trim().take(120)
                    .takeIf { CustomIconChoice.isValidDrawableName(it) } ?: "",
                children = children
            )
        }
    }
}

data class FloatingElement(
    val id: String = UUID.randomUUID().toString(),
    val type: ElementType = ElementType.FloatingButton,
    val name: String = "",
    val enabled: Boolean = false,
    val icon: ElementIcon = ElementIcon.Bolt,
    /** Icône de pack choisie pour cet élément (idée 45) : paquet du
     *  pack + nom du drawable, noms seulement. Vides = icône
     *  vectorielle ci-dessus. Bouton/barre seulement (les poignées
     *  arc/dock gardent leur chevron). */
    val customIconPackPackage: String = "",
    val customIconDrawableName: String = "",
    val shape: ElementShape = ElementShape.Circle,
    val widthDp: Float = 56f,
    val heightDp: Float = 56f,
    /** Coche « lier hauteur et largeur » : ratio figé à l'activation. */
    val lockAspectRatio: Boolean = false,
    val lockedAspectRatio: Float = 1f,
    val colorArgb: Long = 0xFF101418,
    val opacityPercent: Float = 92f,
    val xPercent: Float = 92f,
    val yPercent: Float = 50f,
    val movable: Boolean = true,
    val autoHide: Boolean = false,
    val autoHideEdge: Boolean = false,
    val autoHideFade: Boolean = false,
    val autoHideOpacityPercent: Float = 30f,
    val autoHideDelaySec: Float = 6f,
    val edge: ElementEdge = ElementEdge.Right,
    val arcRadiusDp: Float = 118f,
    val tap: GestureActionChoice = GestureActionChoice(),
    val doubleTap: GestureActionChoice = GestureActionChoice(),
    val longPress: GestureActionChoice = GestureActionChoice(),
    val swipeUp: GestureActionChoice = GestureActionChoice(),
    val swipeDown: GestureActionChoice = GestureActionChoice(),
    val swipeLeft: GestureActionChoice = GestureActionChoice(),
    val swipeRight: GestureActionChoice = GestureActionChoice(),
    /** Glissement long (distance) : glisser loin, environ 120 dp. */
    val swipeLong: GestureActionChoice = GestureActionChoice(),
    /** Glissé long (temps) : glisser puis maintenir environ 0,6 s. */
    val swipeHold: GestureActionChoice = GestureActionChoice(),
    val swipeHoldLeft: GestureActionChoice = GestureActionChoice(),
    val swipeHoldRight: GestureActionChoice = GestureActionChoice(),
    val swipeHoldUp: GestureActionChoice = GestureActionChoice(),
    val swipeHoldDown: GestureActionChoice = GestureActionChoice(),
    val menuTrigger: ElementMenuTrigger = ElementMenuTrigger.Auto,
    val menuStyle: ElementMenuStyle = ElementMenuStyle.Radial,
    /** Bulle orbitale : maintien avant ouverture du menu radial. */
    val orbitHoldMs: Float = 280f,
    /**
     * Bulle orbitale : maintien immobile, plus long, avant que le
     * glisser déplace la bulle au lieu d'actionner le menu radial.
     */
    val orbitMoveHoldMs: Float = 1000f,
    val displayMode: ElementDisplayMode = ElementDisplayMode.Button,
    val interactionMode: ElementInteractionMode =
        ElementInteractionMode.Standard,
    val handleMode: ElementHandleMode = ElementHandleMode.Arc,
    val menuEntries: List<ElementMenuEntry> = emptyList(),
    /** Surcharge d'animation pour cet élément ; null = comme le global. */
    val animationOverride: GestureAnimation? = null,
    /** Surcharge d'animation double tap ; null = comme le global. */
    val doubleTapAnimationOverride: DoubleTapAnimation? = null
) {
    val isHandle: Boolean get() = type == ElementType.EdgeHandle
    val isOrbitBubble: Boolean
        get() = type == ElementType.FloatingButton &&
            interactionMode == ElementInteractionMode.Orbit
    val isBar: Boolean
        get() = type == ElementType.FloatingButton &&
            displayMode == ElementDisplayMode.Bar

    /** Ratio effectif largeur/hauteur, borné comme les dimensions. */
    val effectiveAspectRatio: Float
        get() = if (lockAspectRatio) {
            lockedAspectRatio.takeIf { it.isFinite() && it > 0f }
                ?.coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
                ?: (widthDp / heightDp)
        } else {
            widthDp / heightDp
        }

    /** Après un préréglage de mode qui impose sa géométrie. */
    fun refreezeAspectRatioIfLocked(): FloatingElement =
        if (lockAspectRatio) withAspectRatioLocked(true) else this

    fun withAspectRatioLocked(locked: Boolean): FloatingElement =
        if (locked) {
            copy(
                lockAspectRatio = true,
                lockedAspectRatio = (widthDp / heightDp)
                    .coerceIn(MIN_ASPECT_RATIO, MAX_ASPECT_RATIO)
            )
        } else {
            copy(lockAspectRatio = false)
        }

    /**
     * Nouvelle largeur. Ratio lié : la hauteur suit dans le même
     * objet, sans boucle de réglages, et les deux dimensions restent
     * dans 20..320 dp sans casser le ratio aux bornes.
     */
    fun withWidthDp(newWidthDp: Float): FloatingElement {
        val width = newWidthDp.takeIf { it.isFinite() } ?: widthDp
        if (!lockAspectRatio) {
            return copy(widthDp = width.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP))
        }
        val ratio = effectiveAspectRatio
        val boundedWidth = width.coerceIn(
            maxOf(MIN_SIZE_DP, MIN_SIZE_DP * ratio),
            minOf(MAX_SIZE_DP, MAX_SIZE_DP * ratio)
        )
        return copy(widthDp = boundedWidth, heightDp = boundedWidth / ratio)
    }

    /** Nouvelle hauteur, symétrique de [withWidthDp]. */
    fun withHeightDp(newHeightDp: Float): FloatingElement {
        val height = newHeightDp.takeIf { it.isFinite() } ?: heightDp
        if (!lockAspectRatio) {
            return copy(heightDp = height.coerceIn(MIN_SIZE_DP, MAX_SIZE_DP))
        }
        val ratio = effectiveAspectRatio
        val boundedHeight = height.coerceIn(
            maxOf(MIN_SIZE_DP, MIN_SIZE_DP / ratio),
            minOf(MAX_SIZE_DP, MAX_SIZE_DP / ratio)
        )
        return copy(widthDp = boundedHeight * ratio, heightDp = boundedHeight)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type.name)
        if (name.isNotBlank()) put("name", name)
        put("enabled", enabled)
        put("icon", icon.name)
        if (customIconPackPackage.isNotBlank() &&
            customIconDrawableName.isNotBlank()
        ) {
            put("customIconPackPackage", customIconPackPackage)
            put("customIconDrawableName", customIconDrawableName)
        }
        put("shape", shape.name)
        put("widthDp", widthDp.toDouble())
        put("heightDp", heightDp.toDouble())
        if (lockAspectRatio) {
            put("lockAspectRatio", true)
            put("lockedAspectRatio", effectiveAspectRatio.toDouble())
        }
        put("colorArgb", colorArgb)
        put("opacityPercent", opacityPercent.toDouble())
        put("xPercent", xPercent.toDouble())
        put("yPercent", yPercent.toDouble())
        put("movable", movable)
        put("autoHide", autoHide)
        put("autoHideEdge", autoHideEdge)
        put("autoHideFade", autoHideFade)
        put("autoHideOpacityPercent", autoHideOpacityPercent.toDouble())
        put("autoHideDelaySec", autoHideDelaySec.toDouble())
        put("edge", edge.name)
        put("arcRadiusDp", arcRadiusDp.toDouble())
        put("tap", tap.toJson())
        put("doubleTap", doubleTap.toJson())
        put("longPress", longPress.toJson())
        put("swipeUp", swipeUp.toJson())
        put("swipeDown", swipeDown.toJson())
        put("swipeLeft", swipeLeft.toJson())
        put("swipeRight", swipeRight.toJson())
        put("swipeLong", swipeLong.toJson())
        put("swipeHold", swipeHold.toJson())
        put("swipeHoldLeft", swipeHoldLeft.toJson())
        put("swipeHoldRight", swipeHoldRight.toJson())
        put("swipeHoldUp", swipeHoldUp.toJson())
        put("swipeHoldDown", swipeHoldDown.toJson())
        put("menuTrigger", menuTrigger.name)
        put("menuStyle", menuStyle.name)
        put("orbitHoldMs", orbitHoldMs.toDouble())
        put("orbitMoveHoldMs", orbitMoveHoldMs.toDouble())
        put("displayMode", displayMode.name)
        put("interactionMode", interactionMode.name)
        put("handleMode", handleMode.name)
        put("menuEntries", JSONArray().apply { menuEntries.forEach { put(it.toJson()) } })
        animationOverride?.let { put("animationOverride", it.name) }
        doubleTapAnimationOverride?.let {
            put("doubleTapAnimationOverride", it.name)
        }
    }

    companion object {
        const val MIN_SIZE_DP = 20f
        const val MAX_SIZE_DP = 320f
        const val MIN_ASPECT_RATIO = MIN_SIZE_DP / MAX_SIZE_DP
        const val MAX_ASPECT_RATIO = MAX_SIZE_DP / MIN_SIZE_DP

        fun newOfPreset(preset: ElementPreset): FloatingElement =
            when (preset) {
                ElementPreset.Button -> FloatingElement()
                ElementPreset.Bar -> FloatingElement(
                    shape = ElementShape.Pill,
                    widthDp = 132f, heightDp = 52f,
                    xPercent = 50f, yPercent = 88f,
                    displayMode = ElementDisplayMode.Bar
                )
                ElementPreset.EdgeHandle -> FloatingElement(
                    type = ElementType.EdgeHandle,
                    shape = ElementShape.Pill,
                    widthDp = 26f, heightDp = 96f,
                    xPercent = 100f, yPercent = 55f,
                    menuStyle = ElementMenuStyle.Radial,
                    handleMode = ElementHandleMode.Arc
                )
                // Bulle orbitale : maintien, glisser, relâcher. Le
                // principe de flux tactile est inspiré de Halo
                // (Yogesh Paliyal, MIT) ; réimplémentation Ocelys,
                // aucun code ni asset repris. Désactivée par défaut,
                // entrées sûres et remplaçables par le catalogue.
                ElementPreset.OrbitBubble -> FloatingElement(
                    shape = ElementShape.Circle,
                    widthDp = 56f, heightDp = 56f,
                    xPercent = 96f, yPercent = 55f,
                    arcRadiusDp = 132f,
                    menuStyle = ElementMenuStyle.Radial,
                    interactionMode = ElementInteractionMode.Orbit,
                    tap = GestureActionChoice(GestureAction.PREVIOUS_APP),
                    doubleTap = GestureActionChoice(GestureAction.RECENTS),
                    menuEntries = listOf(
                        GestureAction.PREVIOUS_APP,
                        GestureAction.APP_DRAWER_PANEL,
                        GestureAction.FLASHLIGHT,
                        GestureAction.VOLUME_PANEL,
                        GestureAction.MEDIA_PLAY_PAUSE,
                        GestureAction.NOTIFICATIONS
                    ).map {
                        ElementMenuEntry(choice = GestureActionChoice(it))
                    }
                )
            }

        fun fromJson(json: JSONObject?): FloatingElement? {
            if (json == null) return null
            val base = FloatingElement()
            fun choice(key: String): GestureActionChoice =
                GestureActionChoice.fromJson(json.optJSONObject(key))
                    .let { if (it.action.supported) it else GestureActionChoice() }
            val entriesArray = json.optJSONArray("menuEntries")
            val entries = if (entriesArray == null) emptyList() else
                (0 until minOf(entriesArray.length(), 16))
                    .mapNotNull { ElementMenuEntry.fromJson(entriesArray.optJSONObject(it)) }
            // DEMANDE-024 : migration sans perte des anciens types.
            // Toutes les autres valeurs (position, taille, actions,
            // entrées, réglages) sont relues telles quelles ci-dessous.
            val legacyType = json.optString("type", "")
            val migratedType = when (legacyType) {
                "EdgeHandle", "ArcMenu", "Dock" -> ElementType.EdgeHandle
                else -> ElementType.FloatingButton
            }
            val migratedDisplay = ElementDisplayMode.entries.firstOrNull {
                it.name == json.optString("displayMode", "")
            } ?: if (legacyType == "FloatingBar") {
                ElementDisplayMode.Bar
            } else {
                ElementDisplayMode.Button
            }
            val migratedInteraction =
                ElementInteractionMode.entries.firstOrNull {
                    it.name == json.optString("interactionMode", "")
                } ?: if (legacyType == "OrbitBubble") {
                    ElementInteractionMode.Orbit
                } else {
                    ElementInteractionMode.Standard
                }
            val migratedHandle = ElementHandleMode.entries.firstOrNull {
                it.name == json.optString("handleMode", "")
            } ?: if (legacyType == "Dock") {
                ElementHandleMode.Dock
            } else {
                ElementHandleMode.Arc
            }
            val restoredWidth = json.floatOr(
                "widthDp", base.widthDp, MIN_SIZE_DP, MAX_SIZE_DP
            )
            val restoredHeight = json.floatOr(
                "heightDp", base.heightDp, MIN_SIZE_DP, MAX_SIZE_DP
            )
            val restoredLock = json.boolOr("lockAspectRatio", false)
            val restoredRatio = json.floatOr(
                "lockedAspectRatio",
                restoredWidth / restoredHeight,
                MIN_ASPECT_RATIO,
                MAX_ASPECT_RATIO
            )
            return base.copy(
                id = json.optString("id", "").take(64).ifBlank { UUID.randomUUID().toString() },
                type = migratedType,
                name = json.optString("name", "").take(80),
                enabled = json.boolOr("enabled", false),
                icon = ElementIcon.entries.firstOrNull {
                    it.name == json.optString("icon", "")
                } ?: base.icon,
                customIconPackPackage = json
                    .optString("customIconPackPackage", "").trim().take(200)
                    .takeIf { CustomIconChoice.isValidPackageName(it) } ?: "",
                customIconDrawableName = json
                    .optString("customIconDrawableName", "").trim().take(120)
                    .takeIf { CustomIconChoice.isValidDrawableName(it) } ?: "",
                shape = ElementShape.entries.firstOrNull {
                    it.name == json.optString("shape", "")
                } ?: base.shape,
                widthDp = restoredWidth,
                heightDp = restoredHeight,
                lockAspectRatio = restoredLock,
                lockedAspectRatio = restoredRatio,
                colorArgb = json.optLong("colorArgb", base.colorArgb),
                opacityPercent = json.floatOr("opacityPercent", base.opacityPercent, 15f, 100f),
                xPercent = json.floatOr("xPercent", base.xPercent, 0f, 100f),
                yPercent = json.floatOr("yPercent", base.yPercent, 0f, 100f),
                movable = json.boolOr("movable", base.movable),
                autoHide = json.boolOr("autoHide", false),
                autoHideEdge = json.boolOr("autoHideEdge", false),
                autoHideFade = json.boolOr(
                    "autoHideFade", json.boolOr("autoHide", false)
                ),
                autoHideOpacityPercent = json.floatOr(
                    "autoHideOpacityPercent", base.autoHideOpacityPercent, 5f, 90f
                ),
                autoHideDelaySec = json.floatOr("autoHideDelaySec", base.autoHideDelaySec, 2f, 60f),
                edge = ElementEdge.entries.firstOrNull {
                    it.name == json.optString("edge", "")
                } ?: base.edge,
                arcRadiusDp = json.floatOr("arcRadiusDp", base.arcRadiusDp, 72f, 220f),
                tap = choice("tap"),
                doubleTap = choice("doubleTap"),
                longPress = choice("longPress"),
                swipeUp = choice("swipeUp"),
                swipeDown = choice("swipeDown"),
                swipeLeft = choice("swipeLeft"),
                swipeRight = choice("swipeRight"),
                swipeLong = choice("swipeLong"),
                swipeHold = choice("swipeHold"),
                swipeHoldLeft = choice("swipeHoldLeft"),
                swipeHoldRight = choice("swipeHoldRight"),
                swipeHoldUp = choice("swipeHoldUp"),
                swipeHoldDown = choice("swipeHoldDown"),
                menuTrigger = ElementMenuTrigger.entries.firstOrNull {
                    it.name == json.optString("menuTrigger", "")
                } ?: base.menuTrigger,
                menuStyle = ElementMenuStyle.entries.firstOrNull {
                    it.name == json.optString("menuStyle", "")
                } ?: base.menuStyle,
                orbitHoldMs = json.floatOr("orbitHoldMs", base.orbitHoldMs, 120f, 800f),
                orbitMoveHoldMs = json.floatOr(
                    "orbitMoveHoldMs", base.orbitMoveHoldMs, 700f, 2200f
                ),
                displayMode = migratedDisplay,
                interactionMode = migratedInteraction,
                handleMode = migratedHandle,
                menuEntries = entries,
                animationOverride = GestureAnimation.entries.firstOrNull {
                    it.name == json.optString("animationOverride", "")
                },
                doubleTapAnimationOverride =
                    DoubleTapAnimation.entries.firstOrNull {
                        it.name == json.optString(
                            "doubleTapAnimationOverride", ""
                        )
                    }
            ).let { restored ->
                // Sauvegarde incohérente : le ratio lié fait foi,
                // largeur conservée autant que les bornes le permettent.
                if (restored.lockAspectRatio) {
                    restored.withWidthDp(restored.widthDp)
                } else {
                    restored
                }
            }
        }
    }
}

data class ElementsSettings(
    val enabled: Boolean = false,
    val activeInApp: Boolean = false,
    val vibration: Boolean = true,
    val magneticSnap: Boolean = false,
    val activationAnimation: GestureAnimation = GestureAnimation.HALO,
    val doubleTapDelayMs: Float = 320f,
    /** BUG-038 : animation spéciale du double tap, globale. */
    val doubleTapAnimation: DoubleTapAnimation = DoubleTapAnimation.DoubleRing,
    /**
     * #19 : aperçu et exploration des gestes d'éléments, même
     * principe que l'aperçu des gestes de bord. Désactivé par
     * défaut : désactivé, le comportement est strictement celui
     * d'avant. Activé, une bulle montre l'action du glissé en
     * cours, elle part au relâchement, et relâcher sur l'élément
     * annule. Le contenu de la bulle suit le réglage d'affichage
     * des gestes de bord (un seul style à régler).
     */
    val previewEnabled: Boolean = false,
    val elements: List<FloatingElement> = emptyList()
) {
    /** Style effectif d'un élément : surcharge si présente, sinon global. */
    fun animationFor(element: FloatingElement): GestureAnimation =
        element.animationOverride ?: activationAnimation

    /** Animation double tap effective d'un élément. */
    fun doubleTapAnimationFor(element: FloatingElement): DoubleTapAnimation =
        element.doubleTapAnimationOverride ?: doubleTapAnimation

    fun withElement(updated: FloatingElement): ElementsSettings =
        copy(elements = elements.map { if (it.id == updated.id) updated else it })

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("activeInApp", activeInApp)
        put("vibration", vibration)
        put("magneticSnap", magneticSnap)
        put("activationAnimation", activationAnimation.name)
        put("doubleTapDelayMs", doubleTapDelayMs.toDouble())
        put("doubleTapAnimation", doubleTapAnimation.name)
        put("previewEnabled", previewEnabled)
        put("elements", JSONArray().apply { elements.forEach { put(it.toJson()) } })
    }

    companion object {
        val Default = ElementsSettings()
        const val MAX_ELEMENTS = 16

        fun fromJson(json: JSONObject?): ElementsSettings {
            if (json == null) return Default
            val array = json.optJSONArray("elements")
            val elements = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_ELEMENTS))
                    .mapNotNull { FloatingElement.fromJson(array.optJSONObject(it)) }
                    .distinctBy { it.id }
            return ElementsSettings(
                enabled = json.boolOr("enabled", false),
                activeInApp = json.boolOr("activeInApp", false),
                vibration = json.boolOr("vibration", true),
                magneticSnap = json.boolOr("magneticSnap", false),
                activationAnimation = GestureAnimation.entries.firstOrNull {
                    it.name == json.optString("activationAnimation", "")
                } ?: GestureAnimation.HALO,
                doubleTapDelayMs = json.floatOr("doubleTapDelayMs", 320f, 180f, 600f),
                doubleTapAnimation = DoubleTapAnimation.entries.firstOrNull {
                    it.name == json.optString("doubleTapAnimation", "")
                } ?: DoubleTapAnimation.DoubleRing,
                // #19 : absent des anciennes sauvegardes = désactivé.
                previewEnabled = json.boolOr("previewEnabled", false),
                elements = elements
            )
        }
    }
}

private fun JSONObject.boolOr(key: String, default: Boolean): Boolean =
    opt(key) as? Boolean ?: default

private fun JSONObject.floatOr(key: String, default: Float, min: Float, max: Float): Float {
    val value = when (val raw = opt(key)) {
        is Number -> raw.toFloat()
        is String -> raw.toFloatOrNull()
        else -> null
    } ?: return default
    return if (value.isFinite()) value.coerceIn(min, max) else default
}
