/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gestes de bord réintégrés depuis Orbit Touch 0.9.0 (1.0.0-refonte.4) :
 * 12 zones (4 bords × 3 segments), 9 déclencheurs par zone. Le format JSON
 * est celui de la section `gestures` des sauvegardes 0.9.0, pour que la
 * migration et l'export/import restent compatibles.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject

enum class GestureEdge { LEFT, RIGHT, BOTTOM, TOP }

enum class GestureTrigger {
    SWIPE, SWIPE_LONG, SWIPE_HOLD,
    SWIPE_HOLD_LEFT, SWIPE_HOLD_RIGHT, SWIPE_HOLD_UP, SWIPE_HOLD_DOWN,
    SWIPE_LEFT, SWIPE_RIGHT, SWIPE_UP, SWIPE_DOWN,
    TAP, LONG_PRESS, DOUBLE_TAP
}

/** Styles de retour visuel (idée 36) : aucun, pilule classique,
 *  anneau halo, points rebond, onde. Noms persistés, ne pas renommer. */
enum class GestureAnimation { NONE, CLASSIC, HALO, BOUNCE, WAVE }

/**
 * DEMANDE-022 (aperçu et exploration des gestes) : ce que la bulle
 * d'aperçu affiche pendant le geste. Choix de Miai : icône seule,
 * icône + texte, ou texte seul. Noms persistés, ne pas renommer ;
 * une valeur inconnue (sauvegarde plus récente, import) retombe sur
 * icône + texte, le défaut.
 */
enum class GesturePreviewDisplay {
    ICON, ICON_TEXT, TEXT;

    companion object {
        fun fromName(name: String?): GesturePreviewDisplay =
            entries.firstOrNull { it.name == name } ?: ICON_TEXT
    }
}

/**
 * BUG-038 (animation spéciale double tap) : retour distinct quand un
 * double tap se déclenche, pour le distinguer d'un tap simple ou
 * d'un glissement. [Same] garde l'animation d'activation habituelle
 * (ancien comportement). Réglage global + exception par zone et par
 * élément, comme l'animation d'activation. L'île n'a pas de
 * déclencheur double tap dans l'architecture actuelle (le tap
 * ouvre/replie), donc seuls gestes et éléments sont concernés.
 */
enum class DoubleTapAnimation { Same, DoubleRing, PulsePair, Burst }

/**
 * Catalogue d'actions Orbit. Les noms sont ceux de la 0.9.0 (compatibilité
 * des sauvegardes) ; [supported] dit ce que la refonte sait exécuter.
 * Widgets, macros, presse-papiers et profils ne sont pas encore
 * réintégrés : une action non supportée importée devient « Aucune » et
 * est signalée dans le résumé de migration.
 */
