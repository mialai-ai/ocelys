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
import android.text.method.ScrollingMovementMethod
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
import com.agupta07505.smartisland.model.AppDrawerLaunchMode
import com.agupta07505.smartisland.model.PanelKind
import com.agupta07505.smartisland.model.SavedText
import com.agupta07505.smartisland.model.TaskItem
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.BatterySurface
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
    /** Recherche mémo Mes gestes, mémoire seulement, effacée à la fermeture. */
    private var gestureMemoQuery: String = ""
    private var drawerApps: List<com.agupta07505.smartisland.data.LaunchableApp>? = null
    private var drawerLoading: Boolean = false
    // Batterie (1.11.5) : caches tiroir (normalisation + icônes) et
    // opacité effective du panneau ouvert, pour ne pas reconstruire
    // à chaque frappe ni à chaque bascule d'app sans changement.
    private val drawerNormalizedCache = HashMap<String, String>()
    private val appIconCache = object :
        android.util.LruCache<String, android.graphics.drawable.Drawable>(160) {}
    private var lastPanelOpacityPercent: Float? = null


    // Idée 58 : masquage par contexte, posé par le service.
    private var contextHidden: Boolean = false

    // Idée 84 : capteurs seulement panneau outils ouvert.
    private var utilitySensorManager: android.hardware.SensorManager? = null
    private var utilitySensorListener:
        android.hardware.SensorEventListener? = null

    private fun stopUtilitySensors() {
        val listener = utilitySensorListener ?: return
        utilitySensorListener = null
        runCatching { utilitySensorManager?.unregisterListener(listener) }
        utilitySensorManager = null
    }

    /**
     * Batterie : niveau de lampe en cours de glisser, pas encore
     * sauvegardé. Chaque pas du curseur sérialisait tout le JSON des
     * réglages et émettait le StateFlow (rafraîchissement de l'hôte
     * des gestes à chaque pas) ; on ne sauvegarde qu'une fois, au
     * relâchement du curseur ou à la fermeture du panneau.
     */
    private var pendingLampPercent: Int? = null

    /** Sauvegarde le niveau de lampe en attente, s'il y en a un. */
    private fun flushPendingLampLevel() {
        val percent = pendingLampPercent ?: return
        pendingLampPercent = null
        val current = ToolsStore.load(context)
        if (current.utilityLampLevelPercent == percent.toFloat()) return
        ToolsStore.save(
            context,
            current.copy(utilityLampLevelPercent = percent.toFloat())
        )
    }

    fun setContextHidden(hidden: Boolean) {
        if (contextHidden == hidden) return
        contextHidden = hidden
        if (hidden && panelView != null) close()
    }

    fun toggle(kind: PanelKind) {
        // DEMANDE-009 : l'ancien panneau récentes et l'ancien
        // tiroir basculent le même panneau Applications ; appuyer
        // l'une des deux anciennes actions referme donc l'autre.
        val canonical = kind.canonical()
        if (panelView != null && currentKind == canonical) {
            close()
            return
        }
        show(canonical)
    }

    fun show(kind: PanelKind) {
        show(kind.canonical(), animateOpen = true)
    }

    fun isShowing(kind: PanelKind): Boolean =
        panelView != null && currentKind == kind.canonical()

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
        if (override?.panels == false) {
            close()
            return
        }
        // Batterie : reconstruction seulement si l'opacité effective
        // change vraiment pour la nouvelle application.
        val tools = ToolsStore.load(context)
        val opacity = override?.panelOpacityPercent ?: tools.opacityFor(kind)
        if (opacity == lastPanelOpacityPercent) return
        show(kind, animateOpen = false)
    }

    private fun show(rawKind: PanelKind, animateOpen: Boolean) {
        val kind = rawKind.canonical()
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
        // Idée 58 : contexte actif, message lisible plutôt qu'un silence.
        if (contextHidden) {
            toast(context.getString(R.string.context_hide_panels_hidden))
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
            // DEMANDE-006 : île ouverte et maintenue ouverte tant
            // que le panneau vit ; relâchée à sa fermeture.
            IslandControlBridge.holdIsland?.invoke(true)
                ?: IslandControlBridge.openIsland?.invoke()
        }
        val metrics = context.resources.displayMetrics
        // Largeur adaptée au contenu : petite pilule pour les réglages
        // rapides, carte douce bornée pour les listes. Hauteur au
        // contenu (WRAP_CONTENT), plafonnée par le défilement interne.
        val cardWidthDp = when (kind) {
            PanelKind.Volume, PanelKind.Brightness -> 320
            PanelKind.Breezy, PanelKind.Agenda -> 340
            PanelKind.Clipboard, PanelKind.Tasks, PanelKind.Notes, PanelKind.Pins,
            PanelKind.ScreenTextCopy,
            PanelKind.Reminder, PanelKind.History,
            PanelKind.IslandControl, PanelKind.Recents,
            PanelKind.InternalShortcuts, PanelKind.UtilityTools, PanelKind.Ocr,
            PanelKind.GestureMemo, PanelKind.Steps,
            PanelKind.AppDrawer -> 380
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
            kind == PanelKind.AppDrawer || kind == PanelKind.GestureMemo ||
            // BUG-060 : les poignées de sélection du grand champ
            // demandent une fenêtre focalisable ; le champ est en
            // lecture seule sans clavier (voir buildScreenTextCopy).
            kind == PanelKind.ScreenTextCopy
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
                val saved = ToolsStore.load(context)
                if (saved.islandControlXPercent >= 0f &&
                    saved.islandControlYPercent >= 0f
                ) {
                    gravity = Gravity.TOP or Gravity.START
                    x = (metrics.widthPixels *
                        saved.islandControlXPercent / 100f).toInt()
                    y = (metrics.heightPixels *
                        saved.islandControlYPercent / 100f).toInt()
                } else {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = dp(24)
                }
            } else {
                gravity = Gravity.CENTER
            }
            // BUG-057 : ADJUST_RESIZE + hauteur WRAP_CONTENT +
            // gravité centre faisait ouvrir puis refermer le
            // clavier au premier appui (redimensionnement de la
            // fenêtre overlay, perte de focus). ADJUST_PAN déplace
            // la carte bornée sans la redimensionner : un seul
            // appui, clavier stable.
            softInputMode =
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_UNCHANGED
        }
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                BatteryDiagnostics.registerWindow(view, BatterySurface.Panels, params)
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
        stopUtilitySensors()
        flushPendingLampLevel()
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        if (currentKind == PanelKind.IslandControl) {
            IslandControlBridge.holdIsland?.invoke(false)
        }
        // Copier le texte de l'écran : la lecture ne survit pas au
        // panneau (fermeture manuelle, automatique ou d'urgence).
        if (currentKind == PanelKind.ScreenTextCopy) {
            ScreenTextCaptureStore.clear()
        }
        if (currentKind == PanelKind.AppDrawer) {
            drawerQuery = ""
            drawerApps = null
            drawerLoading = false
        }
        if (currentKind == PanelKind.GestureMemo) {
            gestureMemoQuery = ""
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
                closingKind == PanelKind.GestureMemo)
        ) {
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            runCatching {
                windowManager.updateViewLayout(view, params)
                BatteryDiagnostics.onWindowUpdateLayout(view, BatterySurface.Panels, params)
            }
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
        BatteryDiagnostics.unregisterWindow(view)
        if (view.parent != null) {
            runCatching { windowManager.removeView(view) }
        }
    }

    private fun removeCurrentNow() {
        stopUtilitySensors()
        // Remplacement/rafraîchissement du panneau : même sauvegarde
        // différée qu'à la fermeture, avant de reconstruire.
        flushPendingLampLevel()
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        // Remplacement par un autre panneau : l'île n'est plus
        // maintenue, sauf si le nouveau panneau est le contrôle.
        if (currentKind == PanelKind.IslandControl) {
            IslandControlBridge.holdIsland?.invoke(false)
        }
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

    /**
     * DEMANDE-009 : explications autrefois affichées en pavé en
     * haut du panneau, désormais derrière le bouton « i » (repliées
     * par défaut). Null = panneau sans explication nécessaire.
     * Les états vides et consignes indispensables (consentement,
     * rien à copier…) restent affichés dans le panneau lui-même.
     */
    private fun panelExplanation(kind: PanelKind): String? = when (kind) {
        PanelKind.AppDrawer, PanelKind.Recents ->
            context.getString(R.string.app_drawer_desc) + "\n\n" +
                context.getString(R.string.tools_recents_hint) + " " +
                context.getString(R.string.tools_recents_favorite_hint)
        PanelKind.History ->
            context.getString(R.string.tools_history_privacy)
        PanelKind.Pins ->
            context.getString(R.string.pins_panel_intro)
        PanelKind.ScreenTextCopy ->
            context.getString(R.string.copy_screen_intro)
        PanelKind.InternalShortcuts ->
            context.getString(R.string.internal_shortcuts_dynamic_note)
        PanelKind.UtilityTools ->
            context.getString(R.string.tools_panel_utility_tools_desc)
        PanelKind.Ocr ->
            context.getString(R.string.tools_ocr_desc) + "\n\n" +
                context.getString(R.string.tools_ocr_table_note)
        PanelKind.GestureMemo ->
            context.getString(R.string.gesture_memo_desc)
        PanelKind.Steps ->
            context.getString(R.string.step_counter_panel_desc)
        else -> null
    }

    private fun buildPanel(kind: PanelKind): View {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onPanelBuild()
        val tools = ToolsStore.load(context)
        // Opacité : exception de l'app au premier plan, sinon opacité
        // du panneau (elle-même exception ou global, voir ToolsSettings).
        val opacityPercent = appOverride()?.panelOpacityPercent ?: tools.opacityFor(kind)
        lastPanelOpacityPercent = opacityPercent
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
            PanelKind.Pins -> R.drawable.ic_pin
            PanelKind.ScreenTextCopy -> R.drawable.ic_copy_text
            PanelKind.Reminder -> R.drawable.ic_reminder
            PanelKind.History -> R.drawable.ic_history
            PanelKind.AppDrawer -> R.drawable.ic_app_drawer
            PanelKind.Steps -> R.drawable.ic_steps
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
                        PanelKind.Recents -> ""
                        PanelKind.Breezy, PanelKind.Pins,
                        PanelKind.ScreenTextCopy,
                        PanelKind.Reminder, PanelKind.History,
                        PanelKind.AppDrawer, PanelKind.Steps -> ""
                        PanelKind.IslandControl -> "◉"
                        PanelKind.InternalShortcuts -> "↗"
                        PanelKind.UtilityTools -> "◎"
                        PanelKind.Ocr -> "⌕"
                        PanelKind.GestureMemo -> "☰"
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
                        PanelKind.Recents -> R.string.app_drawer_title
                        PanelKind.Breezy -> R.string.tools_panel_breezy
                        PanelKind.Pins -> R.string.pins_title
                        PanelKind.ScreenTextCopy -> R.string.copy_screen_title
                        PanelKind.Reminder -> R.string.tools_reminder_title
                        PanelKind.History -> R.string.tools_history_title
                        PanelKind.IslandControl -> R.string.island_control_title
                        PanelKind.AppDrawer -> R.string.app_drawer_title
                        PanelKind.InternalShortcuts ->
                            R.string.internal_shortcuts_title
                        PanelKind.UtilityTools -> R.string.utility_tools_title
                        PanelKind.Ocr -> R.string.tools_ocr_title
                        PanelKind.GestureMemo -> R.string.gesture_memo_title
                        PanelKind.Steps -> R.string.step_counter_title
                    }
                )
                setTextColor(Color.WHITE)
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        // DEMANDE-009 : plus de pavé d'explication en haut des
        // panneaux. L'info utile reste accessible, repliée, via le
        // petit bouton « i » de l'en-tête ; elle s'affiche dans la
        // zone défilante bornée, donc l'en-tête et la croix restent
        // toujours visibles et tactiles.
        val explanation = panelExplanation(kind)
        val explanationView = explanation?.let { text ->
            label(text).apply {
                textSize = 12.5f
                visibility = View.GONE
            }
        }
        if (explanationView != null) {
            header.addView(
                glyphButton("i", R.string.tools_panel_info) {
                    explanationView.visibility =
                        if (explanationView.visibility == View.VISIBLE) {
                            View.GONE
                        } else {
                            View.VISIBLE
                        }
                }
            )
        }
        // BUG-067 : le contrôle de l'île ferme en bas, aux
        // pouces avec les autres boutons, pas en haut.
        if (kind != PanelKind.IslandControl) {
            header.addView(closeButton())
        }
        card.addView(header)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        explanationView?.let { content.addView(it) }
        when (kind) {
            PanelKind.Clipboard -> buildClipboard(content)
            PanelKind.Tasks -> buildTasks(content)
            PanelKind.Notes -> buildNotes(content)
            PanelKind.Volume -> buildVolume(content)
            PanelKind.Brightness -> buildBrightness(content)
            PanelKind.Agenda -> buildAgenda(content)
            PanelKind.Recents -> buildAppDrawer(content)
            PanelKind.Breezy -> buildBreezy(content)
            PanelKind.Pins -> buildPins(content)
            PanelKind.ScreenTextCopy -> buildScreenTextCopy(content)
            PanelKind.Reminder -> buildRemindersSection(
                content, withInput = true, standalone = true
            )
            PanelKind.History -> buildHistory(content)
            PanelKind.IslandControl -> buildIslandControl(content)
            PanelKind.AppDrawer -> buildAppDrawer(content)
            PanelKind.InternalShortcuts -> buildInternalShortcuts(content)
            PanelKind.UtilityTools -> buildUtilityTools(content)
            PanelKind.Ocr -> buildOcr(content)
            PanelKind.GestureMemo -> buildGestureMemo(content)
            PanelKind.Steps -> buildSteps(content)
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
        // DEMANDE-006 : poignée de déplacement, position mémorisée.
        content.addView(TextView(context).apply {
            text = context.getString(R.string.island_control_drag)
            setTextColor(Color.argb(170, 255, 255, 255))
            textSize = 12.5f
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(8))
            contentDescription =
                context.getString(R.string.island_control_drag)
            var startRawX = 0f
            var startRawY = 0f
            var startX = 0
            var startY = 0
            setOnTouchListener { _, event ->
                val view = panelView ?: return@setOnTouchListener false
                val params = panelParams ?: return@setOnTouchListener false
                val metrics = context.resources.displayMetrics
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        // Bascule en coordonnées absolues depuis la
                        // position actuelle à l'écran.
                        val loc = IntArray(2)
                        view.getLocationOnScreen(loc)
                        params.gravity = Gravity.TOP or Gravity.START
                        params.x = loc[0]
                        params.y = loc[1]
                        startRawX = event.rawX
                        startRawY = event.rawY
                        startX = params.x
                        startY = params.y
                        runCatching {
                            windowManager.updateViewLayout(view, params)
                            BatteryDiagnostics.onWindowUpdateLayout(
                                view, BatterySurface.Panels, params)
                        }
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (startX + (event.rawX - startRawX).toInt())
                            .coerceIn(0, (metrics.widthPixels - view.width)
                                .coerceAtLeast(0))
                        params.y = (startY + (event.rawY - startRawY).toInt())
                            .coerceIn(0, (metrics.heightPixels - view.height)
                                .coerceAtLeast(0))
                        runCatching {
                            windowManager.updateViewLayout(view, params)
                            BatteryDiagnostics.onWindowUpdateLayout(
                                view, BatterySurface.Panels, params)
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val tools = ToolsStore.load(context)
                        ToolsStore.save(
                            context,
                            tools.copy(
                                islandControlXPercent =
                                    params.x * 100f / metrics.widthPixels,
                                islandControlYPercent =
                                    params.y * 100f / metrics.heightPixels
                            )
                        )
                        true
                    }
                    else -> false
                }
            }
        })
        // BUG-067 : zone texte à hauteur fixe. Quelle que soit la
        // notification (titre court ou long, corps présent ou
        // non, réponse possible ou non), les boutons restent
        // exactement à la même hauteur, aux pouces.
        fun fixedText(
            text: String,
            size: Float,
            lines: Int,
            color: Int,
            topPad: Int,
            bottomPad: Int
        ): TextView = TextView(context).apply {
            this.text = text
            setTextColor(color)
            textSize = size
            // BUG-067 retour : texte entier, retour à la ligne,
            // jamais tronqué ; c'est la zone défilante à hauteur
            // fixe qui borne, pas les trois points.
            minLines = lines
            setPadding(0, dp(topPad), 0, dp(bottomPad))
        }
        fun bottomClose() {
            val closeRow = row()
            closeRow.addView(
                smallButton(R.string.island_control_close) { close() }
                    .apply {
                        layoutParams = LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        ).apply {
                            marginStart = dp(3)
                            marginEnd = dp(3)
                            topMargin = dp(4)
                            bottomMargin = dp(4)
                        }
                    }
            )
            content.addView(closeRow)
        }
        // BUG-067 retour : zone texte défilante à hauteur fixe,
        // texte lisible en entier au doigt, boutons immobiles.
        fun textZone(block: LinearLayout.() -> Unit) {
            val inner = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                block()
            }
            content.addView(
                android.widget.ScrollView(context).apply {
                    // BUG-090 : jamais de barre native sur une vue
                    // créée depuis le contexte service, le thème
                    // peut ne fournir aucun drawable et Android
                    // plante dans onDrawScrollBars (mutate null).
                    // Le défilement tactile reste entier.
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    addView(inner)
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(168)
                )
            )
        }
        val state = IslandControlBridge.state?.invoke()
        if (state == null) {
            textZone {
                addView(
                    fixedText(
                        context.getString(R.string.island_control_unavailable),
                        14.5f, 4, Color.argb(242, 255, 255, 255), 4, 6
                    )
                )
            }
            bottomClose()
            return
        }
        val current = state.current
        if (current == null) {
            textZone {
                addView(
                    fixedText(
                        context.getString(R.string.island_control_empty),
                        14.5f, 4, Color.argb(242, 255, 255, 255), 4, 6
                    )
                )
            }
            bottomClose()
            return
        }
        textZone {
            addView(
                fixedText(
                    current.appName, 13.5f, 1,
                    Color.argb(178, 255, 255, 255), 8, 4
                )
            )
            addView(
                fixedText(
                    current.title.ifBlank { current.appName }, 14.5f, 1,
                    Color.argb(242, 255, 255, 255), 0, 2
                )
            )
            addView(
                fixedText(
                    current.text, 13.5f, 1,
                    Color.argb(190, 255, 255, 255), 2, 6
                )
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
        // Emplacement fixe : la mention prend la même hauteur que
        // son absence, les boutons ne sautent pas d'une
        // notification à l'autre.
        content.addView(
            fixedText(
                if (state.canReply) "" else context.getString(
                    R.string.island_control_no_reply
                ),
                13.5f, 1, Color.argb(178, 255, 255, 255), 8, 4
            )
        )
        bottomClose()
    }

    // ---------- Idée 64 : raccourcis internes ----------

    private fun buildInternalShortcuts(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        val packages = tools.internalShortcutPackages
            .ifEmpty { tools.favoriteApps }
        val status = label(
            context.getString(R.string.internal_shortcuts_empty)
        )
        content.addView(status)
        if (packages.isEmpty()) return
        status.text = "…"
        // Lecture locale bornée hors fil principal, à l'ouverture.
        Thread {
            val shortcuts = com.agupta07505.smartisland.util
                .InternalShortcuts.load(context, packages)
            handler.post {
                if (currentKind != PanelKind.InternalShortcuts ||
                    panelView == null
                ) return@post
                if (shortcuts.isEmpty()) {
                    status.text = context.getString(
                        R.string.internal_shortcuts_empty
                    )
                    return@post
                }
                content.removeView(status)
                var lastApp = ""
                for (shortcut in shortcuts) {
                    if (shortcut.appLabel != lastApp) {
                        lastApp = shortcut.appLabel
                        content.addView(sectionLabel(lastApp))
                    }
                    val rowView = row(card = true)
                    rowView.addView(
                        bodyText(shortcut.label),
                        LinearLayout.LayoutParams(
                            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                        )
                    )
                    rowView.isClickable = true
                    rowView.setOnClickListener {
                        val launched = com.agupta07505.smartisland.util
                            .InternalShortcuts.launch(context, shortcut)
                        if (launched) {
                            close()
                        } else {
                            toast(
                                context.getString(
                                    R.string.internal_shortcuts_fallback
                                )
                            )
                            com.agupta07505.smartisland.util
                                .InternalShortcuts.launchApp(
                                    context, shortcut.packageName
                                )
                            close()
                        }
                    }
                    content.addView(rowView)
                }
            }
        }.start()
    }

    // ---------- Mémo Mes gestes (#20) ----------

    /**
     * Liste lisible des gestes configurés, construite depuis les
     * réglages réels à l'ouverture (aucune copie, aucun suivi).
     * Panneau borné habituel : carte 380 dp, défilement interne
     * plafonné, recherche focalisable seulement dans ce panneau,
     * fermeture auto repoussée pendant la saisie et toucher
     * extérieur comme les autres panneaux.
     */
    private fun buildGestureMemo(content: LinearLayout) {
        val edge = com.agupta07505.smartisland.data.EdgeGestureStore
            .load(context)
        val elements = com.agupta07505.smartisland.data.ElementsStore
            .load(context)
        val tools = ToolsStore.load(context)
        val memo = com.agupta07505.smartisland.model.GestureMemoBuilder
            .build(edge, elements, tools)
        val listContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val searchRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val searchInput = editText(R.string.gesture_memo_search_hint).apply {
            filters = arrayOf(InputFilter.LengthFilter(80))
            maxLines = 1
            setText(gestureMemoQuery)
            setSelection(text.length)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { bottomMargin = dp(8) }
        }
        val clearButton = smallButton(R.string.gesture_memo_search_clear) {
            searchInput.setText("")
            searchInput.requestFocus()
        }.apply {
            visibility = if (gestureMemoQuery.isEmpty()) {
                View.GONE
            } else {
                View.VISIBLE
            }
        }
        fun render() {
            listContainer.removeAllViews()
            if (memo.entries.isEmpty()) {
                listContainer.addView(
                    label(context.getString(R.string.gesture_memo_empty))
                )
                return
            }
            var shown = 0
            for (section in
                com.agupta07505.smartisland.model.GestureMemoSection.entries) {
                val sectionLabel = GestureMemoLabels.section(context, section)
                val entries = memo.entriesOf(section).filter { entry ->
                    com.agupta07505.smartisland.model.GestureMemoSearch.matches(
                        gestureMemoQuery,
                        sectionLabel,
                        GestureMemoLabels.source(context, entry, elements),
                        GestureMemoLabels.gesture(context, entry),
                        GestureMemoLabels.action(context, entry.choice),
                        if (entry.active) "" else context.getString(
                            R.string.gesture_memo_inactive
                        )
                    )
                }
                if (entries.isEmpty()) continue
                shown += entries.size
                listContainer.addView(sectionLabel(sectionLabel))
                for (entry in entries) {
                    val source = GestureMemoLabels.source(
                        context, entry, elements
                    )
                    val gesture = GestureMemoLabels.gesture(context, entry)
                    val action = GestureMemoLabels.action(
                        context, entry.choice
                    )
                    val inactive = if (entry.active) {
                        ""
                    } else {
                        " (" + context.getString(
                            R.string.gesture_memo_inactive
                        ) + ")"
                    }
                    listContainer.addView(gestureMemoRow(
                        section, source, gesture, action, entry.active, inactive
                    ))
                }
            }
            if (shown == 0) {
                listContainer.addView(label(context.getString(
                    R.string.gesture_memo_search_empty,
                    gestureMemoQuery.trim()
                )))
            }
            if (memo.truncated) {
                listContainer.addView(
                    label(context.getString(R.string.gesture_memo_truncated))
                )
            }
        }
        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) = Unit

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) = Unit

            override fun afterTextChanged(s: Editable?) {
                gestureMemoQuery = s?.toString().orEmpty()
                clearButton.visibility = if (gestureMemoQuery.isEmpty()) {
                    View.GONE
                } else {
                    View.VISIBLE
                }
                // Saisie active : ne pas fermer sous les doigts.
                autoCloseHandler.removeCallbacks(autoCloseRunnable)
                autoCloseHandler.postDelayed(autoCloseRunnable, 90_000L)
                render()
            }
        })
        searchRow.addView(searchInput)
        searchRow.addView(clearButton)
        content.addView(searchRow)
        content.addView(listContainer)
        render()
    }

    /**
     * Ligne mémo visuelle (retour Miai : « pas assez visuel ») :
     * pictogramme de famille coloré, source en gras, geste en
     * pastille, action lisible. Famille inactive grisée et barrée
     * par une pastille explicite, jamais seulement du texte.
     */
    private fun gestureMemoRow(
        section: com.agupta07505.smartisland.model.GestureMemoSection,
        source: String,
        gesture: String,
        action: String,
        active: Boolean,
        inactive: String
    ): LinearLayout {
        val (glyph, tint) = when (section) {
            com.agupta07505.smartisland.model.GestureMemoSection.EdgeZones ->
                "▥" to Color.rgb(103, 232, 249)
            com.agupta07505.smartisland.model.GestureMemoSection.Elements ->
                "◉" to Color.rgb(196, 181, 253)
            com.agupta07505.smartisland.model.GestureMemoSection.TwoFinger ->
                "✌" to Color.rgb(134, 239, 172)
            com.agupta07505.smartisland.model.GestureMemoSection.Compound ->
                "⛓" to Color.rgb(253, 224, 171)
        }
        val alpha = if (active) 255 else 120
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = ripplePill(
                Color.argb(if (active) 28 else 14, 255, 255, 255),
                radiusDp = 18
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
            addView(TextView(context).apply {
                text = glyph
                gravity = Gravity.CENTER
                textSize = 17f
                setTextColor(Color.argb(alpha, Color.red(tint), Color.green(tint), Color.blue(tint)))
                background = oval(
                    Color.argb(if (active) 42 else 20, Color.red(tint), Color.green(tint), Color.blue(tint)),
                    Color.argb(alpha, Color.red(tint), Color.green(tint), Color.blue(tint))
                )
            }, LinearLayout.LayoutParams(dp(38), dp(38)).apply { marginEnd = dp(10) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(bodyText(source).apply {
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    setTextColor(Color.argb(alpha, 255, 255, 255))
                })
                addView(bodyText("$gesture\n→  $action$inactive").apply {
                    textSize = 13f
                    setTextColor(Color.argb(if (active) 205 else 115, 255, 255, 255))
                })
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    // ---------- Compteur de pas (#29) ----------

    /**
     * Panneau dédié borné habituel : pas du jour, objectif et
     * progression, historique local, selon les coches de
     * l'emplacement panneau. Capteur absent ou permission refusée :
     * message clair, aucune valeur estimée. Lecture déjà armée par
     * l'hôte écran allumé ; ouvrir le panneau ne sonde rien.
     */
    private fun buildSteps(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        val settings = tools.stepCounter
        StepCounterController.update(context, settings, screenOn = true)
        val state = StepCounterController.state.value
        val fmt = java.text.NumberFormat.getIntegerInstance(
            java.util.Locale.getDefault()
        )
        when (state.availability) {
            com.agupta07505.smartisland.model.StepAvailability.NoSensor -> {
                content.addView(label(context.getString(
                    R.string.step_counter_no_sensor
                )))
                return
            }
            com.agupta07505.smartisland.model.StepAvailability
                .PermissionDenied -> {
                content.addView(label(context.getString(
                    R.string.step_counter_permission_denied
                )))
                return
            }
            com.agupta07505.smartisland.model.StepAvailability.Disabled -> {
                content.addView(label(context.getString(
                    R.string.tools_panel_disabled
                )))
                return
            }
            else -> Unit
        }
        if (!state.ready) {
            content.addView(label(context.getString(
                R.string.step_counter_waiting
            )))
        } else {
            if (settings.panelToday) {
                content.addView(sectionLabel(context.getString(
                    R.string.step_counter_today
                )))
                content.addView(bodyText(context.getString(
                    R.string.step_counter_today_value,
                    fmt.format(state.todaySteps)
                )).apply { textSize = 24f })
            }
            if (settings.panelGoal) {
                val percent = (state.progress(settings.effectiveGoal) * 100)
                    .toInt().coerceIn(0, 100)
                content.addView(sectionLabel(context.getString(
                    R.string.step_counter_goal
                )))
                content.addView(bodyText(context.getString(
                    R.string.step_counter_goal_value,
                    fmt.format(state.todaySteps),
                    fmt.format(settings.effectiveGoal),
                    percent
                )))
                content.addView(android.widget.ProgressBar(
                    context, null,
                    android.R.attr.progressBarStyleHorizontal
                ).apply {
                    max = 100
                    progress = percent
                    progressTintList =
                        android.content.res.ColorStateList.valueOf(ACCENT)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(8)
                    ).apply { topMargin = dp(6) }
                })
            }
        }
        if (settings.panelHistory) {
            content.addView(sectionLabel(context.getString(
                R.string.step_counter_history
            )))
            if (state.history.isEmpty()) {
                content.addView(label(context.getString(
                    R.string.step_counter_history_empty
                )))
            } else {
                content.addView(bodyText(context.getString(
                    R.string.step_counter_seven_days,
                    fmt.format(state.lastSevenDaysTotal())
                )))
                state.history.take(14).forEach { day ->
                    content.addView(bodyText(context.getString(
                        R.string.step_counter_history_day,
                        day.date, fmt.format(day.steps)
                    )).apply {
                        textSize = 13.5f
                        setPadding(0, dp(3), 0, dp(3))
                    })
                }
            }
        }
    }

    // ---------- OCR local Tesseract ----------

    private fun buildOcr(content: LinearLayout) {
        val text = com.agupta07505.smartisland.util.OcrResultStore.text
        if (text.isNullOrBlank()) {
            content.addView(
                label(context.getString(R.string.tools_ocr_empty))
            )
            return
        }
        val field = readableSelectableField(text, heightDp = 300)
        content.addView(field)
        content.addView(
            android.widget.Button(context).apply {
                setText(R.string.copy_screen_copy_all)
                setOnClickListener {
                    val clipboard = context.getSystemService(
                        Context.CLIPBOARD_SERVICE
                    ) as? android.content.ClipboardManager
                    clipboard?.setPrimaryClip(
                        android.content.ClipData.newPlainText("OCR", text)
                    )
                    android.widget.Toast.makeText(
                        context,
                        R.string.tools_copied,
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }

    // ---------- Idée 84 : boussole, niveau, règle, lampe ----------

    private fun buildUtilityTools(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        content.addView(sectionLabel(context.getString(R.string.utility_compass)))
        val compassText = bodyText("— °")
        compassText.textSize = 22f
        content.addView(compassText)
        content.addView(sectionLabel(context.getString(R.string.utility_level)))
        val levelText = bodyText("— °")
        levelText.textSize = 22f
        content.addView(levelText)

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE)
            as? android.hardware.SensorManager
        val rotation = sensorManager?.getDefaultSensor(
            android.hardware.Sensor.TYPE_ROTATION_VECTOR
        )
        val accel = sensorManager?.getDefaultSensor(
            android.hardware.Sensor.TYPE_ACCELEROMETER
        )
        if (sensorManager == null || (rotation == null && accel == null)) {
            content.addView(
                label(context.getString(R.string.utility_no_sensor))
            )
        } else {
            stopUtilitySensors()
            val listener = object : android.hardware.SensorEventListener {
                private var lastUpdateMs = 0L
                override fun onAccuracyChanged(
                    sensor: android.hardware.Sensor?, accuracy: Int
                ) = Unit

                override fun onSensorChanged(
                    event: android.hardware.SensorEvent
                ) {
                    // Au plus ~10 mises à jour par seconde, panneau ouvert.
                    val now = android.os.SystemClock.uptimeMillis()
                    if (now - lastUpdateMs < 100L) return
                    lastUpdateMs = now
                    if (event.sensor.type ==
                        android.hardware.Sensor.TYPE_ROTATION_VECTOR
                    ) {
                        val matrix = FloatArray(9)
                        android.hardware.SensorManager
                            .getRotationMatrixFromVector(matrix, event.values)
                        val orientation = FloatArray(3)
                        android.hardware.SensorManager
                            .getOrientation(matrix, orientation)
                        var azimuth = Math.toDegrees(
                            orientation[0].toDouble()
                        ).toFloat()
                        if (azimuth < 0f) azimuth += 360f
                        val cardinal = arrayOf(
                            "N", "NE", "E", "SE", "S", "SO", "O", "NO"
                        )[((azimuth + 22.5f) / 45f).toInt() % 8]
                        compassText.text =
                            "${azimuth.toInt()}° $cardinal"
                    } else if (event.sensor.type ==
                        android.hardware.Sensor.TYPE_ACCELEROMETER
                    ) {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val tilt = Math.toDegrees(
                            kotlin.math.atan2(
                                kotlin.math.sqrt(
                                    (x * x + y * y).toDouble()
                                ),
                                kotlin.math.abs(z.toDouble())
                            )
                        )
                        levelText.text = "${"%.1f".format(tilt)}°"
                    }
                }
            }
            utilitySensorManager = sensorManager
            utilitySensorListener = listener
            // Batterie : échantillonnage explicite 100 ms, aligné sur
            // l'affichage throttlé à 10/s du panneau outils.
            rotation?.let {
                sensorManager.registerListener(listener, it, 100_000)
            }
            accel?.let {
                sensorManager.registerListener(listener, it, 100_000)
            }
        }

        content.addView(sectionLabel(context.getString(R.string.utility_ruler)))
        content.addView(RulerView(context))
        content.addView(
            label(context.getString(R.string.utility_ruler_note))
        )

        content.addView(sectionLabel(context.getString(R.string.utility_lamp)))
        val lampRow = row()
        lampRow.addView(
            smallButton(R.string.utility_lamp_on, primary = true) {
                com.agupta07505.smartisland.util.TorchController
                    .attach(context, true)
                com.agupta07505.smartisland.util.TorchController.powerTap()
            }
        )
        val levelLabel = label(
            context.getString(
                R.string.utility_lamp_level,
                tools.utilityLampLevelPercent.toInt()
            )
        )
        lampRow.addView(levelLabel)
        content.addView(lampRow)
        // Batterie : dernier palier 1..10 envoyé à la lampe pendant
        // ce glisser ; le niveau ne repart que s'il change.
        var lastLampLevelSent: Int? = null
        val seek = SeekBar(context).apply {
            max = 90
            progress = (tools.utilityLampLevelPercent - 10f)
                .toInt().coerceIn(0, 90)
            setOnSeekBarChangeListener(
                object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(
                        bar: SeekBar?, progress: Int, fromUser: Boolean
                    ) {
                        if (!fromUser) return
                        val percent = progress + 10
                        levelLabel.text = context.getString(
                            R.string.utility_lamp_level, percent
                        )
                        // Pas de sauvegarde par pas : niveau en
                        // attente, écrit une fois au relâchement ou
                        // à la fermeture du panneau.
                        pendingLampPercent = percent
                        // Niveau 1..10 approximatif, borné par
                        // l'appareil, envoyé seulement au changement
                        // de palier.
                        val level = (percent / 10).coerceIn(1, 10)
                        if (level != lastLampLevelSent) {
                            lastLampLevelSent = level
                            com.agupta07505.smartisland.util.TorchController
                                .attach(context, true)
                            com.agupta07505.smartisland.util.TorchController
                                .setLevel(level)
                        }
                    }

                    override fun onStartTrackingTouch(bar: SeekBar?) = Unit

                    override fun onStopTrackingTouch(bar: SeekBar?) {
                        flushPendingLampLevel()
                    }
                }
            )
        }
        content.addView(seek)
    }

    /** Règle horizontale en centimètres, densité déclarée de l'écran. */
    private inner class RulerView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            strokeWidth = dp(1).toFloat()
            textSize = dp(11).toFloat()
        }

        override fun onMeasure(
            widthMeasureSpec: Int, heightMeasureSpec: Int
        ) {
            setMeasuredDimension(
                MeasureSpec.getSize(widthMeasureSpec), dp(44)
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val xdpi = resources.displayMetrics.xdpi
                .takeIf { it > 50f } ?: resources.displayMetrics.densityDpi
                    .toFloat()
            val pxPerCm = xdpi / 2.54f
            val baseline = height - dp(14).toFloat()
            canvas.drawLine(0f, baseline, width.toFloat(), baseline, paint)
            var mm = 0
            while (mm * pxPerCm / 10f <= width) {
                val x = mm * pxPerCm / 10f
                val len = when {
                    mm % 10 == 0 -> dp(16)
                    mm % 5 == 0 -> dp(10)
                    else -> dp(6)
                }.toFloat()
                canvas.drawLine(x, baseline, x, baseline - len, paint)
                if (mm % 10 == 0) {
                    canvas.drawText(
                        "${mm / 10}", x + dp(2), baseline - dp(18).toFloat(),
                        paint
                    )
                }
                mm++
            }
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
            isFocusable = true
            isFocusableInTouchMode = true
            setOnFocusChangeListener { view, hasFocus ->
                if (hasFocus) {
                    // BUG-057 : demande explicite du clavier dès le
                    // premier focus, sans attendre un deuxième appui.
                    view.post {
                        val imm = context.getSystemService(
                            android.view.inputmethod.InputMethodManager::class.java
                        )
                        imm?.showSoftInput(
                            view,
                            android.view.inputmethod
                                .InputMethodManager.SHOW_IMPLICIT
                        )
                    }
                }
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
        // Icônes personnalisées (idée 45) : choix par application ou
        // pack global (Cuscon…), repli propre sur l'icône d'origine.
        // Couvre tiroir, favoris et récentes (même ligne).
        val toolsNow = ToolsStore.load(context)
        val iconKey = "$packageName|${toolsNow.customIconsEnabled}|" +
            toolsNow.customIconPackPackage
        val cachedIcon = appIconCache.get(iconKey)
        val resolvedIcon = cachedIcon ?: run {
            val customIcon = com.agupta07505.smartisland.util.IconPacks.appIcon(
                context, toolsNow, packageName
            )
            val icon = customIcon ?: runCatching {
                pm.getApplicationIcon(packageName)
            }.getOrNull()
            if (icon != null) appIconCache.put(iconKey, icon)
            icon
        }
        resolvedIcon?.let { icon ->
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
        // Issue #43 : bouton du clic secondaire à côté de
        // l'étoile, icône selon le mode choisi pour ce clic.
        row.addView(
            secondaryLaunchButton(
                packageName, appLabel,
                toolsNow.appDrawerSecondaryLaunch, drawerLaunch
            )
        )
        row.addView(favoriteStar(packageName, appLabel, favorite))
        row.setOnClickListener {
            launchAppFromDrawer(
                packageName,
                ToolsStore.load(context).appDrawerPrimaryLaunch,
                drawerLaunch
            )
        }
        row.setOnLongClickListener {
            launchAppFromDrawer(
                packageName,
                ToolsStore.load(context).appDrawerSecondaryLaunch,
                drawerLaunch
            )
            true
        }
        return row
    }

    /**
     * Issue #43 : bouton à côté de l'étoile, déclenche le clic
     * secondaire sans appui long. Même surface bornée que
     * l'étoile, description parlée selon le mode effectif.
     */
    private fun secondaryLaunchButton(
        packageName: String,
        appLabel: String,
        mode: AppDrawerLaunchMode,
        drawerLaunch: Boolean
    ): View = ImageView(context).apply {
        setImageResource(
            when (mode) {
                AppDrawerLaunchMode.Fullscreen ->
                    R.drawable.ic_open_fullscreen
                AppDrawerLaunchMode.Floating ->
                    R.drawable.ic_open_floating
            }
        )
        imageTintList = ColorStateList.valueOf(
            Color.argb(200, 255, 255, 255)
        )
        setPadding(dp(7), dp(7), dp(7), dp(7))
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            oval(Color.argb(26, 255, 255, 255)),
            oval(Color.WHITE)
        )
        contentDescription = context.getString(
            when (mode) {
                AppDrawerLaunchMode.Fullscreen ->
                    R.string.app_drawer_open_fullscreen
                AppDrawerLaunchMode.Floating ->
                    R.string.app_drawer_open_floating
            },
            appLabel
        )
        isClickable = true
        isFocusable = true
        layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            gravity = Gravity.CENTER_VERTICAL
            marginStart = dp(6)
        }
        setOnClickListener {
            launchAppFromDrawer(
                packageName,
                ToolsStore.load(context).appDrawerSecondaryLaunch,
                drawerLaunch
            )
        }
    }

    /**
     * Issue #43 : ouverture depuis le panneau selon le mode du
     * clic. Flottant via le pont existant (même route que
     * l'action catalogue « ouvrir en fenêtre flottante ») ; route
     * coupée ou pont absent = message dit franchement, puis repli
     * plein écran plutôt qu'un clic mort. Application introuvable
     * = message, panneau gardé ouvert (tiroir).
     */
    private fun launchAppFromDrawer(
        packageName: String,
        mode: AppDrawerLaunchMode,
        drawerLaunch: Boolean
    ) {
        val pm = context.packageManager
        val launch = pm.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            if (drawerLaunch) {
                toast(context.getString(R.string.gesture_app_not_found))
            } else {
                close()
            }
            return
        }
        if (mode == AppDrawerLaunchMode.Floating) {
            val started = com.agupta07505.smartisland.util.UtilityBridge
                .openFloating?.invoke(packageName) == true
            if (started) {
                if (drawerLaunch) {
                    com.agupta07505.smartisland.util.HapticPatterns.play(
                        context,
                        com.agupta07505.smartisland.model.HapticEvent
                            .AppDrawerLaunch
                    )
                }
                close()
                return
            }
            toast(context.getString(R.string.shortcut_floating_window_off))
        }
        if (drawerLaunch) {
            com.agupta07505.smartisland.util.HapticPatterns.play(
                context,
                com.agupta07505.smartisland.model.HapticEvent.AppDrawerLaunch
            )
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val started = runCatching { context.startActivity(launch) }
            .onFailure {
                if (drawerLaunch) {
                    toast(context.getString(R.string.gesture_app_not_found))
                }
            }
            .isSuccess
        // Échec de lancement : panneau gardé ouvert pour réessayer,
        // comme l'application introuvable ci-dessus.
        if (started || !drawerLaunch) close()
    }

    /** « Vu aujourd'hui à 14:32 » / hier / date, pour les récentes. */
    private fun recentSeenLabel(lastSeenMs: Long): String {
        if (lastSeenMs <= 0L) {
            return context.getString(R.string.tools_recents_seen_unknown)
        }
        val seenFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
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

    /** Normalisation de recherche : minuscules, accents retirés, cachée. */
    private fun drawerNormalize(text: String): String =
        drawerNormalizedCache.getOrPut(text) {
            java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
                .replace(DIACRITICS_REGEX, "")
                .lowercase(java.util.Locale.FRENCH)
        }

    /**
     * Panneau Applications unique (DEMANDE-009, fusion récentes +
     * tiroir idée 50) : recherche sans accents en haut, puis
     * favoris, récentes (suivi local opt-in inchangé, BUG-017/041)
     * et toutes les applications lançables par ordre alphabétique.
     * Même panneau borné et arrondi que les autres (croix, toucher
     * extérieur, retour, fermeture auto, urgence), jamais plein
     * écran. Icônes personnalisées Cuscon via appRow, comme avant.
     * Liste bornée à l'affichage pour rester fluide ; la recherche
     * retrouve le reste. Aucun pavé d'explication en haut : le
     * bouton « i » de l'en-tête donne le mode d'emploi.
     */
    private fun buildAppDrawer(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        if (tools.customIconsEnabled) {
            com.agupta07505.smartisland.util.IconPacks
                .invalidateIfChanged(context, tools.customIconPackPackage)
        }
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
        fun addRow(
            app: com.agupta07505.smartisland.data.LaunchableApp,
            subtitle: String? = null
        ) {
            if (shown >= maxShown) return
            shown += 1
            container.addView(
                appRow(
                    app.packageName, app.label, subtitle,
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
        if (query.isBlank() && tools.appDrawerShowRecents) {
            container.addView(sectionLabel(
                context.getString(R.string.tools_recents_section)
            ))
            if (!tools.recentsTrackingEnabled) {
                // État expliqué en une phrase, activation sur place
                // (tap = opt-in explicite), comme l'ancien panneau.
                container.addView(label(
                    context.getString(R.string.tools_recents_tracking_off)
                ))
                container.addView(
                    smallButton(R.string.tools_recents_enable, primary = true) {
                        ToolsStore.save(
                            context,
                            ToolsStore.load(context)
                                .copy(recentsTrackingEnabled = true)
                        )
                        RecentAppsStore.onTrackingChanged(context, enabled = true)
                        refresh()
                    }
                )
            } else {
                val recents = RecentAppsStore.entries(context)
                    .distinctBy { it.packageName }
                    .mapNotNull { entry ->
                        byPackage[entry.packageName]?.let { entry to it }
                    }
                    .take(12)
                if (recents.isEmpty()) {
                    container.addView(label(
                        context.getString(R.string.tools_recents_empty)
                    ))
                }
                recents.forEach { (entry, app) ->
                    addRow(app, recentSeenLabel(entry.lastSeenMs))
                }
                val since = RecentAppsStore.trackingSinceMs(context)
                if (since > 0L) {
                    val format =
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    container.addView(label(context.getString(
                        R.string.tools_recents_since,
                        format.format(Date(since))
                    )).apply { textSize = 12f })
                }
                if (recents.isNotEmpty()) {
                    container.addView(smallButton(R.string.tools_recents_clear) {
                        RecentAppsStore.clear(context)
                        refresh()
                    })
                }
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
        // DEMANDE-009 : plus de ligne « fermeture : … » en bas,
        // la croix et le toucher extérieur se voient.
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
        // DEMANDE-009 : explication confidentialité derrière « i ».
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

    private fun buildPins(content: LinearLayout) {
        val pins = PinsStore.load(context)
        // Concept réel seulement : capture au premier plan + zone,
        // déclenchée par l'action dédiée dans l'autre application
        // (capturer depuis ce panneau photographierait le panneau).
        // DEMANDE-009 : mode d'emploi des épingles derrière « i ».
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
    /**
     * BUG-060 : un seul grand champ de texte sélectionnable plutôt
     * que des blocs imposés avec cases. Sélection libre aux poignées
     * Android, copier la sélection ou tout. Lecture seule, aucun
     * clavier, défilement interne borné ; la lecture partagée ne lit
     * jamais les mots de passe et s'efface à la fermeture.
     */
    /**
     * Champ de résultat lisible (capture Miai 2026-12-27 : texte
     * tronqué horizontalement au centre d'une grande zone grise).
     * Retour à la ligne forcé, aucun défilement horizontal, texte
     * aligné en haut à gauche, fond contrasté, sélection aux
     * poignées, défilement vertical interne borné.
     */
    private fun readableSelectableField(text: String, heightDp: Int): TextView =
        TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 15f
            setLineSpacing(0f, 1.18f)
            setSingleLine(false)
            setHorizontallyScrolling(false)
            gravity = Gravity.TOP or Gravity.START
            // Sélection système Android : appui long, deux
            // poignées habituelles et barre d'actions système.
            // TextView sélectionnable, pas EditText : aucun
            // clavier, aucun curseur d'édition, texte en lecture
            // seule. Le défilement vertical est interne au champ
            // et le parent ne vole pas le geste pendant qu'on
            // lit ou qu'on déplace une poignée.
            setTextIsSelectable(true)
            movementMethod = ScrollingMovementMethod.getInstance()
            isFocusable = true
            isFocusableInTouchMode = true
            isLongClickable = true
            // BUG-090 : pas de barre de défilement native ici.
            // Vue créée depuis le contexte service : le thème
            // peut ne fournir aucun ScrollBarDrawable, et
            // View.onDrawScrollBars plante sur mutate() null
            // (crash OCR du 2027-01-01). Le défilement interne
            // (ScrollingMovementMethod) et la sélection système
            // aux deux poignées ne dépendent pas de la barre.
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = ripplePill(Color.argb(52, 255, 255, 255), radiusDp = 18)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(heightDp)
            ).apply { bottomMargin = dp(8) }
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    private fun buildScreenTextCopy(content: LinearLayout) {
        val capture = ScreenTextCaptureStore.last
        if (capture == null) {
            content.addView(label(context.getString(R.string.copy_screen_hint)))
            return
        }
        if (capture.isEmpty) {
            content.addView(label(context.getString(R.string.copy_screen_empty)))
            return
        }
        val fullText = buildList {
            capture.selection?.takeIf { it.isNotBlank() }?.let { add(it) }
            addAll(capture.candidates)
        }.joinToString("\n\n").take(ScreenTextCapture.MAX_COPY_CHARS)

        content.addView(label(context.getString(R.string.copy_screen_field_hint)))
        val field = readableSelectableField(fullText, heightDp = 300)
        content.addView(field)

        val footer = row()
        footer.addView(
            smallButton(R.string.copy_screen_copy_selection, primary = true) {
                val start = field.selectionStart.coerceAtLeast(0)
                val end = field.selectionEnd.coerceAtLeast(0)
                val chosen = if (end > start) {
                    field.text.substring(start, end)
                } else {
                    ""
                }
                if (chosen.isNotBlank()) {
                    copyToClipboard(chosen.take(ScreenTextCapture.MAX_COPY_CHARS))
                    close()
                } else {
                    toast(context.getString(R.string.copy_screen_field_hint))
                }
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginEnd = dp(6) }
        )
        footer.addView(
            smallButton(R.string.copy_screen_select_all) {
                field.requestFocus()
                (field.text as? android.text.Spannable)?.let { spannable ->
                    android.text.Selection.setSelection(
                        spannable, 0, spannable.length
                    )
                }
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply { marginEnd = dp(6) }
        )
        footer.addView(
            smallButton(R.string.copy_screen_copy_all) {
                copyToClipboard(fullText)
                close()
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        )
        content.addView(footer)
        // Ouverture externe générique conservée (ex-panneau
        // traduction retiré) : sur appui explicite seulement,
        // le texte part vers l'app choisie par l'utilisateur.
        val externalRow = row()
        externalRow.addView(
            smallButton(R.string.copy_screen_open_external) {
                openTextInExternalApp(fullText)
            },
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        )
        content.addView(externalRow)
        content.addView(label(
            context.getString(R.string.copy_screen_external_note)
        ))
    }

    /**
     * Ouvre le texte copié dans une autre application installée
     * (ACTION_PROCESS_TEXT générique : traduction, recherche,
     * dictionnaire… selon les apps présentes), sur appui explicite
     * seulement. Aucun moteur de traduction dans Ocelys ; Ocelys
     * n'a aucun réseau et n'envoie rien elle-même, l'app choisie
     * reçoit le texte, ce que le panneau dit avant l'appui.
     */
    private fun openTextInExternalApp(text: String) {
        if (text.isBlank()) return
        val process = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_PROCESS_TEXT, text.take(4_000))
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
        }
        val chooser = Intent.createChooser(
            process,
            context.getString(R.string.copy_screen_open_external)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val opened = runCatching { context.startActivity(chooser) }.isSuccess
        if (opened) {
            close()
        } else {
            toast(context.getString(R.string.copy_screen_no_external))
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
        val DIACRITICS_REGEX = Regex("\\p{Mn}+")

        /** Marge transparente autour de la carte, pour l'ombre portée. */
        const val OUTER_PADDING_DP = 10

        /** Lignes Tasks.org affichées au plus, reste annoncé. */
        const val MAX_TASKS_SHOWN = 100

        /** Entrées d'historique affichées au plus, reste annoncé. */
        const val MAX_HISTORY_SHOWN = 60

        /** Événements à venir affichés au plus, reste annoncé. */
        const val MAX_UPCOMING_SHOWN = 20

        /** Étiquette du compteur dépliant les sous-tâches (BUG-044). */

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
    // Batterie (1.11.5) : si l'écran s'éteint ou part en AOD malgré
    // la caféine (bouton d'alimentation), elle s'arrête pour de bon :
    // rien ne doit garder ni réveiller l'écran en veille.
    private val screenWatcher = com.agupta07505.smartisland.util.ScreenPowerWatcher(context) { interactive ->
        if (!interactive) stop()
    }

    val active: Boolean get() = keepView != null

    private val tick = object : Runnable {
        override fun run() {
            if (!com.agupta07505.smartisland.util.ScreenPowerState.isInteractiveDisplay(context)) {
                stop()
                return
            }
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
        screenWatcher.start()
        endAtMs = System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L
        onStateChanged(true, minutes.coerceIn(1, 240))
        handler.postDelayed(tick, 30_000L)
    }

    fun stop(notify: Boolean = true) {
        screenWatcher.stop()
        handler.removeCallbacks(tick)
        keepView?.let { view -> runCatching { windowManager.removeView(view) } }
        val wasActive = keepView != null
        keepView = null
        endAtMs = 0L
        if (notify && wasActive) onStateChanged(false, 0)
    }
}
