// Attention : Code généré par IA
package dev.miai.orbittouch.floating

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.FloatingItem
import dev.miai.orbittouch.model.FloatingSettings
import dev.miai.orbittouch.model.FloatingShape
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.MenuLayout
import dev.miai.orbittouch.gestures.ActivationFeedback
import dev.miai.orbittouch.model.MenuTrigger
import dev.miai.orbittouch.model.Trigger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Crée et retire les fenêtres des boutons et barres flottants.
 * Mêmes règles que les zones de gestes : fenêtres d'accessibilité non
 * focusables, taille physique complète de l'écran, aucun polling,
 * cache d'état pour ne pas recréer les fenêtres à chaque sauvegarde.
 */
class FloatingOverlayController(
    private val context: Context,
    private val onAction: (ActionChoice) -> Unit,
    private val onPositionChanged: (itemId: String, xPercent: Float, yPercent: Float) -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<View>()
    private var menuView: View? = null

    /** Nombre d'éléments actuellement affichés (diagnostic dans les réglages). */
    var activeItemCount: Int = 0
        private set

    private var lastState: String? = null

    fun update(settings: FloatingSettings, accentColor: Int, visible: Boolean) {
        val metrics = context.resources.displayMetrics
        val state = "$settings|$accentColor|$visible|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        if (state == lastState) return
        lastState = state
        lastAccentColor = accentColor
        removeAll()
        activeItemCount = 0
        if (!settings.enabled || !visible) return

        val (screenWidth, screenHeight) = screenSize()
        val density = metrics.density

        settings.items.filter { it.enabled }.forEach { item ->
            val widthPx = (item.widthDp * density).toInt().coerceAtLeast(24)
            val heightPx = (item.heightDp * density).toInt().coerceAtLeast(24)
            val params = overlayParams(widthPx, heightPx).apply {
                x = (item.positionXPercent / 100f * (screenWidth - widthPx)).toInt()
                y = (item.positionYPercent / 100f * (screenHeight - heightPx)).toInt()
            }
            val view = FloatingItemView(
                context = context,
                item = item,
                settings = settings,
                accentColor = accentColor,
                params = params,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                onTrigger = { trigger -> handleTrigger(item, trigger, params) },
                onDragEnd = { xPercent, yPercent ->
                    onPositionChanged(item.id, xPercent, yPercent)
                },
                updateLayout = { runCatching { windowManager.updateViewLayout(it, params) } },
            )
            runCatching { windowManager.addView(view, params) }
                .onSuccess {
                    views.add(view)
                    activeItemCount = views.size
                }
        }
    }

    fun removeAll() {
        closeMenu()
        views.forEach { view -> runCatching { windowManager.removeView(view) } }
        views.clear()
        activeItemCount = 0
    }

    private var lastAccentColor: Int = Color.DKGRAY

    private fun handleTrigger(
        item: FloatingItem,
        trigger: Trigger,
        anchorParams: WindowManager.LayoutParams,
    ) {
        val menuMatches = when (item.menuTrigger) {
            MenuTrigger.NONE -> false
            MenuTrigger.TAP -> trigger == Trigger.TAP
            MenuTrigger.LONG_PRESS -> trigger == Trigger.LONG_PRESS
            MenuTrigger.SWIPE_LONG -> trigger == Trigger.SWIPE_LONG
            MenuTrigger.SWIPE_HOLD -> trigger == Trigger.SWIPE_HOLD
            MenuTrigger.SWIPE_LEFT -> trigger == Trigger.SWIPE_LEFT
            MenuTrigger.SWIPE_RIGHT -> trigger == Trigger.SWIPE_RIGHT
            MenuTrigger.SWIPE_UP -> trigger == Trigger.SWIPE_UP
            MenuTrigger.SWIPE_DOWN -> trigger == Trigger.SWIPE_DOWN
        }
        if (menuMatches && item.menuActions.isNotEmpty()) {
            openMenu(item, anchorParams)
            return
        }
        val choice = item.choiceFor(trigger)
        if (choice.action == GestureAction.SUBMENU &&
            item.submenuActions.isNotEmpty()
        ) {
            openMenu(item, anchorParams, submenuOnly = true)
            return
        }
        if (choice.action != GestureAction.NONE) onAction(choice)
    }

    private fun openMenu(
        item: FloatingItem,
        anchorParams: WindowManager.LayoutParams,
        submenuOnly: Boolean = false,
    ) {
        closeMenu()
        val (screenWidth, screenHeight) = screenSize()
        val view = FloatingMenuView(
            context = context,
            item = item,
            accentColor = lastAccentColor,
            anchorCenterX = anchorParams.x + anchorParams.width / 2f,
            anchorCenterY = anchorParams.y + anchorParams.height / 2f,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            initialActions = if (submenuOnly) {
                item.submenuActions
            } else {
                item.menuActions
            },
            onSelect = { choice ->
                closeMenu()
                onAction(choice)
            },
            onDismiss = { closeMenu() },
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Pas de FLAG_NOT_TOUCH_MODAL : le tap extérieur doit fermer le menu.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        runCatching { windowManager.addView(view, params) }
            .onSuccess { menuView = view }
    }

    private fun closeMenu() {
        menuView?.let { view -> runCatching { windowManager.removeView(view) } }
        menuView = null
    }

    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        // Taille physique complète, comme pour les zones de gestes :
        // displayMetrics exclut la barre de navigation.
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        return (bounds?.width() ?: metrics.widthPixels) to
            (bounds?.height() ?: metrics.heightPixels)
    }

    private fun overlayParams(width: Int, height: Int): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
}