enum class GestureAction(val supported: Boolean = true) {
    NONE,
    BACK,
    HOME,
    RECENTS,
    NOTIFICATIONS,
    QUICK_SETTINGS,
    SPLIT_SCREEN,
    SCREENSHOT,
    LOCK_SCREEN,
    POWER_MENU,
    FLASHLIGHT,
    VOLUME_UP,
    VOLUME_DOWN,
    MEDIA_PLAY_PAUSE,
    MEDIA_NEXT,
    MEDIA_PREVIOUS,
    OPEN_APP,
    PREVIOUS_APP,
    OPEN_FILE,
    TOGGLE_WIDGET,
    VOLUME_PANEL,
    BRIGHTNESS_PANEL,
    RUN_MACRO,
    PASTE_TEXT,
    CLIPBOARD_PANEL,
    ROTATION_AUTO,
    DO_NOT_DISTURB,
    TIMER_EXPRESS(supported = false),
    OPEN_SETTING,
    SWITCH_PROFILE,
    SUBMENU(supported = false),
    STOP_MACRO,
    TASKS_PANEL,
    NOTES_PANEL,
    AGENDA_PANEL,
    // DEMANDE-009 : alias historique du panneau Applications
    // (APP_DRAWER_PANEL), conservé pour les réglages enregistrés.
    RECENTS_PANEL,
    BREEZY_PANEL,
    CAFFEINE,
    INPUT_METHOD,
    PINS_PANEL,
    // Nom historique conservé pour les gestes enregistrés :
    // épingle désormais une capture d'écran (consentie), plus du texte.
    PIN_SCREEN_TEXT,
    COPY_SCREEN_TEXT,
    ONE_HAND_TOGGLE,
    GRAVITY_TRIGGER,
    // BUG-033 : raccourci vers un dossier (URI d'arbre SAF choisie
    // explicitement, permission persistante en lecture seule).
    OPEN_FOLDER,
    // BUG-034 : saisie rapide d'un pense-bête épinglé en notification.
    REMINDER_PANEL,
    // BUG-037 : panneau historique des notifications (local, opt-in).
    HISTORY_PANEL,
    // BUG-043 : panneau bas de contrôle de l'île aux pouces.
    ISLAND_CONTROL_PANEL,
    // BUG-039 : enregistrer / rejouer une séquence de clics.
    RECORD_SEQUENCE,
    RUN_SEQUENCE,
    // Idée 50 + DEMANDE-009 : panneau Applications unique
    // (favoris, récentes, toutes les applications).
    APP_DRAWER_PANEL,
    // DEMANDE-005 : ouvrir une application en fenêtre flottante.
    OPEN_APP_FLOATING,
    // BUG-030 : ouvrir une ou deux applications choisies en écran
    // partagé (target = "haut|bas" ou "haut" seul, voir SplitPair).
    OPEN_SPLIT_PAIR,
    // Idée 64 : panneau des raccourcis internes des applications.
    INTERNAL_SHORTCUTS_PANEL,
    // Idée 84 : panneau boussole, niveau, règle, lampe.
    UTILITY_TOOLS_PANEL,
    // OCR local Tesseract, modèles via Ocelys Downloader.
    OCR_SCREEN,
    // BUG-075 : panneau de défilement à poignée déportée (barre de
    // l'app essayée d'abord par glissement injecté au bord, repli
    // proportionnel par nœuds d'accessibilité).
    SCROLL_PANEL,
    // BUG-075 : désactiver les zones de gestes 10 s, réactivation
    // automatique, compte à rebours visible non tactile.
    PAUSE_GESTURES_10S,
    // #53 : ouvrir un site web (adresse saisie et validée par
    // l'utilisateur, target = URL normalisée) dans le navigateur du
    // système, sur action explicite. Aucun réseau côté Ocelys.
    OPEN_WEBSITE,
    // #20 : panneau mémo « Mes gestes » (liste lisible des gestes
    // configurés), opt-in désactivé par défaut.
    GESTURE_MEMO_PANEL,
    // #13 : basculer le filtre d'écran (« encore moins lumineux »),
    // seulement si l'opt-in des réglages est accordé.
    SCREEN_FILTER_TOGGLE,
    // #14 : ouvrir les réglages rapides sur la tuile d'enregistrement
    // d'écran du système. Aucun enregistreur maison : Android ne
    // donne pas d'API publique pour démarrer/arrêter celui du système,
    // l'action mène honnêtement à sa tuile.
    SCREEN_RECORD_SYSTEM,
    // #29 : panneau compteur de pas, opt-in désactivé par défaut.
    STEP_COUNTER_PANEL;

    companion object {
        fun fromName(name: String?): GestureAction =
            entries.firstOrNull { it.name == name } ?: NONE
    }
}

/** Une action choisie ; [target] = paquet (OPEN_APP), URI (OPEN_FILE/OPEN_FOLDER) ou clé de réglage. */
data class GestureActionChoice(
    val action: GestureAction = GestureAction.NONE,
    val target: String = "",
    val label: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("action", action.name)
        if (target.isNotBlank()) put("target", target)
        if (label.isNotBlank()) put("label", label)
    }

    companion object {
        fun fromJson(json: JSONObject?): GestureActionChoice {
            if (json == null) return GestureActionChoice()
            val action = GestureAction.fromName(json.optString("action", ""))
            // Migration : une action retirée du catalogue (ex.
            // « Traduire l'écran », dictionnaire abandonné) ou
            // inconnue retombe sur « Aucune », sans cible ni
            // libellé fantôme, dans les gestes, éléments, macros
            // et sauvegardes anciennes. Jamais de crash.
            if (action == GestureAction.NONE) return GestureActionChoice()
            val target = json.optString("target", "").take(2048)
            val label = json.optString("label", "").take(200)
            // #53 : une adresse de site relue (sauvegarde, import)
            // est revalidée et normalisée ; invalide ou autre schéma
            // = « Aucune », jamais une adresse douteuse conservée.
            if (action == GestureAction.OPEN_WEBSITE) {
                val normalized = WebsiteUrl.normalize(target)
                    ?: return GestureActionChoice()
                return GestureActionChoice(
                    action, normalized,
                    label.ifBlank { WebsiteUrl.hostOf(normalized) }
                )
            }
            return GestureActionChoice(action, target, label)
        }
    }
}


