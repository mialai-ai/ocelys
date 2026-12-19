/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Panneaux flottants et caféine. Cartes discrètes dimensionnées au
 * contenu (petite pilule pour volume/luminosité, carte bornée à
 * défilement interne pour les listes), fond sombre translucide très
 * arrondi, animations d'ouverture/fermeture en fondu + échelle.
 * Fenêtres limitées à leurs bornes visibles, FLAG_NOT_TOUCH_MODAL :
 * le reste de l'écran, clavier compris, reste utilisable. Pendant
 * l'animation de fermeture la fenêtre devient non tactile et non
 * focalisable, et son retrait est garanti par un délai de sécurité
 * même si l'animation est interrompue. Aucun polling.
 */

package com.agupta07505.smartisland.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.AppProfilesStore
import com.agupta07505.smartisland.data.NotificationHistoryDbHelper
import com.agupta07505.smartisland.data.NotificationHistoryEntry
import com.agupta07505.smartisland.data.GravityStore
import com.agupta07505.smartisland.data.PinImages
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.NoteItem
import com.agupta07505.smartisland.model.ReminderItem
import com.agupta07505.smartisland.model.PinItem
import com.agupta07505.smartisland.model.PinsSettings
import com.agupta07505.smartisland.model.GravityStyle
import com.agupta07505.smartisland.model.PanelKind
import com.agupta07505.smartisland.model.SavedText
import com.agupta07505.smartisland.model.ScreenTranslator
import com.agupta07505.smartisland.model.TranslateDirection
import com.agupta07505.smartisland.model.TaskItem
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.CalendarReader
import com.agupta07505.smartisland.util.SystemAnimScale
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import com.agupta07505.smartisland.util.OcelysMessage

