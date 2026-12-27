/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.IslandNotification
import com.agupta07505.smartisland.model.PanelKind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.util.TorchController
import com.agupta07505.smartisland.util.OcelysMessage

/**
 * Exécute les actions des gestes de bord (catalogue Orbit 0.9.0, partie
 * réintégrée). Actions globales d'accessibilité + intents ; aucune
 * lecture du contenu de l'écran. Jamais d'échec silencieux : un toast
 * explique quand une action est impossible.
 */
class EdgeGestureExecutor(
    private val service: AccessibilityService,
    private val previousPackageProvider: () -> String? = { null },
    private val notificationRepository: INotificationRepository? = null,
    private val foregroundPackageProvider: () -> String? = { null },
    private val oneHandToggle: () -> Unit = {},
    private val gravityTrigger: () -> Unit = {},
    private val scrollPanelToggle: () -> Unit = {},
    private val pauseGesturesToggle: () -> Unit = {}
) {
    private val macroScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var macroJob: Job? = null

    private val panels = ToolsPanelController(service, foregroundPackageProvider) { text -> pasteText(text) }

    /** Branchement capture épingles, posé par l'hôte au démarrage. */
    var pinScreenshotHandler: () -> Unit = {}

    /** BUG-039 : branchements séquences, posés par l'hôte. */
    var recordSequenceHandler: () -> Unit = {}
    var runSequenceHandler: (String) -> Unit = {}
    var stopSequenceHandler: () -> Unit = {}

    private val caffeine = CaffeineController(service) { active, minutesLeft ->
        val settings = ToolsStore.load(service)
        if (active && settings.caffeineIndicator) {
            notificationRepository?.postNotification(
                IslandNotification(
                    key = CAFFEINE_KEY,
                    packageName = service.packageName,
                    appName = "Ocelys",
                    title = service.getString(R.string.tools_caffeine_card_title),
                    text = service.getString(
                        R.string.tools_caffeine_card_text, minutesLeft
                    ),
                    category = "caffeine",
                    mode = IslandMode.LiveActivity,
                    timeMillis = System.currentTimeMillis()
                ),
                autoExpand = false
            )
        } else {
            notificationRepository?.removeNotification(CAFFEINE_KEY)
        }
        if (!active) toast(service.getString(R.string.tools_caffeine_off))
    }

    /** Changement d'app au premier plan : le panneau ouvert suit l'exception de la nouvelle app. */
    fun onForegroundAppChanged(packageName: String?) {
        panels.onForegroundAppChanged(packageName)
    }

    /** Idée 58 : panneaux masqués par le contexte actuel. */
    fun setPanelsContextHidden(hidden: Boolean) {
        panels.setContextHidden(hidden)
    }

    /** Retour physique : ferme le panneau ouvert, s'il y en a un. */
    fun closePanelIfOpen(): Boolean = panels.closeIfShowing()

    /** Batterie : écran éteint/AOD, la caféine s'arrête (voir aussi son watcher). */
    fun stopCaffeine() {
        caffeine.stop(notify = false)
        notificationRepository?.removeNotification(CAFFEINE_KEY)
    }

    /**
     * Annulation silencieuse de la macro en cours (extinction/AOD,
     * service délié) : aucun toast, aucune action ne doit continuer
     * écran éteint. L'arrêt manuel garde son toast (stopMacro) et
     * l'urgence son shutdown complet.
     */
    fun cancelMacro() {
        macroJob?.cancel()
        macroJob = null
    }

    fun shutdown() {
        macroJob?.cancel()
        macroJob = null
        panels.close()
        caffeine.stop(notify = false)
        notificationRepository?.removeNotification(CAFFEINE_KEY)
    }


    /**
     * [hapticEvent] : source du déclenchement (geste de bord ou
     * élément) pour le motif haptique par événement/action (idée 37).
     * Null pour les exécutions internes (macros, démos) : pas de
     * vibration en cascade. Si les motifs sont désactivés, rien ne
     * change, le retour habituel des vues a déjà eu lieu.
     */
    fun execute(
        choice: GestureActionChoice,
        hapticEvent: com.agupta07505.smartisland.model.HapticEvent? = null
    ) {
        if (hapticEvent != null && choice.action != GestureAction.NONE) {
            com.agupta07505.smartisland.util.HapticPatterns.play(
                service, hapticEvent, choice.action
            )
        }
        // BUG-051 : aucune action ne doit planter le service.
        // Un échec inattendu devient un message lisible.
        runCatching {
        when (choice.action) {
            GestureAction.NONE -> Unit
            GestureAction.BACK ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            GestureAction.HOME ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            GestureAction.RECENTS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)
            GestureAction.NOTIFICATIONS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            GestureAction.QUICK_SETTINGS ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
            GestureAction.SPLIT_SCREEN -> toggleSplitScreen()
            GestureAction.SCREENSHOT ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            GestureAction.LOCK_SCREEN ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            GestureAction.POWER_MENU ->
                service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            GestureAction.FLASHLIGHT -> TorchController.powerTap()
            GestureAction.VOLUME_UP -> adjustVolume(AudioManager.ADJUST_RAISE)
            GestureAction.VOLUME_DOWN -> adjustVolume(AudioManager.ADJUST_LOWER)
            GestureAction.MEDIA_PLAY_PAUSE -> mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            GestureAction.MEDIA_NEXT -> mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
            GestureAction.MEDIA_PREVIOUS -> mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            GestureAction.OPEN_APP -> openApp(choice.target)
            GestureAction.PREVIOUS_APP -> openPreviousApp()
            GestureAction.OPEN_FILE -> openFile(choice)
            GestureAction.OPEN_FOLDER -> openFolder(choice)
            GestureAction.ROTATION_AUTO -> toggleRotation()
            GestureAction.DO_NOT_DISTURB -> toggleDoNotDisturb()
            GestureAction.OPEN_SETTING -> openSetting(choice.target)
            GestureAction.INPUT_METHOD -> showInputMethodPicker()
            GestureAction.RUN_MACRO -> runMacro(choice.target)
            GestureAction.STOP_MACRO -> stopMacro()
            GestureAction.CLIPBOARD_PANEL -> panels.toggle(PanelKind.Clipboard)
            GestureAction.TASKS_PANEL -> panels.toggle(PanelKind.Tasks)
            GestureAction.NOTES_PANEL -> panels.toggle(PanelKind.Notes)
            GestureAction.VOLUME_PANEL -> panels.toggle(PanelKind.Volume)
            GestureAction.BRIGHTNESS_PANEL -> panels.toggle(PanelKind.Brightness)
            GestureAction.AGENDA_PANEL -> panels.toggle(PanelKind.Agenda)
            // DEMANDE-009 : ancienne action récentes = panneau
            // Applications unique, comme l'action tiroir.
            GestureAction.RECENTS_PANEL -> panels.toggle(PanelKind.AppDrawer)
            GestureAction.BREEZY_PANEL -> panels.toggle(PanelKind.Breezy)
            GestureAction.OPEN_APP_FLOATING -> openAppFloating(choice.target)
            GestureAction.OPEN_SPLIT_PAIR -> openSplitPair(choice.target)
            GestureAction.PASTE_TEXT -> pasteSavedText(choice.target)
            GestureAction.SWITCH_PROFILE -> switchProfile(choice.target)
            GestureAction.CAFFEINE -> toggleCaffeine()
            GestureAction.REMINDER_PANEL -> panels.toggle(PanelKind.Reminder)
            GestureAction.HISTORY_PANEL -> panels.toggle(PanelKind.History)
            GestureAction.ISLAND_CONTROL_PANEL ->
                panels.toggle(PanelKind.IslandControl)
            GestureAction.APP_DRAWER_PANEL -> panels.toggle(PanelKind.AppDrawer)
            GestureAction.RECORD_SEQUENCE -> recordSequenceHandler()
            GestureAction.RUN_SEQUENCE -> runSequenceHandler(choice.target)
            GestureAction.PINS_PANEL -> panels.toggle(PanelKind.Pins)
            GestureAction.PIN_SCREEN_TEXT -> pinScreenshotHandler()
            GestureAction.COPY_SCREEN_TEXT -> copyScreenText()
            GestureAction.ONE_HAND_TOGGLE -> oneHandToggle()
            GestureAction.GRAVITY_TRIGGER -> gravityTrigger()
            GestureAction.INTERNAL_SHORTCUTS_PANEL ->
                panels.toggle(PanelKind.InternalShortcuts)
            GestureAction.UTILITY_TOOLS_PANEL ->
                panels.toggle(PanelKind.UtilityTools)
            GestureAction.OCR_SCREEN -> runOcrScreen()
            GestureAction.SCROLL_PANEL -> scrollPanelToggle()
            GestureAction.PAUSE_GESTURES_10S -> pauseGesturesToggle()
            GestureAction.OPEN_WEBSITE -> openWebsite(choice.target)
            GestureAction.GESTURE_MEMO_PANEL ->
                panels.toggle(PanelKind.GestureMemo)
            GestureAction.SCREEN_FILTER_TOGGLE -> toggleScreenFilter()
            GestureAction.SCREEN_RECORD_SYSTEM -> openSystemScreenRecorder()
            GestureAction.STEP_COUNTER_PANEL ->
                panels.toggle(PanelKind.Steps)
            // Filet de sécurité pour les actions non réintégrées.
            else -> toast(service.getString(R.string.gesture_action_unavailable))
        }
        }.onFailure {
            toast(service.getString(R.string.gesture_action_failed))
        }
    }


    /**
     * Copier le texte de l'écran (1.3.0), app légère : aucun OCR, seuls
     * les nœuds d'accessibilité déjà accordés sont lus, avant
     * l'ouverture du panneau (sinon la fenêtre active devient la
     * nôtre). Re-déclencher pendant que le panneau est ouvert le
     * ferme, sans relire notre propre fenêtre. Rien n'est écrit sur
     * disque : la lecture reste en mémoire et est effacée à la
     * fermeture du panneau ; seul le choix explicite copie (presse-
     * papiers).
     */
    private fun copyScreenText() {
        if (panels.isShowing(PanelKind.ScreenTextCopy)) {
            panels.close()
            return
        }
        if (!ToolsStore.load(service).copyScreenTextEnabled) {
            toast(service.getString(R.string.copy_screen_disabled))
            return
        }
        val capture = ScreenTextReader.capture(service)
        ScreenTextCaptureStore.last = capture
        if (capture.isEmpty) {
            toast(service.getString(R.string.copy_screen_empty))
        }
        panels.show(PanelKind.ScreenTextCopy)
    }

    private fun runMacro(macroId: String) {
        val settings = ToolsStore.load(service)
        val macro = settings.macros.firstOrNull { it.id == macroId }
        if (!settings.macrosEnabled || macro == null || !macro.enabled ||
            macro.steps.isEmpty()
        ) {
            toast(service.getString(R.string.tools_macro_not_found))
            return
        }
        macroJob?.cancel()
        toast(service.getString(R.string.tools_macro_running))
        macroJob = macroScope.launch {
            try {
                for (step in macro.steps.take(24)) {
                    // Garde-fou : jamais de macro récursive, jamais
                    // d'enregistrement/rejeu de séquence depuis une
                    // macro (déclenchement manuel explicite seulement).
                    if (step.choice.action != GestureAction.RUN_MACRO &&
                        step.choice.action != GestureAction.RECORD_SEQUENCE &&
                        step.choice.action != GestureAction.RUN_SEQUENCE
                    ) {
                        execute(step.choice)
                    }
                    val delayMs = step.delayAfterMs.toLong().coerceIn(0L, 10_000L)
                    if (delayMs > 0L) delay(delayMs)
                }
                toast(service.getString(R.string.tools_macro_done))
            } finally {
                // Course : une macro annulée puis remplacée ne doit
                // pas effacer la référence de la nouvelle, sinon
                // elle devient inarrêtable (stopMacro/cancelMacro).
                if (macroJob === coroutineContext[Job]) macroJob = null
            }
        }
    }

    private fun stopMacro() {
        // Arrêter vaut aussi pour un rejeu de séquence en cours.
        stopSequenceHandler()
        if (macroJob?.isActive == true) {
            macroJob?.cancel()
            macroJob = null
            toast(service.getString(R.string.tools_macro_stopped))
        }
    }

    private fun pasteSavedText(textId: String) {
        val settings = ToolsStore.load(service)
        val entry = settings.savedTexts.firstOrNull { it.id == textId }
            ?: settings.clipboardHistory.firstOrNull { it.id == textId }
        if (entry == null) {
            toast(service.getString(R.string.tools_target_empty))
            return
        }
        val manager = service.getSystemService(
            android.content.ClipboardManager::class.java
        )
        manager?.setPrimaryClip(
            android.content.ClipData.newPlainText("Ocelys", entry.text)
        )
        if (!pasteText(entry.text)) {
            toast(service.getString(R.string.tools_paste_failed))
        }
    }

    /** Colle dans le champ ciblé, sans lire le contenu de l'écran. */
    private fun pasteText(text: String): Boolean {
        val focused = runCatching {
            service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        }.getOrNull() ?: return false
        val pasted = runCatching {
            focused.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }.getOrDefault(false)
        if (pasted) return true
        // Repli : insertion directe si le champ l'accepte.
        val arguments = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text
            )
        }
        return runCatching {
            focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        }.getOrDefault(false)
    }

    private fun switchProfile(profileId: String) {
        val settings = ToolsStore.load(service)
        val profile = settings.profiles.firstOrNull { it.id == profileId }
        if (!settings.profilesEnabled || profile == null) {
            toast(service.getString(R.string.tools_target_empty))
            return
        }
        val next = if (settings.manualProfileId == profileId) "" else profileId
        ToolsStore.save(service, settings.copy(manualProfileId = next))
        toast(
            if (next.isBlank()) {
                service.getString(R.string.tools_profile_none_active)
            } else {
                service.getString(R.string.tools_profile_active, profile.name)
            }
        )
    }

    private fun toggleCaffeine() {
        val settings = ToolsStore.load(service)
        if (!settings.caffeineEnabled) {
            toast(service.getString(R.string.tools_caffeine_disabled))
            return
        }
        val minutes = settings.caffeineMinutes.toInt().coerceIn(1, 240)
        val wasActive = caffeine.active
        caffeine.toggle(minutes)
        if (!wasActive && caffeine.active) {
            toast(service.getString(R.string.tools_caffeine_on, minutes))
        }
    }

    /**
     * #13 : bascule le voile du filtre d'écran. L'opt-in des
     * réglages reste maître (comme la caféine) : sans lui, un
     * message explique au lieu d'activer la fonctionnalité en
     * silence. L'hôte applique le nouvel état via le flux des
     * réglages, avec les mêmes coupures que les autres surfaces
     * (urgence, écran éteint) — la fenêtre elle-même est non
     * tactile en permanence.
     */
    private fun toggleScreenFilter() {
        val settings = ToolsStore.load(service)
        val filter = settings.screenFilter
        if (!filter.enabled) {
            toast(service.getString(R.string.screen_filter_disabled))
            return
        }
        val nowActive = !filter.active
        ToolsStore.save(
            service,
            settings.copy(screenFilter = filter.copy(active = nowActive))
        )
        toast(
            service.getString(
                if (nowActive) R.string.screen_filter_on
                else R.string.screen_filter_off
            )
        )
    }

    /**
     * #14 : enregistrement d'écran du système, sans enregistreur
     * maison. Android n'expose aucune API publique pour démarrer
     * ou arrêter l'enregistreur intégré (chaque constructeur a le
     * sien, derrière sa tuile des réglages rapides et sa
     * notification). L'action ouvre donc les réglages rapides et
     * dit de toucher la tuile : honnête, aucun consentement
     * MediaProjection, aucune permission nouvelle, rien n'est
     * capturé par Ocelys. L'arrêt reste sur la notification de
     * l'enregistreur système, déjà affichée dans l'île.
     */
    private fun openSystemScreenRecorder() {
        val opened = service.performGlobalAction(
            AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
        )
        toast(
            service.getString(
                if (opened) R.string.utility_recorder_use_tile
                else R.string.gesture_action_failed
            )
        )
    }

    private companion object {
        const val CAFFEINE_KEY = "ocelys_caffeine"
    }

    /**
     * #53 : ouvrir un site dans le navigateur du système, sur
     * action explicite seulement. L'adresse est revalidée ici
     * (http/https seulement, aucun identifiant embarqué) : même une
     * sauvegarde importée à la main ne peut pas faire ouvrir autre
     * chose. Ocelys ne fait aucun réseau, ne lit pas la page et ne
     * force aucun navigateur : le système choisit, comme un lien
     * touché dans une autre application.
     */
    private fun openWebsite(rawUrl: String) {
        val url = com.agupta07505.smartisland.model.WebsiteUrl
            .normalize(rawUrl)
        if (url == null) {
            toast(service.getString(R.string.website_invalid_toast))
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { service.startActivity(intent) }
            .onFailure {
                toast(service.getString(R.string.website_no_browser))
            }
    }

    private fun openApp(packageName: String) {
        if (packageName.isBlank()) return
        val intent = service.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            toast(service.getString(R.string.gesture_app_not_found))
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_app_not_found)) }
    }


    /**
     * DEMANDE-005 : ouvrir une application en fenêtre flottante.
     * Même voie que les raccourcis de l'île : demande freeform au
     * système (mode de fenêtrage + bornes), aucune autorisation en
     * plus. Honnête : Android/MIUI peut ignorer la demande et
     * ouvrir en plein écran, Ocelys ne peut pas le forcer sans
     * root ; un refus franc donne un message lisible, jamais un
     * plein écran silencieux présenté comme flottant.
     */
    private fun openAppFloating(packageName: String) {
        if (packageName.isBlank()) {
            toast(service.getString(R.string.gesture_no_app_floating))
            return
        }
        val intent = service.packageManager
            .getLaunchIntentForPackage(packageName)
        if (intent == null) {
            toast(service.getString(R.string.gesture_app_not_found))
            return
        }
        intent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )
        val options = android.app.ActivityOptions.makeBasic()
        runCatching {
            val metrics = service.resources.displayMetrics
            val w = (metrics.widthPixels * 0.90f).toInt()
            val h = (metrics.heightPixels * 0.65f).toInt()
            val left = (metrics.widthPixels - w) / 2
            val top = (metrics.heightPixels - h) / 2
            options.setLaunchBounds(
                android.graphics.Rect(left, top, left + w, top + h)
            )
        }
        val bundle = options.toBundle() ?: android.os.Bundle()
        // WINDOWING_MODE_FREEFORM = 5 (clé système, comme l'île).
        bundle.putInt("android.activity.windowingMode", 5)
        runCatching { service.startActivity(intent, bundle) }
            .onFailure {
                toast(
                    service.getString(R.string.gesture_floating_refused)
                )
            }
    }

    private fun openPreviousApp() {
        val previous = previousPackageProvider()
        if (previous.isNullOrBlank() || previous == service.packageName) {
            toast(service.getString(R.string.gesture_no_previous_app))
            return
        }
        val intent = service.packageManager.getLaunchIntentForPackage(previous)
        if (intent == null) {
            toast(service.getString(R.string.gesture_app_not_found))
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_app_not_found)) }
    }

    /**
     * BUG-030 : ouvrir une ou deux applications choisies en écran
     * partagé, comme les applications dédiées. La séquence fiable
     * vit dans SplitLaunchActivity (tremplin plein écran +
     * lancement adjacent, mécanisme Android 12L+) ; ici on résout
     * seulement la paire : deux applications choisies, ou une
     * choisie (en haut) + celle ouverte au moment du geste (en bas).
     * Aucune permission nouvelle.
     */
    private fun openSplitPair(target: String) {
        val pair = com.agupta07505.smartisland.model
            .decodeSplitPairTarget(target)
        if (pair == null) {
            toast(service.getString(R.string.split_pair_bad_target))
            return
        }
        val homePackages = runCatching {
            service.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
            ).map { it.activityInfo.packageName }.toSet()
        }.getOrDefault(emptySet())
        when (val resolution = com.agupta07505.smartisland.model.resolveSplitPair(
            pair, foregroundPackageProvider(), homePackages, service.packageName
        )) {
            is com.agupta07505.smartisland.model.SplitPairResolution.Ready ->
                runCatching {
                    service.startActivity(
                        SplitLaunchActivity.pairIntent(
                            service, resolution.top, resolution.bottom
                        )
                    )
                }.onFailure {
                    toast(service.getString(R.string.split_launch_refused))
                }
            is com.agupta07505.smartisland.model.SplitPairResolution.Blocked -> {
                when (resolution.problem) {
                    com.agupta07505.smartisland.model.SplitPairProblem
                        .NoForegroundApp -> {
                        toast(
                            service.getString(
                                R.string.split_pair_no_foreground
                            )
                        )
                        openApp(pair.first)
                    }
                    com.agupta07505.smartisland.model.SplitPairProblem
                        .SameAsForeground -> toast(
                        service.getString(
                            R.string.split_pair_same_as_foreground
                        )
                    )
                }
            }
        }
    }

    /**
     * BUG-030 (écran partagé Android 13/MIUI) : avant, le résultat
     * de l'action globale était ignoré, donc un refus MIUI ou une
     * application non redimensionnable ne donnait aucun retour
     * (« ne fonctionne pas », sans explication). Maintenant :
     * refus explicite si aucune application partageable n'est au
     * premier plan (accueil, Ocelys, inconnu), et message honnête
     * avec le repli manuel (récents, appui long) si le système
     * refuse. Aucune promesse : MIUI peut toujours refuser.
     */
    private fun toggleSplitScreen() {
        val foreground = foregroundPackageProvider()
        val homePackages = runCatching {
            service.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0
            ).map { it.activityInfo.packageName }.toSet()
        }.getOrDefault(emptySet())
        if (foreground.isNullOrBlank() ||
            foreground == service.packageName ||
            foreground == "com.android.systemui" ||
            foreground in homePackages
        ) {
            // BUG-050/030 : raison précise et lisible en entier,
            // plus le toast tronqué.
            toast(service.getString(R.string.shortcut_split_no_foreground))
            return
        }
        // BUG-030 : la bascule n'agit que si le système l'expose
        // dans ses actions d'accessibilité ; MIUI peut ne pas la
        // proposer, auquel cas performGlobalAction rend faux (ou
        // pire, vrai sans effet). Le dire et pointer vers l'action
        // « une ou deux applications », qui ne dépend pas d'elle.
        val exposed = android.os.Build.VERSION.SDK_INT < 30 || runCatching {
            service.systemActions.any {
                it.id == AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            }
        }.getOrDefault(true)
        if (!exposed) {
            toast(service.getString(R.string.split_toggle_unavailable))
            return
        }
        fun attempt(): Boolean = runCatching {
            service.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
            )
        }.getOrDefault(false)
        if (!attempt()) {
            // Un seul nouvel essai : MIUI répond parfois faux le
            // temps que l'application se stabilise au premier plan.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!attempt()) {
                    toast(service.getString(R.string.shortcut_split_refused))
                }
            }, 700L)
        }
    }

    /**
     * BUG-033 : ouvrir le dossier choisi dans l'application
     * fichiers. URI d'arbre SAF, permission persistante en lecture
     * seule prise au choix explicite ; on transmet l'accès en
     * lecture à l'application fichiers, rien d'autre. Échec =
     * message honnête (accès retiré, dossier déplacé, MIUI sans
     * gestionnaire compatible), jamais de silence.
     *
     * BUG-058 : Material Files déclare ouvrir les dossiers mais ne
     * sait pas lister une URI `content://` SAF (écran « Erreur »,
     * UnsupportedOperationException, capture de Miai) ; aucune
     * variante d'URI/MIME/drapeau ne corrige ça chez lui et
     * `file://` est interdit aux applications modernes. Donc :
     * intention SAF standard enrichie du chemin absolu en extra
     * OpenIntents pour les gestionnaires tiers qui le lisent, et
     * routage (model/FolderOpen.kt) qui ouvre avec un autre
     * gestionnaire — en l'expliquant — plutôt que d'envoyer
     * l'utilisateur dans l'écran d'erreur de Material Files.
     */
    private fun openFolder(choice: GestureActionChoice) {
        // BUG-051 (crash systématique) : avant, ClipData.newUri()
        // interrogeait le fournisseur pour le type d'une URI
        // d'arbre SAF, hors de tout runCatching ; l'exception du
        // fournisseur plantait Ocelys à chaque fois. Maintenant :
        // URI de document construite depuis l'arbre, ClipData
        // manuel sans interrogation, tout est protégé, repli sur
        // l'URI d'arbre, puis échec propre et lisible.
        val treeUri = runCatching { Uri.parse(choice.target) }.getOrNull()
        if (treeUri == null || choice.target.isBlank()) {
            toast(service.getString(R.string.gesture_no_folder))
            return
        }
        val documentUri = runCatching {
            android.provider.DocumentsContract.buildDocumentUriUsingTree(
                treeUri,
                android.provider.DocumentsContract.getTreeDocumentId(treeUri)
            )
        }.getOrNull()
        val absolutePath = runCatching {
            com.agupta07505.smartisland.model.folderAbsolutePath(
                authority = treeUri.authority,
                treeDocumentId =
                    android.provider.DocumentsContract.getTreeDocumentId(treeUri),
                primaryStorageRoot =
                    android.os.Environment.getExternalStorageDirectory().path
            )
        }.getOrNull()
        val candidates = listOfNotNull(documentUri, treeUri).distinct()
        var opened = false
        for (uri in candidates) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(
                    uri,
                    android.provider.DocumentsContract.Document.MIME_TYPE_DIR
                )
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                )
                // Chemin absolu pour les gestionnaires tiers qui
                // lisent l'extra OpenIntents ; les autres l'ignorent
                // et utilisent l'URI SAF ci-dessus.
                absolutePath?.let {
                    putExtra(
                        com.agupta07505.smartisland.model.EXTRA_ABSOLUTE_PATH, it
                    )
                }
                clipData = android.content.ClipData(
                    choice.label.ifBlank { "Dossier" },
                    arrayOf(
                        android.provider.DocumentsContract.Document.MIME_TYPE_DIR
                    ),
                    android.content.ClipData.Item(uri)
                )
            }
            opened = startFolderIntent(intent)
            if (opened) break
        }
        if (!opened) {
            toast(service.getString(R.string.gesture_folder_unavailable))
        }
    }

    /**
     * BUG-058 : envoie l'intention dossier selon les gestionnaires
     * installés. Le choix par défaut de l'utilisateur est respecté
     * sauf s'il mène à l'écran d'erreur connu de Material Files
     * alors qu'un autre gestionnaire sait ouvrir le dossier.
     */
    private fun startFolderIntent(intent: Intent): Boolean {
        val packageManager = service.packageManager
        val handlers = runCatching {
            packageManager.queryIntentActivities(
                intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
            )
        }.getOrDefault(emptyList())
        val defaultPackage = runCatching {
            packageManager.resolveActivity(
                intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY
            )?.activityInfo?.packageName
        }.getOrNull()
            // Le résolveur système répond quand aucun défaut n'est choisi.
            ?.takeUnless {
                it == "android" || it == "com.android.internal.app.ResolverActivity"
            }
        val route = com.agupta07505.smartisland.model.folderOpenRoute(
            defaultPackage = defaultPackage,
            handlerPackages = handlers.map { it.activityInfo.packageName },
            ownPackage = service.packageName
        )
        return when (route) {
            com.agupta07505.smartisland.model.FolderOpenRoute.Implicit ->
                runCatching { service.startActivity(intent) }.isSuccess
            com.agupta07505.smartisland.model.FolderOpenRoute.BrokenOnly -> {
                val started = runCatching { service.startActivity(intent) }.isSuccess
                if (started) {
                    OcelysMessage.show(
                        service,
                        service.getString(R.string.gesture_folder_material_files_only),
                        long = true
                    )
                }
                started
            }
            com.agupta07505.smartisland.model.FolderOpenRoute.BypassBrokenDefault -> {
                // Gestionnaire d'Android d'abord : c'est celui qui
                // ouvre l'URI SAF à coup sûr sur l'appareil de Miai.
                val alternative = handlers
                    .filter {
                        it.activityInfo.packageName !=
                            com.agupta07505.smartisland.model.MATERIAL_FILES_PACKAGE &&
                            it.activityInfo.packageName != service.packageName
                    }
                    .sortedBy {
                        when (it.activityInfo.packageName) {
                            "com.android.documentsui",
                            "com.google.android.documentsui" -> 0
                            else -> 1
                        }
                    }
                    .firstOrNull()
                if (alternative == null) {
                    runCatching { service.startActivity(intent) }.isSuccess
                } else {
                    val targeted = Intent(intent).setComponent(
                        android.content.ComponentName(
                            alternative.activityInfo.packageName,
                            alternative.activityInfo.name
                        )
                    )
                    val started =
                        runCatching { service.startActivity(targeted) }.isSuccess
                    if (started) {
                        OcelysMessage.show(
                            service,
                            service.getString(
                                R.string.gesture_folder_material_files_bypass
                            ),
                            long = true
                        )
                    }
                    started
                }
            }
            com.agupta07505.smartisland.model.FolderOpenRoute.ChooserExcludingBroken -> {
                val excluded = handlers
                    .filter {
                        it.activityInfo.packageName ==
                            com.agupta07505.smartisland.model.MATERIAL_FILES_PACKAGE
                    }
                    .map {
                        android.content.ComponentName(
                            it.activityInfo.packageName, it.activityInfo.name
                        )
                    }
                    .toTypedArray()
                val chooser = Intent.createChooser(
                    intent,
                    service.getString(R.string.gesture_folder_chooser_title)
                ).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                    )
                    if (excluded.isNotEmpty()) {
                        putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, excluded)
                    }
                }
                runCatching { service.startActivity(chooser) }.isSuccess
            }
        }
    }

    private fun openFile(choice: GestureActionChoice) {
        val uri = runCatching { Uri.parse(choice.target) }.getOrNull()
        if (uri == null || choice.target.isBlank()) {
            toast(service.getString(R.string.gesture_no_file))
            return
        }
        val type = runCatching { service.contentResolver.getType(uri) }.getOrNull()
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, type ?: "*/*")
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        runCatching { service.startActivity(intent) }
            .onFailure { toast(service.getString(R.string.gesture_file_unavailable)) }
    }

    private fun toggleRotation() {
        if (!Settings.System.canWrite(service)) {
            openWriteSettings()
            return
        }
        runCatching {
            val current = Settings.System.getInt(
                service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 0
            )
            val next = if (current == 1) 0 else 1
            Settings.System.putInt(
                service.contentResolver, Settings.System.ACCELEROMETER_ROTATION, next
            )
            toast(
                service.getString(
                    if (next == 1) R.string.gesture_rotation_on
                    else R.string.gesture_rotation_off
                )
            )
        }.onFailure { toast(service.getString(R.string.gesture_action_unavailable)) }
    }

    private fun toggleDoNotDisturb() {
        val manager = service.getSystemService(NotificationManager::class.java)
        if (manager == null || !manager.isNotificationPolicyAccessGranted) {
            runCatching {
                service.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            toast(service.getString(R.string.gesture_dnd_needs_access))
            return
        }
        runCatching {
            val active = manager.currentInterruptionFilter !=
                NotificationManager.INTERRUPTION_FILTER_ALL
            manager.setInterruptionFilter(
                if (active) {
                    NotificationManager.INTERRUPTION_FILTER_ALL
                } else {
                    NotificationManager.INTERRUPTION_FILTER_PRIORITY
                }
            )
            toast(
                service.getString(
                    if (active) R.string.gesture_dnd_off else R.string.gesture_dnd_on
                )
            )
        }.onFailure { toast(service.getString(R.string.gesture_action_unavailable)) }
    }

    private fun openSetting(key: String) {
        val action = when (key) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "apps" -> Settings.ACTION_APPLICATION_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            "date" -> Settings.ACTION_DATE_SETTINGS
            "input" -> Settings.ACTION_INPUT_METHOD_SETTINGS
            "security" -> Settings.ACTION_SECURITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        runCatching {
            service.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            runCatching {
                service.startActivity(
                    Intent(Settings.ACTION_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    private fun showInputMethodPicker() {
        val manager = service.getSystemService(InputMethodManager::class.java)
        val shown = runCatching {
            manager?.showInputMethodPicker()
            true
        }.getOrDefault(false)
        if (!shown) {
            toast(service.getString(R.string.gesture_input_picker_blocked))
            openSetting("input")
        }
    }

    private fun openWriteSettings() {
        runCatching {
            service.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    Uri.parse("package:${service.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        toast(service.getString(R.string.gesture_write_settings_needed))
    }

    /**
     * OCR local : capture au premier plan sur action explicite,
     * modèles via Ocelys Downloader, résultat en mémoire dans un
     * panneau borné. Aucun envoi, aucun réseau.
     */
    private fun runOcrScreen() {
        val settings = ToolsStore.load(service)
        if (!settings.ocrEnabled) {
            toast(service.getString(R.string.tools_ocr_disabled_toast))
            return
        }
        if (com.agupta07505.smartisland.util.OcrModels
                .installedLanguages(service).isEmpty()
        ) {
            toast(service.getString(R.string.tools_ocr_no_model_toast))
            return
        }
        panels.close()
        macroScope.launch {
            delay(250)
            service.takeScreenshot(
                android.view.Display.DEFAULT_DISPLAY,
                service.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(
                        result: AccessibilityService.ScreenshotResult
                    ) {
                        val bitmap = android.graphics.Bitmap
                            .wrapHardwareBuffer(
                                result.hardwareBuffer, result.colorSpace
                            )?.copy(
                                android.graphics.Bitmap.Config.ARGB_8888,
                                false
                            )
                        result.hardwareBuffer.close()
                        if (bitmap == null) {
                            toast(
                                service.getString(
                                    R.string.tools_ocr_failed_toast
                                )
                            )
                            return
                        }
                        macroScope.launch(Dispatchers.Default) {
                            val text = com.agupta07505.smartisland.util
                                .OcrModels.recognize(service, bitmap)
                            bitmap.recycle()
                            launch(Dispatchers.Main) {
                                com.agupta07505.smartisland.util
                                    .OcrResultStore.text = text
                                panels.show(PanelKind.Ocr)
                            }
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        toast(
                            service.getString(R.string.tools_ocr_failed_toast)
                        )
                    }
                }
            )
        }
    }

    private fun toast(message: String) {
        OcelysMessage.show(service, message, long = false)
    }

    private fun adjustVolume(direction: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
    }

    private fun mediaKey(keyCode: Int) {
        val audio = service.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }
}
