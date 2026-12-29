/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Macros, presse-papiers, profils, panneaux et caféine
 * (1.0.0-refonte.11, idées 3 à 7 et 59). Tout est optionnel et
 * désactivé par défaut quand c'est cohérent. Format JSON propre à
 * Ocelys, tolérant à la lecture, borné partout.
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class MacroStep(
    val id: String = UUID.randomUUID().toString(),
    val choice: GestureActionChoice = GestureActionChoice(),
    val delayAfterMs: Float = 400f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("choice", choice.toJson())
        put("delayAfterMs", delayAfterMs.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject?): MacroStep? {
            if (json == null) return null
            val choice = GestureActionChoice.fromJson(json.optJSONObject("choice"))
            // Garde-fou : pas de macro dans une macro, pas d'action
            // inconnue ou retirée (repli « Aucune » = étape retirée,
            // le reste de la macro est conservé).
            if (choice.action == GestureAction.NONE ||
                !choice.action.supported ||
                choice.action == GestureAction.RUN_MACRO ||
                choice.action == GestureAction.RECORD_SEQUENCE ||
                choice.action == GestureAction.RUN_SEQUENCE
            ) {
                return null
            }
            return MacroStep(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                choice = choice,
                delayAfterMs = json.floatOr("delayAfterMs", 400f, 0f, 10_000f)
            )
        }
    }
}

data class OcelysMacro(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    val steps: List<MacroStep> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("enabled", enabled)
        put("steps", JSONArray().apply { steps.forEach { put(it.toJson()) } })
    }

    companion object {
        const val MAX_STEPS = 24

        fun fromJson(json: JSONObject?): OcelysMacro? {
            if (json == null) return null
            val array = json.optJSONArray("steps")
            val steps = if (array == null) emptyList() else
                (0 until minOf(array.length(), MAX_STEPS))
                    .mapNotNull { MacroStep.fromJson(array.optJSONObject(it)) }
            return OcelysMacro(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "").take(80),
                enabled = json.boolOr("enabled", true),
                steps = steps
            )
        }
    }
}

data class SavedText(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val text: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("text", text)
        put("createdAtMs", createdAtMs)
    }

    companion object {
        fun fromJson(json: JSONObject?): SavedText? {
            if (json == null) return null
            val text = json.optString("text", "").take(4_000)
            if (text.isBlank()) return null
            return SavedText(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                title = json.optString("title", "").take(80),
                text = text,
                createdAtMs = json.optLong("createdAtMs", 0L)
            )
        }
    }
}

enum class ProfileCondition { Manual, Time, App, Orientation }

enum class ProfileOrientation { Portrait, Landscape }

/**
 * Profil : quand sa condition est remplie, il peut forcer l'état des
 * gestes et des éléments (null = ne touche à rien). Priorité explicite :
 * à condition égale, la priorité la plus haute gagne. Aucun réglage
 * existant n'est écrasé, l'effet est calculé à l'affichage des overlays.
 */
data class OcelysProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = false,
    val priority: Int = 0,
    val condition: ProfileCondition = ProfileCondition.Manual,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 7 * 60,
    val packageName: String = "",
    val appLabel: String = "",
    val orientation: ProfileOrientation = ProfileOrientation.Landscape,
    val gesturesOverride: Boolean? = null,
    val elementsOverride: Boolean? = null
) {
    fun matches(
        minuteOfDay: Int,
        foregroundPackage: String?,
        landscape: Boolean,
        manualProfileId: String?
    ): Boolean {
        if (!enabled) return false
        return when (condition) {
            ProfileCondition.Manual -> id == manualProfileId
            ProfileCondition.Time -> if (startMinute <= endMinute) {
                minuteOfDay in startMinute until endMinute
            } else {
                minuteOfDay >= startMinute || minuteOfDay < endMinute
            }
            ProfileCondition.App ->
                packageName.isNotBlank() && packageName == foregroundPackage
            ProfileCondition.Orientation ->
                landscape == (orientation == ProfileOrientation.Landscape)
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("enabled", enabled)
        put("priority", priority)
        put("condition", condition.name)
        put("startMinute", startMinute)
        put("endMinute", endMinute)
        put("packageName", packageName)
        put("appLabel", appLabel)
        put("orientation", orientation.name)
        gesturesOverride?.let { put("gesturesOverride", it) }
        elementsOverride?.let { put("elementsOverride", it) }
    }

    companion object {
        fun fromJson(json: JSONObject?): OcelysProfile? {
            if (json == null) return null
            fun overrideOrNull(key: String): Boolean? =
                json.opt(key) as? Boolean
            return OcelysProfile(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "").take(80),
                enabled = json.boolOr("enabled", false),
                priority = json.optInt("priority", 0).coerceIn(-10, 10),
                condition = ProfileCondition.entries.firstOrNull {
                    it.name == json.optString("condition", "")
                } ?: ProfileCondition.Manual,
                startMinute = json.optInt("startMinute", 22 * 60).coerceIn(0, 1439),
                endMinute = json.optInt("endMinute", 7 * 60).coerceIn(0, 1439),
                packageName = json.optString("packageName", "").take(200),
                appLabel = json.optString("appLabel", "").take(120),
                orientation = ProfileOrientation.entries.firstOrNull {
                    it.name == json.optString("orientation", "")
                } ?: ProfileOrientation.Landscape,
                gesturesOverride = overrideOrNull("gesturesOverride"),
                elementsOverride = overrideOrNull("elementsOverride")
            )
        }
    }
}