class ToolsPanelController(
    private val context: Context,
    private val foregroundPackageProvider: () -> String? = { null },
    private val onPasteText: (String) -> Boolean
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var currentKind: PanelKind? = null

    /**
     * BUG-044 : sous-tâches dépliées/repliées du panneau Tasks.org,
     * par identifiant de tâche. Mémoire seulement (rien sur disque),
     * déplié par défaut comme dans l'application Tasks.org.
     */
    private val tasksOrgExpanded = mutableMapOf<Long, Boolean>()

    /** Brouillon d'ajout/édition Tasks.org, mémoire seulement :
     *  la fermeture auto du panneau ne perd pas la saisie, rouvrir
     *  le panneau la retrouve ; Annuler/Enregistrer l'efface. */
    private data class TasksOrgDraft(
        val original: TasksOrgTask?,
        var title: String,
        var notes: String,
        var dueText: String,
        var dueAllDay: Boolean,
        var listId: Long?,
        var listName: String?,
        var confirmPending: Boolean = false
    )

    private data class TasksOrgPendingToggle(
        val task: TasksOrgTask,
        val completed: Boolean,
        val childCount: Int
    )

    private data class TasksOrgBanner(
        val message: String,
        val undo: (() -> TasksOrgWriteResult)? = null
    )

    private var tasksOrgDraft: TasksOrgDraft? = null
    /** BUG-053 : tâche dont les détails sont ouverts dans le
     *  panneau (mémoire seulement). Toucher une tâche ouvre
     *  toujours ses détails ici, écriture active ou non. */
    private var tasksOrgDetail: TasksOrgTask? = null
    private var tasksOrgHideClosed: Boolean = false

    /**
     * Panneau historique (BUG-037) : recherche et résultats en
     * mémoire seulement, effacés à la fermeture du panneau.
     * Lecture bornée hors fil principal, à l'ouverture/recherche.
     */
    private var historyQuery: String = ""
    private var historyEntries: List<NotificationHistoryEntry>? = null
    private var historyLoading: Boolean = false
    private var historyPendingDeleteId: Long? = null
    private var historyClearPending: Boolean = false
    /**
     * Tiroir d'applications (idée 50) : recherche et liste en mémoire
     * seulement, chargées hors fil principal à l'ouverture, effacées
     * à la fermeture. Aucun suivi nouveau : favoris existants et
     * récentes seulement si leur suivi opt-in est déjà actif.
     */
    private var drawerQuery: String = ""
    private var drawerApps: List<com.agupta07505.smartisland.data.LaunchableApp>? = null
    private var drawerLoading: Boolean = false

    private var tasksOrgPendingToggle: TasksOrgPendingToggle? = null
    private var tasksOrgBanner: TasksOrgBanner? = null
    private var tasksOrgBusy: Boolean = false

    fun toggle(kind: PanelKind) {
        if (panelView != null && currentKind == kind) {
            close()
            return
        }
        show(kind)
    }

    fun show(kind: PanelKind) {
        show(kind, animateOpen = true)
    }

    fun isShowing(kind: PanelKind): Boolean =
        panelView != null && currentKind == kind

    /** BUG-042 : les panneaux sans saisie ne prennent plus le focus,
     *  le retour physique est donc géré par le service. */
    fun closeIfShowing(): Boolean {
        if (panelView == null) return false
        close()
        return true
    }

    /** Exception par application de l'app au premier plan, si elle existe. */
    private fun appOverride() = AppProfilesStore.load(context)
        .activeOverrideFor(foregroundPackageProvider())

    /**
     * Changement d'app au premier plan pendant qu'un panneau est
     * ouvert : fermé si la nouvelle app interdit les panneaux,
     * redessiné sans animation pour appliquer son opacité d'exception.
     */
    fun onForegroundAppChanged(packageName: String?) {
        val kind = currentKind ?: return
        if (panelView == null) return
        val override = AppProfilesStore.load(context).activeOverrideFor(packageName)
        if (override?.panels == false) close() else show(kind, animateOpen = false)
    }

    private fun show(kind: PanelKind, animateOpen: Boolean) {
        val settings = ToolsStore.load(context)
        // Épingles : interrupteur propre, pas celui des panneaux outils.
        val panelEnabled = if (kind == PanelKind.Pins) {
            PinsStore.load(context).enabled
        } else {
            settings.panelEnabled(kind)
        }
        if (!panelEnabled) {
            toast(
                context.getString(
                    if (kind == PanelKind.Pins) R.string.pins_disabled
                    else R.string.tools_panel_disabled
                )
            )
            return
        }
        // Personnalisation par application : panneaux interdits dans
        // l'app au premier plan (exception explicite, jamais silencieuse).
        if (appOverride()?.panels == false) {
            toast(context.getString(R.string.app_profiles_panels_forbidden))
            return
        }
        // Remplacement (autre panneau ou refresh après action) : retrait
        // immédiat de l'ancienne fenêtre, sans animation, pour ne jamais
        // empiler deux fenêtres tactiles.
        removeCurrentNow()
        currentKind = kind
        // BUG-043 : le panneau bas ouvre l'île en même temps, cartes
        // rangées révélées. Si l'île ne peut pas s'ouvrir, le
        // panneau l'explique au lieu de rester muet.
        if (kind == PanelKind.IslandControl) {
            IslandControlBridge.openIsland?.invoke()
        }
        val metrics = context.resources.displayMetrics
        // Largeur adaptée au contenu : petite pilule pour les réglages
        // rapides, carte douce bornée pour les listes. Hauteur au
        // contenu (WRAP_CONTENT), plafonnée par le défilement interne.
        val cardWidthDp = when (kind) {
            PanelKind.Volume, PanelKind.Brightness -> 320
            PanelKind.Breezy, PanelKind.Agenda,
            PanelKind.Recents, PanelKind.TasksOrg -> 340
            PanelKind.Clipboard, PanelKind.Tasks, PanelKind.Notes, PanelKind.Pins,
            PanelKind.ScreenTextCopy, PanelKind.ScreenTranslate,
            PanelKind.Reminder, PanelKind.History,
            PanelKind.IslandControl, PanelKind.AppDrawer -> 380
        }
        // Marge transparente autour de la carte pour l'ombre portée.
        val width = min(
            (metrics.widthPixels * 0.94f).toInt(),
            dp(cardWidthDp) + dp(OUTER_PADDING_DP * 2)
        )
        val view = buildPanel(kind)
        // Animation d'ouverture enrichie (1.3.0) : si la gravité est
        // activée, son style global donne le caractère du panneau
        // (doux, rebond, joueur). Animations réduites du système :
        // aucun déplacement, simple apparition.
        val gravitySettings = GravityStore.load(context)
        val reducedMotion = SystemAnimScale.animationsOff()
        if (animateOpen && !reducedMotion) {
            view.alpha = 0f
            val playful = gravitySettings.enabled && gravitySettings.style == GravityStyle.Playful
            val bouncy = gravitySettings.enabled && gravitySettings.style == GravityStyle.Bounce
            view.scaleX = if (playful) 0.88f else 0.93f
            view.scaleY = if (playful) 0.88f else 0.93f
            view.translationY = dp(if (playful || bouncy) 34 else 20).toFloat()
            if (playful) view.rotation = -1.6f
        } else if (animateOpen) {
            view.alpha = 1f
        } else {
            // Refresh après action : simple fondu court, pas de saut.
            view.alpha = 0.35f
        }
        // BUG-042 (fermeture saccadée) : seuls les panneaux avec
        // saisie (tâches, notes) ont besoin du focus. Les autres
        // naissent non focalisables : plus de transfert de focus ni
        // de redimensionnement clavier à la fermeture, qui faisaient
        // sauter la carte pendant son animation.
        val needsFocus = kind == PanelKind.Tasks || kind == PanelKind.Notes ||
            kind == PanelKind.Reminder || kind == PanelKind.History ||
            kind == PanelKind.AppDrawer ||
            (kind == PanelKind.TasksOrg && tasksOrgDraft != null)
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (needsFocus) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE),
            PixelFormat.TRANSLUCENT
        ).apply {
            // BUG-043 : contrôle aux pouces, ancré en bas, borné à
            // la carte ; les autres panneaux restent centrés.
            if (kind == PanelKind.IslandControl) {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(24)
            } else {
                gravity = Gravity.CENTER
            }
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                panelView = view
                panelParams = params
                autoCloseHandler.removeCallbacks(autoCloseRunnable)
                autoCloseHandler.postDelayed(
                    autoCloseRunnable,
                    // Panneau de contrôle : fermeture auto plus
                    // courte, il ne doit pas traîner sous les pouces.
                    if (kind == PanelKind.IslandControl) 30_000L else 90_000L
                )
                view.post {
                    // Fermé ou remplacé entre-temps : ne pas relancer
                    // l'animation d'ouverture sur une fenêtre partie.
                    if (panelView !== view) return@post
                    if (view.width > 0) {
                        view.pivotX = view.width / 2f
                        view.pivotY = view.height * 0.82f
                    }
                    val gravityNow = GravityStore.load(context)
                    val bouncyOpen = animateOpen && gravityNow.enabled &&
                        gravityNow.style != GravityStyle.Gentle &&
                        !SystemAnimScale.animationsOff()
                    // Couche matérielle le temps de l'animation :
                    // la hiérarchie (listes, ombres) n'est pas
                    // redessinée à chaque image.
                    view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    view.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .rotation(0f)
                        .setDuration(
                            when {
                                SystemAnimScale.animationsOff() -> 1L
                                bouncyOpen -> 380L
                                animateOpen -> 260L
                                else -> 140L
                            }
                        )
                        .setInterpolator(
                            if (bouncyOpen) OvershootInterpolator(1.35f)
                            else DecelerateInterpolator(1.4f)
                        )
                        .withEndAction {
                            view.setLayerType(View.LAYER_TYPE_NONE, null)
                        }
                        .start()
                }
            }
            .onFailure {
                currentKind = null
                panelParams = null
            }
    }

    private val autoCloseHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoCloseRunnable = Runnable { close() }

    /**
     * Fermeture animée (fondu + léger retrait vers le bas). Dès le
     * début, la fenêtre devient non tactile et non focalisable : elle
     * ne peut plus intercepter aucun toucher pendant l'animation, et
     * le champ d'origine retrouve le focus tout de suite. Le retrait
     * est garanti par un délai de sécurité, même si l'animation est
     * interrompue.
     */
    fun close() {
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        // Copier le texte de l'écran : la lecture ne survit pas au
        // panneau (fermeture manuelle, automatique ou d'urgence).
        if (currentKind == PanelKind.ScreenTextCopy ||
            currentKind == PanelKind.ScreenTranslate
        ) {
            ScreenTextCaptureStore.clear()
        }
        if (currentKind == PanelKind.AppDrawer) {
            drawerQuery = ""
            drawerApps = null
            drawerLoading = false
        }
        if (currentKind == PanelKind.History) {
            historyEntries = null
            historyQuery = ""
            historyPendingDeleteId = null
            historyClearPending = false
        }
        val view = panelView ?: return
        val params = panelParams
        val closingKind = currentKind
        panelView = null
        panelParams = null
        currentKind = null
        // Animations réduites du système : fermeture immédiate,
        // comme l'ouverture (avant, la fermeture animait quand même).
        if (SystemAnimScale.animationsOff()) {
            view.animate().cancel()
            removeNow(view)
            return
        }
        // BUG-042 : ne plus appeler updateViewLayout au début de la
        // fermeture. Changer les flags relançait mesure, focus et
        // clavier (SOFT_INPUT_ADJUST_RESIZE + hauteur WRAP_CONTENT +
        // gravité centre) : la carte sautait et se redimensionnait
        // pendant ses 180 ms. La fenêtre reste bornée à la carte,
        // la vue avale les touchers, le retrait est garanti à
        // 300 ms au plus tard — aucun blocage tactile possible.
        // Seuls les panneaux de saisie rendent le focus tout de
        // suite, pour que le clavier revienne à l'app d'origine.
        if (params != null &&
            (closingKind == PanelKind.Tasks || closingKind == PanelKind.Notes ||
                closingKind == PanelKind.Reminder ||
                closingKind == PanelKind.History ||
                closingKind == PanelKind.AppDrawer ||
                closingKind == PanelKind.TasksOrg)
        ) {
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            runCatching { windowManager.updateViewLayout(view, params) }
        }
        view.setOnTouchListener { _, _ -> true }
        view.animate().cancel()
        if (view.width > 0 && view.pivotX == 0f) {
            view.pivotX = view.width / 2f
            view.pivotY = view.height * 0.82f
        }
        view.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        view.animate()
            .alpha(0f)
            .scaleX(0.96f)
            .scaleY(0.96f)
            .translationY(dp(14).toFloat())
            .setDuration(170L)
            // Sortie en accélération (ease-in) : douce au départ,
            // franche à la fin — l'inverse donnait un sursaut.
            .setInterpolator(AccelerateInterpolator(1.3f))
            .withEndAction { removeNow(view) }
            .start()
        handler.postDelayed({ removeNow(view) }, 300L)
    }

    private fun removeNow(view: View) {
        view.setLayerType(View.LAYER_TYPE_NONE, null)
        if (view.parent != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun removeCurrentNow() {
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        panelView?.let { view ->
            view.animate().cancel()
            removeNow(view)
        }
        panelView = null
        panelParams = null
        currentKind = null
    }

    private fun refresh() {
        val kind = currentKind ?: return
        show(kind, animateOpen = false)
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        OcelysMessage.show(context, message, long = false)
    }

    // ---------- Style Ocelys ----------

    private fun pill(fill: Int, radiusDp: Int = 999, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun ripplePill(fill: Int, radiusDp: Int = 999): Drawable {
        val mask = GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.WHITE)
        }
        return RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            pill(fill, radiusDp),
            mask
        )
    }

    private fun oval(fill: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fill)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun buildPanel(kind: PanelKind): View {
        val tools = ToolsStore.load(context)
        // Opacité : exception de l'app au premier plan, sinon opacité
        // du panneau (elle-même exception ou global, voir ToolsSettings).
        val opacityPercent = appOverride()?.panelOpacityPercent ?: tools.opacityFor(kind)
        val alpha = (opacityPercent * 255f / 100f).toInt().coerceIn(0, 255)
        val compact = kind == PanelKind.Volume || kind == PanelKind.Brightness
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(16))
            elevation = dp(16).toFloat()
            background = GradientDrawable().apply {
                cornerRadius = dp(if (compact) 32 else 28).toFloat()
                // Opacité par panneau + noir pur OLED optionnel.
                if (tools.panelOledBlack) {
                    setColor(Color.argb(alpha, 0, 0, 0))
                } else {
                    setColor(Color.argb(alpha, 16, 19, 24))
                }
                setStroke(dp(1), Color.argb(38, 255, 255, 255))
            }
        }
        // En-tête : pastille glyphe, titre, croix discrète dessinée.
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        // Intégrations locales : icônes vectorielles (soleil/nuage,
        // liste avec coches) plutôt qu'un glyphe ou une lettre.
        val integrationDrawable = when (kind) {
            PanelKind.Breezy -> R.drawable.ic_integration_breezy
            PanelKind.TasksOrg -> R.drawable.ic_integration_tasks
            PanelKind.Pins -> R.drawable.ic_pin
            PanelKind.ScreenTextCopy -> R.drawable.ic_copy_text
            PanelKind.ScreenTranslate -> R.drawable.ic_translate
            PanelKind.Reminder -> R.drawable.ic_reminder
            PanelKind.History -> R.drawable.ic_history
            PanelKind.AppDrawer -> R.drawable.ic_app_drawer
            else -> null
        }
        if (integrationDrawable != null) {
            header.addView(
                ImageView(context).apply {
                    setImageResource(integrationDrawable)
                    imageTintList = ColorStateList.valueOf(ACCENT)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                    background = oval(
                        Color.argb(34, 103, 232, 249),
                        Color.argb(80, 103, 232, 249)
                    )
                },
                LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(10) }
            )
        } else {
            header.addView(
                TextView(context).apply {
                    text = when (kind) {
                        PanelKind.Clipboard -> "▤"
                        PanelKind.Tasks -> "✓"
                        PanelKind.Notes -> "✎"
                        PanelKind.Volume -> "♪"
                        PanelKind.Brightness -> "☀"
                        PanelKind.Agenda -> "◷"
                        PanelKind.Recents -> "▦"
                        PanelKind.Breezy, PanelKind.TasksOrg, PanelKind.Pins,
                        PanelKind.ScreenTextCopy, PanelKind.ScreenTranslate,
                        PanelKind.Reminder, PanelKind.History,
                        PanelKind.AppDrawer -> ""
                        PanelKind.IslandControl -> "◉"
                    }
                    gravity = Gravity.CENTER
                    setTextColor(ACCENT)
                    textSize = 15f
                    background = oval(
                        Color.argb(34, 103, 232, 249),
                        Color.argb(80, 103, 232, 249)
                    )
                },
                LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(10) }
            )
        }
        header.addView(
            TextView(context).apply {
                text = context.getString(
                    when (kind) {
                        PanelKind.Clipboard -> R.string.tools_clipboard_title
                        PanelKind.Tasks -> R.string.tools_tasks_title
                        PanelKind.Notes -> R.string.tools_notes_title
                        PanelKind.Volume -> R.string.tools_panel_volume
                        PanelKind.Brightness -> R.string.tools_panel_brightness
                        PanelKind.Agenda -> R.string.tools_agenda_title
                        PanelKind.Recents -> R.string.tools_panel_recents
                        PanelKind.Breezy -> R.string.tools_panel_breezy
                        PanelKind.TasksOrg -> R.string.tools_panel_tasksorg
                        PanelKind.Pins -> R.string.pins_title
                        PanelKind.ScreenTextCopy -> R.string.copy_screen_title
                        PanelKind.ScreenTranslate -> R.string.translate_screen_title
                        PanelKind.Reminder -> R.string.tools_reminder_title
                        PanelKind.History -> R.string.tools_history_title
                        PanelKind.IslandControl -> R.string.island_control_title
                        PanelKind.AppDrawer -> R.string.app_drawer_title
                    }
                )
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(closeButton())
        card.addView(header)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        when (kind) {
            PanelKind.Clipboard -> buildClipboard(content)
            PanelKind.Tasks -> buildTasks(content)
            PanelKind.Notes -> buildNotes(content)
            PanelKind.Volume -> buildVolume(content)
            PanelKind.Brightness -> buildBrightness(content)
            PanelKind.Agenda -> buildAgenda(content)
            PanelKind.Recents -> buildRecents(content)
            PanelKind.Breezy -> buildBreezy(content)
            PanelKind.TasksOrg -> buildTasksOrg(content)
            PanelKind.Pins -> buildPins(content)
            PanelKind.ScreenTextCopy -> buildScreenTextCopy(content)
            PanelKind.ScreenTranslate -> buildScreenTranslate(content)
            PanelKind.Reminder -> buildRemindersSection(
                content, withInput = true, standalone = true
            )
            PanelKind.History -> buildHistory(content)
            PanelKind.IslandControl -> buildIslandControl(content)
            PanelKind.AppDrawer -> buildAppDrawer(content)
        }
        if (compact) {
            card.addView(content)
        } else {
            val metrics = context.resources.displayMetrics
            val scroll = CappedScrollView(context).apply {
                maxHeightPx = min((metrics.heightPixels * 0.62f).toInt(), dp(560))
                isVerticalScrollBarEnabled = false
                overScrollMode = View.OVER_SCROLL_NEVER
                clipToPadding = false
                addView(content)
            }
            card.addView(
                scroll,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        // Conteneur transparent : place pour l'ombre, toucher extérieur
        // détecté ici. Borné à la carte + marge, jamais plein écran.
        val root = object : FrameLayout(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    close()
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setPadding(
                dp(OUTER_PADDING_DP), dp(OUTER_PADDING_DP),
                dp(OUTER_PADDING_DP), dp(OUTER_PADDING_DP)
            )
            addView(
                card,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        return root
    }

    /** Croix dessinée en vectoriel, dans un cercle sombre discret. */
    private fun closeButton(): View {
        val view = object : View(context) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(220, 255, 255, 255)
                strokeWidth = dp(2).toFloat()
                strokeCap = Paint.Cap.ROUND
            }

            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val inset = width * 0.36f
                canvas.drawLine(inset, inset, width - inset, height - inset, paint)
                canvas.drawLine(width - inset, inset, inset, height - inset, paint)
            }
        }
        view.apply {
            contentDescription = context.getString(R.string.tools_close)
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
                oval(Color.argb(26, 255, 255, 255)),
                oval(Color.WHITE)
            )
            setOnClickListener { close() }
        }
        view.layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        return view
    }

    /** ScrollView plafonnée : la carte grandit au contenu, puis défile. */
    private inner class CappedScrollView(ctx: Context) : ScrollView(ctx) {
        var maxHeightPx: Int = 0

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            if (maxHeightPx <= 0) {
                super.onMeasure(widthMeasureSpec, heightMeasureSpec)
                return
            }
            val mode = MeasureSpec.getMode(heightMeasureSpec)
            val cap = if (mode == MeasureSpec.UNSPECIFIED) {
                maxHeightPx
            } else {
                min(maxHeightPx, MeasureSpec.getSize(heightMeasureSpec))
            }
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST)
            )
        }
    }

    /**
     * BUG-043 : contenu du panneau bas. Instantané relu à chaque
     * construction ; après une action, le panneau se reconstruit
     * (refresh borné) pour montrer la carte et le compteur à jour.
     * Répondre n'apparaît que si la notification propose une
     * réponse, sinon la raison est écrite.
     */
    private fun buildIslandControl(content: LinearLayout) {
        val state = IslandControlBridge.state?.invoke()
        if (state == null) {
            content.addView(
                bodyText(context.getString(R.string.island_control_unavailable))
            )
            return
        }
        val current = state.current
        if (current == null) {
            content.addView(
                bodyText(context.getString(R.string.island_control_empty))
            )
            return
        }
        content.addView(label(current.appName))
        content.addView(bodyText(current.title.ifBlank { current.appName }))
        if (current.text.isNotBlank()) {
            content.addView(
                TextView(context).apply {
                    text = current.text
                    setTextColor(Color.argb(190, 255, 255, 255))
                    textSize = 13.5f
                    maxLines = 3
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    setPadding(0, dp(2), 0, dp(6))
                }
            )
        }
        content.addView(
            TextView(context).apply {
                text = context.getString(
                    R.string.island_control_counter,
                    state.selectedIndex.coerceIn(0, state.cards.lastIndex) + 1,
                    state.cards.size
                )
                setTextColor(ACCENT)
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, dp(4))
            }
        )
        fun refreshSoon() {
            handler.postDelayed({
                if (isShowing(PanelKind.IslandControl)) refresh()
            }, 140L)
        }
        fun weighted(button: Button): Button = button.apply {
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
                topMargin = dp(4)
                bottomMargin = dp(4)
            }
        }
        val navRow = row()
        navRow.addView(weighted(smallButton(R.string.island_control_previous) {
            IslandControlBridge.previous?.invoke()
            refreshSoon()
        }))
        navRow.addView(weighted(smallButton(R.string.island_control_next, primary = true) {
            IslandControlBridge.next?.invoke()
            refreshSoon()
        }))
        content.addView(navRow)
        val actionRow = row()
        actionRow.addView(weighted(smallButton(R.string.island_control_dismiss) {
            IslandControlBridge.dismissCurrent?.invoke()
            refreshSoon()
        }))
        actionRow.addView(weighted(smallButton(R.string.island_control_open) {
            IslandControlBridge.openCurrent?.invoke()
            close()
        }))
        if (state.canReply) {
            actionRow.addView(weighted(smallButton(R.string.island_control_reply) {
                if (IslandControlBridge.replyCurrent?.invoke() == true) {
                    close()
                } else {
                    refreshSoon()
                }
            }))
        }
        content.addView(actionRow)
        if (!state.canReply) {
            content.addView(
                label(context.getString(R.string.island_control_no_reply))
            )
        }
    }

    private fun label(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.argb(178, 255, 255, 255))
        textSize = 13.5f
        setPadding(0, dp(8), 0, dp(4))
    }

    private fun sectionLabel(text: String): TextView = TextView(context).apply {
        this.text = text.uppercase(Locale.getDefault())
        setTextColor(Color.argb(140, 255, 255, 255))
        textSize = 11f
        letterSpacing = 0.08f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(2), dp(14), 0, dp(6))
    }

    private fun bodyText(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.argb(242, 255, 255, 255))
        textSize = 14.5f
    }

    private fun row(card: Boolean = false): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        if (card) {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = ripplePill(Color.argb(20, 255, 255, 255), radiusDp = 18)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        } else {
            setPadding(0, dp(4), 0, dp(4))
        }
    }

    /** Bouton pilule sombre ; variante primaire aux couleurs Ocelys. */
    private fun smallButton(
        textRes: Int,
        primary: Boolean = false,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = context.getString(textRes)
        isAllCaps = false
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        stateListAnimator = null
        elevation = 0f
        backgroundTintList = null
        setPadding(dp(14), dp(8), dp(14), dp(8))
        if (primary) {
            setTextColor(Color.rgb(6, 24, 30))
            background = ripplePill(Color.argb(235, 103, 232, 249))
        } else {
            setTextColor(Color.argb(238, 255, 255, 255))
            background = ripplePill(Color.argb(36, 255, 255, 255))
        }
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            marginStart = dp(6)
            topMargin = dp(4)
            bottomMargin = dp(4)
        }
        setOnClickListener { onClick() }
    }

    /** Petit bouton rond à glyphe (suppression), description parlée. */
    private fun glyphButton(
        glyph: String,
        descriptionRes: Int,
        onClick: () -> Unit
    ): Button = Button(context).apply {
        text = glyph
        contentDescription = context.getString(descriptionRes)
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.argb(210, 255, 255, 255))
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        stateListAnimator = null
        elevation = 0f
        backgroundTintList = null
        setPadding(0, 0, 0, 0)
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            oval(Color.argb(26, 255, 255, 255)),
            oval(Color.WHITE)
        )
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = dp(6)
        }
        setOnClickListener { onClick() }
    }

    private fun editText(hintRes: Int): EditText {
        val bg = pill(
            Color.argb(26, 255, 255, 255),
            radiusDp = 16,
            stroke = Color.argb(46, 255, 255, 255)
        )
        return EditText(context).apply {
            hint = context.getString(hintRes)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.argb(120, 255, 255, 255))
            textSize = 15f
            background = bg
            backgroundTintList = null
            setPadding(dp(14), dp(11), dp(14), dp(11))
            minHeight = dp(46)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
            setOnFocusChangeListener { _, hasFocus ->
                bg.setStroke(
                    dp(1),
                    if (hasFocus) Color.argb(170, 103, 232, 249)
                    else Color.argb(46, 255, 255, 255)
                )
            }
        }
    }

    /** Curseur Ocelys : piste et progression arrondies, pouce blanc. */
    private fun styledSeekBar(): SeekBar {
        val track = pill(Color.argb(48, 255, 255, 255), radiusDp = 999)
        val progress = pill(ACCENT, radiusDp = 999)
        val layers = LayerDrawable(
            arrayOf(
                track,
                ClipDrawable(progress, Gravity.START, ClipDrawable.HORIZONTAL)
            )
        ).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
            setLayerHeight(0, dp(6))
            setLayerHeight(1, dp(6))
            setLayerGravity(0, Gravity.CENTER_VERTICAL)
            setLayerGravity(1, Gravity.CENTER_VERTICAL)
        }
        return SeekBar(context).apply {
            progressDrawable = layers
            thumb = oval(Color.WHITE, Color.argb(200, 103, 232, 249)).apply {
                setSize(dp(22), dp(22))
            }
            thumbOffset = dp(4)
            splitTrack = false
            setPadding(dp(6), dp(10), dp(6), dp(10))
            minHeight = dp(42)
        }
    }

    private fun valueLabel(): TextView = TextView(context).apply {
        setTextColor(Color.WHITE)
        textSize = 15f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
        minWidth = dp(54)
    }

    private fun copyToClipboard(text: String) {
        val manager = context.getSystemService(ClipboardManager::class.java)
        manager?.setPrimaryClip(ClipData.newPlainText("Ocelys", text))
        toast(context.getString(R.string.tools_copied))
    }

    private fun paste(text: String) {
        copyToClipboard(text)
        close()
        // Laisser le champ d'origine reprendre le focus avant de coller.
        handler.postDelayed({
            if (!onPasteText(text)) {
                toast(context.getString(R.string.tools_paste_failed))
            }
        }, 180L)
    }

    private fun buildClipboard(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        if (settings.clipboardHistoryEnabled) {
            content.addView(smallButton(R.string.tools_capture, primary = true) {
                val manager = context.getSystemService(ClipboardManager::class.java)
                val text = manager?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (text.isBlank()) {
                    toast(context.getString(R.string.tools_capture_empty))
                } else {
                    val current = ToolsStore.load(context)
                    val entry = SavedText(
                        title = text.lineSequence().firstOrNull().orEmpty().take(60),
                        text = text.take(4_000)
                    )
                    ToolsStore.save(
                        context,
                        current.copy(
                            clipboardHistory = (listOf(entry) + current.clipboardHistory)
                                .distinctBy { it.text }
                                .take(ToolsSettings.MAX_HISTORY)
                        )
                    )
                    refresh()
                }
            })
        }
        content.addView(sectionLabel(context.getString(R.string.tools_clipboard_saved)))
        if (settings.savedTexts.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_text_empty)))
        }
        settings.savedTexts.forEach { entry -> content.addView(textRow(entry, history = false)) }
        if (settings.clipboardHistoryEnabled) {
            content.addView(sectionLabel(context.getString(R.string.tools_clipboard_history)))
            if (settings.clipboardHistory.isEmpty()) {
                content.addView(label(context.getString(R.string.tools_history_empty)))
            }
            settings.clipboardHistory.forEach { entry ->
                content.addView(textRow(entry, history = true))
            }
            if (settings.clipboardHistory.isNotEmpty()) {
                content.addView(smallButton(R.string.tools_history_clear) {
                    val current = ToolsStore.load(context)
                    ToolsStore.save(context, current.copy(clipboardHistory = emptyList()))
                    refresh()
                })
            }
        }
    }

    private fun textRow(entry: SavedText, history: Boolean): View {
        val row = row(card = true)
        row.addView(
            bodyText(entry.title.ifBlank { entry.text }).apply { maxLines = 2 },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(smallButton(R.string.tools_copy) { copyToClipboard(entry.text) })
        row.addView(smallButton(R.string.tools_paste, primary = true) { paste(entry.text) })
        row.addView(glyphButton("✕", R.string.tools_delete) {
            val current = ToolsStore.load(context)
            ToolsStore.save(
                context,
                if (history) {
                    current.copy(
                        clipboardHistory = current.clipboardHistory
                            .filterNot { it.id == entry.id }
                    )
                } else {
                    current.copy(
                        savedTexts = current.savedTexts.filterNot { it.id == entry.id }
                    )
                }
            )
            refresh()
        })
        return row
    }

    /**
     * Pense-bêtes (BUG-034), intégrés aux panneaux tâches et notes
     * (saisie rapide) et Tasks.org (liste seule, pour ne pas voler
     * le focus à ce panneau), plus panneau dédié par geste.
     * Enregistrement local d'abord, notification épinglée ensuite :
     * si la permission manque, le texte reste, et l'écran le dit.
     * Retrait seulement par « Terminer », jamais en silence.
     */
    private fun buildRemindersSection(
        content: LinearLayout,
        withInput: Boolean,
        standalone: Boolean = false
    ) {
        val settings = ToolsStore.load(context)
        if (!settings.reminderEnabled) return
        if (!standalone) {
            content.addView(
                sectionLabel(context.getString(R.string.tools_reminder_section))
            )
        }
        if (withInput) {
            val input = editText(R.string.tools_reminder_hint).apply {
                filters = arrayOf(
                    InputFilter.LengthFilter(ReminderItem.MAX_TEXT)
                )
                maxLines = 2
            }
            val addRow = row()
            addRow.addView(
                input,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginEnd = dp(2) }
            )
            addRow.addView(smallButton(R.string.tools_reminder_add, primary = true) {
                val text = input.text.toString().trim()
                if (text.isBlank()) return@smallButton
                val current = ToolsStore.load(context)
                if (current.reminders.size >= ToolsSettings.MAX_REMINDERS) {
                    toast(context.getString(R.string.tools_reminder_full))
                    return@smallButton
                }
                val reminder = ReminderItem(text = text)
                ToolsStore.save(
                    context,
                    current.copy(reminders = listOf(reminder) + current.reminders)
                )
                val posted = ReminderNotifications.post(context, reminder)
                toast(
                    context.getString(
                        if (posted) R.string.tools_reminder_posted
                        else R.string.tools_reminder_no_permission
                    )
                )
                refresh()
            })
            content.addView(addRow)
        }
        if (settings.reminders.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_reminder_empty)))
        }
        val dateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.FRENCH)
        settings.reminders.forEach { reminder ->
            val row = row(card = true)
            row.addView(
                ImageView(context).apply {
                    setImageResource(R.drawable.ic_reminder)
                    imageTintList = ColorStateList.valueOf(ACCENT)
                    setPadding(dp(5), dp(5), dp(5), dp(5))
                    background = oval(
                        Color.argb(34, 103, 232, 249),
                        Color.argb(80, 103, 232, 249)
                    )
                },
                LinearLayout.LayoutParams(dp(30), dp(30))
                    .apply { marginEnd = dp(10) }
            )
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            texts.addView(bodyText(reminder.text).apply { maxLines = 3 })
            if (reminder.createdAtMs > 0L) {
                texts.addView(label(dateFormat.format(Date(reminder.createdAtMs))).apply {
                    textSize = 12f
                    setPadding(0, dp(2), 0, 0)
                })
            }
            row.addView(
                texts,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            )
            row.addView(smallButton(R.string.tools_reminder_done) {
                ReminderNotifications.finish(context, reminder.id)
                refresh()
            }.apply {
                contentDescription = context.getString(
                    R.string.tools_reminder_done_desc, reminder.text
                )
            })
            content.addView(row)
        }
    }

    private fun buildTasks(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        val input = editText(R.string.tools_task_hint)
        val addRow = row()
        addRow.addView(
            input,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(2) }
        )
        addRow.addView(smallButton(R.string.tools_task_add, primary = true) {
            val title = input.text.toString().trim()
            if (title.isNotBlank()) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(
                        tasks = (current.tasks + TaskItem(title = title.take(200)))
                            .take(ToolsSettings.MAX_TASKS)
                    )
                )
                refresh()
            }
        })
        content.addView(addRow)
        if (settings.tasks.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_tasks_empty)))
        }
        settings.tasks.forEach { task ->
            val row = row(card = true)
            val titleView = bodyText(task.title)
            fun applyDoneStyle(done: Boolean) {
                titleView.setTextColor(
                    if (done) Color.argb(130, 255, 255, 255)
                    else Color.argb(242, 255, 255, 255)
                )
                titleView.paintFlags = if (done) {
                    titleView.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                } else {
                    titleView.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                }
            }
            applyDoneStyle(task.done)
            row.addView(CheckBox(context).apply {
                isChecked = task.done
                buttonTintList = ColorStateList(
                    arrayOf(
                        intArrayOf(android.R.attr.state_checked),
                        intArrayOf()
                    ),
                    intArrayOf(ACCENT, Color.argb(150, 255, 255, 255))
                )
                setPadding(0, 0, dp(2), 0)
                setOnCheckedChangeListener { _, checked ->
                    applyDoneStyle(checked)
                    val current = ToolsStore.load(context)
                    ToolsStore.save(
                        context,
                        current.copy(
                            tasks = current.tasks.map {
                                if (it.id == task.id) it.copy(done = checked) else it
                            }
                        )
                    )
                }
            })
            row.addView(
                titleView,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(glyphButton("✕", R.string.tools_delete) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(tasks = current.tasks.filterNot { it.id == task.id })
                )
                refresh()
            })
            content.addView(row)
        }
        buildRemindersSection(content, withInput = true)
    }

    private fun buildNotes(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        val titleInput = editText(R.string.tools_note_title_hint)
        val bodyInput = editText(R.string.tools_note_body_hint)
        content.addView(titleInput)
        content.addView(bodyInput)
        content.addView(smallButton(R.string.tools_note_add, primary = true) {
            val title = titleInput.text.toString().trim()
            val body = bodyInput.text.toString().trim()
            if (title.isNotBlank() || body.isNotBlank()) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(
                        notes = (listOf(
                            NoteItem(title = title.take(120), body = body.take(4_000))
                        ) + current.notes).take(ToolsSettings.MAX_NOTES)
                    )
                )
                refresh()
            }
        })
        if (settings.notes.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_notes_empty)))
        }
        settings.notes.forEach { note ->
            val row = row(card = true)
            row.addView(
                bodyText(
                    listOf(note.title, note.body)
                        .filter { it.isNotBlank() }.joinToString("\n")
                ).apply { maxLines = 4 },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(smallButton(R.string.tools_copy) {
                copyToClipboard(listOf(note.title, note.body)
                    .filter { it.isNotBlank() }.joinToString("\n"))
            })
            row.addView(glyphButton("✕", R.string.tools_delete) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(notes = current.notes.filterNot { it.id == note.id })
                )
                refresh()
            })
            content.addView(row)
        }
        buildRemindersSection(content, withInput = true)
    }

    private fun buildVolume(content: LinearLayout) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val maxVolume = max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
        val value = valueLabel()
        fun showValue() {
            val percent = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume
            value.text = "$percent %"
        }
        val sliderRow = row()
        sliderRow.addView(
            styledSeekBar().apply {
                max = maxVolume
                progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, v: Int, fromUser: Boolean) {
                        if (fromUser) {
                            audio.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0)
                            showValue()
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        sliderRow.addView(value)
        content.addView(sliderRow)
        showValue()
    }

    private fun buildBrightness(content: LinearLayout) {
        if (!Settings.System.canWrite(context)) {
            content.addView(smallButton(R.string.btn_grant, primary = true) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                close()
            })
            return
        }
        val current = runCatching {
            Settings.System.getInt(
                context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128
            )
        }.getOrDefault(128)
        val value = valueLabel().apply { text = "${current * 100 / 255} %" }
        val sliderRow = row()
        sliderRow.addView(
            styledSeekBar().apply {
                max = 255
                progress = current
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar?, v: Int, fromUser: Boolean) {
                        if (fromUser) {
                            runCatching {
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                                )
                                Settings.System.putInt(
                                    context.contentResolver,
                                    Settings.System.SCREEN_BRIGHTNESS,
                                    v.coerceIn(1, 255)
                                )
                            }
                            value.text = "${v * 100 / 255} %"
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                    override fun onStopTrackingTouch(bar: SeekBar?) = Unit
                })
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        sliderRow.addView(value)
        content.addView(sliderRow)
    }

    /**
     * Agenda (BUG-035) : aujourd'hui, puis les prochains événements
     * des 14 jours à venir, même s'ils ne sont pas aujourd'hui.
     * Lecture locale à l'ouverture seulement, aucun polling, dates
     * en français, états vides et permission expliqués séparément.
     */
    private fun buildAgenda(content: LinearLayout) {
        if (!CalendarReader.hasPermission(context)) {
            content.addView(
                label(context.getString(R.string.tools_agenda_no_permission))
            )
            return
        }
        val now = System.currentTimeMillis()
        val timeFormat = SimpleDateFormat("HH:mm", Locale.FRENCH)
        val dayFormat = SimpleDateFormat("EEEE d MMMM", Locale.FRENCH)
        fun eventRow(event: com.agupta07505.smartisland.model.NextEvent): View {
            val allDay = event.endMs - event.beginMs >= 23L * 60L * 60L * 1000L
            val whenText = if (allDay) {
                context.getString(R.string.tools_agenda_all_day)
            } else {
                "${timeFormat.format(Date(event.beginMs))} – " +
                    timeFormat.format(Date(event.endMs))
            }
            val row = row(card = true)
            row.addView(
                TextView(context).apply {
                    text = whenText
                    setTextColor(ACCENT)
                    textSize = 13f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    minWidth = dp(96)
                }
            )
            row.addView(
                bodyText(
                    event.title.ifBlank {
                        context.getString(R.string.tools_tasksorg_untitled)
                    }
                ),
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(10) }
            )
            return row
        }
        fun startOfDay(offsetDays: Int): Long =
            Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_YEAR, offsetDays)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

        content.addView(sectionLabel(
            context.getString(R.string.tools_agenda_today_section) +
                " — " + dayFormat.format(Date(now))
        ))
        val today = CalendarReader.todayEvents(context, now)
        if (today.isEmpty()) {
            content.addView(
                label(context.getString(R.string.tools_agenda_empty_today))
            )
        } else {
            today.forEach { content.addView(eventRow(it)) }
        }

        content.addView(sectionLabel(
            context.getString(R.string.tools_agenda_upcoming_section)
        ))
        val tomorrowStart = startOfDay(1)
        val dayAfterTomorrowStart = startOfDay(2)
        // Après aujourd'hui seulement : pas de doublon avec la
        // section du jour, tri chronologique garanti par la lecture.
        val upcoming = CalendarReader.upcomingEvents(context, now, days = 14, limit = 200)
            .filter { it.beginMs >= tomorrowStart }
        if (upcoming.isEmpty()) {
            content.addView(
                label(context.getString(R.string.tools_agenda_empty_upcoming))
            )
            return
        }
        var lastDayStart = -1L
        upcoming.take(MAX_UPCOMING_SHOWN).forEach { event ->
            val dayStart = Calendar.getInstance().apply {
                timeInMillis = event.beginMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (dayStart != lastDayStart) {
                lastDayStart = dayStart
                val dateText = dayFormat.format(Date(event.beginMs))
                    .replaceFirstChar { it.uppercase(Locale.FRENCH) }
                content.addView(sectionLabel(
                    if (dayStart < dayAfterTomorrowStart) {
                        context.getString(R.string.tools_agenda_tomorrow) +
                            " — " + dateText
                    } else {
                        dateText
                    }
                ))
            }
            content.addView(eventRow(event))
        }
        val remaining = upcoming.size - MAX_UPCOMING_SHOWN
        if (remaining > 0) {
            content.addView(label(
                context.getString(R.string.tools_agenda_more, remaining)
            ))
        }
    }

    /** Étoile favorite (vectorielle), description parlée. */
    private fun favoriteStar(
        packageName: String,
        appLabel: String,
        favorite: Boolean
    ): View = ImageView(context).apply {
        setImageResource(
            if (favorite) R.drawable.ic_star else R.drawable.ic_star_outline
        )
        imageTintList = ColorStateList.valueOf(
            if (favorite) ACCENT else Color.argb(160, 255, 255, 255)
        )
        setPadding(dp(7), dp(7), dp(7), dp(7))
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            oval(Color.argb(26, 255, 255, 255)),
            oval(Color.WHITE)
        )
        contentDescription = context.getString(
            if (favorite) R.string.tools_recents_favorite_remove
            else R.string.tools_recents_favorite_add,
            appLabel
        )
        isClickable = true
        isFocusable = true
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = dp(6)
        }
        setOnClickListener {
            val current = ToolsStore.load(context)
            if (favorite) {
                ToolsStore.save(
                    context,
                    current.copy(
                        favoriteApps = current.favoriteApps - packageName
                    )
                )
            } else if (current.favoriteApps.size >=
                ToolsSettings.MAX_FAVORITE_APPS
            ) {
                toast(context.getString(R.string.tools_favorites_full))
                return@setOnClickListener
            } else {
                ToolsStore.save(
                    context,
                    current.copy(
                        favoriteApps = current.favoriteApps + packageName
                    )
                )
            }
            refresh()
        }
    }

    /** Ligne d'application ouvrable, favorite ou récente. */
    private fun appRow(
        packageName: String,
        appLabel: String,
        subtitle: String?,
        favorite: Boolean,
        drawerLaunch: Boolean = false
    ): View {
        val pm = context.packageManager
        val row = row(card = true)
        row.isClickable = true
        row.isFocusable = true
        runCatching { pm.getApplicationIcon(packageName) }.getOrNull()?.let { icon ->
            row.addView(
                ImageView(context).apply {
                    setImageDrawable(icon)
                    background = pill(Color.argb(26, 255, 255, 255), radiusDp = 12)
                    setPadding(dp(6), dp(6), dp(6), dp(6))
                },
                LinearLayout.LayoutParams(dp(40), dp(40))
                    .apply { marginEnd = dp(12) }
            )
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        texts.addView(bodyText(appLabel).apply { textSize = 15f })
        if (subtitle != null) {
            texts.addView(label(subtitle).apply {
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            })
        }
        row.addView(
            texts,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(favoriteStar(packageName, appLabel, favorite))
        row.setOnClickListener {
            val launch = pm.getLaunchIntentForPackage(packageName)
            if (launch == null) {
                // Tiroir : échec dit franchement, panneau gardé ouvert.
                if (drawerLaunch) {
                    toast(context.getString(R.string.gesture_app_not_found))
                    return@setOnClickListener
                }
                close()
                return@setOnClickListener
            }
            if (drawerLaunch) {
                com.agupta07505.smartisland.util.HapticPatterns.play(
                    context,
                    com.agupta07505.smartisland.model.HapticEvent.AppDrawerLaunch
                )
            }
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
                .onFailure {
                    if (drawerLaunch) {
                        toast(context.getString(R.string.gesture_app_not_found))
                    }
                }
            close()
        }
        return row
    }

    /**
     * Applications récentes et favorites (BUG-041). Les favorites
     * sont en tête, indépendantes du suivi des récentes (elles
     * restent visibles suivi éteint) ; étoile pour ajouter/retirer.
     * Méthode des récentes inchangée et expliquée (BUG-017/036).
     */
    private fun buildRecents(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        val pm = context.packageManager
        fun labelOf(packageName: String): String? = runCatching {
            pm.getApplicationLabel(
                pm.getApplicationInfo(packageName, 0)
            ).toString()
        }.getOrNull()

        val favorites = tools.favoriteApps.mapNotNull { pkg ->
            labelOf(pkg)?.let { pkg to it }
        }
        if (favorites.isNotEmpty()) {
            content.addView(sectionLabel(
                context.getString(R.string.tools_recents_favorites_section)
            ))
            favorites.forEach { (pkg, appLabel) ->
                content.addView(appRow(pkg, appLabel, null, favorite = true))
            }
        }

        if (!tools.recentsTrackingEnabled) {
            // État vide expliqué, activation possible sur place (tap =
            // opt-in explicite), pas seulement un renvoi aux réglages.
            content.addView(sectionLabel(
                context.getString(R.string.tools_recents_section)
            ))
            content.addView(label(context.getString(R.string.tools_recents_tracking_off)))
            content.addView(smallButton(R.string.tools_recents_enable, primary = true) {
                ToolsStore.save(
                    context,
                    ToolsStore.load(context).copy(recentsTrackingEnabled = true)
                )
                RecentAppsStore.onTrackingChanged(context, enabled = true)
                refresh()
            })
            if (favorites.isEmpty()) {
                content.addView(label(
                    context.getString(R.string.tools_favorites_desc)
                ))
            }
            return
        }
        content.addView(sectionLabel(
            context.getString(R.string.tools_recents_section)
        ))
        // BUG-036 : la date du jour, en toutes lettres, en tête de la
        // section récentes — avant, seules des heures dd/MM discrètes
        // existaient, et rien du tout pour les entrées anciennes.
        val todayFormat = SimpleDateFormat("EEEE d MMMM yyyy", Locale.getDefault())
        content.addView(label(context.getString(
            R.string.tools_recents_today, todayFormat.format(Date())
        )).apply { textSize = 13f })
        val since = RecentAppsStore.trackingSinceMs(context)
        if (since > 0L) {
            val format = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            content.addView(label(context.getString(
                R.string.tools_recents_since, format.format(Date(since))
            )).apply { textSize = 12f })
        }
        // Lignes réellement affichables d'abord : une entrée périmée
        // (application désinstallée) ne doit pas masquer l'état vide.
        val entries = RecentAppsStore.entries(context).mapNotNull { entry ->
            labelOf(entry.packageName)?.let { entry to it }
        }
        if (entries.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_recents_empty)))
        }
        val seenFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        fun seenLabel(lastSeenMs: Long): String {
            if (lastSeenMs <= 0L) {
                return context.getString(R.string.tools_recents_seen_unknown)
            }
            val now = Calendar.getInstance()
            val seen = Calendar.getInstance().apply { timeInMillis = lastSeenMs }
            val sameDay = now.get(Calendar.YEAR) == seen.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == seen.get(Calendar.DAY_OF_YEAR)
            val yesterday = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val wasYesterday = yesterday.get(Calendar.YEAR) == seen.get(Calendar.YEAR) &&
                yesterday.get(Calendar.DAY_OF_YEAR) == seen.get(Calendar.DAY_OF_YEAR)
            return when {
                sameDay -> context.getString(
                    R.string.tools_recents_seen_today,
                    timeFormat.format(Date(lastSeenMs))
                )
                wasYesterday -> context.getString(
                    R.string.tools_recents_seen_yesterday,
                    timeFormat.format(Date(lastSeenMs))
                )
                else -> context.getString(
                    R.string.tools_recents_seen_at,
                    seenFormat.format(Date(lastSeenMs))
                )
            }
        }
        entries.forEach { (entry, appLabel) ->
            content.addView(
                appRow(
                    entry.packageName,
                    appLabel,
                    seenLabel(entry.lastSeenMs),
                    favorite = tools.isFavoriteApp(entry.packageName)
                )
            )
        }
        content.addView(label(context.getString(R.string.tools_recents_hint)))
        content.addView(label(
            context.getString(R.string.tools_recents_favorite_hint)
        ))
        if (entries.isNotEmpty()) {
            content.addView(smallButton(R.string.tools_recents_clear) {
                RecentAppsStore.clear(context)
                refresh()
            })
        }
    }

    /** Normalisation de recherche : minuscules, accents retirés. */
    private fun drawerNormalize(text: String): String =
        java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(java.util.Locale.FRENCH)

    /**
     * Tiroir d'applications (idée 50) : même panneau borné et arrondi
     * que les autres (fermeture croix, toucher extérieur, retour,
     * automatique, urgence Haut-Bas-Haut-Bas), jamais plein écran.
     * Recherche insensible aux accents, favoris et récentes en tête
     * si activés/disponibles, puis toutes les applications lançables
     * par ordre alphabétique. Liste bornée à l'affichage pour rester
     * fluide ; la recherche retrouve le reste.
     */
    private fun buildAppDrawer(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        content.addView(label(
            context.getString(R.string.app_drawer_desc)
        ).apply { textSize = 12.5f })
        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val searchInput = editText(R.string.app_drawer_search_hint).apply {
            filters = arrayOf(InputFilter.LengthFilter(80))
            maxLines = 1
            setText(drawerQuery)
            setSelection(text.length)
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) = Unit

            override fun afterTextChanged(s: Editable?) {
                drawerQuery = s?.toString().orEmpty()
                renderDrawerList(listContainer, tools)
            }
        })
        content.addView(searchInput)
        content.addView(listContainer)
        renderDrawerList(listContainer, tools)
        if (drawerApps == null && !drawerLoading) {
            drawerLoading = true
            Thread {
                val apps = runCatching {
                    com.agupta07505.smartisland.data.AppShortcutProvider
                        .installedApps(context)
                }.getOrDefault(emptyList())
                handler.post {
                    drawerLoading = false
                    if (isShowing(PanelKind.AppDrawer)) {
                        drawerApps = apps
                        renderDrawerList(listContainer, ToolsStore.load(context))
                    }
                }
            }.start()
        }
    }

    private fun renderDrawerList(
        container: LinearLayout,
        tools: ToolsSettings
    ) {
        container.removeAllViews()
        val apps = drawerApps
        if (apps == null) {
            container.addView(label(
                context.getString(R.string.app_drawer_loading)
            ))
            return
        }
        if (apps.isEmpty()) {
            container.addView(label(
                context.getString(R.string.app_drawer_empty)
            ))
            return
        }
        val query = drawerNormalize(drawerQuery.trim())
        val byPackage = apps.associateBy { it.packageName }
        fun matches(app: com.agupta07505.smartisland.data.LaunchableApp): Boolean =
            query.isBlank() ||
                drawerNormalize(app.label).contains(query) ||
                drawerNormalize(app.packageName).contains(query)
        var shown = 0
        val maxShown = 120
        fun addRow(app: com.agupta07505.smartisland.data.LaunchableApp) {
            if (shown >= maxShown) return
            shown += 1
            container.addView(
                appRow(
                    app.packageName, app.label, null,
                    favorite = tools.isFavoriteApp(app.packageName),
                    drawerLaunch = true
                )
            )
        }
        if (query.isBlank() && tools.appDrawerShowFavorites) {
            val favorites = tools.favoriteApps.mapNotNull { byPackage[it] }
            if (favorites.isNotEmpty()) {
                container.addView(sectionLabel(
                    context.getString(R.string.tools_recents_favorites_section)
                ))
                favorites.forEach { addRow(it) }
            }
        }
        if (query.isBlank() && tools.appDrawerShowRecents &&
            tools.recentsTrackingEnabled
        ) {
            val recents = RecentAppsStore.entries(context)
                .mapNotNull { byPackage[it.packageName] }
                .distinctBy { it.packageName }
                .take(8)
            if (recents.isNotEmpty()) {
                container.addView(sectionLabel(
                    context.getString(R.string.tools_recents_section)
                ))
                recents.forEach { addRow(it) }
            }
        }
        val filtered = apps.filter { matches(it) }
        if (filtered.isEmpty()) {
            container.addView(label(
                context.getString(R.string.app_drawer_no_result, drawerQuery.trim())
            ))
            return
        }
        container.addView(sectionLabel(
            context.getString(R.string.app_drawer_all_section, filtered.size)
        ))
        var lastLetter: String? = null
        for (app in filtered) {
            if (shown >= maxShown) break
            if (query.isBlank()) {
                val letter = drawerNormalize(app.label)
                    .firstOrNull { it.isLetterOrDigit() }
                    ?.uppercaseChar()?.toString() ?: "#"
                if (letter != lastLetter) {
                    lastLetter = letter
                    container.addView(sectionLabel(letter))
                }
            }
            addRow(app)
        }
        if (filtered.size > maxShown || shown >= maxShown) {
            container.addView(label(
                context.getString(R.string.app_drawer_more)
            ))
        }
        container.addView(label(
            context.getString(R.string.app_drawer_close_hint)
        ).apply { textSize = 12f })
    }

    /**
     * Historique des notifications (BUG-037) : réutilise
     * l'historique local existant (opt-in d'enregistrement séparé,
     * durée de conservation existante), lu à l'ouverture et à la
     * recherche seulement, hors fil principal, borné. Effacement
     * seulement explicite, avec confirmation, une entrée ou tout.
     * Aucune donnée exportée, rien ne survit en mémoire à la
     * fermeture du panneau.
     */
    private fun buildHistory(content: LinearLayout) {
        content.addView(label(
            context.getString(R.string.tools_history_privacy)
        ).apply { textSize = 12.5f })

        val searchInput = editText(R.string.tools_history_search_hint).apply {
            filters = arrayOf(InputFilter.LengthFilter(80))
            maxLines = 1
            setText(historyQuery)
            setSelection(text.length)
        }
        val searchRow = row()
        searchRow.addView(
            searchInput,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { marginEnd = dp(2) }
        )
        searchRow.addView(smallButton(R.string.tools_history_search, primary = true) {
            historyQuery = searchInput.text.toString().trim()
            historyEntries = null
            historyPendingDeleteId = null
            historyClearPending = false
            refresh()
        })
        content.addView(searchRow)
        if (historyQuery.isNotBlank()) {
            content.addView(smallButton(R.string.tools_history_all) {
                historyQuery = ""
                historyEntries = null
                historyPendingDeleteId = null
                historyClearPending = false
                refresh()
            })
        }

        val entries = historyEntries
        if (entries == null) {
            content.addView(label(
                context.getString(R.string.tools_history_loading)
            ))
            loadHistoryAsync()
            return
        }
        if (entries.isEmpty()) {
            content.addView(label(context.getString(
                if (historyQuery.isBlank()) R.string.tools_history_panel_empty
                else R.string.tools_history_no_result
            )))
            return
        }

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRENCH)
        entries.take(MAX_HISTORY_SHOWN).forEach { entry ->
            val row = row(card = true)
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            texts.addView(label(
                entry.appName.ifBlank { entry.packageName } + " · " +
                    dateFormat.format(Date(entry.postTimeMillis))
            ).apply {
                textSize = 12f
                setPadding(0, 0, 0, dp(2))
            })
            if (entry.title.isNotBlank()) {
                texts.addView(bodyText(entry.title).apply {
                    textSize = 14.5f
                    maxLines = 2
                    typeface = Typeface.create(
                        "sans-serif-medium", Typeface.NORMAL
                    )
                })
            }
            if (entry.text.isNotBlank()) {
                texts.addView(bodyText(entry.text).apply {
                    textSize = 13.5f
                    maxLines = 3
                    setTextColor(Color.argb(205, 255, 255, 255))
                })
            }
            row.addView(
                texts,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            )
            row.addView(glyphButton("✕", R.string.tools_history_delete_entry) {
                historyPendingDeleteId = entry.id
                historyClearPending = false
                refresh()
            })
            content.addView(row)
            if (historyPendingDeleteId == entry.id) {
                val confirmRow = row()
                confirmRow.addView(
                    bodyText(context.getString(
                        R.string.tools_history_delete_confirm
                    )),
                    LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                    )
                )
                confirmRow.addView(
                    smallButton(R.string.tools_history_confirm_yes, primary = true) {
                        historyPendingDeleteId = null
                        deleteHistoryAsync(entry.id)
                    }
                )
                confirmRow.addView(smallButton(R.string.tools_history_cancel) {
                    historyPendingDeleteId = null
                    refresh()
                })
                content.addView(confirmRow)
            }
        }
        if (entries.size > MAX_HISTORY_SHOWN) {
            content.addView(label(context.getString(
                R.string.tools_history_more, MAX_HISTORY_SHOWN
            )))
        }
        if (historyClearPending) {
            content.addView(bodyText(
                context.getString(R.string.tools_history_clear_confirm)
            ))
            val confirmRow = row()
            confirmRow.addView(
                smallButton(R.string.tools_history_confirm_yes, primary = true) {
                    historyClearPending = false
                    clearHistoryAsync()
                }
            )
            confirmRow.addView(smallButton(R.string.tools_history_cancel) {
                historyClearPending = false
                refresh()
            })
            content.addView(confirmRow)
        } else {
            content.addView(smallButton(R.string.tools_history_clear_all) {
                historyClearPending = true
                historyPendingDeleteId = null
                refresh()
            })
        }
    }

    /** Lecture bornée hors fil principal, résultat posté au panneau. */
    private fun loadHistoryAsync() {
        if (historyLoading) return
        historyLoading = true
        val query = historyQuery
        Thread {
            val entries = runCatching {
                val db = NotificationHistoryDbHelper(context.applicationContext)
                try {
                    if (query.isBlank()) {
                        db.getAllEntries(MAX_HISTORY_SHOWN + 1)
                    } else {
                        db.searchEntries(query, MAX_HISTORY_SHOWN + 1)
                    }
                } finally {
                    db.close()
                }
            }.getOrDefault(emptyList())
            handler.post {
                historyLoading = false
                // Recherche remplacée ou panneau fermé entre-temps :
                // ne rien garder en mémoire, ne pas rouvrir.
                if (query == historyQuery && isShowing(PanelKind.History)) {
                    historyEntries = entries
                    refresh()
                }
            }
        }.start()
    }

    private fun deleteHistoryAsync(id: Long) {
        Thread {
            runCatching {
                val db = NotificationHistoryDbHelper(context.applicationContext)
                try {
                    db.deleteById(id)
                } finally {
                    db.close()
                }
            }
            handler.post {
                historyEntries = null
                if (isShowing(PanelKind.History)) refresh()
            }
        }.start()
    }

    private fun clearHistoryAsync() {
        Thread {
            runCatching {
                val db = NotificationHistoryDbHelper(context.applicationContext)
                try {
                    db.deleteAll()
                } finally {
                    db.close()
                }
            }
            handler.post {
                historyEntries = null
                if (isShowing(PanelKind.History)) refresh()
            }
        }.start()
    }

    private fun buildBreezy(content: LinearLayout) {
        if (!BreezyStore.installed(context)) {
            content.addView(label(context.getString(R.string.tools_breezy_absent)))
            return
        }
        val weather = BreezyStore.load(context)
        if (weather == null) {
            content.addView(label(context.getString(R.string.tools_breezy_waiting)))
        } else {
            val temp = weather.tempCelsius?.let { "$it °C" } ?: "—"
            content.addView(TextView(context).apply {
                text = temp
                setTextColor(Color.WHITE)
                textSize = 36f
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
                setPadding(dp(2), dp(2), 0, 0)
            })
            val place = listOf(weather.location, weather.condition)
                .filter { it.isNotBlank() }.joinToString(" · ")
            if (place.isNotBlank()) {
                content.addView(bodyText(place).apply {
                    textSize = 15f
                    setPadding(dp(2), dp(2), 0, dp(2))
                })
            }
            val range = listOfNotNull(
                weather.minCelsius?.let { "min $it °C" },
                weather.maxCelsius?.let { "max $it °C" },
                weather.humidity?.let { "$it %" }
            ).joinToString(" · ")
            if (range.isNotBlank()) content.addView(label(range))
            if (weather.updatedAtMs > 0L) {
                val format = SimpleDateFormat("HH:mm", Locale.getDefault())
                content.addView(label(context.getString(
                    R.string.tools_breezy_updated, format.format(Date(weather.updatedAtMs))
                )).apply { textSize = 12f })
            }
        }
        content.addView(smallButton(R.string.tools_open_app, primary = true) {
            val launch = context.packageManager
                .getLaunchIntentForPackage(BreezyStore.PACKAGE)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }
            }
            close()
        })
    }

    /**
     * BUG-044 + écriture opt-in (phase 1) : panneau Tasks.org —
     * cases colorées par priorité, sous-tâches dépliables avec
     * compteur, badge liste, descriptions, bouton +.
     * Par défaut, comportement historique inchangé : lecture seule,
     * toucher une tâche, sa case ou + ouvre Tasks.org.
     * Écriture seulement si panneau activé + écriture choisie dans
     * les réglages + permission accordée + API v0 présente
     * ([TasksOrgWriter.state]) : case = cocher/décocher (avec
     * confirmation si cascade sous-tâches ou tâche récurrente,
     * annulation proposée quand elle est sûre), ligne = éditeur
     * (titre, description, échéance, liste ; confirmation avant
     * enregistrement), + = nouvelle tâche. Aucune suppression,
     * une seule tâche à la fois, écriture hors fil principal,
     * erreurs dites franchement, brouillon conservé en mémoire
     * si le panneau se ferme. Aucun polling.
     */
    private fun buildTasksOrg(content: LinearLayout) {
        // Brouillon en cours d'abord : ne jamais perdre une saisie,
        // même si une permission a été retirée entre-temps (l'erreur
        // sera dite à l'enregistrement, le texte reste visible).
        tasksOrgDraft?.let { draft ->
            buildTasksOrgEditor(content, draft)
            return
        }
        tasksOrgDetail?.let { detail ->
            buildTasksOrgDetail(content, detail)
            return
        }
        if (!TasksOrgReader.installed(context)) {
            content.addView(label(context.getString(R.string.tools_tasksorg_absent)))
            buildRemindersSection(content, withInput = false)
            return
        }
        if (!TasksOrgReader.hasPermission(context)) {
            content.addView(label(context.getString(R.string.tools_tasksorg_permission)))
            content.addView(tasksOrgOpenButton(primary = true))
            buildRemindersSection(content, withInput = false)
            return
        }
        // Toutes les tâches, toutes listes, terminées comprises :
        // aucun filtre silencieux (BUG-016). Affichage plafonné,
        // reste annoncé, jamais coupé en silence.
        val result = TasksOrgReader.all(context)
        when {
            result.tasks.isEmpty() && !result.providerAvailable ->
                content.addView(label(context.getString(R.string.tools_tasksorg_unavailable)))
            result.tasks.isEmpty() && result.readError ->
                content.addView(label(context.getString(R.string.tools_tasksorg_error)))
            result.tasks.isEmpty() ->
                content.addView(label(context.getString(R.string.tools_tasksorg_empty)))
            else -> {
                content.addView(label(context.resources.getQuantityString(
                    R.plurals.tools_tasksorg_count,
                    result.totalCount, result.totalCount
                )).apply { textSize = 12f })
                content.addView(label(
                    context.getString(
                        when (TasksOrgWriter.state(context)) {
                            TasksOrgWriteState.Ready ->
                                R.string.tools_tasksorg_write_active
                            TasksOrgWriteState.NeedsPermission ->
                                R.string.tools_tasksorg_write_waiting
                            TasksOrgWriteState.ApiUnavailable ->
                                R.string.tools_tasksorg_write_unavailable
                            TasksOrgWriteState.Disabled ->
                                R.string.tools_tasksorg_readonly
                        }
                    )
                ).apply { textSize = 12f })
                tasksOrgBanner?.let { banner ->
                    val bannerRow = row(card = true)
                    bannerRow.addView(
                        bodyText(banner.message),
                        LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        )
                    )
                    banner.undo?.let { undo ->
                        bannerRow.addView(
                            smallButton(R.string.tools_tasksorg_undo) {
                                runTasksOrgWrite(undo) { result ->
                                    if (result == TasksOrgWriteResult.Ok) {
                                        tasksOrgBanner = TasksOrgBanner(
                                            context.getString(
                                                R.string.tools_tasksorg_undone
                                            )
                                        )
                                    } else {
                                        tasksOrgBanner = TasksOrgBanner(
                                            tasksOrgWriteErrorText(result)
                                        )
                                    }
                                }
                            }
                        )
                    }
                    bannerRow.addView(
                        glyphButton("✕", R.string.tools_tasksorg_cancel) {
                            tasksOrgBanner = null
                            refresh()
                        }
                    )
                    content.addView(bannerRow)
                }
                tasksOrgPendingToggle?.let { pending ->
                    val confirmRow = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                    }
                    confirmRow.addView(bodyText(
                        context.getString(
                            R.string.tools_tasksorg_confirm_title
                        )
                    ))
                    if (pending.childCount > 0) {
                        confirmRow.addView(label(context.getString(
                            if (pending.completed) {
                                R.string.tools_tasksorg_confirm_cascade
                            } else {
                                R.string.tools_tasksorg_confirm_uncascade
                            }
                        )))
                    }
                    if (pending.completed && pending.task.recurring) {
                        confirmRow.addView(label(context.getString(
                            R.string.tools_tasksorg_confirm_recurring
                        )))
                    }
                    val buttons = row()
                    buttons.addView(smallButton(
                        if (pending.completed) {
                            R.string.tools_tasksorg_confirm_check
                        } else {
                            R.string.tools_tasksorg_confirm_uncheck
                        },
                        primary = true
                    ) {
                        tasksOrgPendingToggle = null
                        executeTasksOrgToggle(
                            pending.task, pending.completed,
                            pending.childCount
                        )
                    })
                    buttons.addView(
                        smallButton(R.string.tools_tasksorg_cancel) {
                            tasksOrgPendingToggle = null
                            refresh()
                        }
                    )
                    confirmRow.addView(buttons)
                    content.addView(confirmRow)
                }
                // Arbre des sous-tâches : parent absent du résultat
                // (plafond, autre liste) = tâche affichée à la racine,
                // jamais perdue. Cycle éventuel du fournisseur :
                // chaque tâche rendue une seule fois (visited).
                content.addView(CheckBox(context).apply {
                    text = context.getString(
                        R.string.tools_tasksorg_hide_closed
                    )
                    setTextColor(Color.argb(220, 255, 255, 255))
                    isChecked = tasksOrgHideClosed
                    buttonTintList = ColorStateList.valueOf(ACCENT)
                    setOnCheckedChangeListener { _, checked ->
                        tasksOrgHideClosed = checked
                        refresh()
                    }
                })
                val visibleTasks = if (tasksOrgHideClosed) {
                    result.tasks.filter { !it.closed }
                } else result.tasks
                val byId = visibleTasks.mapNotNull { task ->
                    task.id?.let { it to task }
                }.toMap()
                val children = HashMap<Long, MutableList<TasksOrgTask>>()
                val roots = mutableListOf<TasksOrgTask>()
                visibleTasks.forEach { task ->
                    val parent = task.parentId?.takeIf {
                        it != task.id && byId.containsKey(it)
                    }
                    if (parent == null) roots += task
                    else children.getOrPut(parent) { mutableListOf() } += task
                }
                val visited = HashSet<Long>()
                var rendered = 0
                fun render(task: TasksOrgTask, depth: Int, parent: LinearLayout) {
                    val key = task.id
                    if (key != null && !visited.add(key)) return
                    if (rendered >= MAX_TASKS_SHOWN) return
                    rendered += 1
                    val kids = key?.let { children[it] }.orEmpty()
                    parent.addView(tasksOrgRow(task, depth, kids.size))
                    if (kids.isNotEmpty() && key != null) {
                        val box = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            visibility = if (tasksOrgExpanded[key] ?: true) {
                                View.VISIBLE
                            } else View.GONE
                        }
                        kids.forEach { render(it, depth + 1, box) }
                        parent.addView(box)
                        // Le compteur de la ligne pilote ce conteneur.
                        val row = parent.getChildAt(parent.childCount - 2)
                        row.findViewWithTag<View>(TASKSORG_TOGGLE_TAG)
                            ?.setOnClickListener { toggle ->
                                val expanded = !(tasksOrgExpanded[key] ?: true)
                                tasksOrgExpanded[key] = expanded
                                toggle.contentDescription = context.getString(
                                    if (expanded) R.string.tools_tasksorg_collapse
                                    else R.string.tools_tasksorg_expand,
                                    task.title
                                )
                                (toggle as? LinearLayout)
                                    ?.getChildAt(0)?.let { icon ->
                                        (icon as? ImageView)?.setImageResource(
                                            if (expanded) R.drawable.ic_chevron_up
                                            else R.drawable.ic_chevron_down
                                        )
                                    }
                                if (SystemAnimScale.animationsOff()) {
                                    box.visibility =
                                        if (expanded) View.VISIBLE else View.GONE
                                } else if (expanded) {
                                    box.alpha = 0f
                                    box.translationY = -dp(6).toFloat()
                                    box.visibility = View.VISIBLE
                                    box.animate().alpha(1f).translationY(0f)
                                        .setDuration(180L)
                                        .setInterpolator(DecelerateInterpolator(1.4f))
                                        .start()
                                } else {
                                    box.animate().alpha(0f)
                                        .translationY(-dp(6).toFloat())
                                        .setDuration(140L)
                                        .setInterpolator(AccelerateInterpolator(1.3f))
                                        .withEndAction {
                                            box.visibility = View.GONE
                                            box.alpha = 1f
                                            box.translationY = 0f
                                        }
                                        .start()
                                }
                            }
                    }
                }
                roots.forEach { render(it, 0, content) }
                // Tâches prisonnières d'un cycle de parents : rendues
                // à la racine plutôt que perdues.
                visibleTasks.forEach { task ->
                    if (task.id != null && task.id !in visited) {
                        render(task, 0, content)
                    }
                }
                val remaining = visibleTasks.size - rendered
                if (remaining > 0) {
                    content.addView(label(context.resources.getQuantityString(
                        R.plurals.tools_tasksorg_more, remaining, remaining
                    )))
                }
            }
        }
        // Ajout + : éditeur Ocelys si écriture active, sinon
        // ouverture de Tasks.org (comportement historique).
        val actions = row()
        actions.addView(tasksOrgAddButton())
        actions.addView(tasksOrgOpenButton(primary = false))
        content.addView(actions)
        buildRemindersSection(content, withInput = false)
    }


    /** BUG-053 : détails complets d'une tâche, dans le panneau. */
    private fun buildTasksOrgDetail(
        content: LinearLayout,
        snapshot: TasksOrgTask
    ) {
        // Relit le fournisseur : détails frais et sous-tâches.
        val all = if (TasksOrgReader.hasPermission(context)) {
            TasksOrgReader.all(context).tasks
        } else emptyList()
        val task = all.firstOrNull { it.id != null && it.id == snapshot.id }
            ?: snapshot
        val children = all.filter {
            it.parentId != null && it.parentId == task.id && it.id != task.id
        }
        val writable = TasksOrgWriter.canWrite(context)
        val editable = writable && !task.readOnly && !task.cancelled
        val backRow = row()
        backRow.addView(smallButton(R.string.tools_tasksorg_back) {
            tasksOrgDetail = null
            refresh()
        })
        content.addView(backRow)
        content.addView(bodyText(
            task.title.ifBlank {
                context.getString(R.string.tools_tasksorg_untitled)
            }
        ).apply {
            textSize = 18f
            if (task.closed) {
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            }
        })
        fun line(res: Int, value: String) {
            content.addView(label(
                context.getString(res, value)
            ).apply { textSize = 13.5f })
        }
        line(
            R.string.tools_tasksorg_detail_status,
            context.getString(
                when {
                    task.cancelled -> R.string.tools_tasksorg_cancelled
                    task.completed -> R.string.tools_tasksorg_completed
                    else -> R.string.tools_tasksorg_detail_open
                }
            )
        )
        task.listName?.let {
            line(R.string.tools_tasksorg_detail_list, it)
        }
        task.priority?.let { priority ->
            line(
                R.string.tools_tasksorg_detail_priority,
                context.getString(
                    when (priority) {
                        "high" -> R.string.tools_tasksorg_priority_high
                        "medium" -> R.string.tools_tasksorg_priority_medium
                        else -> R.string.tools_tasksorg_priority_low
                    }
                )
            )
        }
        task.dueMs?.let { due ->
            val format = SimpleDateFormat(
                if (task.dueAllDay) "EEEE dd/MM/yyyy" else "dd/MM/yyyy HH:mm",
                Locale.getDefault()
            )
            line(R.string.tools_tasksorg_detail_due, format.format(Date(due)))
        }
        task.startMs?.let { start ->
            if (start > System.currentTimeMillis() && !task.closed) {
                val format = SimpleDateFormat(
                    "dd/MM/yyyy", Locale.getDefault()
                )
                line(
                    R.string.tools_tasksorg_detail_start,
                    format.format(Date(start))
                )
            }
        }
        if (task.recurring) {
            content.addView(label(
                context.getString(R.string.tools_tasksorg_detail_recurring)
            ))
        }
        if (task.readOnly) {
            content.addView(label(
                context.getString(R.string.tools_tasksorg_readonly_task)
            ))
        }
        content.addView(label(
            context.getString(R.string.tools_tasksorg_detail_notes)
        ).apply { textSize = 13f })
        content.addView(bodyText(
            task.description.ifBlank {
                context.getString(R.string.tools_tasksorg_detail_no_notes)
            }
        ))
        if (children.isNotEmpty()) {
            content.addView(label(context.resources.getQuantityString(
                R.plurals.tools_tasksorg_detail_children,
                children.size, children.size
            )))
            children.take(30).forEach { child ->
                val childRow = row(card = true)
                childRow.isClickable = true
                childRow.setOnClickListener {
                    tasksOrgDetail = child
                    refresh()
                }
                childRow.addView(bodyText(
                    (if (child.completed) "✓ " else "○ ") +
                        child.title.ifBlank {
                            context.getString(
                                R.string.tools_tasksorg_untitled
                            )
                        }
                ).apply {
                    if (child.closed) {
                        paintFlags =
                            paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                    }
                })
                content.addView(childRow)
            }
        }
        if (!writable) {
            content.addView(label(context.getString(
                when (TasksOrgWriter.state(context)) {
                    TasksOrgWriteState.NeedsPermission ->
                        R.string.tools_tasksorg_write_waiting
                    TasksOrgWriteState.ApiUnavailable ->
                        R.string.tools_tasksorg_write_unavailable
                    else -> R.string.tools_tasksorg_readonly
                }
            )).apply { textSize = 12.5f })
        }
        val actions = row()
        if (editable) {
            actions.addView(smallButton(
                R.string.tools_tasksorg_edit, primary = true
            ) {
                tasksOrgBanner = null
                tasksOrgDraft = TasksOrgDraft(
                    original = task,
                    title = task.title,
                    notes = task.description,
                    dueText = task.dueMs?.let {
                        SimpleDateFormat(
                            "dd/MM/yyyy", Locale.getDefault()
                        ).format(Date(it))
                    }.orEmpty(),
                    dueAllDay = task.dueAllDay,
                    listId = task.listId,
                    listName = task.listName
                )
                refresh()
            })
            actions.addView(smallButton(
                if (task.completed) {
                    R.string.tools_tasksorg_confirm_uncheck
                } else {
                    R.string.tools_tasksorg_confirm_check
                }
            ) {
                tasksOrgDetail = null
                requestTasksOrgToggle(task, !task.completed, children.size)
            })
        }
        actions.addView(tasksOrgOpenButton(primary = !editable))
        content.addView(actions)
        buildRemindersSection(content, withInput = false)
    }

    /** Ouvre Tasks.org et ferme le panneau. */
    private fun openTasksOrg() {
        val launch = context.packageManager
            .getLaunchIntentForPackage(TasksOrgReader.PACKAGE)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        }
        close()
    }

    private fun tasksOrgOpenButton(primary: Boolean): Button =
        smallButton(R.string.tools_open_app, primary = primary) { openTasksOrg() }

    /** Bouton + d'ajout, pilule primaire avec icône vectorielle. */
    private fun tasksOrgAddButton(): Button {
        val writable = TasksOrgWriter.canWrite(context)
        return smallButton(
            if (writable) R.string.tools_tasksorg_add_here
            else R.string.tools_tasksorg_add,
            primary = true
        ) {
            if (writable) {
                tasksOrgBanner = null
                tasksOrgDraft = TasksOrgDraft(
                    original = null, title = "", notes = "", dueText = "",
                    dueAllDay = true, listId = null, listName = null
                )
                refresh()
            } else {
                openTasksOrg()
            }
        }
            .apply {
                setCompoundDrawablesWithIntrinsicBounds(
                    R.drawable.ic_task_plus, 0, 0, 0
                )
                compoundDrawablePadding = dp(6)
                compoundDrawableTintList =
                    ColorStateList.valueOf(Color.rgb(6, 24, 30))
            }
    }

    /** Couleur de case par priorité, comme Tasks.org (capture Miai). */
    private fun tasksOrgPriorityColor(task: TasksOrgTask): Int = when {
        task.closed -> Color.argb(120, 255, 255, 255)
        task.priority == "high" -> Color.rgb(248, 113, 113)
        task.priority == "medium" -> Color.rgb(250, 204, 21)
        task.priority == "low" -> Color.rgb(96, 165, 250)
        else -> Color.argb(170, 255, 255, 255)
    }

    /**
     * Une ligne de tâche : case (cochée = terminée, couleur de
     * priorité), titre, description, détails (échéance, masquée,
     * terminée/annulée), badges compteur de sous-tâches et liste.
     * Lecture seule : toucher ouvre Tasks.org. Écriture active :
     * case = cocher/décocher, ligne = modifier dans Ocelys.
     */
    private fun tasksOrgRow(
        task: TasksOrgTask,
        depth: Int,
        childCount: Int
    ): View {
        val dateTime = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        val dateOnly = SimpleDateFormat("dd/MM", Locale.getDefault())
        val now = System.currentTimeMillis()
        val details = mutableListOf<String>()
        task.dueMs?.let { due ->
            details += context.getString(
                R.string.tools_tasksorg_due,
                if (task.dueAllDay) dateOnly.format(Date(due))
                else dateTime.format(Date(due))
            )
        }
        val startMs = task.startMs
        if (startMs != null && startMs > now && !task.closed) {
            details += context.getString(
                R.string.tools_tasksorg_hidden, dateOnly.format(Date(startMs))
            )
        }
        if (task.completed) {
            details += context.getString(R.string.tools_tasksorg_completed)
        }
        if (task.cancelled) {
            details += context.getString(R.string.tools_tasksorg_cancelled)
        }
        val writable = TasksOrgWriter.canWrite(context)
        val editable = writable && !task.readOnly && !task.cancelled
        val displayTitle = task.title.ifBlank {
            context.getString(R.string.tools_tasksorg_untitled)
        }
        val row = row(card = true).apply {
            gravity = Gravity.TOP
            // Indentation des sous-tâches, plafonnée en profondeur.
            (layoutParams as LinearLayout.LayoutParams).marginStart =
                dp(min(depth, 4) * 22)
            contentDescription = context.getString(
                R.string.tools_tasksorg_detail_task, displayTitle
            )
            isClickable = true
            setOnClickListener {
                // BUG-053 : détails dans le panneau, toujours.
                // Modifier/cocher se font depuis les détails si
                // l'écriture opt-in est active ; sinon les détails
                // restent lisibles et Tasks.org reste accessible.
                tasksOrgDetail = task
                refresh()
            }
        }
        // Case à cocher dessinée : carré arrondi bordé de la couleur
        // de priorité, coche vectorielle si terminée.
        val priorityColor = tasksOrgPriorityColor(task)
        val checkbox = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(7).toFloat()
                setColor(
                    if (task.completed) priorityColor
                    else Color.argb(18, 255, 255, 255)
                )
                setStroke(dp(2), priorityColor)
            }
            if (editable) {
                isClickable = true
                isFocusable = true
                contentDescription = context.getString(
                    R.string.tools_tasksorg_toggle_task, displayTitle
                )
                setOnClickListener {
                    requestTasksOrgToggle(task, !task.completed, childCount)
                }
            }
            if (task.completed) {
                addView(
                    ImageView(context).apply {
                        setImageResource(R.drawable.ic_task_check)
                        imageTintList =
                            ColorStateList.valueOf(Color.rgb(10, 14, 18))
                        setPadding(dp(3), dp(3), dp(3), dp(3))
                    },
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
        row.addView(
            checkbox,
            LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                topMargin = dp(1)
                marginEnd = dp(12)
            }
        )
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        texts.addView(bodyText(
            task.title.ifBlank {
                context.getString(R.string.tools_tasksorg_untitled)
            }
        ).apply {
            if (task.closed) {
                // Terminée/annulée : distinguée, pas masquée.
                paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                setTextColor(Color.argb(160, 255, 255, 255))
            }
        })
        if (task.description.isNotBlank()) {
            texts.addView(label(task.description).apply {
                textSize = 13f
                maxLines = 3
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            })
        }
        if (details.isNotEmpty()) {
            texts.addView(label(details.joinToString(" · ")).apply {
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            })
        }
        if (childCount > 0 || task.listName != null) {
            val badges = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(7), 0, 0)
            }
            if (childCount > 0 && task.id != null) {
                val expanded = tasksOrgExpanded[task.id] ?: true
                val chip = LinearLayout(context).apply {
                    tag = TASKSORG_TOGGLE_TAG
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(4), dp(10), dp(4))
                    background = ripplePill(Color.argb(44, 255, 255, 255), radiusDp = 10)
                    isClickable = true
                    isFocusable = true
                    contentDescription = context.getString(
                        if (expanded) R.string.tools_tasksorg_collapse
                        else R.string.tools_tasksorg_expand,
                        task.title
                    )
                    addView(
                        ImageView(context).apply {
                            setImageResource(
                                if (expanded) R.drawable.ic_chevron_up
                                else R.drawable.ic_chevron_down
                            )
                            imageTintList = ColorStateList.valueOf(
                                Color.argb(220, 255, 255, 255)
                            )
                        },
                        LinearLayout.LayoutParams(dp(16), dp(16))
                    )
                    addView(TextView(context).apply {
                        text = childCount.toString()
                        setTextColor(Color.argb(230, 255, 255, 255))
                        textSize = 12.5f
                        setPadding(dp(3), 0, 0, 0)
                    })
                }
                badges.addView(chip)
            }
            task.listName?.let { listName ->
                val badge = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(8), dp(4), dp(10), dp(4))
                    // Badge liste chaud, écho de la capture Tasks.org.
                    background = pill(Color.argb(120, 146, 64, 14), radiusDp = 10)
                    addView(
                        ImageView(context).apply {
                            setImageResource(R.drawable.ic_integration_tasks)
                            imageTintList = ColorStateList.valueOf(
                                Color.rgb(254, 215, 170)
                            )
                        },
                        LinearLayout.LayoutParams(dp(15), dp(15))
                    )
                    addView(TextView(context).apply {
                        text = listName
                        setTextColor(Color.rgb(255, 237, 213))
                        textSize = 12.5f
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                        setPadding(dp(5), 0, 0, 0)
                    })
                }
                badges.addView(
                    badge,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = if (childCount > 0) dp(7) else 0 }
                )
            }
            texts.addView(badges)
        }
        row.addView(
            texts,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        return row
    }


    // ---------- Écriture Tasks.org opt-in (phase 1) ----------

    private fun tasksOrgWriteErrorText(result: TasksOrgWriteResult): String =
        context.getString(
            when (result) {
                TasksOrgWriteResult.Gone -> R.string.tools_tasksorg_write_gone
                TasksOrgWriteResult.ReadOnly ->
                    R.string.tools_tasksorg_readonly_task
                TasksOrgWriteResult.NoChange -> R.string.tools_tasksorg_no_change
                else -> R.string.tools_tasksorg_write_error
            }
        )

    /**
     * Une écriture à la fois, hors fil principal (binder), jamais
     * de nouvel essai automatique. Le résultat est toujours dit,
     * panneau ouvert ou non (bannière à la réouverture).
     */
    private fun runTasksOrgWrite(
        write: () -> TasksOrgWriteResult,
        onDone: (TasksOrgWriteResult) -> Unit
    ) {
        if (tasksOrgBusy) return
        tasksOrgBusy = true
        Thread {
            val result = runCatching { write() }
                .getOrDefault(TasksOrgWriteResult.Error)
            handler.post {
                tasksOrgBusy = false
                onDone(result)
                if (currentKind == PanelKind.TasksOrg && panelView != null) {
                    refresh()
                }
            }
        }.start()
    }

    private fun requestTasksOrgToggle(
        task: TasksOrgTask,
        completed: Boolean,
        childCount: Int
    ) {
        if (tasksOrgBusy) return
        // Confirmation avant effet sensible : cascade sous-tâches
        // ou avancement d'une série récurrente.
        if (childCount > 0 || (completed && task.recurring)) {
            tasksOrgBanner = null
            tasksOrgPendingToggle =
                TasksOrgPendingToggle(task, completed, childCount)
            refresh()
            return
        }
        executeTasksOrgToggle(task, completed, childCount)
    }

    private fun executeTasksOrgToggle(
        task: TasksOrgTask,
        completed: Boolean,
        childCount: Int
    ) {
        runTasksOrgWrite(
            { TasksOrgWriter.setCompleted(context, task, completed) }
        ) { result ->
            tasksOrgBanner = if (result == TasksOrgWriteResult.Ok) {
                // Annulation seulement quand elle est sûre : pas de
                // série récurrente avancée, pas de cascade dont
                // l'état antérieur des sous-tâches serait perdu.
                val undo: (() -> TasksOrgWriteResult)? =
                    if (!task.recurring && childCount == 0) {
                        {
                            TasksOrgWriter.setCompleted(
                                context, task, !completed
                            )
                        }
                    } else null
                TasksOrgBanner(
                    context.getString(
                        if (completed) R.string.tools_tasksorg_checked
                        else R.string.tools_tasksorg_unchecked,
                        task.title.ifBlank {
                            context.getString(R.string.tools_tasksorg_untitled)
                        }
                    ),
                    undo
                )
            } else {
                TasksOrgBanner(tasksOrgWriteErrorText(result))
            }
        }
    }

    private fun watchDraft(input: EditText, update: (String) -> Unit) {
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) = Unit

            override fun afterTextChanged(s: Editable?) {
                update(s?.toString().orEmpty())
            }
        })
    }

    /** Échéance saisie JJ/MM/AAAA ; null = aucune, -1 = illisible. */
    private fun parseTasksOrgDue(draft: TasksOrgDraft): Long? {
        val text = draft.dueText.trim()
        if (text.isEmpty()) return null
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        format.isLenient = false
        val date = runCatching { format.parse(text) }.getOrNull()
            ?: return -1L
        // Reformatage strict : 31/02 ne devient pas 03/03 en silence.
        if (format.format(date) != text) return -1L
        val calendar = Calendar.getInstance().apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (draft.dueAllDay) return calendar.timeInMillis
        val original = draft.original
        val originalDueMs = original?.dueMs
        // Même jour qu'avant et heure existante : heure préservée.
        if (original != null && originalDueMs != null &&
            !original.dueAllDay
        ) {
            val before = Calendar.getInstance().apply {
                timeInMillis = originalDueMs
            }
            if (before.get(Calendar.YEAR) == calendar.get(Calendar.YEAR) &&
                before.get(Calendar.DAY_OF_YEAR) ==
                calendar.get(Calendar.DAY_OF_YEAR)
            ) {
                return originalDueMs
            }
        }
        calendar.set(Calendar.HOUR_OF_DAY, 9)
        return calendar.timeInMillis
    }

    private fun buildTasksOrgEditor(
        content: LinearLayout,
        draft: TasksOrgDraft
    ) {
        val original = draft.original
        content.addView(bodyText(context.getString(
            if (original == null) R.string.tools_tasksorg_new
            else R.string.tools_tasksorg_edit
        )))
        if (TasksOrgWriter.state(context) != TasksOrgWriteState.Ready) {
            content.addView(label(context.getString(
                when (TasksOrgWriter.state(context)) {
                    TasksOrgWriteState.NeedsPermission ->
                        R.string.tools_tasksorg_write_waiting
                    TasksOrgWriteState.ApiUnavailable ->
                        R.string.tools_tasksorg_write_unavailable
                    else -> R.string.tools_tasksorg_readonly
                }
            )))
        }
        val titleInput = editText(R.string.tools_tasksorg_title_hint).apply {
            setText(draft.title)
            setSelection(text.length)
            isEnabled = !draft.confirmPending && !tasksOrgBusy
        }
        watchDraft(titleInput) { draft.title = it }
        content.addView(titleInput)
        val notesInput = editText(R.string.tools_tasksorg_notes_hint).apply {
            setText(draft.notes)
            minLines = 2
            maxLines = 5
            isEnabled = !draft.confirmPending && !tasksOrgBusy
        }
        watchDraft(notesInput) { draft.notes = it }
        content.addView(notesInput)
        val dueInput = editText(R.string.tools_tasksorg_due_hint).apply {
            setText(draft.dueText)
            inputType = android.text.InputType.TYPE_CLASS_DATETIME or
                android.text.InputType.TYPE_DATETIME_VARIATION_DATE
            isEnabled = !draft.confirmPending && !tasksOrgBusy
        }
        watchDraft(dueInput) { draft.dueText = it }
        content.addView(dueInput)
        content.addView(CheckBox(context).apply {
            text = context.getString(R.string.tools_tasksorg_due_all_day)
            setTextColor(Color.argb(220, 255, 255, 255))
            isChecked = draft.dueAllDay
            isEnabled = !draft.confirmPending && !tasksOrgBusy
            buttonTintList = ColorStateList.valueOf(ACCENT)
            setOnCheckedChangeListener { _, checked ->
                draft.dueAllDay = checked
            }
        })
        // Choix de liste : toucher fait défiler les listes
        // inscriptibles (bornées) ; nouvelle tâche = liste par
        // défaut de Tasks.org possible, jamais de liste lecture seule.
        val writableLists = TasksOrgWriter.lists(context)
            .filter { !it.readOnly }
        val options: List<Pair<Long?, String>> = buildList {
            if (original == null) {
                add(
                    null to context.getString(
                        R.string.tools_tasksorg_list_default
                    )
                )
            } else if (draft.listId != null &&
                writableLists.none { it.id == draft.listId }
            ) {
                add(
                    draft.listId to (draft.listName
                        ?: context.getString(R.string.tools_panel_tasksorg))
                )
            }
            writableLists.forEach { add(it.id to it.name) }
        }
        if (options.isNotEmpty()) {
            val listButton = smallButton(
                R.string.tools_panel_tasksorg, primary = false
            ) { }
            fun renderListButton() {
                val name = options.firstOrNull { it.first == draft.listId }
                    ?.second ?: draft.listName
                    ?: context.getString(R.string.tools_tasksorg_list_default)
                listButton.text = context.getString(
                    R.string.tools_tasksorg_list_label, name
                )
            }
            renderListButton()
            listButton.isEnabled = !draft.confirmPending && !tasksOrgBusy
            listButton.setOnClickListener {
                val index = options.indexOfFirst { it.first == draft.listId }
                val next = options[(index + 1).mod(options.size)]
                draft.listId = next.first
                draft.listName = next.second
                renderListButton()
            }
            content.addView(listButton)
        }
        if (draft.confirmPending && original != null) {
            content.addView(bodyText(context.getString(
                R.string.tools_tasksorg_confirm_title
            )))
            content.addView(label(context.getString(
                R.string.tools_tasksorg_confirm_generic
            )))
            if (draft.listId != null && draft.listId != original.listId) {
                content.addView(label(context.getString(
                    R.string.tools_tasksorg_confirm_list_change
                )))
            }
            if (draft.dueText.isBlank() && original.dueMs != null) {
                content.addView(label(context.getString(
                    R.string.tools_tasksorg_confirm_due_clear
                )))
            }
            if (original.recurring) {
                content.addView(label(context.getString(
                    R.string.tools_tasksorg_confirm_recurring
                )))
            }
        }
        val buttons = row()
        buttons.addView(smallButton(
            when {
                tasksOrgBusy -> R.string.tools_tasksorg_saving
                draft.confirmPending -> R.string.tools_tasksorg_confirm_save
                else -> R.string.tools_tasksorg_save
            },
            primary = true
        ) {
            if (!tasksOrgBusy) saveTasksOrgDraft(draft)
        })
        buttons.addView(smallButton(R.string.tools_tasksorg_cancel) {
            if (draft.confirmPending) {
                // Retour à l'édition, saisie intacte.
                draft.confirmPending = false
            } else {
                tasksOrgDraft = null
            }
            refresh()
        })
        content.addView(buttons)
        content.addView(tasksOrgOpenButton(primary = false))
    }

    private fun saveTasksOrgDraft(draft: TasksOrgDraft) {
        val title = draft.title.trim()
        if (title.isEmpty()) {
            toast(context.getString(R.string.tools_tasksorg_title_required))
            return
        }
        val dueMs = parseTasksOrgDue(draft)
        if (dueMs == -1L) {
            toast(context.getString(R.string.tools_tasksorg_due_invalid))
            return
        }
        val original = draft.original
        // Confirmation avant toute modification d'une tâche
        // existante ; l'ajout, lui, est déjà l'action explicite.
        if (original != null && !draft.confirmPending) {
            val unchanged = title == original.title.trim() &&
                draft.notes.trim() == original.description.trim() &&
                dueMs == original.dueMs &&
                (dueMs == null || draft.dueAllDay == original.dueAllDay) &&
                (draft.listId == null || draft.listId == original.listId)
            if (unchanged) {
                toast(context.getString(R.string.tools_tasksorg_no_change))
                return
            }
            draft.confirmPending = true
            refresh()
            return
        }
        val notes = draft.notes
        val dueAllDay = draft.dueAllDay
        val listId = draft.listId
        runTasksOrgWrite({
            if (original == null) {
                TasksOrgWriter.addTask(
                    context, title, notes, dueMs, dueAllDay, listId
                )
            } else {
                TasksOrgWriter.updateTask(
                    context, original, title, notes, dueMs, dueAllDay, listId
                )
            }
        }) { result ->
            if (result == TasksOrgWriteResult.Ok) {
                tasksOrgDraft = null
                tasksOrgBanner = if (original == null) {
                    // Pas d'annulation d'ajout : elle exigerait une
                    // suppression, interdite depuis Ocelys.
                    TasksOrgBanner(
                        context.getString(R.string.tools_tasksorg_added)
                    )
                } else {
                    val listChanged =
                        listId != null && listId != original.listId
                    val dueCleared = dueMs == null && original.dueMs != null
                    val undoSafe = !dueCleared &&
                        !(listChanged &&
                            (original.parentId != null ||
                                original.listId == null)) &&
                        !(original.recurring && dueMs != original.dueMs)
                    val undo: (() -> TasksOrgWriteResult)? =
                        if (undoSafe) {
                            {
                                val current = original.copy(
                                    title = title,
                                    description = notes.trim(),
                                    dueMs = dueMs,
                                    dueAllDay = dueAllDay,
                                    listId = listId ?: original.listId
                                )
                                TasksOrgWriter.updateTask(
                                    context, current, original.title,
                                    original.description, original.dueMs,
                                    original.dueAllDay, original.listId
                                )
                            }
                        } else null
                    TasksOrgBanner(
                        context.getString(R.string.tools_tasksorg_saved), undo
                    )
                }
            } else {
                // Brouillon conservé : rien n'est perdu, erreur dite.
                draft.confirmPending = false
                toast(tasksOrgWriteErrorText(result))
            }
        }
        // État « en cours » visible, boutons figés par tasksOrgBusy.
        refresh()
    }

    // ---------- Épingles capture d'écran (1.3.0) ----------

    private fun buildPins(content: LinearLayout) {
        val pins = PinsStore.load(context)
        // Concept réel seulement : capture au premier plan + zone,
        // déclenchée par l'action dédiée dans l'autre application
        // (capturer depuis ce panneau photographierait le panneau).
        content.addView(label(context.getString(R.string.pins_panel_intro)))
        if (!pins.consentGiven) {
            content.addView(label(context.getString(R.string.pins_consent_needed)))
        }
        content.addView(sectionLabel(context.getString(R.string.pins_list_title)))
        if (pins.pins.isEmpty()) {
            content.addView(label(context.getString(R.string.pins_list_empty)))
        }
        pins.pins.forEach { pin -> content.addView(pinRow(pin)) }
        if (pins.pins.isNotEmpty()) {
            content.addView(label(context.getString(
                R.string.pins_floating_cap, PinsSettings.MAX_FLOATING
            )))
        }
    }

    /**
     * Copier le texte de l'écran (1.3.0) : liste des textes visibles
     * lus avant l'ouverture (ordre de lecture), copie unitaire,
     * sélection multiple ou tout copier. La lecture vit en
     * mémoire seulement et est effacée à la fermeture du panneau.
     */
    private fun buildScreenTextCopy(content: LinearLayout) {
        // Limite dite franchement, dans l'app comme dans le rapport.
        content.addView(label(context.getString(R.string.copy_screen_intro)))
        val capture = ScreenTextCaptureStore.last
        if (capture == null) {
            content.addView(label(context.getString(R.string.copy_screen_hint)))
            return
        }
        if (capture.isEmpty) {
            content.addView(label(context.getString(R.string.copy_screen_empty)))
            return
        }
        val selected = mutableSetOf<Int>()
        var copySelectedButton: Button? = null
        fun refreshSelectionButton() {
            copySelectedButton?.apply {
                text = context.getString(
                    R.string.copy_screen_copy_selected, selected.size
                )
                isEnabled = selected.isNotEmpty()
                alpha = if (selected.isEmpty()) 0.45f else 1f
            }
        }

        capture.selection?.takeIf { it.isNotBlank() }?.let { selection ->
            content.addView(
                sectionLabel(context.getString(R.string.copy_screen_selection_title))
            )
            content.addView(copyTextRow(
                text = selection,
                primary = true,
                onCheckedChange = null
            ))
        }

        if (capture.candidates.isNotEmpty()) {
            content.addView(
                sectionLabel(context.getString(R.string.copy_screen_visible_title))
            )
            capture.candidates.forEachIndexed { index, candidate ->
                content.addView(copyTextRow(
                    text = candidate,
                    primary = false,
                    onCheckedChange = { checked ->
                        if (checked) selected += index else selected -= index
                        refreshSelectionButton()
                    }
                ))
            }
            val footer = row()
            footer.addView(
                smallButton(R.string.copy_screen_copy_all, primary = true) {
                    copyToClipboard(capture.allTextForCopy)
                    close()
                },
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginEnd = dp(6) }
            )
            val selectedButton = smallButton(R.string.copy_screen_copy_selected) {
                val text = capture.candidates
                    .filterIndexed { index, _ -> index in selected }
                    .joinToString("\n")
                    .take(ScreenTextCapture.MAX_COPY_CHARS)
                if (text.isNotBlank()) {
                    copyToClipboard(text)
                    close()
                }
            }
            copySelectedButton = selectedButton
            footer.addView(
                selectedButton,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            )
            content.addView(footer)
            refreshSelectionButton()
        }
    }

    /** Une ligne copiable : case de sélection, texte, Copier. */
    private fun copyTextRow(
        text: String,
        primary: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?
    ): View {
        val row = row(card = true)
        if (onCheckedChange != null) {
            row.addView(CheckBox(context).apply {
                buttonTintList = ColorStateList.valueOf(ACCENT)
                contentDescription =
                    context.getString(R.string.copy_screen_select_cd)
                setOnCheckedChangeListener { _, checked ->
                    onCheckedChange(checked)
                }
            })
        }
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        column.addView(bodyText(text).apply { maxLines = 3 })
        val actions = row()
        actions.addView(smallButton(R.string.tools_copy, primary = primary) {
            copyToClipboard(text.take(ScreenTextCapture.MAX_COPY_CHARS))
            close()
        })
        column.addView(actions)
        row.addView(
            column,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        return row
    }


    /**
     * Traduction assistée locale (1.4.0) : dictionnaire embarqué
     * anglais <-> français, nommé honnêtement, pas de traduction
     * neuronale promise. Lecture en mémoire seulement, effacée à
     * la fermeture ; couverture du dictionnaire affichée ; ouverture
     * dans une app de traduction installée seulement sur appui
     * explicite, avec l'avertissement que le texte lui sera envoyé.
     * Fluidité : listes bornées par la lecture (50 textes max),
     * dictionnaire analysé une fois. Batterie : aucun polling,
     * aucun capteur. Sécurité : mots de passe jamais lus (lecture
     * partagée), rien sur disque, rien exporté.
     */
    private fun buildScreenTranslate(content: LinearLayout) {
        content.addView(label(context.getString(R.string.translate_screen_intro)))
        val settings = ToolsStore.load(context)
        val direction = if (settings.translateEnToFr) {
            TranslateDirection.EnToFr
        } else {
            TranslateDirection.FrToEn
        }
        val directionRow = row()
        directionRow.addView(
            smallButton(
                R.string.translate_screen_en_fr,
                primary = direction == TranslateDirection.EnToFr
            ) {
                ToolsStore.save(
                    context,
                    ToolsStore.load(context).copy(translateEnToFr = true)
                )
                refresh()
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginEnd = dp(6) }
        )
        directionRow.addView(
            smallButton(
                R.string.translate_screen_fr_en,
                primary = direction == TranslateDirection.FrToEn
            ) {
                ToolsStore.save(
                    context,
                    ToolsStore.load(context).copy(translateEnToFr = false)
                )
                refresh()
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        )
        content.addView(directionRow)

        val capture = ScreenTextCaptureStore.last
        if (capture == null) {
            content.addView(label(context.getString(R.string.translate_screen_hint)))
            return
        }
        if (capture.isEmpty) {
            content.addView(label(context.getString(R.string.translate_screen_empty)))
            return
        }
        val originals = buildList {
            capture.selection?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(capture.candidates)
        }
        val detected = ScreenTranslator.detect(
            originals.joinToString(" ")
        )
        if ((direction == TranslateDirection.EnToFr &&
                detected == ScreenTranslator.Detected.French) ||
            (direction == TranslateDirection.FrToEn &&
                detected == ScreenTranslator.Detected.English)
        ) {
            content.addView(label(context.getString(
                if (detected == ScreenTranslator.Detected.French) {
                    R.string.translate_screen_already_french
                } else {
                    R.string.translate_screen_already_english
                }
            )))
        }
        val translations = originals.map {
            ScreenTranslator.translate(it, direction)
        }
        val known = translations.sumOf { it.knownWords }
        val total = translations.sumOf { it.totalWords }
        if (total > 0) {
            content.addView(label(context.getString(
                R.string.translate_screen_coverage,
                known * 100 / total, known, total
            )))
        }
        originals.forEachIndexed { index, original ->
            val row = row(card = true)
            val column = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
            }
            column.addView(label(original).apply {
                setPadding(0, 0, 0, dp(2))
                maxLines = 3
            })
            column.addView(bodyText(translations[index].text).apply {
                maxLines = 4
            })
            val actions = row()
            actions.addView(smallButton(R.string.translate_screen_copy, primary = true) {
                copyToClipboard(translations[index].text)
                close()
            })
            column.addView(actions)
            row.addView(
                column,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            )
            content.addView(row)
        }
        val allTranslated = translations.joinToString("\n") { it.text }
            .take(ScreenTextCapture.MAX_COPY_CHARS)
        val footer = row()
        footer.addView(
            smallButton(R.string.translate_screen_copy_all, primary = true) {
                copyToClipboard(allTranslated)
                close()
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginEnd = dp(6) }
        )
        footer.addView(
            smallButton(R.string.translate_screen_open_external) {
                openExternalTranslator(capture.allTextForCopy.ifBlank {
                    originals.joinToString("\n")
                })
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        )
        content.addView(footer)
        content.addView(label(
            context.getString(R.string.translate_screen_external_note)
        ))
    }

    /**
     * Ouvre le texte dans une app de traduction déjà installée, sur
     * appui explicite seulement. Ocelys n'a aucun réseau et n'envoie
     * rien elle-même ; l'app choisie reçoit le texte, ce que le
     * panneau dit avant l'appui.
     */
    private fun openExternalTranslator(text: String) {
        if (text.isBlank()) return
        val process = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, text.take(4_000))
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        }
        val chooser = Intent.createChooser(
            process,
            context.getString(R.string.translate_screen_open_external)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val opened = runCatching { context.startActivity(chooser) }.isSuccess
        if (opened) {
            close()
        } else {
            toast(context.getString(R.string.translate_screen_no_external))
        }
    }

    private fun pinRow(pin: PinItem): View {
        val row = row(card = true)
        val bitmap = PinImages.decodeSampled(context, pin.imageFile, dp(112))
        if (bitmap != null) {
            row.addView(
                ImageView(context).apply {
                    setImageBitmap(bitmap)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    contentDescription = pin.title
                },
                LinearLayout.LayoutParams(dp(56), dp(56)).apply {
                    marginEnd = dp(10)
                }
            )
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        texts.addView(bodyText(
            pin.title.ifBlank { context.getString(R.string.pins_title) }
        ).apply { maxLines = 2 })
        texts.addView(label(
            context.getString(R.string.pins_source_screenshot)
        ).apply {
            textSize = 12f
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(
            texts,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(smallButton(
            if (pin.floating) R.string.pins_hide else R.string.pins_show,
            primary = !pin.floating
        ) {
            val current = PinsStore.load(context)
            if (!pin.floating &&
                current.pins.count { it.floating } >= PinsSettings.MAX_FLOATING
            ) {
                toast(context.getString(
                    R.string.pins_floating_cap, PinsSettings.MAX_FLOATING
                ))
            } else {
                PinsStore.save(
                    context, current.withUpdated(pin.copy(floating = !pin.floating))
                )
                refresh()
            }
        })
        row.addView(glyphButton("✕", R.string.tools_delete) {
            val current = PinsStore.load(context)
            // La sauvegarde nettoie aussi le fichier image local.
            PinsStore.save(context, current.without(pin.id))
            refresh()
        })
        return row
    }

    private companion object {
        /** Marge transparente autour de la carte, pour l'ombre portée. */
        const val OUTER_PADDING_DP = 10

        /** Lignes Tasks.org affichées au plus, reste annoncé. */
        const val MAX_TASKS_SHOWN = 100

        /** Entrées d'historique affichées au plus, reste annoncé. */
        const val MAX_HISTORY_SHOWN = 60

        /** Événements à venir affichés au plus, reste annoncé. */
        const val MAX_UPCOMING_SHOWN = 20

        /** Étiquette du compteur dépliant les sous-tâches (BUG-044). */
        const val TASKSORG_TOGGLE_TAG = "tasksorg_subtasks_toggle"

        /** Cyan Ocelys, déjà utilisé pour le contour des panneaux. */
        val ACCENT: Int = Color.rgb(103, 232, 249)
    }
}

/**
 * Caféine : une fenêtre 1×1 non tactile avec FLAG_KEEP_SCREEN_ON garde
 * l'écran allumé sans permission supplémentaire. Arrêt propre à la fin
 * du délai, au second appui ou à l'arrêt du service.
 */
class CaffeineController(
    private val context: Context,
    private val onStateChanged: (active: Boolean, minutesLeft: Int) -> Unit
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var keepView: View? = null
    private var endAtMs: Long = 0L

    val active: Boolean get() = keepView != null

    private val tick = object : Runnable {
        override fun run() {
            val leftMs = endAtMs - System.currentTimeMillis()
            if (leftMs <= 0L) {
                stop()
                return
            }
            onStateChanged(true, ((leftMs + 59_999L) / 60_000L).toInt())
            handler.postDelayed(this, 30_000L)
        }
    }

    fun toggle(minutes: Int) {
        if (active) stop() else start(minutes)
    }

    fun start(minutes: Int) {
        stop(notify = false)
        val view = View(context)
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        val added = runCatching { windowManager.addView(view, params) }.isSuccess
        if (!added) return
        keepView = view
        endAtMs = System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L
        onStateChanged(true, minutes.coerceIn(1, 240))
        handler.postDelayed(tick, 30_000L)
    }

    fun stop(notify: Boolean = true) {
        handler.removeCallbacks(tick)
        keepView?.let { view -> runCatching { windowManager.removeView(view) } }
        val wasActive = keepView != null
        keepView = null
        endAtMs = 0L
        if (notify && wasActive) onStateChanged(false, 0)
    }
}