/**
 * Vue tactile d'un élément flottant : tap, appui long, déplacement au
 * doigt, et glissement rapide (directionnel ou long). Un glissement
 * rapide qui correspond à un déclencheur assigné déclenche l'action et
 * remet l'élément à sa place ; un déplacement lent le repositionne.
 */
private class FloatingItemView(
    context: Context,
    private val item: FloatingItem,
    private val settings: FloatingSettings,
    private val accentColor: Int,
    private val params: WindowManager.LayoutParams,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val onTrigger: (Trigger) -> Unit,
    private val onDragEnd: (xPercent: Float, yPercent: Float) -> Unit,
    private val updateLayout: (View) -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }

    private var dimmed = false
    private var tuckedToEdge = false
    private var baseX = params.x

    private var downRawX = 0f
    private var downRawY = 0f
    private var downParamsX = 0
    private var downParamsY = 0
    private var moved = false
    private var longTriggered = false
    private var downTime = 0L
    private var flashUntil = 0L
    private var holdArmed = false
    private var holdTriggered = false
    private var holdAnchorRawX = 0f
    private var holdAnchorRawY = 0f
    private var holdStartTime = 0L
    private var holdProgress = 0f

    private val longPressRunnable = Runnable {
        if (!moved) {
            longTriggered = true
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            flash()
            onTrigger(Trigger.LONG_PRESS)
        }
    }

    private val autoHideRunnable = Runnable { applyAutoHide() }

    private fun holdConfigured(): Boolean =
        item.swipeHold.action != GestureAction.NONE ||
            (item.menuTrigger == MenuTrigger.SWIPE_HOLD && item.menuActions.isNotEmpty())

    /** Glissé long en temps : glisser puis maintenir, anneau qui se remplit. */
    private val holdRunnable = object : Runnable {
        override fun run() {
            if (!holdArmed || holdTriggered) return
            val elapsed = System.currentTimeMillis() - holdStartTime
            val duration = settings.swipeHoldMs.toLong().coerceIn(250L, 2000L)
            holdProgress = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            invalidate()
            if (elapsed >= duration) {
                holdTriggered = true
                holdArmed = false
                params.x = downParamsX
                params.y = downParamsY
                baseX = params.x
                updateLayout(this@FloatingItemView)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                flash()
                onTrigger(Trigger.SWIPE_HOLD)
                scheduleAutoHide()
            } else {
                handler.postDelayed(this, 50L)
            }
        }
    }

    private fun armHold(rawX: Float, rawY: Float) {
        holdAnchorRawX = rawX
        holdAnchorRawY = rawY
        holdStartTime = System.currentTimeMillis()
        if (!holdArmed) {
            holdArmed = true
            handler.removeCallbacks(holdRunnable)
            handler.postDelayed(holdRunnable, 50L)
        }
    }

    private fun disarmHold() {
        holdArmed = false
        holdProgress = 0f
        handler.removeCallbacks(holdRunnable)
    }

    init {
        contentDescription = item.name
        scheduleAutoHide()
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(autoHideRunnable)
        handler.removeCallbacks(holdRunnable)
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val baseColor = if (item.colorArgb != 0L) item.colorArgb.toInt() else accentColor
        val alphaFactor = if (dimmed) item.autoHideOpacityPercent / 100f else 1f
        fillPaint.color = baseColor
        fillPaint.alpha = (item.opacityPercent / 100f * alphaFactor * 255).toInt()
            .coerceIn(0, 255)
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val radius = when (item.shape) {
            FloatingShape.CIRCLE -> min(width, height) / 2f
            FloatingShape.ROUNDED_SQUARE -> min(width, height) * 0.32f
            FloatingShape.PILL_HORIZONTAL, FloatingShape.BAR_VERTICAL ->
                min(width, height) / 2f
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        if (System.currentTimeMillis() < flashUntil) {
            // Éclair d'activation dans l'élément, en plus de l'anneau externe.
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 90
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
        }
        if (holdProgress > 0f) {
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f * density
                strokeCap = Paint.Cap.ROUND
                color = Color.WHITE
                alpha = 230
            }
            val inset = 3f * density
            canvas.drawArc(
                RectF(inset, inset, width - inset, height - inset),
                -90f, 360f * holdProgress, false, ringPaint,
            )
        }
        glyphPaint.alpha = (alphaFactor * 255).toInt().coerceIn(0, 255)
        glyphPaint.textSize = min(width, height) * 0.48f
        val baseline = height / 2f - (glyphPaint.descent() + glyphPaint.ascent()) / 2f
        canvas.drawText(item.icon.glyph, width / 2f, baseline, glyphPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                wake()
                downRawX = event.rawX
                downRawY = event.rawY
                downParamsX = params.x
                downParamsY = params.y
                moved = false
                longTriggered = false
                holdTriggered = false
                disarmHold()
                downTime = event.eventTime
                handler.postDelayed(
                    longPressRunnable,
                    settings.longPressMs.toLong().coerceIn(150L, 1500L),
                )
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (hypot(dx, dy) > TOUCH_SLOP_DP * density) {
                    handler.removeCallbacks(longPressRunnable)
                    if (holdConfigured() && !holdTriggered &&
                        hypot(dx, dy) >= SWIPE_MIN_DP * density
                    ) {
                        if (!holdArmed) {
                            armHold(event.rawX, event.rawY)
                        } else if (
                            hypot(
                                event.rawX - holdAnchorRawX,
                                event.rawY - holdAnchorRawY,
                            ) > 30f * density
                        ) {
                            armHold(event.rawX, event.rawY)
                        }
                    }
                    if (item.draggable && !longTriggered) {
                        moved = true
                        params.x = (downParamsX + dx).toInt()
                            .coerceIn(0, (screenWidth - params.width).coerceAtLeast(0))
                        params.y = (downParamsY + dy).toInt()
                            .coerceIn(0, (screenHeight - params.height).coerceAtLeast(0))
                        baseX = params.x
                        updateLayout(this)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                disarmHold()
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                val swipeTrigger = swipeTriggerFor(dx, dy, event.eventTime - downTime)
                when {
                    longTriggered || holdTriggered -> Unit
                    swipeTrigger != null -> {
                        // Glissement rapide assigné : l'élément revient à sa
                        // place de départ, la position persistée ne change pas.
                        params.x = downParamsX
                        params.y = downParamsY
                        baseX = params.x
                        updateLayout(this)
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        flash()
                        onTrigger(swipeTrigger)
                    }
                    moved -> {
                        val xPercent = if (screenWidth > params.width) {
                            params.x * 100f / (screenWidth - params.width)
                        } else {
                            0f
                        }
                        val yPercent = if (screenHeight > params.height) {
                            params.y * 100f / (screenHeight - params.height)
                        } else {
                            0f
                        }
                        onDragEnd(xPercent.coerceIn(0f, 100f), yPercent.coerceIn(0f, 100f))
                    }
                    else -> {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        flash()
                        onTrigger(Trigger.TAP)
                    }
                }
                scheduleAutoHide()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                disarmHold()
                scheduleAutoHide()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /**
     * Déclencheur de glissement correspondant au geste, ou null si c'est
     * un simple déplacement. Rapide = moins de 400 ms ; directionnel dès
     * 48 dp, glisser long dès la distance réglée (prioritaire si assigné).
     */
    private fun swipeTriggerFor(dx: Float, dy: Float, durationMs: Long): Trigger? {
        val distance = hypot(dx, dy)
        if (distance < SWIPE_MIN_DP * density) return null
        if (durationMs > SWIPE_MAX_MS && !holdConfigured()) return null
        val direction = if (abs(dx) >= abs(dy)) {
            if (dx >= 0) Trigger.SWIPE_RIGHT else Trigger.SWIPE_LEFT
        } else {
            if (dy >= 0) Trigger.SWIPE_DOWN else Trigger.SWIPE_UP
        }
        val longThreshold = max(
            settings.longSwipeThresholdDp, SWIPE_MIN_DP + 20f,
        ) * density
        val menuOnLong = item.menuTrigger == MenuTrigger.SWIPE_LONG &&
            item.menuActions.isNotEmpty()
        if (distance >= longThreshold &&
            (item.swipeLong.action != GestureAction.NONE || menuOnLong)
        ) {
            return Trigger.SWIPE_LONG
        }
        val menuOnDirection = item.menuActions.isNotEmpty() && when (direction) {
            Trigger.SWIPE_LEFT -> item.menuTrigger == MenuTrigger.SWIPE_LEFT
            Trigger.SWIPE_RIGHT -> item.menuTrigger == MenuTrigger.SWIPE_RIGHT
            Trigger.SWIPE_UP -> item.menuTrigger == MenuTrigger.SWIPE_UP
            Trigger.SWIPE_DOWN -> item.menuTrigger == MenuTrigger.SWIPE_DOWN
            else -> false
        }
        return if (item.choiceFor(direction).action != GestureAction.NONE ||
            menuOnDirection
        ) {
            direction
        } else {
            null
        }
    }

    private fun flash() {
        if (settings.activationAnimation ==
            dev.miai.orbittouch.model.ActivationAnimation.NONE
        ) return
        flashUntil = System.currentTimeMillis() + FLASH_MS
        invalidate()
        handler.postDelayed({ invalidate() }, FLASH_MS + 20)
        ActivationFeedback.showRing(
            context = context,
            centerX = params.x + params.width / 2f,
            centerY = params.y + params.height / 2f,
            startRadiusPx = max(params.width, params.height) / 2f,
            color = if (item.colorArgb != 0L) item.colorArgb.toInt() else accentColor,
            style = settings.activationAnimation,
        )
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(autoHideRunnable)
        if (item.autoHideFade || item.autoHideEdge) {
            handler.postDelayed(
                autoHideRunnable,
                (item.autoHideDelaySec * 1000f).toLong().coerceIn(1_000L, 30_000L),
            )
        }
    }

    /** Les deux effets sont indépendants et peuvent se combiner. */
    private fun applyAutoHide() {
        if (item.autoHideFade) {
            dimmed = true
            invalidate()
        }
        if (item.autoHideEdge && !tuckedToEdge) {
            baseX = params.x
            val centerX = params.x + params.width / 2
            params.x = if (centerX < screenWidth / 2) {
                -params.width / 2
            } else {
                screenWidth - params.width / 2
            }
            tuckedToEdge = true
            updateLayout(this)
        }
    }

    private fun wake() {
        handler.removeCallbacks(autoHideRunnable)
        if (dimmed) {
            dimmed = false
            invalidate()
        }
        if (tuckedToEdge) {
            params.x = baseX
            tuckedToEdge = false
            updateLayout(this)
        }
    }

    companion object {
        private const val TOUCH_SLOP_DP = 10f
        private const val SWIPE_MIN_DP = 48f
        private const val SWIPE_MAX_MS = 400L
        private const val FLASH_MS = 260L
    }
}

/** Menu plein écran transparent : entrées autour de l'élément, tap extérieur pour fermer. */
private class FloatingMenuView(
    context: Context,
    private val item: FloatingItem,
    accentColor: Int,
    private val anchorCenterX: Float,
    private val anchorCenterY: Float,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val initialActions: List<ActionChoice>,
    private val onSelect: (ActionChoice) -> Unit,
    private val onDismiss: () -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val entrySize = 56f * density
    private var actions: List<ActionChoice> = initialActions
    private var inSubmenu = initialActions === item.submenuActions &&
        item.submenuActions.isNotEmpty() && initialActions != item.menuActions
    private var pressedIndex = -1
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (item.colorArgb != 0L) item.colorArgb.toInt() else accentColor
        alpha = 235
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 10f * density
    }

    private var entryRects: List<RectF> = computeEntryRects()

    private fun computeEntryRects(): List<RectF> {
        val actions = this.actions
        if (actions.isEmpty()) return emptyList()
        return when (item.menuLayout) {
            MenuLayout.RADIAL -> {
                val radius = 104f * density
                actions.mapIndexed { index, _ ->
                    val angle = -PI / 2 + index * 2 * PI / actions.size
                    val cx = (anchorCenterX + radius * cos(angle)).toFloat()
                        .coerceIn(entrySize / 2, screenWidth - entrySize / 2)
                    val cy = (anchorCenterY + radius * sin(angle)).toFloat()
                        .coerceIn(entrySize / 2, screenHeight - entrySize / 2)
                    RectF(cx - entrySize / 2, cy - entrySize / 2, cx + entrySize / 2, cy + entrySize / 2)
                }
            }
            MenuLayout.GRID -> {
                val columns = 3
                val gap = 12f * density
                val rows = (actions.size + columns - 1) / columns
                val totalWidth = columns * entrySize + (columns - 1) * gap
                val totalHeight = rows * entrySize + (rows - 1) * gap
                val startX = (anchorCenterX - totalWidth / 2)
                    .coerceIn(8f * density, (screenWidth - totalWidth - 8f * density).coerceAtLeast(8f * density))
                val startY = (anchorCenterY - totalHeight - 24f * density)
                    .coerceIn(8f * density, (screenHeight - totalHeight - 8f * density).coerceAtLeast(8f * density))
                actions.mapIndexed { index, _ ->
                    val column = index % columns
                    val row = index / columns
                    val left = startX + column * (entrySize + gap)
                    val top = startY + row * (entrySize + gap)
                    RectF(left, top, left + entrySize, top + entrySize)
                }
            }
            MenuLayout.LIST -> {
                val rowWidth = 210f * density
                val rowHeight = 52f * density
                val gap = 8f * density
                val totalHeight = actions.size * rowHeight + (actions.size - 1) * gap
                val startX = (anchorCenterX - rowWidth / 2)
                    .coerceIn(8f * density, (screenWidth - rowWidth - 8f * density).coerceAtLeast(8f * density))
                val startY = (anchorCenterY - totalHeight - 24f * density)
                    .coerceIn(8f * density, (screenHeight - totalHeight - 8f * density).coerceAtLeast(8f * density))
                actions.mapIndexed { index, _ ->
                    val top = startY + index * (rowHeight + gap)
                    RectF(startX, top, startX + rowWidth, top + rowHeight)
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // Voile léger pour détacher le menu du fond.
        canvas.drawColor(Color.argb(70, 0, 0, 0))
        actions.forEachIndexed { index, choice ->
            val rect = entryRects.getOrNull(index) ?: return@forEachIndexed
            val radius = min(rect.width(), rect.height()) / 2f
            val previousAlpha = fillPaint.alpha
            fillPaint.alpha = if (index == pressedIndex) 255 else 235
            // Fond noir OLED sobre pour les entrées en liste, accent sinon.
            if (item.menuLayout == MenuLayout.LIST) {
                val accent = fillPaint.color
                fillPaint.color = Color.BLACK
                fillPaint.alpha = if (index == pressedIndex) 255 else 242
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                fillPaint.color = accent
            } else {
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
            }
            fillPaint.alpha = previousAlpha
            val label = shortLabel(choice)
            if (item.menuLayout == MenuLayout.LIST) {
                glyphPaint.textSize = 18f * density
                glyphPaint.textAlign = Paint.Align.LEFT
                val baseline = rect.centerY() - (glyphPaint.descent() + glyphPaint.ascent()) / 2f
                canvas.drawText(actionGlyph(choice.action), rect.left + 18f * density, baseline, glyphPaint)
                labelPaint.textSize = 14f * density
                labelPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(label, rect.left + 52f * density, baseline, labelPaint)
            } else {
                glyphPaint.textSize = 22f * density
                glyphPaint.textAlign = Paint.Align.CENTER
                val glyphBaseline = rect.centerY() - 2f * density -
                    (glyphPaint.descent() + glyphPaint.ascent()) / 2f
                canvas.drawText(actionGlyph(choice.action), rect.centerX(), glyphBaseline, glyphPaint)
                labelPaint.textSize = 9.5f * density
                labelPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(label, rect.centerX(), rect.bottom - 8f * density, labelPaint)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressedIndex = entryRects.indexOfFirst {
                    it.contains(event.x, event.y)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val index = entryRects.indexOfFirst {
                    it.contains(event.x, event.y)
                }
                pressedIndex = -1
                if (index >= 0) {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    val choice = actions[index]
                    if (choice.action == GestureAction.SUBMENU &&
                        !inSubmenu && item.submenuActions.isNotEmpty()
                    ) {
                        // Second niveau : même disposition, entrées du sous-menu.
                        actions = item.submenuActions
                        inSubmenu = true
                        entryRects = computeEntryRects()
                        invalidate()
                    } else if (choice.action == GestureAction.SUBMENU) {
                        onDismiss()
                    } else {
                        onSelect(choice)
                    }
                } else {
                    onDismiss()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressedIndex = -1
                invalidate()
                return true
            }
        }
        return false
    }

    private fun shortLabel(choice: ActionChoice): String {
        if (choice.label.isNotBlank() &&
            choice.action != GestureAction.OPEN_APP
        ) {
            return choice.label.take(18)
        }
        return when (choice.action) {
        GestureAction.OPEN_APP -> "App"
        GestureAction.PREVIOUS_APP -> "App précédente"
        GestureAction.OPEN_FILE -> choice.label.ifBlank { "Fichier" }
        GestureAction.NOTIFICATIONS -> "Notifications"
        GestureAction.QUICK_SETTINGS -> "Réglages rapides"
        GestureAction.RECENTS -> "Récents"
        GestureAction.MEDIA_PLAY_PAUSE -> "Lecture"
        GestureAction.MEDIA_NEXT -> "Suivant"
        GestureAction.MEDIA_PREVIOUS -> "Précédent"
        GestureAction.TOGGLE_WIDGET -> "Widget"
        GestureAction.VOLUME_PANEL -> "Volume"
        GestureAction.BRIGHTNESS_PANEL -> "Luminosité"
        GestureAction.RUN_MACRO -> "Macro"
        GestureAction.PASTE_TEXT -> "Coller"
        GestureAction.CLIPBOARD_PANEL -> "Presse-papiers"
        GestureAction.ROTATION_AUTO -> "Rotation"
        GestureAction.DO_NOT_DISTURB -> "Ne pas déranger"
        GestureAction.TIMER_EXPRESS -> "Minuteur"
        GestureAction.OPEN_SETTING -> "Réglage"
        GestureAction.SWITCH_PROFILE -> "Profil"
        GestureAction.SUBMENU -> "Sous-menu ›"
        GestureAction.INPUT_METHOD -> "Clavier"
        else -> choice.action.label
        }
    }

    private fun actionGlyph(action: GestureAction): String = when (action) {
        GestureAction.NONE -> "∅"
        GestureAction.BACK -> "←"
        GestureAction.HOME -> "⌂"
        GestureAction.RECENTS -> "▦"
        GestureAction.NOTIFICATIONS -> "♪"
        GestureAction.QUICK_SETTINGS -> "⚙"
        GestureAction.SPLIT_SCREEN -> "◫"
        GestureAction.SCREENSHOT -> "▣"
        GestureAction.LOCK_SCREEN -> "⚿"
        GestureAction.POWER_MENU -> "⏻"
        GestureAction.FLASHLIGHT -> "⚡"
        GestureAction.VOLUME_UP -> "＋"
        GestureAction.VOLUME_DOWN -> "－"
        GestureAction.MEDIA_PLAY_PAUSE -> "▶"
        GestureAction.MEDIA_NEXT -> "⏭"
        GestureAction.MEDIA_PREVIOUS -> "⏮"
        GestureAction.OPEN_APP -> "▦"
        GestureAction.PREVIOUS_APP -> "⇄"
        GestureAction.OPEN_FILE -> "▤"
        GestureAction.TOGGLE_WIDGET -> "▩"
        GestureAction.VOLUME_PANEL -> "🔊"
        GestureAction.BRIGHTNESS_PANEL -> "☀"
        GestureAction.RUN_MACRO -> "▶▶"
        GestureAction.PASTE_TEXT -> "⧉"
        GestureAction.CLIPBOARD_PANEL -> "⧉"
        GestureAction.ROTATION_AUTO -> "⟳"
        GestureAction.DO_NOT_DISTURB -> "🔕"
        GestureAction.TIMER_EXPRESS -> "◷"
        GestureAction.OPEN_SETTING -> "⚙"
        GestureAction.SWITCH_PROFILE -> "◎"
        GestureAction.SUBMENU -> "›"
        GestureAction.INPUT_METHOD -> "⌨"
    }
}