/**
 * Styles de languette (#21) : forme du dessin des zones visibles.
 * Dessin statique seulement, zone tactile inchangée quelle que
 * soit la forme. [Current] = style historique, défaut.
 */
enum class EdgeStripStyle {
    Current, ThinPill, ThickPill, Segments, Chevrons;

    companion object {
        fun fromName(name: String?): EdgeStripStyle =
            entries.firstOrNull { it.name == name } ?: Current
    }
}

/** Couleur d'accent de la languette ; [Default] = accent actuel. */
enum class EdgeStripAccent(val argb: Int?) {
    Default(null),
    Cyan(0xFF22D3EE.toInt()),
    Green(0xFF34C759.toInt()),
    Orange(0xFFFF9F0A.toInt()),
    Pink(0xFFFF375F.toInt()),
    Violet(0xFF8B5CF6.toInt()),
    White(0xFFFFFFFF.toInt());

    companion object {
        fun fromName(name: String?): EdgeStripAccent =
            entries.firstOrNull { it.name == name } ?: Default
    }
}

data class GestureZone(
    val edge: GestureEdge,
    val segment: Int,
    val enabled: Boolean = true,
    val swipe: GestureActionChoice = GestureActionChoice(),
    val swipeLong: GestureActionChoice = GestureActionChoice(),
    val swipeHold: GestureActionChoice = GestureActionChoice(),
    // Glissé long temporisé par direction ; vide = repli swipeHold.
    val swipeHoldLeft: GestureActionChoice = GestureActionChoice(),
    val swipeHoldRight: GestureActionChoice = GestureActionChoice(),
    val swipeHoldUp: GestureActionChoice = GestureActionChoice(),
    val swipeHoldDown: GestureActionChoice = GestureActionChoice(),
    val swipeLeft: GestureActionChoice = GestureActionChoice(),
    val swipeRight: GestureActionChoice = GestureActionChoice(),
    val swipeUp: GestureActionChoice = GestureActionChoice(),
    val swipeDown: GestureActionChoice = GestureActionChoice(),
    val tap: GestureActionChoice = GestureActionChoice(),
    val longPress: GestureActionChoice = GestureActionChoice(),
    val doubleTap: GestureActionChoice = GestureActionChoice(),
    /**
     * Surcharge de visibilité pour cette zone (issue #39) ;
     * null = comme le global [EdgeGestureSettings.showZones].
     * true force la surbrillance de cette seule zone, false la
     * masque même si le global affiche toutes les zones. La
     * visibilité ne change jamais la surface tactile : une zone
     * sans action forcée visible existe pour être positionnée,
     * comme avec le global.
     */
    val showOverride: Boolean? = null,
    /** Surcharge d'animation pour cette zone ; null = comme le global. */
    val animationOverride: GestureAnimation? = null,
    /** Surcharge d'animation double tap ; null = comme le global. */
    val doubleTapAnimationOverride: DoubleTapAnimation? = null
) {
    val key: String get() = "${edge.name}_$segment"

    fun choiceFor(trigger: GestureTrigger): GestureActionChoice = when (trigger) {
        GestureTrigger.SWIPE -> swipe
        GestureTrigger.SWIPE_LONG -> swipeLong
        GestureTrigger.SWIPE_HOLD -> swipeHold
        GestureTrigger.SWIPE_HOLD_LEFT -> swipeHoldLeft
        GestureTrigger.SWIPE_HOLD_RIGHT -> swipeHoldRight
        GestureTrigger.SWIPE_HOLD_UP -> swipeHoldUp
        GestureTrigger.SWIPE_HOLD_DOWN -> swipeHoldDown
        GestureTrigger.SWIPE_LEFT -> swipeLeft
        GestureTrigger.SWIPE_RIGHT -> swipeRight
        GestureTrigger.SWIPE_UP -> swipeUp
        GestureTrigger.SWIPE_DOWN -> swipeDown
        GestureTrigger.TAP -> tap
        GestureTrigger.LONG_PRESS -> longPress
        GestureTrigger.DOUBLE_TAP -> doubleTap
    }

    fun withChoice(trigger: GestureTrigger, choice: GestureActionChoice): GestureZone =
        when (trigger) {
            GestureTrigger.SWIPE -> copy(swipe = choice)
            GestureTrigger.SWIPE_LONG -> copy(swipeLong = choice)
            GestureTrigger.SWIPE_HOLD -> copy(swipeHold = choice)
            GestureTrigger.SWIPE_HOLD_LEFT -> copy(swipeHoldLeft = choice)
            GestureTrigger.SWIPE_HOLD_RIGHT -> copy(swipeHoldRight = choice)
            GestureTrigger.SWIPE_HOLD_UP -> copy(swipeHoldUp = choice)
            GestureTrigger.SWIPE_HOLD_DOWN -> copy(swipeHoldDown = choice)
            GestureTrigger.SWIPE_LEFT -> copy(swipeLeft = choice)
            GestureTrigger.SWIPE_RIGHT -> copy(swipeRight = choice)
            GestureTrigger.SWIPE_UP -> copy(swipeUp = choice)
            GestureTrigger.SWIPE_DOWN -> copy(swipeDown = choice)
            GestureTrigger.TAP -> copy(tap = choice)
            GestureTrigger.LONG_PRESS -> copy(longPress = choice)
            GestureTrigger.DOUBLE_TAP -> copy(doubleTap = choice)
        }

    fun hasAnyAction(): Boolean =
        GestureTrigger.entries.any { choiceFor(it).action != GestureAction.NONE }

    fun hasUnsupportedAction(): Boolean =
        GestureTrigger.entries.any {
            val action = choiceFor(it).action
            action != GestureAction.NONE && !action.supported
        }

    /** Remplace les actions non supportées par « Aucune » (import 0.9.0). */
    fun withoutUnsupported(): GestureZone {
        var zone = this
        GestureTrigger.entries.forEach { trigger ->
            val choice = zone.choiceFor(trigger)
            if (!choice.action.supported) {
                zone = zone.withChoice(trigger, GestureActionChoice())
            }
        }
        return zone
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("edge", edge.name)
        put("segment", segment)
        put("enabled", enabled)
        put("swipe", swipe.toJson())
        put("swipeLong", swipeLong.toJson())
        put("swipeHold", swipeHold.toJson())
        put("swipeHoldLeft", swipeHoldLeft.toJson())
        put("swipeHoldRight", swipeHoldRight.toJson())
        put("swipeHoldUp", swipeHoldUp.toJson())
        put("swipeHoldDown", swipeHoldDown.toJson())
        put("swipeLeft", swipeLeft.toJson())
        put("swipeRight", swipeRight.toJson())
        put("swipeUp", swipeUp.toJson())
        put("swipeDown", swipeDown.toJson())
        put("tap", tap.toJson())
        put("longPress", longPress.toJson())
        put("doubleTap", doubleTap.toJson())
        showOverride?.let { put("showOverride", it) }
        animationOverride?.let { put("animationOverride", it.name) }
        doubleTapAnimationOverride?.let {
            put("doubleTapAnimationOverride", it.name)
        }
    }
}