data class TaskItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val done: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("done", done)
    }

    companion object {
        fun fromJson(json: JSONObject?): TaskItem? {
            if (json == null) return null
            val title = json.optString("title", "").take(200)
            if (title.isBlank()) return null
            return TaskItem(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                title = title,
                done = json.boolOr("done", false)
            )
        }
    }
}

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("body", body)
    }

    companion object {
        fun fromJson(json: JSONObject?): NoteItem? {
            if (json == null) return null
            val title = json.optString("title", "").take(120)
            val body = json.optString("body", "").take(4_000)
            if (title.isBlank() && body.isBlank()) return null
            return NoteItem(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                title = title,
                body = body
            )
        }
    }
}

/**
 * Pense-bête (BUG-034) : texte court gardé localement et épinglé en
 * notification discrète. Il ne disparaît que sur action explicite
 * « Terminer » de l'utilisateur (notification ou panneau) : aucune
 * expiration, aucun effacement silencieux. Son texte n'est jamais
 * inclus dans la sauvegarde des réglages (voir toBackupJson).
 */
data class ReminderItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("createdAtMs", createdAtMs)
    }

    companion object {
        const val MAX_TEXT = 200

        fun fromJson(json: JSONObject?): ReminderItem? {
            if (json == null) return null
            val text = json.optString("text", "").trim().take(MAX_TEXT)
            if (text.isBlank()) return null
            return ReminderItem(
                id = json.optString("id", "").take(64)
                    .ifBlank { UUID.randomUUID().toString() },
                text = text,
                createdAtMs = json.optLong("createdAtMs", 0L)
            )
        }
    }
}

/**
 * Panneaux. DEMANDE-009 : [Recents] et [AppDrawer] sont le même
 * panneau « Applications » (favoris, récentes, toutes les
 * applications). [Recents] reste un alias historique pour les
 * réglages déjà enregistrés (opacité, anciennes actions) ; le
 * panneau réellement affiché est toujours [AppDrawer].
 */
enum class PanelKind {
    Clipboard, Tasks, Notes, Volume, Brightness, Agenda, Recents,
    Breezy, Pins, ScreenTextCopy, Reminder, History,
    IslandControl, AppDrawer, InternalShortcuts, UtilityTools, Ocr,
    GestureMemo, Steps;

    /** Panneau réellement affiché : l'alias récentes ouvre Applications. */
    fun canonical(): PanelKind = if (this == Recents) AppDrawer else this
}

/** Côté du pouce pour le pavé du mode une main (1.3.0). */
enum class OneHandSide { Left, Right }

/**
 * Issue #43 : façon d'ouvrir une application depuis le panneau
 * Applications. Le clic principal (appui sur la ligne) et le clic
 * secondaire (appui long sur la ligne, ou bouton à côté de
 * l'étoile) choisissent chacun leur mode. Défauts = comportement
 * actuel pour le principal (plein écran) ; le secondaire, nouveau,
 * ouvre en fenêtre flottante. Noms persistés, ne pas renommer ;
 * une valeur inconnue retombe sur le défaut du champ concerné.
 */
enum class AppDrawerLaunchMode {
    Fullscreen, Floating;

    companion object {
        fun fromName(name: String?, default: AppDrawerLaunchMode): AppDrawerLaunchMode =
            entries.firstOrNull { it.name == name } ?: default
    }
}

