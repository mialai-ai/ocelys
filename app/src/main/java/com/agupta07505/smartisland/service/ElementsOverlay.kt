/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Overlays des éléments flottants (1.0.0-refonte.9) : boutons/barres,
 * menu en arc et dock, hébergés par le service d'accessibilité existant
 * (un seul service). Chaque fenêtre est limitée aux bornes visibles de
 * l'élément et FLAG_NOT_TOUCH_MODAL : rien n'intercepte les touches hors
 * de l'élément (même exigence que BUG-001 pour l'île). Le menu ouvert est
 * la seule fenêtre plein écran, temporaire, fermée au toucher extérieur.
 * Aucun polling : masquage automatique par Handler, seulement si activé.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.agupta07505.smartisland.model.ElementEdge
import com.agupta07505.smartisland.model.ElementHandleMode
import com.agupta07505.smartisland.model.RetractableElementRules
import com.agupta07505.smartisland.model.ElementIcon
import com.agupta07505.smartisland.model.ElementMenuEntry
import com.agupta07505.smartisland.model.ElementMenuStyle
import com.agupta07505.smartisland.model.ElementMenuTrigger
import com.agupta07505.smartisland.model.ElementShape
import com.agupta07505.smartisland.model.ElementType
import com.agupta07505.smartisland.model.BurnInSurfaceConfig
import com.agupta07505.smartisland.model.ElementsSettings
import com.agupta07505.smartisland.model.OcelysIslandRules
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.model.FloatingElement
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.ui.actions.gestureActionLabelRes
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.BatterySurface

class ElementsOverlayController(
    private val context: Context,
    /** Action d'un élément ; second paramètre = clé d'étape composée
     *  (idée 33) quand le déclencheur est connu, sinon null (menu). */
    private val onAction: (GestureActionChoice, String?) -> Unit,
    private val onPositionChanged: (FloatingElement, Float, Float) -> Unit
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<Pair<View, WindowManager.LayoutParams>>()
    private val gravityAnimator = GravityAnimator(windowManager)
    private var menuView: ElementMenuView? = null
    private var menuOffsetX = 0
    private var menuOffsetY = 0
    private val menuHandler = Handler(Looper.getMainLooper())
    private val menuAutoClose = Runnable { closeMenu() }
    private var activationAnimation = com.agupta07505.smartisland.model.GestureAnimation.HALO
    private var lastState: List<Any?>? = null
    private var vibration: Boolean = true
    private var magneticSnap: Boolean = false
    private var doubleTapDelayMs: Float = 320f
    private var swipeHoldMs: Float = 350f

    // Issue #27 : anti-marquage des éléments fixes (boutons,
    // barres, poignées arc et dock). Translation visuelle seule,
    // bornée à l'amplitude du réglage global : la fenêtre tactile
    // ne bouge pas, aucun risque tactile. Minuteur seulement
    // éléments visibles et option active ; coupé par removeAll
    // (écran éteint, urgence, arrêt) comme le reste.
    private var burnIn: BurnInSurfaceConfig = BurnInSurfaceConfig.Off
    private var burnInStep: Long = 0L
    private var burnInScheduled: Boolean = false
    private val burnInHandler = Handler(Looper.getMainLooper())
    private val burnInTick = object : Runnable {
        override fun run() {
            burnInScheduled = false
            if (!burnIn.enabled || views.isEmpty()) return
            burnInStep++
            applyBurnIn()
            scheduleBurnInTick()
        }
    }

    private fun scheduleBurnInTick() {
        if (burnInScheduled) return
        burnInScheduled = true
        burnInHandler.postDelayed(
            burnInTick,
            burnIn.intervalMinutes.coerceIn(1, 60) * 60_000L
        )
    }

    private fun cancelBurnInTick() {
        burnInScheduled = false
        burnInHandler.removeCallbacks(burnInTick)
    }

    /** Config effective posée par l'hôte ; idempotent. */
    fun setBurnIn(config: BurnInSurfaceConfig) {
        if (config == burnIn) return
        burnIn = config
        // Nouvel intervalle éventuel : repartir de maintenant.
        cancelBurnInTick()
        applyBurnIn()
        if (burnIn.enabled && views.isNotEmpty()) scheduleBurnInTick()
    }

    private fun applyBurnIn() {
        val density = context.resources.displayMetrics.density
        views.forEach { (view, _) ->
            if (!burnIn.enabled) {
                view.translationX = 0f
                view.translationY = 0f
            } else {
                val element = view.tag as? FloatingElement
                val edge = if (element?.isHandle == true) {
                    element.edge
                } else {
                    null
                }
                val (xDp, yDp) = OcelysIslandRules.burnInOffsetForEdge(
                    burnInStep, burnIn.amplitudeDp, edge
                )
                // BUG-085 : ne pas décaler la bande rétractée, elle
                // doit rester exactement là où le doigt la voit.
                val retracted = element?.autoHideEdge == true &&
                    view.width > 0 &&
                    view.width < (element.widthDp * density).toInt() - 1
                view.translationX = if (retracted) 0f else xDp * density
                view.translationY = if (retracted) 0f else yDp * density
            }
        }
    }

    private fun restartBurnInTimer() {
        // Sans repousser un minuteur déjà armé : un rafraîchissement
        // fréquent ne doit pas empêcher le pas d'avancer.
        applyBurnIn()
        if (burnIn.enabled && views.isNotEmpty()) scheduleBurnInTick()
    }

    fun update(
        settings: ElementsSettings,
        visible: Boolean,
        swipeHoldMs: Float = 350f,
        compoundKeys: Set<String> = emptySet(),
        // Actions deux doigts armées par id d'élément (idée 34) ;
        // vide = second doigt ignoré comme avant.
        twoFingerActions: Map<String, Map<
            com.agupta07505.smartisland.model.TwoFingerGesture,
            GestureActionChoice>> = emptyMap(),
        // #19 : aperçu deux doigts et style de bulle partagé avec
        // les gestes de bord, désactivés par défaut côté réglages.
        twoFingerPreviewEnabled: Boolean = false,
        previewDisplay:
            com.agupta07505.smartisland.model.GesturePreviewDisplay =
            com.agupta07505.smartisland.model.GesturePreviewDisplay
                .ICON_TEXT,
        accentColor: Int = 0xFF38BDF8.toInt()
    ) {
        // Durée du glissé long partagée avec les gestes de bord
        // (BUG-019), fournie par l'hôte ; lue à l'armement via le
        // fournisseur passé aux vues, sans reconstruire les fenêtres.
        this.swipeHoldMs = swipeHoldMs
        val metrics = context.resources.displayMetrics
        val state = listOf<Any?>(
            settings, visible, metrics.widthPixels, metrics.heightPixels,
            compoundKeys, twoFingerActions, twoFingerPreviewEnabled,
            previewDisplay, accentColor
        )
        if (state == lastState) return
        lastState = state
        gravityAnimator.cancel(restore = false)
        vibration = settings.vibration
        magneticSnap = settings.magneticSnap
        activationAnimation = settings.activationAnimation
        doubleTapDelayMs = settings.doubleTapDelayMs
        closeMenu()
        removeElementViews()
        if (!settings.enabled || !visible) {
            cancelBurnInTick()
            return
        }

        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        val screenWidth = bounds?.width() ?: metrics.widthPixels
        val screenHeight = bounds?.height() ?: metrics.heightPixels
        val density = metrics.density

        settings.elements.filter { it.enabled }.forEach { element ->
            val widthPx = (element.widthDp * density).toInt().coerceAtLeast(24)
            val heightPx = (element.heightDp * density).toInt().coerceAtLeast(24)
            val x = if (element.isHandle) {
                if (element.edge == ElementEdge.Left) 0 else screenWidth - widthPx
            } else {
                (screenWidth * element.xPercent / 100f - widthPx / 2f).toInt()
                    .coerceIn(0, max(0, screenWidth - widthPx))
            }
            val y = (screenHeight * element.yPercent / 100f - heightPx / 2f).toInt()
                .coerceIn(0, max(0, screenHeight - heightPx))
            val params = overlayParams(widthPx, heightPx, x, y)
            val view = ElementView(
                context = context,
                element = element,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                params = params,
                windowManager = windowManager,
                vibration = { vibration },
                magneticSnap = { magneticSnap },
                doubleTapDelayMs = { doubleTapDelayMs },
                swipeHoldMs = { swipeHoldMs },
                activationAnimation = { activationAnimation },
                compoundTriggers = compoundKeys.mapNotNull { key ->
                    if (com.agupta07505.smartisland.model.CompoundStepKey
                            .elementIdOf(key) == element.id
                    ) {
                        com.agupta07505.smartisland.model.CompoundStepKey
                            .triggerOf(key)
                    } else {
                        null
                    }
                }.toSet(),
                twoFingerActions = twoFingerActions[element.id].orEmpty(),
                previewEnabled = settings.previewEnabled,
                twoFingerPreviewEnabled = twoFingerPreviewEnabled,
                previewDisplay = previewDisplay,
                accentColor = accentColor,
                onAction = { choice, compoundKey ->
                    onAction(choice, compoundKey)
                },
                onOpenMenu = { anchorX, anchorY, arcDrag ->
                    openMenu(element, anchorX, anchorY, screenWidth, screenHeight, arcDrag)
                },
                onArcDrag = { rawX, rawY -> menuView?.arcDragTo(rawX - menuOffsetX, rawY - menuOffsetY) },
                onArcRelease = { menuView?.arcRelease() },
                onArcCancel = { closeMenu() },
                onPositionChanged = onPositionChanged
            )
            view.tag = element
            runCatching { windowManager.addView(view, params) }
                .onSuccess {
                    views.add(view to params)
                    BatteryDiagnostics.registerWindow(view, BatterySurface.Elements, params)
                }
        }
        restartBurnInTimer()
    }

    fun invalidate() {
        lastState = null
    }

    fun removeAll() {
        closeMenu()
        // #19 : aucune bulle d'aperçu ne survit à l'arrêt
        // (urgence, écran éteint, arrêt du service).
        GesturePreviewBubbleHost.dismiss(context)
        removeElementViews()
        lastState = null
    }

    private fun removeElementViews() {
        cancelBurnInTick()
        gravityAnimator.cancel(restore = false)
        views.forEach { (view, _) ->
            view.rotation = 0f
            BatteryDiagnostics.unregisterWindow(view)
            runCatching { windowManager.removeView(view) }
        }
        views.clear()
    }

    /**
     * Gravité (1.3.0) : les éléments visibles tombent, rebondissent
     * puis reviennent se ranger. Aucune fenêtre nouvelle ; les
     * positions enregistrées ne changent pas.
     */
    fun playGravity(
        style: com.agupta07505.smartisland.model.GravityStyle,
        intensityPercent: Float
    ) {
        val metrics = context.resources.displayMetrics
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else null
        val screenWidth = bounds?.width() ?: metrics.widthPixels
        val screenHeight = bounds?.height() ?: metrics.heightPixels
        val targets = views.mapNotNull { (view, params) ->
            if (view.parent == null) null else GravityTarget(
                view = view,
                params = params,
                originX = params.x,
                originY = params.y,
                width = if (view.width > 0) view.width else params.width,
                height = if (view.height > 0) view.height else params.height
            )
        }
        gravityAnimator.play(targets, style, intensityPercent, screenWidth, screenHeight)
    }

    fun cancelGravity() = gravityAnimator.cancel(restore = true)

    private fun closeMenu() {
        menuHandler.removeCallbacks(menuAutoClose)
        menuView?.let { view ->
            BatteryDiagnostics.unregisterWindow(view)
            runCatching { windowManager.removeView(view) }
        }
        menuView = null
    }

    private fun openMenu(
        element: FloatingElement,
        anchorX: Float,
        anchorY: Float,
        screenWidth: Int,
        screenHeight: Int,
        arcDrag: Boolean
    ) {
        if (element.menuEntries.isEmpty()) return
        if (menuView != null && !arcDrag) {
            closeMenu()
            return
        }
        closeMenu()
        // BUG-005 : fenêtre bornée autour de l'ancre (rayon du menu +
        // marge), jamais plein écran tactile.
        val density = context.resources.displayMetrics.density
        val menuRadius = max(element.arcRadiusDp, 190f) * density
        val menuWidth = min(screenWidth, (menuRadius * 2).toInt())
        val menuHeight = min(screenHeight, (menuRadius * 2).toInt())
        menuOffsetX = (anchorX - menuWidth / 2f).toInt()
            .coerceIn(0, max(0, screenWidth - menuWidth))
        menuOffsetY = (anchorY - menuHeight / 2f).toInt()
            .coerceIn(0, max(0, screenHeight - menuHeight))
        val view = ElementMenuView(
            context = context,
            element = element,
            anchorX = anchorX - menuOffsetX,
            anchorY = anchorY - menuOffsetY,
            arcDrag = arcDrag,
            onAction = { choice ->
                closeMenu()
                onAction(choice, null)
            },
            onClose = { closeMenu() },
            vibration = { vibration },
            onNeedTouch = {
                // Sous-menu choisi au relâchement : le menu devient
                // tactile, borné, pour le second choix.
                menuView?.let { current ->
                    val currentParams = current.layoutParams as?
                        WindowManager.LayoutParams
                    if (currentParams != null) {
                        currentParams.flags = currentParams.flags and
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                        currentParams.flags = currentParams.flags or
                            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                        runCatching {
                            windowManager.updateViewLayout(current, currentParams)
                        }
                    }
                }
            }
        )
        val params = overlayParams(menuWidth, menuHeight, menuOffsetX, menuOffsetY)
        if (arcDrag) {
            // Maintien-glisser-relâcher : la fenêtre de l'élément,
            // qui a reçu ACTION_DOWN, garde tout le flux ; ce menu
            // borné ne fait que dessiner, jamais tactile.
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        } else {
            params.flags = params.flags or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                BatteryDiagnostics.registerWindow(view, BatterySurface.Elements, params)
                menuView = view
                menuHandler.postDelayed(menuAutoClose, if (arcDrag) 15_000L else 20_000L)
            }
    }

    private fun overlayParams(
        width: Int,
        height: Int,
        x: Int,
        y: Int
    ): WindowManager.LayoutParams = WindowManager.LayoutParams(
        width,
        height,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        this.x = x
        this.y = y
    }
}