data class EdgeGestureSettings(
    val enabled: Boolean = false,
    val thicknessDp: Float = 18f,
    val segmentLengthPercent: Float = 90f,
    val thresholdDp: Float = 56f,
    val longSwipeThresholdDp: Float = 140f,
    val longPressMs: Float = 450f,
    // BUG-019 (glissé long, 300 ms déjà trop long) : défaut plus
    // réactif, plage descendant nettement sous 300 ms.
    val swipeHoldMs: Float = SWIPE_HOLD_DEFAULT_MS,
    val vibration: Boolean = true,
    val animation: GestureAnimation = GestureAnimation.HALO,
    val showZones: Boolean = false,
    val edgeInsetDp: Float = 0f,
    val offsetXDp: Float = 0f,
    val offsetYDp: Float = 0f,
    /**
     * BUG-075 : coin haut exclu des zones de gestes, réglable.
     * 0 = comportement actuel strictement préservé (défaut) ;
     * ~96 dp libère le bouton trois points en haut à droite (et
     * son symétrique à gauche) : les zones hautes démarrent sous
     * la barre d'outils. Tactile seulement réduit, jamais étendu.
     */
    val topCornerExclusionDp: Float = 0f,
    val activeInApp: Boolean = false,
    /**
     * BUG-040 : optionnel, désactivé par défaut (comportement
     * actuel préservé). Quand il est actif et que le clavier est
     * ouvert, les zones latérales basses (gauche/droite, segment du
     * bas) sont retirées pour ne pas voler les touches du clavier.
     */
    val disableLowerSideZonesWithKeyboard: Boolean = false,
    val doubleTapDelayMs: Float = 320f,
    /** BUG-038 : animation spéciale du double tap, globale. */
    val doubleTapAnimation: DoubleTapAnimation = DoubleTapAnimation.DoubleRing,
    /**
     * DEMANDE-022 : aperçu et exploration des gestes de bord.
     * Désactivé par défaut (optionnel toujours) : désactivé, le
     * comportement est strictement celui d'avant, déclenchement dès
     * la détection. Activé, une bulle montre l'action du geste en
     * cours et les glissés ne partent qu'au relâchement du doigt,
     * avec annulation si le doigt est relâché sur la zone du geste.
     */
    val previewEnabled: Boolean = false,
    /** DEMANDE-022 : contenu de la bulle d'aperçu. */
    val previewDisplay: GesturePreviewDisplay = GesturePreviewDisplay.ICON_TEXT,
    /**
     * Issue #41 : bulle d'aperçu discrète (plus petite, plus
     * transparente, armée sans fond plein d'accent). Désactivée
     * par défaut : la bulle actuelle est inchangée tant que
     * l'option n'est pas choisie.
     */
    val previewDiscreet: Boolean = false,
    /** Styles de languette (#21) : forme, transparence et accent
     *  indépendants ; défauts = dessin actuel inchangé. */
    val stripStyle: EdgeStripStyle = EdgeStripStyle.Current,
    /** Opacité du dessin en pour cent (5 à 100) ; 27 ≈ actuel. */
    val stripOpacityPercent: Float = 27f,
    val stripAccent: EdgeStripAccent = EdgeStripAccent.Default,
    val zones: List<GestureZone> = defaultZones()
) {
    fun zone(edge: GestureEdge, segment: Int): GestureZone =
        zones.firstOrNull { it.edge == edge && it.segment == segment }
            ?: GestureZone(edge, segment)

    /** Visibilité effective d'une zone : surcharge, sinon global. */
    fun zoneVisible(zone: GestureZone): Boolean =
        zone.showOverride ?: showZones

    /** Style effectif d'une zone : surcharge si présente, sinon global. */
    fun animationFor(zone: GestureZone): GestureAnimation =
        zone.animationOverride ?: animation

    /** Animation double tap effective d'une zone. */
    fun doubleTapAnimationFor(zone: GestureZone): DoubleTapAnimation =
        zone.doubleTapAnimationOverride ?: doubleTapAnimation

    fun withZone(updated: GestureZone): EdgeGestureSettings =
        copy(zones = zones.map { if (it.key == updated.key) updated else it })

    /** Même format que la section `gestures` des sauvegardes Orbit 0.9.0. */
    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("thicknessDp", thicknessDp.toDouble())
        put("segmentLengthPercent", segmentLengthPercent.toDouble())
        put("thresholdDp", thresholdDp.toDouble())
        put("longSwipeThresholdDp", longSwipeThresholdDp.toDouble())
        put("longPressMs", longPressMs.toDouble())
        put("swipeHoldMs", swipeHoldMs.toDouble())
        put("vibration", vibration)
        put("activationAnimation", animation.name)
        put("showZones", showZones)
        put("edgeInsetDp", edgeInsetDp.toDouble())
        put("offsetXDp", offsetXDp.toDouble())
        put("offsetYDp", offsetYDp.toDouble())
        put("topCornerExclusionDp", topCornerExclusionDp.toDouble())
        put("activeInApp", activeInApp)
        put("disableLowerSideZonesWithKeyboard", disableLowerSideZonesWithKeyboard)
        put("doubleTapDelayMs", doubleTapDelayMs.toDouble())
        put("doubleTapAnimation", doubleTapAnimation.name)
        put("previewEnabled", previewEnabled)
        put("previewDisplay", previewDisplay.name)
        put("previewDiscreet", previewDiscreet)
        put("stripStyle", stripStyle.name)
        put("stripOpacityPercent", stripOpacityPercent.toDouble())
        put("stripAccent", stripAccent.name)
        put("zones", JSONArray().apply { zones.forEach { put(it.toJson()) } })
    }

    companion object {
        const val SWIPE_HOLD_MIN_MS = 80f
        const val SWIPE_HOLD_MAX_MS = 2000f
        const val SWIPE_HOLD_DEFAULT_MS = 350f

        val Default = EdgeGestureSettings()

        fun defaultZones(): List<GestureZone> {
            val defaults = mapOf(
                (GestureEdge.LEFT to 1) to GestureAction.BACK,
                (GestureEdge.RIGHT to 1) to GestureAction.BACK,
                (GestureEdge.BOTTOM to 1) to GestureAction.HOME,
                (GestureEdge.BOTTOM to 0) to GestureAction.RECENTS,
                (GestureEdge.BOTTOM to 2) to GestureAction.NOTIFICATIONS
            )
            return GestureEdge.entries.flatMap { edge ->
                (0..2).map { segment ->
                    GestureZone(
                        edge = edge,
                        segment = segment,
                        swipe = GestureActionChoice(
                            defaults[edge to segment] ?: GestureAction.NONE
                        )
                    )
                }
            }
        }

        /**
         * Lecture tolérante (sauvegarde 0.9.0 ou export refonte) : champs
         * manquants/inconnus ignorés, valeurs bornées comme en 0.9.0.
         */
        fun fromJson(json: JSONObject?): EdgeGestureSettings {
            if (json == null) return Default
            val defaults = Default
            val zonesByKey = defaults.zones.associateBy { it.key }.toMutableMap()
            val zonesJson = json.optJSONArray("zones")
            if (zonesJson != null) {
                for (index in 0 until zonesJson.length()) {
                    val zoneJson = zonesJson.optJSONObject(index) ?: continue
                    val edge = GestureEdge.entries.firstOrNull {
                        it.name == zoneJson.optString("edge", "")
                    } ?: continue
                    val segment = zoneJson.optInt("segment", -1)
                    if (segment !in 0..2) continue
                    val base = zonesByKey["${edge.name}_$segment"] ?: continue
                    zonesByKey[base.key] = base.copy(
                        enabled = zoneJson.boolOr("enabled", base.enabled),
                        swipe = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipe")),
                        swipeLong = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeLong")),
                        swipeHold = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeHold")),
                        swipeHoldLeft = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeHoldLeft")),
                        swipeHoldRight = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeHoldRight")),
                        swipeHoldUp = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeHoldUp")),
                        swipeHoldDown = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeHoldDown")),
                        swipeLeft = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeLeft")),
                        swipeRight = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeRight")),
                        swipeUp = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeUp")),
                        swipeDown = GestureActionChoice.fromJson(zoneJson.optJSONObject("swipeDown")),
                        tap = GestureActionChoice.fromJson(zoneJson.optJSONObject("tap")),
                        longPress = GestureActionChoice.fromJson(zoneJson.optJSONObject("longPress")),
                        doubleTap = GestureActionChoice.fromJson(zoneJson.optJSONObject("doubleTap")),
                        // Absent ou non booléen (ancienne sauvegarde,
                        // import) : null, donc comme le global.
                        showOverride = zoneJson.opt("showOverride") as? Boolean,
                        animationOverride = GestureAnimation.entries.firstOrNull {
                            it.name == zoneJson.optString("animationOverride", "")
                        },
                        doubleTapAnimationOverride =
                            DoubleTapAnimation.entries.firstOrNull {
                                it.name == zoneJson.optString(
                                    "doubleTapAnimationOverride", ""
                                )
                            }
                    )
                }
            }
            return defaults.copy(
                enabled = json.boolOr("enabled", defaults.enabled),
                thicknessDp = json.floatOr("thicknessDp", defaults.thicknessDp, 8f, 40f),
                segmentLengthPercent = json.floatOr(
                    "segmentLengthPercent", defaults.segmentLengthPercent, 30f, 100f
                ),
                thresholdDp = json.floatOr("thresholdDp", defaults.thresholdDp, 24f, 120f),
                longSwipeThresholdDp = json.floatOr(
                    "longSwipeThresholdDp", defaults.longSwipeThresholdDp, 80f, 260f
                ),
                longPressMs = json.floatOr("longPressMs", defaults.longPressMs, 250f, 900f),
                // Réglage existant préservé tel quel (300 ms reste
                // 300 ms) ; seule la borne basse descend à 80 ms.
                swipeHoldMs = json.floatOr(
                    "swipeHoldMs", defaults.swipeHoldMs,
                    SWIPE_HOLD_MIN_MS, SWIPE_HOLD_MAX_MS
                ),
                vibration = json.boolOr("vibration", defaults.vibration),
                animation = GestureAnimation.entries.firstOrNull {
                    it.name == json.optString("activationAnimation", "")
                } ?: defaults.animation,
                showZones = json.boolOr("showZones", defaults.showZones),
                edgeInsetDp = json.floatOr("edgeInsetDp", defaults.edgeInsetDp, -24f, 48f),
                offsetXDp = json.floatOr("offsetXDp", defaults.offsetXDp, -60f, 60f),
                offsetYDp = json.floatOr("offsetYDp", defaults.offsetYDp, -60f, 60f),
                topCornerExclusionDp = json.floatOr(
                    "topCornerExclusionDp", defaults.topCornerExclusionDp, 0f, 160f
                ),
                activeInApp = json.boolOr("activeInApp", defaults.activeInApp),
                disableLowerSideZonesWithKeyboard = json.boolOr(
                    "disableLowerSideZonesWithKeyboard",
                    defaults.disableLowerSideZonesWithKeyboard
                ),
                doubleTapDelayMs = json.floatOr("doubleTapDelayMs", defaults.doubleTapDelayMs, 180f, 600f),
                doubleTapAnimation = DoubleTapAnimation.entries.firstOrNull {
                    it.name == json.optString("doubleTapAnimation", "")
                } ?: defaults.doubleTapAnimation,
                // DEMANDE-022 : absents des anciennes sauvegardes,
                // les défauts (désactivé, icône + texte) s'appliquent.
                previewEnabled = json.boolOr(
                    "previewEnabled", defaults.previewEnabled
                ),
                previewDisplay = GesturePreviewDisplay.fromName(
                    json.optString("previewDisplay", "")
                ),
                previewDiscreet = json.boolOr(
                    "previewDiscreet", defaults.previewDiscreet
                ),
                stripStyle = EdgeStripStyle.fromName(
                    json.optString("stripStyle", "")
                ),
                stripOpacityPercent = json.floatOr(
                    "stripOpacityPercent",
                    defaults.stripOpacityPercent, 5f, 100f
                ),
                stripAccent = EdgeStripAccent.fromName(
                    json.optString("stripAccent", "")
                ),
                zones = defaults.zones.map { zonesByKey[it.key] ?: it }
            )
        }

        private fun JSONObject.boolOr(key: String, default: Boolean): Boolean =
            opt(key) as? Boolean ?: default

        private fun JSONObject.floatOr(
            key: String,
            default: Float,
            min: Float,
            max: Float
        ): Float {
            val value = when (val raw = opt(key)) {
                is Number -> raw.toFloat()
                is String -> raw.toFloatOrNull()
                else -> null
            } ?: return default
            return if (value.isFinite()) value.coerceIn(min, max) else default
        }
    }
}