data class ToolsSettings(
    val macrosEnabled: Boolean = false,
    val macros: List<OcelysMacro> = emptyList(),
    val clipboardEnabled: Boolean = false,
    /** Historique local : opt-in strict, rien n'est capturé sans lui. */
    val clipboardHistoryEnabled: Boolean = false,
    val savedTexts: List<SavedText> = emptyList(),
    val clipboardHistory: List<SavedText> = emptyList(),
    val profilesEnabled: Boolean = false,
    val profiles: List<OcelysProfile> = emptyList(),
    val manualProfileId: String = "",
    val tasksPanelEnabled: Boolean = false,
    val notesPanelEnabled: Boolean = false,
    val volumePanelEnabled: Boolean = false,
    val brightnessPanelEnabled: Boolean = false,
    val agendaPanelEnabled: Boolean = false,
    val recentsPanelEnabled: Boolean = false,
    /** Suivi local des applications récentes : opt-in strict, aucun usage-stats. */
    val recentsTrackingEnabled: Boolean = false,
    val breezyPanelEnabled: Boolean = false,
    /** Copier le texte de l'écran (1.3.0) : opt-in, désactivé par défaut. */
    val copyScreenTextEnabled: Boolean = false,
    /**
     * Pas de vibration en mode silencieux (1.3.0) : activé par
     * défaut à la demande de Miai, désactivable dans Gestes.
     * DEMANDE-008 : coche distincte de celle Ne pas déranger,
     * les deux se combinent (chacune coupe de son côté).
     */
    val noVibrationInSilentMode: Boolean = true,
    /**
     * Pas de vibration en Ne pas déranger (DEMANDE-008) : coche
     * distincte de celle du mode silencieux, désactivée par
     * défaut pour ne rien imposer ni changer le comportement
     * existant à la migration ; Miai la coche s'il la veut.
     */
    val noVibrationInDndMode: Boolean = false,
    /** Mode une main (1.3.0) : prototype opt-in, désactivé par défaut. */
    val oneHandEnabled: Boolean = false,
    /** BUG-075 : panneau de défilement opt-in, désactivé par défaut. */
    val scrollPanelEnabled: Boolean = false,
    /**
     * Rail de défilement dessiné hors panneau pendant le glissement
     * (principe de flux tactile inspiré de Halo, aucun code repris).
     * Activé par défaut dans le panneau déjà opt-in, désactivable.
     */
    val scrollPanelHaloRailEnabled: Boolean = true,
    val oneHandSide: OneHandSide = OneHandSide.Right,
    /** Sensibilité du pavé : déplacement du curseur par rapport au pouce. */
    val oneHandSensitivity: Float = 1.6f,
    /** Largeur du pavé en dp ; la hauteur suit proportionnellement. */
    val oneHandSizeDp: Float = 136f,
    /** Persistance opt-in : sinon fermeture auto après inactivité. */
    val oneHandKeepOpen: Boolean = false,
    /** Position du pavé en % du centre ; -1 = position par défaut du côté choisi. */
    val oneHandPadXPercent: Float = -1f,
    val oneHandPadYPercent: Float = -1f,
    /** Opacité globale des panneaux, en pour cent (40 à 100). */
    val globalPanelOpacityPercent: Float = 96f,
    /** Surcharges d'opacité par panneau ; absent = comme le global. */
    val panelOpacityPercent: Map<String, Float> = emptyMap(),
    /** Fond noir pur OLED pour les panneaux. */
    val panelOledBlack: Boolean = false,
    val tasks: List<TaskItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    /** Pense-bête par geste (BUG-034) : opt-in, désactivé par défaut. */
    val reminderEnabled: Boolean = false,
    val reminders: List<ReminderItem> = emptyList(),
    /** Panneau historique des notifications (BUG-037) : opt-in,
     *  désactivé par défaut ; ne change pas l'enregistrement
     *  existant, il ne fait qu'afficher l'historique local. */
    val historyPanelEnabled: Boolean = false,
    /** Panneau bas de contrôle de l'île (BUG-043) : opt-in. */
    val islandControlPanelEnabled: Boolean = false,
    /** DEMANDE-006 : position mémorisée du panneau contrôle île,
     *  en % de l'écran ; -1 = bas centré par défaut. */
    val islandControlXPercent: Float = -1f,
    val islandControlYPercent: Float = -1f,
    /** Applications favorites du panneau récentes (BUG-041) :
     *  noms de paquets, ordre d'ajout, persistées localement. */
    val favoriteApps: List<String> = emptyList(),
    /** Gestes composés (idée 33) : opt-in, désactivés par défaut. */
    val compoundGesturesEnabled: Boolean = false,
    val compoundGestures: List<CompoundGesture> = emptyList(),
    /** Gestes deux doigts (idée 34) : opt-in, désactivés par défaut. */
    val twoFingerEnabled: Boolean = false,
    /** Actions globales par geste (nom TwoFingerGesture -> choix). */
    val twoFingerGlobalActions: Map<String, GestureActionChoice> = emptyMap(),
    /**
     * Exceptions par surface (clé TwoFingerSurfaceKey -> gestes).
     * Une exception présente prime sur le global, y compris
     * « Aucune » qui désactive le geste sur cette surface.
     */
    val twoFingerSurfaceActions:
        Map<String, Map<String, GestureActionChoice>> = emptyMap(),
    /**
     * #19 : aperçu des gestes deux doigts, désactivé par défaut.
     * Activé, la bulle montre le candidat pendant le déplacement,
     * l'action part au relâchement du premier doigt, et ramener le
     * centre des doigts près du départ annule. Sans lui, le
     * déclenchement dès la détection est inchangé.
     */
    val twoFingerPreviewEnabled: Boolean = false,
    /** #20 : panneau mémo « Mes gestes », opt-in désactivé par défaut. */
    val gestureMemoPanelEnabled: Boolean = false,
    /** Motifs haptiques (idée 37) : opt-in ; désactivés, les
     *  vibrations restent exactement celles d'avant. */
    val hapticPatternsEnabled: Boolean = false,
    /** Motif global ; les exceptions par événement/action priment. */
    val hapticGlobalPattern: HapticPattern = HapticPattern.Classic,
    /** Exceptions par événement (nom HapticEvent -> nom HapticPattern). */
    val hapticEventPatterns: Map<String, String> = emptyMap(),
    /** Exceptions par action (nom GestureAction -> nom HapticPattern). */
    val hapticActionPatterns: Map<String, String> = emptyMap(),
    /** Intensité des motifs, en pour cent (20 à 150). */
    val hapticIntensityPercent: Float = 100f,
    /** Retour visuel au choix (idée 36) : style commun optionnel,
     *  null tant qu'il n'est pas choisi (réglages par famille gardés). */
    val visualFeedback: VisualFeedbackSettings = VisualFeedbackSettings.Default,
    /** Ancien tiroir (idée 50), fusionné DEMANDE-009 : voir appsPanelEnabled. */
    val appDrawerEnabled: Boolean = false,
    /** Sections favoris/récentes en tête du panneau Applications. */
    val appDrawerShowFavorites: Boolean = true,
    val appDrawerShowRecents: Boolean = true,
    /** Issue #43 : clic principal sur une ligne du panneau. */
    val appDrawerPrimaryLaunch: AppDrawerLaunchMode =
        AppDrawerLaunchMode.Fullscreen,
    /** Issue #43 : clic secondaire (appui long, bouton près de l'étoile). */
    val appDrawerSecondaryLaunch: AppDrawerLaunchMode =
        AppDrawerLaunchMode.Floating,
    /** Icônes personnalisées (idée 45, packs type Cuscon) : opt-in,
     *  désactivées par défaut ; désactivées, toutes les icônes sont
     *  exactement celles d'avant. */
    val customIconsEnabled: Boolean = false,
    /** Pack global choisi (paquet installé) ; vide = aucun pack. */
    val customIconPackPackage: String = "",
    /** Exceptions par application : paquet -> choix encodé
     *  (CustomIconChoice), noms seulement, jamais d'image. */
    val appIconChoices: Map<String, String> = emptyMap(),
    /** Exceptions par action du catalogue : nom GestureAction -> choix. */
    val actionIconChoices: Map<String, String> = emptyMap(),
    /** Bande de statistiques (DEMANDE-011) : opt-in, désactivée
     *  par défaut ; contenu/position dans StatsStripSettings,
     *  opacité en exception du global des panneaux ci-dessous. */
    val statsStrip: StatsStripSettings = StatsStripSettings.Default,
    /** Raccourcis internes (idée 64) : opt-in, désactivé par défaut. */
    val internalShortcutsPanelEnabled: Boolean = false,
    /** Applications dont montrer les raccourcis ; vide = favoris. */
    val internalShortcutPackages: List<String> = emptyList(),
    /** Outils boussole/niveau/règle/lampe (idée 84) : opt-in. */
    val utilityToolsPanelEnabled: Boolean = false,
    /** Intensité lampe en pour cent, si l'appareil la règle. */
    val utilityLampLevelPercent: Float = 100f,
    /** OCR local Tesseract : opt-in, désactivé par défaut. */
    val ocrEnabled: Boolean = false,
    val caffeineEnabled: Boolean = false,
    val caffeineMinutes: Float = 30f,
    val caffeineIndicator: Boolean = true,
    /** Filtre d'écran (#13, « encore moins lumineux ») : opt-in
     *  désactivé par défaut, voile non tactile plafonné. */
    val screenFilter: ScreenFilterSettings = ScreenFilterSettings.Default,
    /** Compteur de pas (#29) : opt-in désactivé par défaut,
     *  permission demandée seulement à l'activation. */
    val stepCounter: StepCounterSettings = StepCounterSettings.Default,
    /** Paroles défilantes (#40) : dossier local choisi par SAF
     *  (.lrc et MP3 à tags embarqués), vide = aucun dossier.
     *  Le réglage d'affichage existant n'est pas retiré. */
    val lyricsFolderUri: String = ""
) {
    /**
     * DEMANDE-009, migration sans perte : le panneau Applications
     * unique est actif si l'ancien panneau récentes OU l'ancien
     * tiroir l'était. Les deux anciens interrupteurs restent
     * stockés et exportés tels quels ; l'interrupteur unique des
     * réglages les écrit ensemble, donc un ancien réglage importé
     * plus tard retrouve le même état.
     */
    val appsPanelEnabled: Boolean
        get() = recentsPanelEnabled || appDrawerEnabled

    /** Écrit l'interrupteur unique dans les deux anciens champs. */
    fun withAppsPanelEnabled(enabled: Boolean): ToolsSettings =
        copy(recentsPanelEnabled = enabled, appDrawerEnabled = enabled)

    fun panelEnabled(kind: PanelKind): Boolean = when (kind) {
        PanelKind.Clipboard -> clipboardEnabled
        PanelKind.Tasks -> tasksPanelEnabled
        PanelKind.Notes -> notesPanelEnabled
        PanelKind.Volume -> volumePanelEnabled
        PanelKind.Brightness -> brightnessPanelEnabled
        PanelKind.Agenda -> agendaPanelEnabled
        PanelKind.Recents -> appsPanelEnabled
        PanelKind.Breezy -> breezyPanelEnabled
        // Épingles : interrupteur propre (PinsSettings), vérifié par le
        // contrôleur de panneaux ; pas de second interrupteur ici.
        PanelKind.Pins -> false
        PanelKind.ScreenTextCopy -> copyScreenTextEnabled
        PanelKind.Reminder -> reminderEnabled
        PanelKind.History -> historyPanelEnabled
        PanelKind.IslandControl -> islandControlPanelEnabled
        PanelKind.AppDrawer -> appsPanelEnabled
        PanelKind.InternalShortcuts -> internalShortcutsPanelEnabled
        PanelKind.UtilityTools -> utilityToolsPanelEnabled
        PanelKind.Ocr -> ocrEnabled
        PanelKind.GestureMemo -> gestureMemoPanelEnabled
        PanelKind.Steps -> stepCounter.surfaceEnabled(StepSurface.Panel)
    }

    /** Motif effectif : exception d'action, sinon d'événement, sinon global. */
    fun hapticPatternFor(event: HapticEvent, action: GestureAction? = null): HapticPattern {
        // DEMANDE-009 : exception posée sur l'ancienne action
        // récentes vaut pour le panneau Applications unique.
        val byAction = action?.let {
            hapticActionPatterns[it.name] ?: when (it) {
                GestureAction.APP_DRAWER_PANEL ->
                    hapticActionPatterns[GestureAction.RECENTS_PANEL.name]
                GestureAction.RECENTS_PANEL ->
                    hapticActionPatterns[GestureAction.APP_DRAWER_PANEL.name]
                else -> null
            }
        }
        val name = byAction ?: hapticEventPatterns[event.name]
        return HapticPattern.entries.firstOrNull { it.name == name }
            ?: hapticGlobalPattern
    }

    /** Choix effectif deux doigts : exception de surface, sinon global. */
    fun twoFingerChoiceFor(
        surfaceKey: String,
        gesture: TwoFingerGesture
    ): GestureActionChoice {
        if (!twoFingerEnabled) return GestureActionChoice()
        val exception = twoFingerSurfaceActions[surfaceKey]
        if (exception != null && gesture.name in exception) {
            return exception[gesture.name] ?: GestureActionChoice()
        }
        return twoFingerGlobalActions[gesture.name] ?: GestureActionChoice()
    }

    /** Actions deux doigts réellement armées sur une surface (hors « Aucune »). */
    fun twoFingerActionsFor(
        surfaceKey: String
    ): Map<TwoFingerGesture, GestureActionChoice> {
        if (!twoFingerEnabled) return emptyMap()
        return TwoFingerGesture.entries.mapNotNull { gesture ->
            val choice = twoFingerChoiceFor(surfaceKey, gesture)
            if (choice.action == GestureAction.NONE || !choice.action.supported) {
                null
            } else {
                gesture to choice
            }
        }.toMap()
    }

    fun isFavoriteApp(packageName: String): Boolean =
        packageName in favoriteApps

    fun opacityFor(kind: PanelKind): Float {
        // DEMANDE-009 : exception d'opacité du panneau Applications,
        // avec repli sur l'ancienne exception « récentes » si le
        // tiroir n'en avait pas (aucun réglage perdu à la fusion).
        val override = if (kind.canonical() == PanelKind.AppDrawer) {
            panelOpacityPercent[PanelKind.AppDrawer.name]
                ?: panelOpacityPercent[PanelKind.Recents.name]
        } else {
            panelOpacityPercent[kind.name]
        }
        return (override ?: globalPanelOpacityPercent).coerceIn(40f, 100f)
    }

    /** Opacité du pavé une main : exception éventuelle, sinon le global. */
    fun oneHandOpacityPercent(): Float =
        (panelOpacityPercent[ONE_HAND_OPACITY_KEY] ?: globalPanelOpacityPercent)
            .coerceIn(40f, 100f)

    /** Opacité de la bande de statistiques : exception, sinon le global. */
    fun statsStripOpacityPercent(): Float =
        (panelOpacityPercent[STATS_STRIP_OPACITY_KEY] ?: globalPanelOpacityPercent)
            .coerceIn(40f, 100f)

    /** Profil gagnant : condition remplie, priorité la plus haute. */
    fun activeProfile(
        minuteOfDay: Int,
        foregroundPackage: String?,
        landscape: Boolean
    ): OcelysProfile? {
        if (!profilesEnabled) return null
        return profiles
            .filter { it.matches(minuteOfDay, foregroundPackage, landscape, manualProfileId) }
            .maxWithOrNull(compareBy({ it.priority }, { it.name }))
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("macrosEnabled", macrosEnabled)
        put("macros", JSONArray().apply { macros.forEach { put(it.toJson()) } })
        put("clipboardEnabled", clipboardEnabled)
        put("clipboardHistoryEnabled", clipboardHistoryEnabled)
        put("savedTexts", JSONArray().apply { savedTexts.forEach { put(it.toJson()) } })
        put(
            "clipboardHistory",
            JSONArray().apply { clipboardHistory.forEach { put(it.toJson()) } }
        )
        put("profilesEnabled", profilesEnabled)
        put("profiles", JSONArray().apply { profiles.forEach { put(it.toJson()) } })
        put("manualProfileId", manualProfileId)
        put("tasksPanelEnabled", tasksPanelEnabled)
        put("notesPanelEnabled", notesPanelEnabled)
        put("volumePanelEnabled", volumePanelEnabled)
        put("brightnessPanelEnabled", brightnessPanelEnabled)
        put("agendaPanelEnabled", agendaPanelEnabled)
        put("recentsPanelEnabled", recentsPanelEnabled)
        put("recentsTrackingEnabled", recentsTrackingEnabled)
        put("breezyPanelEnabled", breezyPanelEnabled)
        put("copyScreenTextEnabled", copyScreenTextEnabled)
        put("noVibrationInSilentMode", noVibrationInSilentMode)
        put("noVibrationInDndMode", noVibrationInDndMode)
        put("oneHandEnabled", oneHandEnabled)
        put("scrollPanelEnabled", scrollPanelEnabled)
        put("scrollPanelHaloRailEnabled", scrollPanelHaloRailEnabled)
        put("oneHandSide", oneHandSide.name)
        put("oneHandSensitivity", oneHandSensitivity.toDouble())
        put("oneHandSizeDp", oneHandSizeDp.toDouble())
        put("oneHandKeepOpen", oneHandKeepOpen)
        put("oneHandPadXPercent", oneHandPadXPercent.toDouble())
        put("oneHandPadYPercent", oneHandPadYPercent.toDouble())
        put("globalPanelOpacityPercent", globalPanelOpacityPercent.toDouble())
        put("panelOpacityPercent", JSONObject().apply {
            panelOpacityPercent.forEach { (k, v) -> put(k, v.toDouble()) }
        })
        put("panelOledBlack", panelOledBlack)
        put("tasks", JSONArray().apply { tasks.forEach { put(it.toJson()) } })
        put("notes", JSONArray().apply { notes.forEach { put(it.toJson()) } })
        put("reminderEnabled", reminderEnabled)
        put("reminders", JSONArray().apply { reminders.forEach { put(it.toJson()) } })
        put("historyPanelEnabled", historyPanelEnabled)
        put("islandControlPanelEnabled", islandControlPanelEnabled)
        put("internalShortcutsPanelEnabled", internalShortcutsPanelEnabled)
        put("internalShortcutPackages", JSONArray(internalShortcutPackages))
        put("utilityToolsPanelEnabled", utilityToolsPanelEnabled)
        put("utilityLampLevelPercent", utilityLampLevelPercent.toDouble())
        put("ocrEnabled", ocrEnabled)
        put("islandControlXPercent", islandControlXPercent.toDouble())
        put("islandControlYPercent", islandControlYPercent.toDouble())
        put("favoriteApps", JSONArray().apply { favoriteApps.forEach { put(it) } })
        put("compoundGesturesEnabled", compoundGesturesEnabled)
        put("compoundGestures", JSONArray().apply {
            compoundGestures.forEach { put(it.toJson()) }
        })
        put("twoFingerEnabled", twoFingerEnabled)
        put("twoFingerPreviewEnabled", twoFingerPreviewEnabled)
        put("gestureMemoPanelEnabled", gestureMemoPanelEnabled)
        put("twoFingerGlobalActions", twoFingerChoicesToJson(twoFingerGlobalActions))
        put("twoFingerSurfaceActions", JSONObject().apply {
            twoFingerSurfaceActions.entries
                .filter { TwoFingerSurfaceKey.isValid(it.key) }
                .take(MAX_TWO_FINGER_SURFACES)
                .forEach { (surface, choices) ->
                    put(surface, twoFingerChoicesToJson(choices))
                }
        })
        put("hapticPatternsEnabled", hapticPatternsEnabled)
        put("hapticGlobalPattern", hapticGlobalPattern.name)
        put("hapticEventPatterns", JSONObject().apply {
            hapticEventPatterns.forEach { (k, v) -> put(k, v) }
        })
        put("hapticActionPatterns", JSONObject().apply {
            hapticActionPatterns.forEach { (k, v) -> put(k, v) }
        })
        put("hapticIntensityPercent", hapticIntensityPercent.toDouble())
        put("visualFeedback", visualFeedback.toJson())
        put("appDrawerEnabled", appDrawerEnabled)
        put("appDrawerShowFavorites", appDrawerShowFavorites)
        put("appDrawerShowRecents", appDrawerShowRecents)
        put("appDrawerPrimaryLaunch", appDrawerPrimaryLaunch.name)
        put("appDrawerSecondaryLaunch", appDrawerSecondaryLaunch.name)
        // Icônes personnalisées : noms de pack/composant seulement,
        // jamais les images du pack (export/import léger).
        put("customIconsEnabled", customIconsEnabled)
        put("customIconPackPackage", customIconPackPackage)
        put("appIconChoices", JSONObject().apply {
            appIconChoices.entries.take(MAX_APP_ICON_CHOICES)
                .forEach { (k, v) -> put(k, v) }
        })
        put("actionIconChoices", JSONObject().apply {
            actionIconChoices.entries.take(MAX_ACTION_ICON_CHOICES)
                .forEach { (k, v) -> put(k, v) }
        })
        put("statsStrip", statsStrip.toJson())
        put("caffeineEnabled", caffeineEnabled)
        put("caffeineMinutes", caffeineMinutes.toDouble())
        put("caffeineIndicator", caffeineIndicator)
        put("screenFilter", screenFilter.toJson())
        put("stepCounter", stepCounter.toJson())
        put("lyricsFolderUri", lyricsFolderUri)
    }

    /**
     * Sauvegarde des réglages : les interrupteurs et les favoris
     * voyagent, jamais le contenu sensible — ni le texte des
     * pense-bêtes, ni l'historique du presse-papiers. L'historique
     * des notifications n'est de toute façon jamais exporté (il vit
     * dans sa base locale, hors réglages).
     */
    fun toBackupJson(): JSONObject = toJson().apply {
        put("reminders", JSONArray())
        put("clipboardHistory", JSONArray())
    }

    companion object {
        val Default = ToolsSettings()
        const val ONE_HAND_OPACITY_KEY = "OneHand"
        const val STATS_STRIP_OPACITY_KEY = "StatsStrip"
        const val MAX_MACROS = 32
        const val MAX_SAVED_TEXTS = 64
        const val MAX_HISTORY = 32
        const val MAX_PROFILES = 24
        const val MAX_TASKS = 128
        const val MAX_NOTES = 64
        const val MAX_REMINDERS = 32
        const val MAX_FAVORITE_APPS = 24
        const val MAX_COMPOUND_GESTURES = 24
        const val MAX_TWO_FINGER_SURFACES = 64
        const val MAX_APP_ICON_CHOICES = 256
        const val MAX_ACTION_ICON_CHOICES = 128

        /** Carte de choix d'icônes relue en tolérant, bornée et validée. */
        private fun iconChoiceMap(
            json: JSONObject,
            key: String,
            max: Int,
            validKey: (String) -> Boolean
        ): Map<String, String> {
            val obj = json.optJSONObject(key) ?: return emptyMap()
            return obj.keys().asSequence()
                .filter { validKey(it) }
                .take(max)
                .mapNotNull { entryKey ->
                    val choice = CustomIconChoice.decode(
                        obj.optString(entryKey, "")
                    ) ?: return@mapNotNull null
                    entryKey to choice.encode()
                }
                .toMap()
        }

        /**
         * Import de sauvegarde : les réglages importés s'appliquent,
         * mais les pense-bêtes et l'historique du presse-papiers
         * locaux sont préservés tels quels (ils ne sont pas dans la
         * sauvegarde, donc l'import ne doit jamais les effacer en
         * silence). Même principe que les épingles.
         */
        /** Carte de motifs relue en tolérant : clés et valeurs inconnues ignorées. */
        private fun patternMap(
            json: JSONObject,
            key: String,
            validKeys: Set<String>
        ): Map<String, String> {
            val obj = json.optJSONObject(key) ?: return emptyMap()
            val validValues = HapticPattern.entries.map { it.name }.toSet()
            return validKeys.mapNotNull { entryKey ->
                val value = obj.optString(entryKey, "")
                if (value in validValues) entryKey to value else null
            }.toMap()
        }

        fun fromBackupJson(json: JSONObject?, current: ToolsSettings): ToolsSettings =
            fromJson(json).copy(
                reminders = current.reminders,
                clipboardHistory = current.clipboardHistory
            )

        fun fromJson(json: JSONObject?): ToolsSettings {
            if (json == null) return Default
            fun <T> list(key: String, max: Int, parse: (JSONObject?) -> T?): List<T> {
                val array = json.optJSONArray(key) ?: return emptyList()
                return (0 until minOf(array.length(), max))
                    .mapNotNull { parse(array.optJSONObject(it)) }
            }
            return ToolsSettings(
                macrosEnabled = json.boolOr("macrosEnabled", false),
                macros = list("macros", MAX_MACROS) { OcelysMacro.fromJson(it) }
                    .distinctBy { it.id },
                clipboardEnabled = json.boolOr("clipboardEnabled", false),
                clipboardHistoryEnabled = json.boolOr("clipboardHistoryEnabled", false),
                savedTexts = list("savedTexts", MAX_SAVED_TEXTS) { SavedText.fromJson(it) }
                    .distinctBy { it.id },
                clipboardHistory = list("clipboardHistory", MAX_HISTORY) {
                    SavedText.fromJson(it)
                }.distinctBy { it.id },
                profilesEnabled = json.boolOr("profilesEnabled", false),
                profiles = list("profiles", MAX_PROFILES) { OcelysProfile.fromJson(it) }
                    .distinctBy { it.id },
                manualProfileId = json.optString("manualProfileId", "").take(64),
                tasksPanelEnabled = json.boolOr("tasksPanelEnabled", false),
                notesPanelEnabled = json.boolOr("notesPanelEnabled", false),
                volumePanelEnabled = json.boolOr("volumePanelEnabled", false),
                brightnessPanelEnabled = json.boolOr("brightnessPanelEnabled", false),
                agendaPanelEnabled = json.boolOr("agendaPanelEnabled", false),
                recentsPanelEnabled = json.boolOr("recentsPanelEnabled", false),
                recentsTrackingEnabled = json.boolOr("recentsTrackingEnabled", false),
                breezyPanelEnabled = json.boolOr("breezyPanelEnabled", false),
                copyScreenTextEnabled = json.boolOr("copyScreenTextEnabled", false),
                // Migration : les anciennes clés de traduction
                // (translateScreenEnabled, translateEnToFr) et
                // l'ancienne opacité du panneau ScreenTranslate
                // sont simplement ignorées à la lecture ; le reste
                // de l'ancien JSON s'applique tel quel.
                // Migration DEMANDE-008 : une ancienne sauvegarde
                // sans la clé Ne pas déranger garde le choix
                // silencieux tel quel et laisse Ne pas déranger
                // décoché, comme avant (rien d'imposé).
                noVibrationInSilentMode =
                    json.boolOr("noVibrationInSilentMode", true),
                noVibrationInDndMode =
                    json.boolOr("noVibrationInDndMode", false),
                oneHandEnabled = json.boolOr("oneHandEnabled", false),
                scrollPanelEnabled = json.boolOr("scrollPanelEnabled", false),
                scrollPanelHaloRailEnabled =
                    json.boolOr("scrollPanelHaloRailEnabled", true),
                oneHandSide = OneHandSide.entries.firstOrNull {
                    it.name == json.optString("oneHandSide", "")
                } ?: OneHandSide.Right,
                oneHandSensitivity = json.floatOr("oneHandSensitivity", 1.6f, 0.8f, 3f),
                oneHandSizeDp = json.floatOr("oneHandSizeDp", 136f, 104f, 176f),
                oneHandKeepOpen = json.boolOr("oneHandKeepOpen", false),
                oneHandPadXPercent = json.floatOr("oneHandPadXPercent", -1f, -1f, 100f),
                oneHandPadYPercent = json.floatOr("oneHandPadYPercent", -1f, -1f, 100f),
                globalPanelOpacityPercent =
                    json.floatOr("globalPanelOpacityPercent", 96f, 40f, 100f),
                panelOpacityPercent = run {
                    val obj = json.optJSONObject("panelOpacityPercent")
                    if (obj == null) emptyMap() else
                        (PanelKind.entries.map { it.name } +
                                listOf(ONE_HAND_OPACITY_KEY, STATS_STRIP_OPACITY_KEY))
                            .mapNotNull { key ->
                                val raw = obj.opt(key) as? Number
                                    ?: return@mapNotNull null
                                key to raw.toFloat().coerceIn(40f, 100f)
                            }.toMap()
                },
                panelOledBlack = json.boolOr("panelOledBlack", false),
                tasks = list("tasks", MAX_TASKS) { TaskItem.fromJson(it) }
                    .distinctBy { it.id },
                notes = list("notes", MAX_NOTES) { NoteItem.fromJson(it) }
                    .distinctBy { it.id },
                reminderEnabled = json.boolOr("reminderEnabled", false),
                reminders = list("reminders", MAX_REMINDERS) {
                    ReminderItem.fromJson(it)
                }.distinctBy { it.id },
                historyPanelEnabled = json.boolOr("historyPanelEnabled", false),
                islandControlPanelEnabled =
                    json.boolOr("islandControlPanelEnabled", false),
                internalShortcutsPanelEnabled =
                    json.boolOr("internalShortcutsPanelEnabled", false),
                internalShortcutPackages = run {
                    val array = json.optJSONArray("internalShortcutPackages")
                    if (array == null) emptyList() else
                        (0 until minOf(array.length(), 24))
                            .mapNotNull { array.optString(it, "").take(200)
                                .ifBlank { null } }
                            .distinct()
                },
                utilityToolsPanelEnabled =
                    json.boolOr("utilityToolsPanelEnabled", false),
                utilityLampLevelPercent =
                    json.optDouble("utilityLampLevelPercent", 100.0)
                        .toFloat().coerceIn(10f, 100f),
                ocrEnabled = json.boolOr("ocrEnabled", false),
                islandControlXPercent =
                    json.optDouble("islandControlXPercent", -1.0)
                        .toFloat().coerceIn(-1f, 100f),
                islandControlYPercent =
                    json.optDouble("islandControlYPercent", -1.0)
                        .toFloat().coerceIn(-1f, 100f),
                favoriteApps = run {
                    val array = json.optJSONArray("favoriteApps")
                    if (array == null) emptyList() else
                        (0 until minOf(array.length(), MAX_FAVORITE_APPS))
                            .mapNotNull { index ->
                                array.optString(index, "").trim().take(200)
                                    .takeIf { pkg ->
                                        pkg.isNotBlank() &&
                                            pkg.none { it.isWhitespace() }
                                    }
                            }
                            .distinct()
                },
                compoundGesturesEnabled =
                    json.boolOr("compoundGesturesEnabled", false),
                compoundGestures = list("compoundGestures", MAX_COMPOUND_GESTURES) {
                    CompoundGesture.fromJson(it)
                }.distinctBy { it.id },
                twoFingerEnabled = json.boolOr("twoFingerEnabled", false),
                // #19/#20 : absents des anciennes sauvegardes =
                // désactivés, comportement inchangé.
                twoFingerPreviewEnabled =
                    json.boolOr("twoFingerPreviewEnabled", false),
                gestureMemoPanelEnabled =
                    json.boolOr("gestureMemoPanelEnabled", false),
                twoFingerGlobalActions = twoFingerChoicesFromJson(
                    json.optJSONObject("twoFingerGlobalActions")
                ),
                twoFingerSurfaceActions = run {
                    val obj = json.optJSONObject("twoFingerSurfaceActions")
                    if (obj == null) {
                        emptyMap()
                    } else {
                        obj.keys().asSequence()
                            .filter { TwoFingerSurfaceKey.isValid(it) }
                            .take(MAX_TWO_FINGER_SURFACES)
                            .mapNotNull { surface ->
                                val choices = twoFingerChoicesFromJson(
                                    obj.optJSONObject(surface)
                                )
                                if (choices.isEmpty()) null else surface to choices
                            }
                            .toMap()
                    }
                },
                hapticPatternsEnabled =
                    json.boolOr("hapticPatternsEnabled", false),
                hapticGlobalPattern = HapticPattern.entries.firstOrNull {
                    it.name == json.optString("hapticGlobalPattern", "")
                } ?: HapticPattern.Classic,
                hapticEventPatterns = patternMap(
                    json, "hapticEventPatterns",
                    HapticEvent.entries.map { it.name }.toSet()
                ),
                hapticActionPatterns = patternMap(
                    json, "hapticActionPatterns",
                    GestureAction.entries.map { it.name }.toSet()
                ),
                hapticIntensityPercent =
                    json.floatOr("hapticIntensityPercent", 100f, 20f, 150f),
                visualFeedback = VisualFeedbackSettings.fromJson(
                    json.optJSONObject("visualFeedback")
                ),
                appDrawerEnabled = json.boolOr("appDrawerEnabled", false),
                // DEMANDE-009 : qui n'avait que l'ancien panneau
                // récentes y voyait toujours favoris et récentes ;
                // ces sections restent donc affichées après fusion.
                // Si le tiroir était actif, son choix d'afficher ou
                // non chaque section est respecté tel quel.
                appDrawerShowFavorites =
                    json.boolOr("appDrawerShowFavorites", true) ||
                        (json.boolOr("recentsPanelEnabled", false) &&
                            !json.boolOr("appDrawerEnabled", false)),
                appDrawerShowRecents =
                    json.boolOr("appDrawerShowRecents", true) ||
                        (json.boolOr("recentsPanelEnabled", false) &&
                            !json.boolOr("appDrawerEnabled", false)),
                appDrawerPrimaryLaunch = AppDrawerLaunchMode.fromName(
                    json.optString("appDrawerPrimaryLaunch", ""),
                    AppDrawerLaunchMode.Fullscreen
                ),
                appDrawerSecondaryLaunch = AppDrawerLaunchMode.fromName(
                    json.optString("appDrawerSecondaryLaunch", ""),
                    AppDrawerLaunchMode.Floating
                ),
                customIconsEnabled =
                    json.boolOr("customIconsEnabled", false),
                customIconPackPackage = json
                    .optString("customIconPackPackage", "")
                    .trim().take(200)
                    .takeIf { CustomIconChoice.isValidPackageName(it) }
                    ?: "",
                appIconChoices = iconChoiceMap(
                    json, "appIconChoices", MAX_APP_ICON_CHOICES
                ) { CustomIconChoice.isValidPackageName(it) },
                actionIconChoices = iconChoiceMap(
                    json, "actionIconChoices", MAX_ACTION_ICON_CHOICES
                ) { key ->
                    GestureAction.entries.any { it.name == key }
                },
                statsStrip = StatsStripSettings.fromJson(
                    json.optJSONObject("statsStrip")
                ),
                caffeineEnabled = json.boolOr("caffeineEnabled", false),
                caffeineMinutes = json.floatOr("caffeineMinutes", 30f, 1f, 240f),
                caffeineIndicator = json.boolOr("caffeineIndicator", true),
                screenFilter = ScreenFilterSettings.fromJson(
                    json.optJSONObject("screenFilter")
                ),
                stepCounter = StepCounterSettings.fromJson(
                    json.optJSONObject("stepCounter")
                ),
                lyricsFolderUri = json.optString("lyricsFolderUri", "")
                    .take(2048)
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