private class ElementView(
    context: Context,
    private val element: FloatingElement,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val params: WindowManager.LayoutParams,
    private val windowManager: WindowManager,
    private val vibration: () -> Boolean,
    private val magneticSnap: () -> Boolean = { false },
    private val doubleTapDelayMs: () -> Float = { 320f },
    private val swipeHoldMs: () -> Float = { 350f },
    private val activationAnimation: () -> com.agupta07505.smartisland.model.GestureAnimation =
        { com.agupta07505.smartisland.model.GestureAnimation.HALO },
    /** Étapes composées utilisant cet élément (idée 33). */
    private val compoundTriggers: Set<com.agupta07505.smartisland.model.GestureTrigger> =
        emptySet(),
    /** Actions deux doigts armées sur cet élément (idée 34). */
    private val twoFingerActions: Map<
        com.agupta07505.smartisland.model.TwoFingerGesture,
        GestureActionChoice> = emptyMap(),
    /** #19 : aperçu des gestes de cet élément, désactivé par défaut. */
    private val previewEnabled: Boolean = false,
    private val twoFingerPreviewEnabled: Boolean = false,
    private val previewDisplay:
        com.agupta07505.smartisland.model.GesturePreviewDisplay =
        com.agupta07505.smartisland.model.GesturePreviewDisplay.ICON_TEXT,
    private val accentColor: Int = 0xFF38BDF8.toInt(),
    private val onAction: (GestureActionChoice, String?) -> Unit,
    private val onOpenMenu: (Float, Float, Boolean) -> Unit,
    private val onArcDrag: (Float, Float) -> Unit,
    private val onArcRelease: () -> Unit,
    private val onArcCancel: () -> Unit = {},
    private val onPositionChanged: (FloatingElement, Float, Float) -> Unit
) : View(context) {

    private val density = resources.displayMetrics.density

    // Icône de pack de l'élément (idée 45) : lue une fois, paresseusement
    // au premier dessin, seulement si les icônes personnalisées sont
    // activées et qu'un choix existe ; null = glyphe vectoriel habituel.
    private val customIconBitmap: android.graphics.Bitmap? by lazy {
        if (element.customIconPackPackage.isBlank() ||
            element.customIconDrawableName.isBlank()
        ) {
            null
        } else {
            com.agupta07505.smartisland.util.IconPacks.elementIcon(
                context, ToolsStore.load(context),
                element.customIconPackPackage,
                element.customIconDrawableName
            )?.let { drawable ->
                runCatching {
                    val size = (56f * density).toInt().coerceIn(24, 192)
                    android.graphics.Bitmap.createBitmap(
                        size, size, android.graphics.Bitmap.Config.ARGB_8888
                    ).also { bitmap ->
                        drawable.setBounds(0, 0, size, size)
                        drawable.draw(android.graphics.Canvas(bitmap))
                    }
                }.getOrNull()
            }
        }
    }
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.WHITE
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.1f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 13f * density
        textAlign = Paint.Align.CENTER
    }

    private var downRawX = 0f
    private var downRawY = 0f
    private var downTime = 0L
    private var startParamsX = 0
    private var startParamsY = 0
    private var dragging = false
    private var longFired = false
    private var swipeFired = false
    private var arcOpened = false
    private var orbitOpened = false
    // BUG-086 : déplacement de la bulle armé seulement après un
    // maintien immobile plus long que celui du menu.
    private var orbitMoveArmed = false
    private var orbitMaxDistanceDp = 0f
    private var snapped = false
    private var pendingTapAtMs = 0L
    private var swipeCandidate: GestureActionChoice? = null
    private var swipeCandidateTrigger: ElementMenuTrigger? = null
    private var swipeHoldArmed = false
    private var swipeHoldTrigger =
        com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD
    private var swipeHoldAnchorX = 0f
    private var swipeHoldAnchorY = 0f

    // #19 : aperçu et exploration des gestes d'élément, désactivé
    // par défaut. Activé (boutons/barres seulement, les poignées
    // arc/dock gardent leur menu visuel), la bulle montre le
    // candidat pendant le glissé, l'action part au relâchement, et
    // relâcher sur l'élément après un vrai glissé annule tout.
    // Appui et double appui inchangés ; appui long montré avec sa
    // progression, déclenché à l'échéance comme avant.
    private val previewActive: Boolean
        get() = previewEnabled && !element.isHandle && !element.isOrbitBubble
    private var previewBubble: GesturePreviewBubble? = null
    private var previewKey: String? = null
    private var previewTools:
        com.agupta07505.smartisland.model.ToolsSettings? = null
    private var maxDistancePx = 0f
    private var holdReady = false
    private var holdConsumed = false
    private var holdStartTime = 0L
    private var longPressPreviewActive = false

    private fun dismissPreview() {
        previewBubble = null
        previewKey = null
        handler.removeCallbacks(holdPreviewTick)
        handler.removeCallbacks(longPressPreviewTick)
        longPressPreviewActive = false
        GesturePreviewBubbleHost.dismiss(context)
    }

    /** Affiche la bulle pour ce candidat ; re-résolue si elle change. */
    private fun showPreview(
        choice: GestureActionChoice?,
        trigger: com.agupta07505.smartisland.model.GestureTrigger?,
        compoundOnly: Boolean,
        titleOverride: String?,
        armed: Boolean,
        progress: Float?,
        rawX: Float,
        rawY: Float
    ) {
        val key = listOf(
            choice?.action?.name, choice?.target, choice?.label,
            trigger?.name, compoundOnly, titleOverride,
            previewDisplay.name
        ).joinToString("|")
        if (key != previewKey || previewBubble == null) {
            previewKey = key
            val tools = previewTools ?: ToolsStore.load(context)
                .also { previewTools = it }
            previewBubble = GesturePreviewResolver.resolve(
                context = context,
                tools = tools,
                choice = choice?.takeIf {
                    it.action != GestureAction.NONE
                },
                trigger = trigger,
                compoundOnly = compoundOnly,
                display = previewDisplay,
                titleOverride = titleOverride
            )
        }
        val bubble = previewBubble ?: return
        GesturePreviewBubbleHost.show(
            context, bubble.copy(armed = armed, progress = progress),
            accentColor, rawX, rawY, screenWidth
        )
    }

    private fun hasLongDistance(): Boolean =
        element.swipeLong.action != GestureAction.NONE ||
            hasCompound(
                com.agupta07505.smartisland.model.GestureTrigger.SWIPE_LONG
            ) ||
            (element.menuTrigger == ElementMenuTrigger.SwipeLong &&
                element.menuEntries.isNotEmpty())

    private fun menuTitle(): String =
        context.getString(
            com.agupta07505.smartisland.R.string.gesture_preview_menu
        )

    /** Candidat du glissé en cours, affiché dans la bulle. */
    private fun updateSwipePreview(dx: Float, dy: Float, rawX: Float, rawY: Float) {
        if (!previewActive || swipeFired || longFired || dragging) return
        if (holdReady) {
            val menu = element.menuTrigger == ElementMenuTrigger.SwipeHold &&
                element.menuEntries.isNotEmpty()
            val directional = holdChoice(swipeHoldTrigger)
            val useDirectional =
                directional.action != GestureAction.NONE ||
                    hasCompound(swipeHoldTrigger)
            val trigger = if (useDirectional) {
                swipeHoldTrigger
            } else {
                com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD
            }
            showPreview(
                choice = if (menu) {
                    null
                } else if (useDirectional) {
                    directional
                } else {
                    element.swipeHold
                },
                trigger = trigger,
                compoundOnly = !menu && hasCompound(trigger) &&
                    (if (useDirectional) directional else element.swipeHold)
                        .action == GestureAction.NONE,
                titleOverride = if (menu) menuTitle() else null,
                armed = true, progress = null, rawX = rawX, rawY = rawY
            )
            return
        }
        val distance = hypot(dx, dy)
        if (distance <=
            com.agupta07505.smartisland.model.GesturePreviewDecision
                .ELEMENT_SLOP_DP * density
        ) {
            if (!longPressPreviewActive) dismissPreview()
            return
        }
        val direction = directionTrigger(dx, dy)
        val directionChoice = directionChoice(direction)
        val directionGestureTrigger =
            gestureTriggerOf(direction)
        val hasDirection =
            (element.menuTrigger == direction &&
                element.menuEntries.isNotEmpty()) ||
                directionChoice.action != GestureAction.NONE ||
                hasCompound(directionGestureTrigger)
        val candidate =
            com.agupta07505.smartisland.model.GesturePreviewDecision
                .elementCandidate(
                    dx, dy, density, directionGestureTrigger,
                    hasDirection, hasLongDistance()
                )
        when (candidate) {
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_LONG -> {
                val menu = element.menuTrigger ==
                    ElementMenuTrigger.SwipeLong &&
                    element.menuEntries.isNotEmpty()
                showPreview(
                    choice = if (menu) null else element.swipeLong,
                    trigger = candidate,
                    compoundOnly = !menu &&
                        element.swipeLong.action == GestureAction.NONE &&
                        hasCompound(candidate),
                    titleOverride = if (menu) menuTitle() else null,
                    armed = true, progress = null,
                    rawX = rawX, rawY = rawY
                )
            }
            null -> showPreview(
                choice = null, trigger = directionGestureTrigger,
                compoundOnly = false, titleOverride = null,
                armed = false, progress = null, rawX = rawX, rawY = rawY
            )
            else -> {
                val menu = element.menuTrigger == direction &&
                    element.menuEntries.isNotEmpty()
                showPreview(
                    choice = if (menu) null else directionChoice,
                    trigger = candidate,
                    compoundOnly = !menu &&
                        directionChoice.action == GestureAction.NONE &&
                        hasCompound(candidate),
                    titleOverride = if (menu) menuTitle() else null,
                    armed = com.agupta07505.smartisland.model
                        .GesturePreviewDecision.elementArmed(
                            candidate, dx, dy, density, hasLongSwipe()
                        ),
                    progress = null, rawX = rawX, rawY = rawY
                )
            }
        }
    }

    /** Progression du maintien dans la bulle, pendant le geste seul. */
    private val holdPreviewTick = object : Runnable {
        override fun run() {
            if (!previewActive || !swipeHoldArmed || holdReady) return
            val durationMs = swipeHoldMs().toLong().coerceIn(80L, 2000L)
            val elapsed = android.os.SystemClock.uptimeMillis() -
                holdStartTime
            val menu = element.menuTrigger == ElementMenuTrigger.SwipeHold &&
                element.menuEntries.isNotEmpty()
            val directional = holdChoice(swipeHoldTrigger)
            val useDirectional =
                directional.action != GestureAction.NONE ||
                    hasCompound(swipeHoldTrigger)
            val trigger = if (useDirectional) {
                swipeHoldTrigger
            } else {
                com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD
            }
            showPreview(
                choice = if (menu) {
                    null
                } else if (useDirectional) {
                    directional
                } else {
                    element.swipeHold
                },
                trigger = trigger,
                compoundOnly = !menu && hasCompound(trigger) &&
                    (if (useDirectional) directional else element.swipeHold)
                        .action == GestureAction.NONE,
                titleOverride = if (menu) menuTitle() else null,
                armed = false,
                progress = (elapsed.toFloat() / durationMs)
                    .coerceIn(0f, 1f),
                rawX = lastRawMoveX, rawY = lastRawMoveY
            )
            if (elapsed < durationMs) {
                handler.postDelayed(this, 50L)
            }
        }
    }

    /** Vrai si l'appui long déclenchera quelque chose (pas le déplacement). */
    private fun longPressWillFire(): Boolean =
        (element.menuTrigger == ElementMenuTrigger.LongPress &&
            element.menuEntries.isNotEmpty()) ||
            hasCompound(
                com.agupta07505.smartisland.model.GestureTrigger.LONG_PRESS
            ) ||
            (!element.movable &&
                (element.longPress.action != GestureAction.NONE ||
                    element.menuEntries.isNotEmpty()))

    private val longPressPreviewTick = object : Runnable {
        override fun run() {
            if (!previewActive || longFired || swipeFired || dragging ||
                maxDistancePx >
                com.agupta07505.smartisland.model.GesturePreviewDecision
                    .ELEMENT_SLOP_DP * density
            ) {
                longPressPreviewActive = false
                return
            }
            longPressPreviewActive = true
            val menu = element.menuEntries.isNotEmpty() &&
                (element.menuTrigger == ElementMenuTrigger.LongPress ||
                    (!element.movable &&
                        element.longPress.action == GestureAction.NONE &&
                        !hasCompound(
                            com.agupta07505.smartisland.model
                                .GestureTrigger.LONG_PRESS
                        )))
            val elapsed = android.os.SystemClock.uptimeMillis() - downTime
            showPreview(
                choice = if (menu) null else element.longPress,
                trigger = com.agupta07505.smartisland.model
                    .GestureTrigger.LONG_PRESS,
                compoundOnly = !menu &&
                    element.longPress.action == GestureAction.NONE &&
                    hasCompound(
                        com.agupta07505.smartisland.model
                            .GestureTrigger.LONG_PRESS
                    ),
                titleOverride = if (menu) menuTitle() else null,
                armed = false,
                progress = (elapsed.toFloat() / 420f).coerceIn(0f, 1f),
                rawX = downRawX, rawY = downRawY
            )
            if (elapsed < 420L) handler.postDelayed(this, 50L)
        }
    }

    // Glissé long (temps) des boutons : même durée réglable que les
    // gestes de bord (BUG-019), fournie par l'hôte, 80 à 2000 ms.
    // Le doigt doit rester quasi immobile autour de l'ancre ; bouger
    // de plus de 30 dp réarme, pour ne pas déclencher en pleine
    // course, surtout aux durées courtes.
    private fun armSwipeHold(rawX: Float, rawY: Float) {
        swipeHoldAnchorX = rawX
        swipeHoldAnchorY = rawY
        swipeHoldArmed = true
        holdStartTime = android.os.SystemClock.uptimeMillis()
        handler.removeCallbacks(swipeHoldRunnable)
        val durationMs = swipeHoldMs().toLong().coerceIn(80L, 2000L)
        handler.postDelayed(swipeHoldRunnable, durationMs)
        if (previewActive) {
            handler.removeCallbacks(holdPreviewTick)
            handler.postDelayed(holdPreviewTick, 50L)
        }
    }
    private val swipeHoldRunnable = Runnable {
        swipeHoldArmed = false
        handler.removeCallbacks(holdPreviewTick)
        if (swipeFired || dragging) return@Runnable
        if (previewActive) {
            // #19 : maintien armé, il part au relâchement hors de
            // l'élément ; relâcher sur l'élément ou bouger
            // franchement annule. La bulle le montre armé.
            holdReady = true
            handler.removeCallbacks(longPressRunnable)
            handler.removeCallbacks(longPressPreviewTick)
            longPressPreviewActive = false
            updateSwipePreview(
                lastRawMoveX - downRawX, lastRawMoveY - downRawY,
                lastRawMoveX, lastRawMoveY
            )
            return@Runnable
        }
        swipeFired = true
        handler.removeCallbacks(longPressRunnable)
        haptic()
        if (element.menuTrigger == ElementMenuTrigger.SwipeHold &&
            element.menuEntries.isNotEmpty()
        ) {
            openMenu(arcDrag = false)
        } else {
            val directional = holdChoice(swipeHoldTrigger)
            val useDirectional = directional.action != GestureAction.NONE ||
                hasCompound(swipeHoldTrigger)
            if (useDirectional || element.swipeHold.action != GestureAction.NONE ||
                hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD)
            ) {
                fireAction(
                    if (useDirectional) directional else element.swipeHold,
                    trigger = if (useDirectional) swipeHoldTrigger
                    else com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD
                )
            }
        }
    }
    private val pendingTapRunnable = Runnable {
        pendingTapAtMs = 0L
        performTap()
    }

    // Deux doigts (idée 34) : engagé seulement si rien n'a encore
    // déclenché (ni déplacement, ni menu d'arc ouvert, ni glissé) ;
    // à l'engagement, minuteurs un doigt coupés. Le menu ouvert
    // (fenêtre séparée) n'est pas concerné.
    private val twoFingerPreview = TwoFingerPreviewBubble(
        context = context,
        accentColor = { accentColor },
        display = { previewDisplay },
        screenWidth = { screenWidth }
    )
    private val twoFinger = TwoFingerTracker(
        density = resources.displayMetrics.density,
        actions = { twoFingerActions },
        onEngage = {
            handler.removeCallbacks(longPressRunnable)
            handler.removeCallbacks(orbitMoveRunnable)
            orbitMoveArmed = false
            handler.removeCallbacks(swipeHoldRunnable)
            handler.removeCallbacks(pendingTapRunnable)
            pendingTapAtMs = 0L
            swipeHoldArmed = false
            holdReady = false
            swipeCandidate = null
            swipeCandidateTrigger = null
            dismissPreview()
        },
        onRecognized = { _, choice ->
            haptic()
            fireAction(choice, twoFinger = true)
        },
        previewEnabled = { twoFingerPreviewEnabled },
        onPreview = { candidate, choice, armed, rawX, rawY ->
            twoFingerPreview.onPreview(candidate, choice, armed, rawX, rawY)
        }
    )
    private var lastRawMoveX = 0f
    private var lastRawMoveY = 0f

    private val longPressRunnable = Runnable {
        if (dragging || swipeFired) return@Runnable
        dismissPreview()
        if (element.isOrbitBubble && element.menuEntries.isNotEmpty()) {
            val (_, action) =
                com.agupta07505.smartisland.model.OrbitBubbleGestureRules
                    .onMenuHoldElapsed(
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.State(
                                menuOpened = orbitOpened,
                                moveArmed = orbitMoveArmed,
                                dragging = dragging,
                                maxDistanceDp = orbitMaxDistanceDp
                            ),
                        hasMenuEntries = true
                    )
            if (action ==
                com.agupta07505.smartisland.model.OrbitBubbleGestureRules
                    .Action.OpenMenu
            ) {
                orbitOpened = true
                longFired = true
                haptic()
                openMenu(arcDrag = true)
            }
            return@Runnable
        }
        if (element.isOrbitBubble && element.movable &&
            element.menuEntries.isEmpty()
        ) {
            // Pas de menu à ouvrir : le déplacement attend quand
            // même le délai long armé par orbitMoveRunnable.
            return@Runnable
        }
        if (element.menuTrigger == ElementMenuTrigger.LongPress &&
            element.menuEntries.isNotEmpty() && !element.isHandle
        ) {
            longFired = true
            haptic()
            openMenu(arcDrag = false)
        } else if (hasCompound(
                com.agupta07505.smartisland.model.GestureTrigger.LONG_PRESS
            ) && !element.isHandle
        ) {
            // Étape composée en appui long : elle prime sur le
            // déplacement, sinon elle ne pourrait jamais partir.
            longFired = true
            haptic()
            fireAction(
                element.longPress,
                trigger = com.agupta07505.smartisland.model.GestureTrigger.LONG_PRESS
            )
        } else if (element.movable && !element.isHandle) {
            revealFromRetracted()
            dragging = true
            haptic()
            invalidate()
        } else if (element.longPress.action != GestureAction.NONE) {
            longFired = true
            haptic()
            fireAction(
                element.longPress,
                trigger = com.agupta07505.smartisland.model.GestureTrigger.LONG_PRESS
            )
        } else if (element.menuEntries.isNotEmpty()) {
            longFired = true
            haptic()
            openMenu(arcDrag = false)
        }
    }

    /**
     * BUG-086 : le maintien immobile a duré assez longtemps pour
     * dépasser le menu. On ferme le menu, on signale l'armement par
     * contour + vibration, et seul le glisser suivant déplace.
     */
    private val orbitMoveRunnable = Runnable {
        if (!element.isOrbitBubble || !element.movable) return@Runnable
        val (_, action) =
            com.agupta07505.smartisland.model.OrbitBubbleGestureRules
                .onMoveHoldElapsed(
                    com.agupta07505.smartisland.model
                        .OrbitBubbleGestureRules.State(
                            menuOpened = orbitOpened,
                            moveArmed = orbitMoveArmed,
                            dragging = dragging,
                            maxDistanceDp = orbitMaxDistanceDp
                        ),
                    movable = true
                )
        if (action !=
            com.agupta07505.smartisland.model.OrbitBubbleGestureRules
                .Action.ArmMove
        ) {
            return@Runnable
        }
        orbitOpened = false
        orbitMoveArmed = true
        longFired = true
        onArcCancel()
        revealFromRetracted()
        // Nouvelle ancre : le déplacement part d'ici, sans saut dû
        // aux micro-mouvements du maintien.
        downRawX = lastRawMoveX
        downRawY = lastRawMoveY
        startParamsX = params.x
        startParamsY = params.y
        orbitMaxDistanceDp = 0f
        haptic()
        invalidate()
    }

    // BUG-085 (élément rétractable au bord, bouton impossible à
    // cliquer) : la fenêtre rétractée reste entièrement à l'écran,
    // bornée à une bande tactile de 28 dp dont 18 dp dessinés.
    // Elle ne bouge jamais pendant un toucher : le dépliage attend
    // le relâchement ou l'annulation, donc le clic arrive entier.
    private val fullWidthPx: Int = params.width
    private var homeX: Int = params.x
    private var retracted: Boolean = false
    private var retractedDrawOffsetX: Int = 0

    private fun updateWindowLayout() {
        runCatching {
            windowManager.updateViewLayout(this, params)
            BatteryDiagnostics.onWindowUpdateLayout(
                this, BatterySurface.Elements, params
            )
        }
    }

    private val autoHideRunnable = Runnable {
        // BUG-006 : rétractable au bord ET semi-transparent, combinables.
        if (element.autoHideFade || element.autoHide) {
            alpha = (element.autoHideOpacityPercent / 100f).coerceIn(0.05f, 0.9f)
        }
        if (element.autoHideEdge && !element.isHandle && !retracted) {
            homeX = params.x
            val geometry = RetractableElementRules.geometry(
                screenWidth = screenWidth,
                fullWidth = fullWidthPx,
                homeX = homeX,
                density = density
            )
            params.x = geometry.windowX
            params.width = geometry.windowWidth
            retractedDrawOffsetX = geometry.drawOffsetX
            retracted = true
            translationX = 0f
            translationY = 0f
            updateWindowLayout()
            invalidate()
        }
    }

    /** Réveil visuel seul, sans toucher à la géométrie. */
    private fun wakeFromAutoHide() {
        alpha = 1f
    }

    /** Déplie après la fin du toucher, jamais pendant. */
    private fun revealFromRetracted() {
        alpha = 1f
        if (!retracted) return
        retracted = false
        retractedDrawOffsetX = 0
        params.width = fullWidthPx
        params.x = homeX.coerceIn(0, max(0, screenWidth - fullWidthPx))
        updateWindowLayout()
        invalidate()
    }

    init {
        alpha = 1f
        scheduleAutoHide()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(orbitMoveRunnable)
        handler.removeCallbacks(autoHideRunnable)
        handler.removeCallbacks(pendingTapRunnable)
        handler.removeCallbacks(swipeHoldRunnable)
        dismissPreview()
        twoFingerPreview.dismiss()
        super.onDetachedFromWindow()
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(autoHideRunnable)
        if (element.autoHide || element.autoHideEdge || element.autoHideFade) {
            handler.postDelayed(
                autoHideRunnable,
                (element.autoHideDelaySec * 1000f).toLong().coerceIn(2_000L, 60_000L)
            )
        }
    }

    private fun haptic() {
        // Motifs haptiques actifs : l'exécuteur joue le motif de
        // l'action, pas de double vibration ici.
        if (vibration() &&
            !com.agupta07505.smartisland.util.HapticPatterns.enabled(context)
        ) {
            com.agupta07505.smartisland.util.VibrationGate.perform(
                this, HapticFeedbackConstants.VIRTUAL_KEY, "élément flottant"
            )
        }
    }

    private fun openMenu(arcDrag: Boolean) {
        dismissPreview()
        onOpenMenu(
            (if (retracted) homeX else params.x) + fullWidthPx / 2f,
            params.y + height / 2f,
            arcDrag
        )
    }

    private fun hasCompound(
        trigger: com.agupta07505.smartisland.model.GestureTrigger
    ): Boolean = trigger in compoundTriggers

    private fun fireAction(
        choice: GestureActionChoice,
        doubleTap: Boolean = false,
        trigger: com.agupta07505.smartisland.model.GestureTrigger? = null,
        twoFinger: Boolean = false
    ) {
        dismissPreview()
        val loaded = ElementsStore.load(context)
        val feedback = ToolsStore.load(context).visualFeedback
        EdgeGestureFeedback.showAt(
            context,
            params.x + width / 2f,
            params.y + height / 2f,
            element.colorArgb.toInt(),
            // Relu au déclenchement, comme les gestes de bord (idée 36 :
            // exception élément/surface, famille, commun, historique).
            if (twoFinger) {
                feedback.resolve(
                    FeedbackFamily.TwoFinger,
                    legacy = loaded.animationFor(element),
                    specific = feedback.twoFingerSurfaceOverride(
                        com.agupta07505.smartisland.model.TwoFingerSurfaceKey
                            .element(element.id)
                    )
                )
            } else {
                feedback.resolve(
                    FeedbackFamily.Elements,
                    legacy = loaded.activationAnimation,
                    specific = element.animationOverride
                )
            },
            // BUG-038 : style distinct seulement au double tap.
            if (doubleTap) {
                loaded.doubleTapAnimationFor(element)
            } else {
                com.agupta07505.smartisland.model.DoubleTapAnimation.Same
            }
        )
        onAction(
            choice,
            trigger?.let {
                com.agupta07505.smartisland.model.CompoundStepKey
                    .element(element.id, it)
            }
        )
    }

    private fun performTap() {
        when {
            element.isHandle -> openMenu(arcDrag = false)
            element.menuTrigger == ElementMenuTrigger.Tap &&
                element.menuEntries.isNotEmpty() -> openMenu(arcDrag = false)
            element.tap.action != GestureAction.NONE ||
                hasCompound(com.agupta07505.smartisland.model.GestureTrigger.TAP) ->
                fireAction(
                    element.tap,
                    trigger = com.agupta07505.smartisland.model.GestureTrigger.TAP
                )
            element.menuTrigger == ElementMenuTrigger.Auto &&
                element.menuEntries.isNotEmpty() &&
                element.menuStyle != ElementMenuStyle.None -> openMenu(arcDrag = false)
            else -> Unit
        }
    }

    private fun directionTrigger(dx: Float, dy: Float): ElementMenuTrigger = when {
        abs(dx) > abs(dy) && dx > 0 -> ElementMenuTrigger.SwipeRight
        abs(dx) > abs(dy) -> ElementMenuTrigger.SwipeLeft
        dy > 0 -> ElementMenuTrigger.SwipeDown
        else -> ElementMenuTrigger.SwipeUp
    }

    private fun directionChoice(trigger: ElementMenuTrigger): GestureActionChoice =
        when (trigger) {
            ElementMenuTrigger.SwipeRight -> element.swipeRight
            ElementMenuTrigger.SwipeLeft -> element.swipeLeft
            ElementMenuTrigger.SwipeDown -> element.swipeDown
            else -> element.swipeUp
        }

    private fun gestureTriggerOf(
        trigger: ElementMenuTrigger
    ): com.agupta07505.smartisland.model.GestureTrigger = when (trigger) {
        ElementMenuTrigger.SwipeUp ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_UP
        ElementMenuTrigger.SwipeDown ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_DOWN
        ElementMenuTrigger.SwipeLeft ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_LEFT
        ElementMenuTrigger.SwipeRight ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_RIGHT
        ElementMenuTrigger.SwipeLong ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_LONG
        ElementMenuTrigger.SwipeHold ->
            com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD
        ElementMenuTrigger.DoubleTap ->
            com.agupta07505.smartisland.model.GestureTrigger.DOUBLE_TAP
        ElementMenuTrigger.LongPress ->
            com.agupta07505.smartisland.model.GestureTrigger.LONG_PRESS
        else -> com.agupta07505.smartisland.model.GestureTrigger.TAP
    }

    private fun holdChoice(
        trigger: com.agupta07505.smartisland.model.GestureTrigger
    ): GestureActionChoice = when (trigger) {
        com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_LEFT ->
            element.swipeHoldLeft
        com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_RIGHT ->
            element.swipeHoldRight
        com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_UP ->
            element.swipeHoldUp
        com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_DOWN ->
            element.swipeHoldDown
        else -> element.swipeHold
    }

    private fun hasAnyHold(): Boolean =
        element.swipeHold.action != GestureAction.NONE ||
            element.swipeHoldLeft.action != GestureAction.NONE ||
            element.swipeHoldRight.action != GestureAction.NONE ||
            element.swipeHoldUp.action != GestureAction.NONE ||
            element.swipeHoldDown.action != GestureAction.NONE ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD) ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_LEFT) ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_RIGHT) ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_UP) ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_HOLD_DOWN)

    private fun hasLongSwipe(): Boolean =
        element.swipeLong.action != GestureAction.NONE ||
            hasAnyHold() ||
            hasCompound(com.agupta07505.smartisland.model.GestureTrigger.SWIPE_LONG) ||
            element.menuTrigger == ElementMenuTrigger.SwipeLong ||
            element.menuTrigger == ElementMenuTrigger.SwipeHold

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val opacity = (element.opacityPercent / 100f).coerceIn(0.15f, 1f)
        fillPaint.color = element.colorArgb.toInt()
        fillPaint.alpha = (255 * opacity).toInt()
        strokePaint.alpha = (140 * opacity).toInt()
        val drawWidth = if (retracted) fullWidthPx else width
        val drawOffset = if (retracted) retractedDrawOffsetX.toFloat() else 0f
        val rect = RectF(
            drawOffset + strokePaint.strokeWidth,
            strokePaint.strokeWidth,
            drawOffset + drawWidth - strokePaint.strokeWidth,
            height - strokePaint.strokeWidth
        )
        val radius = when (element.shape) {
            ElementShape.Circle -> min(drawWidth, height) / 2f
            ElementShape.Pill -> min(drawWidth, height) / 2f
            ElementShape.Rounded -> 16f * density
            ElementShape.Square -> 6f * density
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        if (snapped || orbitMoveArmed ||
            (element.isOrbitBubble && dragging)
        ) {
            val snapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.4f * density
                // Orange = déplacement armé, en attente du glisser ;
                // cyan = déplacement en cours ou aimantation.
                color = if (orbitMoveArmed) {
                    Color.rgb(255, 176, 64)
                } else {
                    Color.rgb(64, 224, 255)
                }
            }
            canvas.drawRoundRect(rect, radius, radius, snapPaint)
        } else {
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        glyphPaint.alpha = (255 * opacity).toInt()
        textPaint.alpha = (255 * opacity).toInt()

        if (element.isHandle) {
            drawChevron(canvas)
            return
        }
        val showLabel = element.isBar && element.name.isNotBlank()
        val iconCx = drawOffset +
            if (showLabel) 26f * density else drawWidth / 2f
        val customBitmap = customIconBitmap
        if (customBitmap != null) {
            val side = min(drawWidth, height) * 0.72f
            iconPaint.alpha = (255 * opacity).toInt()
            canvas.drawBitmap(
                customBitmap, null,
                RectF(
                    iconCx - side / 2f, height / 2f - side / 2f,
                    iconCx + side / 2f, height / 2f + side / 2f
                ),
                iconPaint
            )
        } else {
            drawGlyph(canvas, element.icon, iconCx, height / 2f, min(drawWidth, height) * 0.30f)
        }
        if (showLabel) {
            val labelX = drawOffset + (drawWidth + 34f * density) / 2f
            val baseline = height / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(element.name.take(18), labelX, baseline, textPaint)
        }
    }

    private fun drawChevron(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val s = min(width, height) * 0.26f
        val direction = if (element.edge == ElementEdge.Left) 1f else -1f
        val path = Path().apply {
            moveTo(cx - direction * s * 0.5f, cy - s)
            lineTo(cx + direction * s * 0.5f, cy)
            lineTo(cx - direction * s * 0.5f, cy + s)
        }
        canvas.drawPath(path, glyphPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Deux doigts d'abord : consommé = la logique un doigt ne
        // voit rien (ni tap, ni déplacement, ni menu).
        if (event.actionMasked == MotionEvent.ACTION_MOVE) {
            lastRawMoveX = event.rawX
            lastRawMoveY = event.rawY
        }
        val canEngageTwoFinger = !dragging && !longFired && !swipeFired &&
            !arcOpened && !orbitOpened && !orbitMoveArmed &&
            hypot(lastRawMoveX - downRawX, lastRawMoveY - downRawY) <
            48f * density
        if (twoFinger.onTouch(event, canEngageTwoFinger)) {
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                revealFromRetracted()
                scheduleAutoHide()
            }
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                wakeFromAutoHide()
                handler.removeCallbacks(autoHideRunnable)
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawMoveX = event.rawX
                lastRawMoveY = event.rawY
                downTime = event.eventTime
                startParamsX = if (retracted) homeX else params.x
                startParamsY = params.y
                dragging = false
                longFired = false
                swipeFired = false
                arcOpened = false
                orbitOpened = false
                orbitMoveArmed = false
                orbitMaxDistanceDp = 0f
                swipeCandidate = null
                swipeCandidateTrigger = null
                handler.removeCallbacks(swipeHoldRunnable)
                swipeHoldArmed = false
                maxDistancePx = 0f
                holdReady = false
                holdConsumed = false
                previewTools = null
                dismissPreview()
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(orbitMoveRunnable)
                handler.postDelayed(
                    longPressRunnable,
                    if (element.isOrbitBubble) {
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules
                            .menuHoldDelayMs(element.orbitHoldMs)
                    } else {
                        420L
                    }
                )
                if (element.isOrbitBubble && element.movable) {
                    handler.postDelayed(
                        orbitMoveRunnable,
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.moveHoldDelayMs(
                                element.orbitHoldMs,
                                element.orbitMoveHoldMs
                            )
                    )
                }
                if (previewActive && longPressWillFire()) {
                    handler.postDelayed(longPressPreviewTick, 180L)
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                val distance = hypot(dx, dy)
                if (element.isHandle && element.handleMode == ElementHandleMode.Arc) {
                    val inward = if (element.edge == ElementEdge.Left) dx else -dx
                    if (!arcOpened && inward > 18f * density) {
                        arcOpened = true
                        handler.removeCallbacks(longPressRunnable)
                        haptic()
                        openMenu(arcDrag = true)
                    }
                    if (arcOpened) onArcDrag(event.rawX, event.rawY)
                    return true
                }
                if (element.isOrbitBubble && !dragging) {
                    val (nextState, action) =
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.onMove(
                                com.agupta07505.smartisland.model
                                    .OrbitBubbleGestureRules.State(
                                        menuOpened = orbitOpened,
                                        moveArmed = orbitMoveArmed,
                                        dragging = false,
                                        maxDistanceDp = orbitMaxDistanceDp
                                    ),
                                distanceDp = distance / density,
                                hasMenuEntries =
                                    element.menuEntries.isNotEmpty()
                            )
                    orbitMaxDistanceDp = nextState.maxDistanceDp
                    when (action) {
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.Action.OpenMenu -> {
                            // Glissé simple : menu radial, jamais
                            // déplacement de la bulle.
                            orbitOpened = true
                            longFired = true
                            handler.removeCallbacks(longPressRunnable)
                            handler.removeCallbacks(orbitMoveRunnable)
                            haptic()
                            openMenu(arcDrag = true)
                            onArcDrag(event.rawX, event.rawY)
                        }
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.Action.DragMenu -> {
                            if (orbitMaxDistanceDp >
                                com.agupta07505.smartisland.model
                                    .OrbitBubbleGestureRules.MENU_SLOP_DP
                            ) {
                                // Geste parti vers le menu : il ne
                                // se convertira pas en déplacement.
                                handler.removeCallbacks(orbitMoveRunnable)
                            }
                            onArcDrag(event.rawX, event.rawY)
                        }
                        com.agupta07505.smartisland.model
                            .OrbitBubbleGestureRules.Action.StartMove -> {
                            orbitMoveArmed = false
                            dragging = true
                            // Compense le seuil franchi : la bulle
                            // ne saute pas de 18 dp au premier pas.
                            startParamsX -= dx.toInt()
                            startParamsY -= dy.toInt()
                            invalidate()
                            // Tombe dans le déplacement ci-dessous.
                        }
                        else -> return true
                    }
                    if (!dragging) return true
                }
                if (dragging) {
                    var nextX = (startParamsX + dx.toInt())
                        .coerceIn(0, max(0, screenWidth - fullWidthPx))
                    var nextY = (startParamsY + dy.toInt())
                        .coerceIn(0, max(0, screenHeight - height))
                    snapped = false
                    if (magneticSnap()) {
                        val threshold = (14f * density).toInt()
                        val grid = max(8, (24f * density).toInt())
                        fun snapAxis(value: Int, size: Int, screen: Int): Int {
                            val targets = mutableListOf(0, screen - size, (screen - size) / 2)
                            var gridTarget = 0
                            while (gridTarget <= screen - size) {
                                targets += gridTarget
                                gridTarget += grid
                            }
                            val best = targets.minByOrNull { abs(it - value) }
                            return if (best != null && abs(best - value) <= threshold) {
                                snapped = true
                                best
                            } else {
                                value
                            }
                        }
                        nextX = snapAxis(nextX, fullWidthPx, screenWidth)
                        nextY = snapAxis(nextY, height, screenHeight)
                    }
                    params.x = nextX
                    params.y = nextY
                    runCatching {
                windowManager.updateViewLayout(this, params)
                BatteryDiagnostics.onWindowUpdateLayout(this, BatterySurface.Elements, params)
            }
                    invalidate()
                    return true
                }
                maxDistancePx = max(maxDistancePx, distance)
                if (previewActive && !swipeFired && !longFired) {
                    // #19 : rien ne part pendant le déplacement.
                    // La bulle montre le candidat et son armement,
                    // le maintien s'arme puis attend le relâchement,
                    // revenir sur l'élément annulera au relâchement.
                    if (distance >
                        com.agupta07505.smartisland.model
                            .GesturePreviewDecision.ELEMENT_SLOP_DP * density
                    ) {
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(longPressPreviewTick)
                        longPressPreviewActive = false
                    }
                    val menuHold = element.menuTrigger ==
                        ElementMenuTrigger.SwipeHold &&
                        element.menuEntries.isNotEmpty()
                    if (holdReady) {
                        if (hypot(
                                event.rawX - swipeHoldAnchorX,
                                event.rawY - swipeHoldAnchorY
                            ) > 30f * density
                        ) {
                            // Bouger franchement désarme le maintien
                            // pour ce geste et réévalue le glissé.
                            holdReady = false
                            holdConsumed = true
                        }
                    } else if (!holdConsumed &&
                        (hasAnyHold() || menuHold) &&
                        distance > 48f * density
                    ) {
                        swipeHoldTrigger = when {
                            abs(dx) >= abs(dy) && dx >= 0 ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_RIGHT
                            abs(dx) >= abs(dy) ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_LEFT
                            dy >= 0 ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_DOWN
                            else ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_UP
                        }
                        if (!swipeHoldArmed) {
                            armSwipeHold(event.rawX, event.rawY)
                        } else if (hypot(
                                event.rawX - swipeHoldAnchorX,
                                event.rawY - swipeHoldAnchorY
                            ) > 30f * density
                        ) {
                            armSwipeHold(event.rawX, event.rawY)
                        }
                    }
                    if (distance <= 32f * density) {
                        handler.removeCallbacks(swipeHoldRunnable)
                        handler.removeCallbacks(holdPreviewTick)
                        swipeHoldArmed = false
                    }
                    updateSwipePreview(dx, dy, event.rawX, event.rawY)
                    return true
                }
                if (!swipeFired && distance > 48f * density) {
                    val trigger = directionTrigger(dx, dy)
                    swipeCandidateTrigger = trigger
                    swipeCandidate = directionChoice(trigger)
                    // Glissement long (distance) : environ 120 dp.
                    if (distance > 120f * density &&
                        (element.swipeLong.action != GestureAction.NONE ||
                            hasCompound(
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_LONG
                            ) ||
                            element.menuTrigger == ElementMenuTrigger.SwipeLong)
                    ) {
                        swipeFired = true
                        handler.removeCallbacks(longPressRunnable)
                        handler.removeCallbacks(swipeHoldRunnable)
                        haptic()
                        if (element.menuTrigger == ElementMenuTrigger.SwipeLong &&
                            element.menuEntries.isNotEmpty()
                        ) {
                            openMenu(arcDrag = false)
                        } else {
                            fireAction(
                                element.swipeLong,
                                trigger = com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_LONG
                            )
                        }
                        return true
                    }
                    // Glissé long (temps) : glisser puis maintenir.
                    if (hasAnyHold() ||
                        element.menuTrigger == ElementMenuTrigger.SwipeHold
                    ) {
                        swipeHoldTrigger = when {
                            abs(dx) >= abs(dy) && dx >= 0 ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_RIGHT
                            abs(dx) >= abs(dy) ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_LEFT
                            dy >= 0 ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_DOWN
                            else ->
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.SWIPE_HOLD_UP
                        }
                        if (swipeCandidate != null && !swipeHoldArmed) {
                            armSwipeHold(event.rawX, event.rawY)
                        } else if (swipeHoldArmed &&
                            hypot(
                                event.rawX - swipeHoldAnchorX,
                                event.rawY - swipeHoldAnchorY
                            ) > 30f * density
                        ) {
                            armSwipeHold(event.rawX, event.rawY)
                        }
                    } else if (!hasLongSwipe() &&
                        event.eventTime - downTime < 450L
                    ) {
                        // Comportement historique sans glisser long configuré.
                        val choice = swipeCandidate
                        if (element.menuTrigger == trigger &&
                            element.menuEntries.isNotEmpty()
                        ) {
                            swipeFired = true
                            handler.removeCallbacks(longPressRunnable)
                            haptic()
                            openMenu(arcDrag = false)
                        } else if (choice != null &&
                            (choice.action != GestureAction.NONE ||
                                hasCompound(gestureTriggerOf(trigger)))
                        ) {
                            swipeFired = true
                            handler.removeCallbacks(longPressRunnable)
                            haptic()
                            fireAction(choice, trigger = gestureTriggerOf(trigger))
                        }
                    }
                } else if (distance <= 32f * density) {
                    handler.removeCallbacks(swipeHoldRunnable)
                    swipeHoldArmed = false
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                // BUG-085 : le toucher est terminé, on peut déplier
                // sans risquer de perdre le clic.
                revealFromRetracted()
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(orbitMoveRunnable)
                if (orbitMoveArmed) {
                    orbitMoveArmed = false
                    invalidate()
                }
                handler.removeCallbacks(swipeHoldRunnable)
                handler.removeCallbacks(holdPreviewTick)
                handler.removeCallbacks(longPressPreviewTick)
                longPressPreviewActive = false
                swipeHoldArmed = false
                scheduleAutoHide()
                if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
                    dismissPreview()
                    holdReady = false
                    if (arcOpened || orbitOpened) onArcCancel()
                    arcOpened = false
                    orbitOpened = false
                    orbitMoveArmed = false
                    return true
                }
                if ((element.isHandle && element.handleMode == ElementHandleMode.Arc && arcOpened) ||
                    (element.isOrbitBubble && orbitOpened)
                ) {
                    arcOpened = false
                    orbitOpened = false
                    onArcRelease()
                    return true
                }
                if (dragging) {
                    dragging = false
                    snapped = false
                    if (element.isOrbitBubble) {
                        // La bulle se range au bord le plus proche.
                        params.x = if (params.x + fullWidthPx / 2 < screenWidth / 2) {
                            0
                        } else {
                            max(0, screenWidth - fullWidthPx)
                        }
                        runCatching {
                            windowManager.updateViewLayout(this, params)
                            BatteryDiagnostics.onWindowUpdateLayout(
                                this, BatterySurface.Elements, params
                            )
                        }
                    }
                    homeX = params.x
                    val xPercent = (params.x + fullWidthPx / 2f) / screenWidth * 100f
                    val yPercent = (params.y + height / 2f) / screenHeight * 100f
                    onPositionChanged(element, xPercent, yPercent)
                    invalidate()
                    return true
                }
                if (longFired || swipeFired) {
                    dismissPreview()
                    return true
                }
                val distance = hypot(event.rawX - downRawX, event.rawY - downRawY)
                if (previewActive) {
                    // #19 : le relâchement décide, sur le candidat
                    // affiché. Sur l'élément après un vrai glissé =
                    // annulation propre, tap en attente compris.
                    val inside = event.rawX >= params.x &&
                        event.rawX <= params.x + width &&
                        event.rawY >= params.y &&
                        event.rawY <= params.y + height
                    val cancelled =
                        com.agupta07505.smartisland.model
                            .GesturePreviewDecision
                            .elementCancelOnRelease(
                                inside, maxDistancePx, density
                            )
                    val wasHoldReady = holdReady
                    holdReady = false
                    dismissPreview()
                    when {
                        cancelled -> {
                            handler.removeCallbacks(pendingTapRunnable)
                            pendingTapAtMs = 0L
                            return true
                        }
                        wasHoldReady -> {
                            swipeFired = true
                            haptic()
                            if (element.menuTrigger ==
                                ElementMenuTrigger.SwipeHold &&
                                element.menuEntries.isNotEmpty()
                            ) {
                                openMenu(arcDrag = false)
                            } else {
                                val directional =
                                    holdChoice(swipeHoldTrigger)
                                val useDirectional =
                                    directional.action !=
                                        GestureAction.NONE ||
                                        hasCompound(swipeHoldTrigger)
                                if (useDirectional ||
                                    element.swipeHold.action !=
                                    GestureAction.NONE ||
                                    hasCompound(
                                        com.agupta07505.smartisland.model
                                            .GestureTrigger.SWIPE_HOLD
                                    )
                                ) {
                                    fireAction(
                                        if (useDirectional) {
                                            directional
                                        } else {
                                            element.swipeHold
                                        },
                                        trigger = if (useDirectional) {
                                            swipeHoldTrigger
                                        } else {
                                            com.agupta07505.smartisland
                                                .model.GestureTrigger
                                                .SWIPE_HOLD
                                        }
                                    )
                                }
                            }
                            return true
                        }
                        distance > 120f * density && hasLongDistance() -> {
                            swipeFired = true
                            haptic()
                            if (element.menuTrigger ==
                                ElementMenuTrigger.SwipeLong &&
                                element.menuEntries.isNotEmpty()
                            ) {
                                openMenu(arcDrag = false)
                            } else if (element.swipeLong.action !=
                                GestureAction.NONE ||
                                hasCompound(
                                    com.agupta07505.smartisland.model
                                        .GestureTrigger.SWIPE_LONG
                                )
                            ) {
                                fireAction(
                                    element.swipeLong,
                                    trigger = com.agupta07505
                                        .smartisland.model.GestureTrigger
                                        .SWIPE_LONG
                                )
                            }
                            return true
                        }
                        distance > 48f * density &&
                            (!hasLongSwipe() ||
                                distance <= 120f * density) -> {
                            val trigger = directionTrigger(
                                event.rawX - downRawX,
                                event.rawY - downRawY
                            )
                            val choice = directionChoice(trigger)
                            if (element.menuTrigger == trigger &&
                                element.menuEntries.isNotEmpty()
                            ) {
                                swipeFired = true
                                haptic()
                                openMenu(arcDrag = false)
                            } else if (choice.action !=
                                GestureAction.NONE ||
                                hasCompound(gestureTriggerOf(trigger))
                            ) {
                                swipeFired = true
                                haptic()
                                fireAction(
                                    choice,
                                    trigger = gestureTriggerOf(trigger)
                                )
                            } else if (maxDistancePx > 24f * density) {
                                // Vrai glissé sans action : pas de
                                // tap en attente après coup.
                                handler.removeCallbacks(pendingTapRunnable)
                                pendingTapAtMs = 0L
                            }
                            return true
                        }
                        distance > 48f * density -> {
                            // Au-delà du seuil long sans long
                            // configuré (maintien seul, non armé) :
                            // rien ne part, comme avant l'aperçu.
                            handler.removeCallbacks(pendingTapRunnable)
                            pendingTapAtMs = 0L
                            return true
                        }
                        // Petit déplacement : tap/double appui
                        // inchangés, logique historique ci-dessous.
                    }
                }
                // Glisser normal différé quand un glisser long est
                // configuré : il part au relâchement, sous le seuil long.
                if (hasLongSwipe() && distance > 48f * density &&
                    distance <= 120f * density && !element.isHandle
                ) {
                    haptic()
                    val trigger = swipeCandidateTrigger
                        ?: directionTrigger(event.rawX - downRawX, event.rawY - downRawY)
                    val choice = swipeCandidate ?: directionChoice(trigger)
                    if (element.menuTrigger == trigger &&
                        element.menuEntries.isNotEmpty()
                    ) {
                        openMenu(arcDrag = false)
                    } else if (choice.action != GestureAction.NONE ||
                        hasCompound(gestureTriggerOf(trigger))
                    ) {
                        fireAction(choice, trigger = gestureTriggerOf(trigger))
                    }
                    return true
                }
                if (distance > 64f * density && element.isHandle && element.handleMode == ElementHandleMode.Dock) {
                    val inward = if (element.edge == ElementEdge.Left) {
                        event.rawX - downRawX
                    } else {
                        downRawX - event.rawX
                    }
                    if (inward > 24f * density) {
                        haptic()
                        openMenu(arcDrag = false)
                        return true
                    }
                }
                if (distance <= 24f * density) {
                    haptic()
                    val delayMs = doubleTapDelayMs().toLong().coerceIn(180L, 600L)
                    val doubleTapConfigured = !element.isHandle &&
                        (element.doubleTap.action != GestureAction.NONE ||
                            hasCompound(
                                com.agupta07505.smartisland.model
                                    .GestureTrigger.DOUBLE_TAP
                            ) ||
                            (element.menuTrigger == ElementMenuTrigger.DoubleTap &&
                                element.menuEntries.isNotEmpty()))
                    if (doubleTapConfigured &&
                        pendingTapAtMs > 0L &&
                        event.eventTime - pendingTapAtMs <= delayMs
                    ) {
                        handler.removeCallbacks(pendingTapRunnable)
                        pendingTapAtMs = 0L
                        if (element.menuTrigger == ElementMenuTrigger.DoubleTap &&
                            element.menuEntries.isNotEmpty()
                        ) {
                            openMenu(arcDrag = false)
                        } else {
                            fireAction(
                                element.doubleTap,
                                doubleTap = true,
                                trigger = com.agupta07505.smartisland.model
                                    .GestureTrigger.DOUBLE_TAP
                            )
                        }
                    } else if (doubleTapConfigured) {
                        pendingTapAtMs = event.eventTime
                        handler.removeCallbacks(pendingTapRunnable)
                        handler.postDelayed(pendingTapRunnable, delayMs)
                    } else {
                        performTap()
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

private class ElementMenuView(
    context: Context,
    private val element: FloatingElement,
    private val anchorX: Float,
    private val anchorY: Float,
    private val arcDrag: Boolean,
    private val onAction: (GestureActionChoice) -> Unit,
    private val onClose: () -> Unit,
    private val vibration: () -> Boolean = { true },
    private val onNeedTouch: () -> Unit = {}
) : View(context) {

    private val density = resources.displayMetrics.density
    private var entries: List<ElementMenuEntry> = element.menuEntries
    private var parentEntries: List<ElementMenuEntry>? = null
    private var highlighted: Int = -1

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = element.colorArgb.toInt()
    }
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(38, 132, 255)
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.argb(160, 255, 255, 255)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 12f * density
        textAlign = Paint.Align.CENTER
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    private val entryIconPaint = Paint(
        Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
    )
    private val entryIconBitmaps =
        mutableMapOf<String, android.graphics.Bitmap?>()

    init {
        // Aucun voile sur la fenêtre bornée : seuls les cercles ou
        // lignes du menu sont dessinés, le fond reste transparent.
        setBackgroundColor(Color.TRANSPARENT)
        updateMenuContentDescription()
    }

    private data class Slot(val entry: ElementMenuEntry?, val cx: Float, val cy: Float, val r: Float)

    private fun slots(): List<Slot> {
        val style = when (element.type) {
            ElementType.EdgeHandle ->
                if (element.handleMode == ElementHandleMode.Dock) {
                    ElementMenuStyle.Grid
                } else {
                    ElementMenuStyle.Radial
                }
            ElementType.FloatingButton ->
                if (element.isOrbitBubble) {
                    ElementMenuStyle.Radial
                } else {
                    element.menuStyle
                }
        }
        val visible = entries.take(12)
        val backSlot = if (parentEntries != null) 1 else 0
        val count = visible.size + backSlot
        if (count == 0) return emptyList()
        return when (style) {
            ElementMenuStyle.Radial, ElementMenuStyle.None -> {
                val radius = element.arcRadiusDp * density
                val direction = when {
                    element.isHandle && element.handleMode == ElementHandleMode.Arc && element.edge == ElementEdge.Left -> 0f
                    element.isHandle && element.handleMode == ElementHandleMode.Arc -> Math.PI.toFloat()
                    element.isOrbitBubble && anchorX < width / 2f -> 0f
                    element.isOrbitBubble -> Math.PI.toFloat()
                    else -> -Math.PI.toFloat() / 2f
                }
                val spread = if ((element.isHandle && element.handleMode == ElementHandleMode.Arc) ||
                    element.isOrbitBubble
                ) {
                    Math.PI.toFloat() * 0.92f
                } else {
                    Math.PI.toFloat() * 1.5f
                }
                (0 until count).map { index ->
                    val entry = if (index < backSlot) null else visible[index - backSlot]
                    val fraction = if (count == 1) 0.5f else index.toFloat() / (count - 1)
                    val angle = direction - spread / 2f + spread * fraction
                    val slotRadius = 30f * density
                    Slot(
                        entry = entry,
                        cx = (anchorX + cos(angle) * radius).coerceIn(
                            slotRadius, max(slotRadius, width - slotRadius)
                        ),
                        cy = (anchorY + sin(angle) * radius).coerceIn(
                            slotRadius, max(slotRadius, height - slotRadius)
                        ),
                        r = slotRadius
                    )
                }
            }
            ElementMenuStyle.Grid -> {
                val columns = min(4, max(1, count))
                val cell = 76f * density
                val rows = (count + columns - 1) / columns
                val panelW = columns * cell
                val panelH = rows * cell
                val left = when {
                    element.isHandle && element.handleMode == ElementHandleMode.Dock && element.edge == ElementEdge.Left ->
                        34f * density
                    element.isHandle && element.handleMode == ElementHandleMode.Dock -> width - panelW - 34f * density
                    else -> (anchorX - panelW / 2f).coerceIn(8f * density, width - panelW - 8f * density)
                }
                val top = (anchorY - panelH / 2f)
                    .coerceIn(24f * density, max(24f * density, height - panelH - 24f * density))
                (0 until count).map { index ->
                    val entry = if (index < backSlot) null else visible[index - backSlot]
                    Slot(
                        entry = entry,
                        cx = left + (index % columns + 0.5f) * cell,
                        cy = top + (index / columns + 0.5f) * cell,
                        r = 30f * density
                    )
                }
            }
            ElementMenuStyle.List -> {
                val rowH = 56f * density
                val panelW = min(width - 32f * density, 300f * density)
                val left = (anchorX - panelW / 2f)
                    .coerceIn(16f * density, width - panelW - 16f * density)
                val top = (anchorY - count * rowH / 2f)
                    .coerceIn(24f * density, max(24f * density, height - count * rowH - 24f * density))
                (0 until count).map { index ->
                    val entry = if (index < backSlot) null else visible[index - backSlot]
                    Slot(
                        entry = entry,
                        cx = left + panelW / 2f,
                        cy = top + (index + 0.5f) * rowH,
                        r = rowH / 2f
                    )
                }
            }
        }
    }

    private fun labelOf(entry: ElementMenuEntry?): String = when {
        entry == null -> "‹"
        entry.label.isNotBlank() -> entry.label
        entry.choice.label.isNotBlank() -> entry.choice.label
        else -> context.getString(gestureActionLabelRes(entry.choice.action))
    }

    /**
     * Description accessible du menu dessiné : même en icône seule,
     * le texte conservé (ou le libellé d'action) reste annoncé.
     */
    private fun updateMenuContentDescription() {
        contentDescription = entries.joinToString(", ") { labelOf(it) }
    }

    private fun entryIconBitmap(
        entry: ElementMenuEntry
    ): android.graphics.Bitmap? {
        if (entry.labelIconPackPackage.isBlank() ||
            entry.labelIconDrawableName.isBlank()
        ) {
            return null
        }
        val key = entry.labelIconPackPackage + "/" +
            entry.labelIconDrawableName
        if (key in entryIconBitmaps) return entryIconBitmaps[key]
        val bitmap = com.agupta07505.smartisland.util.IconPacks.elementIcon(
            context, ToolsStore.load(context),
            entry.labelIconPackPackage,
            entry.labelIconDrawableName
        )?.let { drawable ->
            runCatching {
                val size = (72f * density).toInt().coerceIn(24, 192)
                android.graphics.Bitmap.createBitmap(
                    size, size, android.graphics.Bitmap.Config.ARGB_8888
                ).also { created ->
                    drawable.setBounds(0, 0, size, size)
                    drawable.draw(android.graphics.Canvas(created))
                }
            }.getOrNull()
        }
        if (entryIconBitmaps.size >= 24) entryIconBitmaps.clear()
        entryIconBitmaps[key] = bitmap
        return bitmap
    }

    private fun drawEntryIcon(
        canvas: Canvas,
        entry: ElementMenuEntry,
        cx: Float,
        cy: Float,
        halfSize: Float
    ) {
        val bitmap = entryIconBitmap(entry)
        if (bitmap != null) {
            canvas.drawBitmap(
                bitmap,
                null,
                RectF(
                    cx - halfSize, cy - halfSize,
                    cx + halfSize, cy + halfSize
                ),
                entryIconPaint
            )
        } else {
            drawGlyph(canvas, entry.labelIcon, cx, cy, halfSize)
        }
    }

    /**
     * Libellé radial complet sur plusieurs lignes, taille réduite
     * seulement si nécessaire. L'ancien découpage à dix caractères
     * rendait les entrées illisibles (« Panneau cu », « Lampe torc »).
     */
    private fun drawCircularLabel(canvas: Canvas, label: String, slot: Slot) {
        textPaint.textAlign = Paint.Align.CENTER
        val maxWidth = slot.r * 1.62f
        var textSize = 11f * density
        var lines: List<String>
        while (true) {
            textPaint.textSize = textSize
            lines = wrapLabel(label, maxWidth)
            if (lines.size <= 3 || textSize <= 8.5f * density) break
            textSize -= 0.5f * density
        }
        if (lines.size > 3) {
            lines = lines.take(2) + lines.drop(2).joinToString(" ")
            while (lines.last().length > 1 &&
                textPaint.measureText(lines.last() + "…") > maxWidth
            ) {
                lines = lines.dropLast(1) +
                    lines.last().dropLast(1).trimEnd()
            }
            if (lines.last() != label) {
                lines = lines.dropLast(1) + (lines.last() + "…")
            }
        }
        val lineHeight = textPaint.fontSpacing
        val firstBaseline = slot.cy - lineHeight * (lines.size - 1) / 2f -
            (textPaint.descent() + textPaint.ascent()) / 2f
        lines.forEachIndexed { index, line ->
            canvas.drawText(
                line, slot.cx, firstBaseline + index * lineHeight, textPaint
            )
        }
    }

    private fun wrapLabel(label: String, maxWidth: Float): List<String> {
        if (label.isBlank()) return listOf(label)
        val lines = mutableListOf<String>()
        var current = ""
        fun addWord(word: String) {
            var rest = word
            while (rest.isNotEmpty()) {
                val candidate = if (current.isEmpty()) rest else "$current $rest"
                if (textPaint.measureText(candidate) <= maxWidth) {
                    current = candidate
                    return
                }
                if (current.isNotEmpty()) {
                    lines += current
                    current = ""
                    continue
                }
                val count = textPaint.breakText(rest, true, maxWidth, null)
                    .coerceAtLeast(1)
                lines += rest.take(count)
                rest = rest.drop(count)
            }
        }
        label.split(Regex("\\s+")).filter { it.isNotEmpty() }
            .forEach(::addWord)
        if (current.isNotEmpty() || lines.isEmpty()) lines += current
        return lines
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val isList = !element.isHandle &&
            element.menuStyle == ElementMenuStyle.List
        slots().forEachIndexed { index, slot ->
            val paint = if (index == highlighted) highlightPaint else fillPaint
            if (isList) {
                val rect = RectF(
                    slot.cx - 150f * density, slot.cy - slot.r + 4f * density,
                    slot.cx + 150f * density, slot.cy + slot.r - 4f * density
                )
                canvas.drawRoundRect(rect, 18f * density, 18f * density, paint)
                canvas.drawRoundRect(rect, 18f * density, 18f * density, strokePaint)
                val entry = slot.entry
                if (entry?.iconOnlyLabel == true) {
                    drawEntryIcon(
                        canvas, entry,
                        rect.left + 34f * density, slot.cy,
                        16f * density
                    )
                } else {
                    textPaint.textAlign = Paint.Align.LEFT
                    textPaint.textSize = 15f * density
                    canvas.drawText(
                        labelOf(slot.entry).take(28),
                        rect.left + 18f * density,
                        slot.cy - (textPaint.descent() + textPaint.ascent()) / 2f,
                        textPaint
                    )
                }
                if (slot.entry?.children?.isNotEmpty() == true) {
                    textPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText("›", rect.right - 16f * density, slot.cy + 6f * density, textPaint)
                }
            } else {
                canvas.drawCircle(slot.cx, slot.cy, slot.r, paint)
                canvas.drawCircle(slot.cx, slot.cy, slot.r, strokePaint)
                val entry = slot.entry
                if (entry?.iconOnlyLabel == true) {
                    drawEntryIcon(
                        canvas, entry, slot.cx, slot.cy, slot.r * 0.48f
                    )
                } else {
                    drawCircularLabel(canvas, labelOf(slot.entry), slot)
                }
                if (slot.entry?.children?.isNotEmpty() == true) {
                    textPaint.textAlign = Paint.Align.CENTER
                    textPaint.textSize = 11f * density
                    canvas.drawText("›", slot.cx + slot.r * 0.62f, slot.cy - slot.r * 0.45f, textPaint)
                }
            }
        }
    }

    fun arcDragTo(rawX: Float, rawY: Float) {
        val slots = slots()
        var best = -1
        var bestDistance = Float.MAX_VALUE
        slots.forEachIndexed { index, slot ->
            val distance = hypot(rawX - slot.cx, rawY - slot.cy)
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }
        val nearAnchor = hypot(rawX - anchorX, rawY - anchorY) <
            48f * density
        val next = if (!nearAnchor && bestDistance <= 72f * density) {
            best
        } else {
            -1
        }
        // Batterie : redessin seulement si la surbrillance change,
        // pas à chaque événement de glisser.
        if (next != highlighted) {
            highlighted = next
            contentDescription = slots.getOrNull(next)?.let {
                labelOf(it.entry)
            } ?: entries.joinToString(", ") { labelOf(it) }
            if (next >= 0 && vibration() &&
                !com.agupta07505.smartisland.util.HapticPatterns
                    .enabled(context)
            ) {
                com.agupta07505.smartisland.util.VibrationGate.perform(
                    this, HapticFeedbackConstants.CLOCK_TICK,
                    "menu maintien-glisser"
                )
            }
            invalidate()
        }
    }

    fun arcRelease() {
        val slot = slots().getOrNull(highlighted)
        if (slot == null) {
            onClose()
        } else {
            activate(slot)
        }
    }

    private fun activate(slot: Slot) {
        val entry = slot.entry
        when {
            entry == null -> {
                entries = parentEntries ?: element.menuEntries
                parentEntries = null
                highlighted = -1
                updateMenuContentDescription()
                if (arcDrag) onNeedTouch()
                invalidate()
            }
            entry.children.isNotEmpty() -> {
                parentEntries = entries
                entries = entry.children
                highlighted = -1
                updateMenuContentDescription()
                if (arcDrag) onNeedTouch()
                invalidate()
            }
            entry.choice.action != GestureAction.NONE -> onAction(entry.choice)
            else -> onClose()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
            onClose()
            return true
        }
        if (arcDrag) return true
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val isList = !element.isHandle &&
                element.menuStyle == ElementMenuStyle.List
            val slot = slots().firstOrNull { candidate ->
                if (isList) {
                    abs(event.x - candidate.cx) <= 150f * density &&
                        abs(event.y - candidate.cy) <= candidate.r
                } else {
                    hypot(event.x - candidate.cx, event.y - candidate.cy) <= candidate.r + 8f * density
                }
            }
            if (slot == null) onClose() else activate(slot)
            return true
        }
        return true
    }
}

/** Dessine une icône vectorielle simple, centrée en (cx, cy). */
private fun View.drawGlyph(canvas: Canvas, icon: ElementIcon, cx: Float, cy: Float, s: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = max(2f, s * 0.16f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.WHITE
    }
    val path = Path()
    when (icon) {
        ElementIcon.Bolt -> {
            path.moveTo(cx + s * 0.25f, cy - s)
            path.lineTo(cx - s * 0.45f, cy + s * 0.15f)
            path.lineTo(cx - s * 0.02f, cy + s * 0.15f)
            path.lineTo(cx - s * 0.25f, cy + s)
            path.lineTo(cx + s * 0.5f, cy - s * 0.2f)
            path.lineTo(cx + s * 0.05f, cy - s * 0.2f)
            path.close()
            canvas.drawPath(path, paint)
        }
        ElementIcon.Home -> {
            path.moveTo(cx - s, cy)
            path.lineTo(cx, cy - s)
            path.lineTo(cx + s, cy)
            path.moveTo(cx - s * 0.7f, cy - s * 0.25f)
            path.lineTo(cx - s * 0.7f, cy + s)
            path.lineTo(cx + s * 0.7f, cy + s)
            path.lineTo(cx + s * 0.7f, cy - s * 0.25f)
            canvas.drawPath(path, paint)
        }
        ElementIcon.Apps -> {
            for (row in -1..1) for (col in -1..1) {
                canvas.drawCircle(cx + col * s * 0.65f, cy + row * s * 0.65f, s * 0.16f, paint)
            }
        }
        ElementIcon.Flashlight -> {
            path.moveTo(cx - s * 0.35f, cy - s)
            path.lineTo(cx + s * 0.35f, cy - s)
            path.lineTo(cx + s * 0.22f, cy - s * 0.25f)
            path.lineTo(cx + s * 0.22f, cy + s)
            path.lineTo(cx - s * 0.22f, cy + s)
            path.lineTo(cx - s * 0.22f, cy - s * 0.25f)
            path.close()
            canvas.drawPath(path, paint)
        }
        ElementIcon.Volume -> {
            path.moveTo(cx - s, cy - s * 0.35f)
            path.lineTo(cx - s * 0.35f, cy - s * 0.35f)
            path.lineTo(cx + s * 0.25f, cy - s)
            path.lineTo(cx + s * 0.25f, cy + s)
            path.lineTo(cx - s * 0.35f, cy + s * 0.35f)
            path.lineTo(cx - s, cy + s * 0.35f)
            path.close()
            canvas.drawPath(path, paint)
            canvas.drawArc(
                RectF(cx + s * 0.35f, cy - s * 0.55f, cx + s * 1.05f, cy + s * 0.55f),
                -55f, 110f, false, paint
            )
        }
        ElementIcon.Play -> {
            path.moveTo(cx - s * 0.55f, cy - s)
            path.lineTo(cx + s, cy)
            path.lineTo(cx - s * 0.55f, cy + s)
            path.close()
            canvas.drawPath(path, paint)
        }
        ElementIcon.Back -> {
            path.moveTo(cx + s * 0.65f, cy - s)
            path.lineTo(cx - s * 0.65f, cy)
            path.lineTo(cx + s * 0.65f, cy + s)
            canvas.drawPath(path, paint)
        }
        ElementIcon.Notifications -> {
            path.moveTo(cx - s * 0.75f, cy + s * 0.65f)
            path.lineTo(cx + s * 0.75f, cy + s * 0.65f)
            path.moveTo(cx - s * 0.55f, cy + s * 0.65f)
            path.cubicTo(cx - s * 0.55f, cy - s * 0.2f, cx - s * 0.45f, cy - s, cx, cy - s)
            path.cubicTo(cx + s * 0.45f, cy - s, cx + s * 0.55f, cy - s * 0.2f, cx + s * 0.55f, cy + s * 0.65f)
            canvas.drawPath(path, paint)
            canvas.drawCircle(cx, cy + s * 0.95f, s * 0.14f, paint)
        }
        ElementIcon.Settings -> {
            canvas.drawCircle(cx, cy, s * 0.42f, paint)
            for (i in 0 until 8) {
                val angle = i * Math.PI.toFloat() / 4f
                canvas.drawLine(
                    cx + cos(angle) * s * 0.62f, cy + sin(angle) * s * 0.62f,
                    cx + cos(angle) * s, cy + sin(angle) * s, paint
                )
            }
        }
        ElementIcon.Star -> {
            for (i in 0 until 10) {
                val angle = -Math.PI.toFloat() / 2f + i * Math.PI.toFloat() / 5f
                val radius = if (i % 2 == 0) s else s * 0.45f
                val x = cx + cos(angle) * radius
                val y = cy + sin(angle) * radius
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            canvas.drawPath(path, paint)
        }
        ElementIcon.Camera -> {
            canvas.drawRoundRect(
                RectF(cx - s, cy - s * 0.65f, cx + s, cy + s * 0.8f),
                s * 0.25f, s * 0.25f, paint
            )
            canvas.drawCircle(cx, cy + s * 0.05f, s * 0.42f, paint)
        }
        ElementIcon.Lock -> {
            canvas.drawRoundRect(
                RectF(cx - s * 0.75f, cy - s * 0.1f, cx + s * 0.75f, cy + s),
                s * 0.2f, s * 0.2f, paint
            )
            canvas.drawArc(
                RectF(cx - s * 0.45f, cy - s, cx + s * 0.45f, cy + s * 0.25f),
                180f, 180f, false, paint
            )
        }
    }
}
