// Attention : Code généré par IA
package dev.miai.orbittouch.arcdock

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.BitmapDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.miai.orbittouch.icons.actionIconName
import dev.miai.orbittouch.icons.drawOrbitIcon
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ArcDockSettings
import dev.miai.orbittouch.model.ArcMenuSettings
import dev.miai.orbittouch.model.DockSettings
import dev.miai.orbittouch.model.EdgeSide
import dev.miai.orbittouch.model.FloatingItem
import dev.miai.orbittouch.model.FloatingItemType
import dev.miai.orbittouch.model.GestureAction
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Menu en arc et dock latéral escamotable (0.7.0).
 *
 * Mêmes règles que les autres overlays : fenêtres d'accessibilité non
 * focusables, taille physique complète, aucun polling, cache d'état
 * anti-recréation. Le service filtre déjà les événements de fenêtre de
 * nos propres overlays, donc aucune boucle de masquage/réaffichage.
 * Les deux fonctions sont optionnelles et désactivées par défaut.
 */
class ArcDockOverlayController(
    private val context: Context,
    private val onAction: (ActionChoice) -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val views = mutableListOf<View>()
    private var arcView: ArcMenuView? = null
    private var dockView: DockPanelView? = null
    private var lastState: String? = null
    private var lastSettings: ArcDockSettings = ArcDockSettings()
    private var lastAccent: Int = Color.DKGRAY

    /** Nombre de poignées/languettes affichées (diagnostic réglages). */
    var activeCount: Int = 0
        private set

    fun update(settings: ArcDockSettings, accentColor: Int, visible: Boolean) {
        updateItems(
            listOf(
                FloatingItem.arcItem("arc", settings.arc),
                FloatingItem.dockItem("dock", settings.dock),
            ),
            accentColor, visible, inApp = false,
        )
    }

    /**
     * 0.8.0 : l'arc et le dock sont des types d'éléments flottants.
     * Chaque élément activé de type arc/dock affiche sa poignée.
     */
    fun updateItems(
        items: List<FloatingItem>,
        accentColor: Int,
        visible: Boolean,
        inApp: Boolean,
    ) {
        val metrics = context.resources.displayMetrics
        val state = "$items|$accentColor|$visible|$inApp|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        if (state == lastState) return
        lastState = state
        lastAccent = accentColor
        removeAll()
        if (!visible) return
        val (screenWidth, screenHeight) = screenSize()
        items.filter { it.enabled }.forEach { item ->
            when (item.type) {
                FloatingItemType.ARC -> {
                    val arc = item.arc
                    if ((!inApp || arc.activeInApp) && arc.actions.isNotEmpty()) {
                        addHandle(
                            side = arc.side,
                            positionYPercent = arc.positionYPercent,
                            lengthDp = arc.handleLengthDp,
                            thicknessDp = arc.handleThicknessDp,
                            colorArgb = arc.colorArgb,
                            opacityPercent = arc.opacityPercent,
                            screenWidth = screenWidth,
                            screenHeight = screenHeight,
                            glyph = "arc",
                            onTouch = { view, event ->
                                handleArcTouch(view, event, arc, screenWidth, screenHeight)
                            },
                        )
                    }
                }
                FloatingItemType.DOCK -> {
                    val dock = item.dock
                    if (!inApp || dock.activeInApp) {
                        addHandle(
                            side = dock.side,
                            positionYPercent = dock.positionYPercent,
                            lengthDp = dock.tabLengthDp,
                            thicknessDp = dock.tabThicknessDp,
                            colorArgb = dock.colorArgb,
                            opacityPercent = dock.opacityPercent,
                            screenWidth = screenWidth,
                            screenHeight = screenHeight,
                            glyph = "menu",
                            onTouch = { view, event ->
                                handleDockTouch(view, event, dock, screenWidth, screenHeight)
                            },
                        )
                    }
                }
                else -> Unit
            }
        }
        activeCount = views.size
    }

    fun removeAll() {
        closeArc()
        closeDock()
        views.forEach { view -> runCatching { windowManager.removeView(view) } }
        views.clear()
        activeCount = 0
    }

    // --- Poignées au bord -------------------------------------------------

    private fun addHandle(
        side: EdgeSide,
        positionYPercent: Float,
        lengthDp: Float,
        thicknessDp: Float,
        colorArgb: Long,
        opacityPercent: Float,
        screenWidth: Int,
        screenHeight: Int,
        glyph: String,
        onTouch: (View, MotionEvent) -> Boolean,
    ) {
        val density = context.resources.displayMetrics.density
        val widthPx = (thicknessDp * density).toInt().coerceAtLeast(20)
        val heightPx = (lengthDp * density).toInt().coerceAtLeast(40)
        val params = overlayParams(widthPx, heightPx).apply {
            x = if (side == EdgeSide.LEFT) 0 else screenWidth - widthPx
            y = (positionYPercent / 100f * (screenHeight - heightPx)).toInt()
                .coerceIn(0, max(0, screenHeight - heightPx))
        }
        val color = resolveColor(colorArgb, lastAccent, opacityPercent)
        val view = HandleView(context, color, glyph, side)
        view.setOnTouchListener { touched, event -> onTouch(touched, event) }
        runCatching { windowManager.addView(view, params) }
            .onSuccess { views.add(view) }
    }

    // --- Menu en arc ------------------------------------------------------

    private var arcDownX = 0f
    private var arcDownY = 0f
    private var arcOpened = false

    private fun handleArcTouch(
        view: View,
        event: MotionEvent,
        arc: ArcMenuSettings,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean {
        val density = context.resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                arcDownX = event.rawX
                arcDownY = event.rawY
                arcOpened = false
            }
            MotionEvent.ACTION_MOVE -> {
                val inward = if (arc.side == EdgeSide.LEFT) {
                    event.rawX - arcDownX
                } else {
                    arcDownX - event.rawX
                }
                if (!arcOpened && inward > 14f * density) {
                    arcOpened = true
                    openArc(arc, screenWidth, screenHeight)
                }
                arcView?.onFingerMove(event.rawX, event.rawY)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val selected = arcView?.selectedChoice()
                val wasOpened = arcOpened
                closeArc()
                arcOpened = false
                if (event.actionMasked == MotionEvent.ACTION_UP &&
                    wasOpened && selected != null
                ) {
                    if (arc.vibration) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                    }
                    onAction(selected)
                }
            }
        }
        return true
    }

    private fun openArc(arc: ArcMenuSettings, screenWidth: Int, screenHeight: Int) {
        closeArc()
        val view = ArcMenuView(
            context = context,
            arc = arc,
            accentColor = lastAccent,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            centerY = arcDownY,
        )
        val params = fullScreenParams(touchable = false)
        runCatching { windowManager.addView(view, params) }
            .onSuccess { arcView = view }
    }

    private fun closeArc() {
        arcView?.let { view -> runCatching { windowManager.removeView(view) } }
        arcView = null
    }

    // --- Dock -------------------------------------------------------------

    private var dockDownX = 0f
    private var dockDownY = 0f

    private fun handleDockTouch(
        view: View,
        event: MotionEvent,
        dock: DockSettings,
        screenWidth: Int,
        screenHeight: Int,
    ): Boolean {
        val density = context.resources.displayMetrics.density
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dockDownX = event.rawX
                dockDownY = event.rawY
            }
            MotionEvent.ACTION_UP -> {
                val inward = if (dock.side == EdgeSide.LEFT) {
                    event.rawX - dockDownX
                } else {
                    dockDownX - event.rawX
                }
                val moved = hypot(event.rawX - dockDownX, event.rawY - dockDownY)
                // Tap ou glisser vers l'intérieur : les deux ouvrent le dock.
                if (inward > 20f * density || moved < 18f * density) {
                    if (dockView != null) closeDock() else {
                        openDock(dock, screenWidth, screenHeight)
                    }
                }
            }
        }
        return true
    }

    private fun openDock(dock: DockSettings, screenWidth: Int, screenHeight: Int) {
        closeDock()
        val view = DockPanelView(
            context = context,
            dock = dock,
            accentColor = lastAccent,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            onSelect = { choice ->
                if (dock.closeAfterChoice) closeDock()
                onAction(choice)
            },
            onDismiss = { closeDock() },
            onInteract = { scheduleDockAutoHide(dock) },
        )
        val params = fullScreenParams(touchable = true)
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                dockView = view
                scheduleDockAutoHide(dock)
            }
    }

    private val dockAutoHide = Runnable { closeDock() }

    private fun scheduleDockAutoHide(dock: DockSettings) {
        handler.removeCallbacks(dockAutoHide)
        if (dock.autoHideSec > 0f) {
            handler.postDelayed(dockAutoHide, (dock.autoHideSec * 1000f).toLong())
        }
    }


    private fun closeDock() {
        handler.removeCallbacks(dockAutoHide)
        dockView?.let { view -> runCatching { windowManager.removeView(view) } }
        dockView = null
    }

    // --- Commun -----------------------------------------------------------

    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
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

    private fun fullScreenParams(touchable: Boolean): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
    }
}

private fun resolveColor(colorArgb: Long, accent: Int, opacityPercent: Float): Int {
    val base = if (colorArgb != 0L) colorArgb.toInt() else accent
    val alpha = (opacityPercent.coerceIn(5f, 100f) / 100f * 255f).toInt()
    return Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
}


private fun choiceLabel(choice: ActionChoice): String =
    choice.label.ifBlank { choice.action.label }

/** Icônes d'applications, mises en cache par paquet (mémoire seulement). */
private object AppIconCache {
    private val cache = mutableMapOf<String, Bitmap?>()

    fun icon(context: Context, packageName: String, sizePx: Int): Bitmap? {
        if (packageName.isBlank()) return null
        val key = "$packageName@$sizePx"
        if (cache.containsKey(key)) return cache[key]
        val bitmap = runCatching {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                Bitmap.createScaledBitmap(drawable.bitmap, sizePx, sizePx, true)
            } else {
                val created = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(created)
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(canvas)
                created
            }
        }.getOrNull()
        if (cache.size > 64) cache.clear()
        cache[key] = bitmap
        return bitmap
    }
}

/** Poignée / languette discrète collée au bord. */
private class HandleView(
    context: Context,
    private val color: Int,
    private val glyph: String,
    private val side: EdgeSide,
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = min(width, height) / 2f
        val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
        paint.color = color
        // Coins arrondis seulement côté intérieur : la poignée épouse le bord.
        val radii = if (side == EdgeSide.LEFT) {
            floatArrayOf(0f, 0f, radius, radius, radius, radius, 0f, 0f)
        } else {
            floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius)
        }
        val path = android.graphics.Path().apply {
            addRoundRect(rect, radii, android.graphics.Path.Direction.CW)
        }
        canvas.drawPath(path, paint)
        drawOrbitIcon(
            canvas, glyph, width / 2f, height / 2f,
            min(width * 0.8f, 20f * resources.displayMetrics.density),
            Color.WHITE,
        )
    }
}

/**
 * Vue plein écran du menu en arc. Non tactile : le geste reste capté par
 * la poignée, qui lui transmet la position du doigt. Relâcher sur une
 * action la déclenche ; relâcher au centre ou hors arc annule.
 */
private class ArcMenuView(
    context: Context,
    private val arc: ArcMenuSettings,
    private val accentColor: Int,
    private val screenWidth: Int,
    private val screenHeight: Int,
    centerY: Float,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val centerX = if (arc.side == EdgeSide.LEFT) 0f else screenWidth.toFloat()
    private val centerYClamped = centerY.coerceIn(
        arc.radiusDp * density * 0.8f,
        max(arc.radiusDp * density * 0.8f, screenHeight - arc.radiusDp * density * 0.8f),
    )
    private val openedAt = System.currentTimeMillis()
    private var fingerX = centerX
    private var fingerY = centerYClamped
    private var selectedIndex = -1

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }

    fun onFingerMove(rawX: Float, rawY: Float) {
        fingerX = rawX
        fingerY = rawY
        val next = computeSelection()
        if (next != selectedIndex) {
            selectedIndex = next
            if (next >= 0 && arc.vibration) {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        invalidate()
    }

    fun selectedChoice(): ActionChoice? =
        arc.actions.getOrNull(selectedIndex)

    private fun entryCenter(index: Int, progress: Float): Pair<Float, Float> {
        val count = arc.actions.size
        val inwardAngle = if (arc.side == EdgeSide.LEFT) 0.0 else PI
        val spread = Math.toRadians(arc.openingAngleDeg.toDouble())
        val angle = if (count <= 1) {
            inwardAngle
        } else {
            inwardAngle - spread / 2 + spread * index / (count - 1)
        }
        val radius = arc.radiusDp * density * progress
        return (centerX + radius * cos(angle)).toFloat() to
            (centerYClamped + radius * sin(angle)).toFloat()
    }

    private fun computeSelection(): Int {
        val distance = hypot(fingerX - centerX, fingerY - centerYClamped)
        val radius = arc.radiusDp * density
        // Centre = annulation ; trop loin de l'arc = annulation aussi.
        if (distance < radius * 0.42f || distance > radius * 1.75f) return -1
        var best = -1
        var bestDistance = Float.MAX_VALUE
        arc.actions.indices.forEach { index ->
            val (x, y) = entryCenter(index, 1f)
            val d = hypot(fingerX - x, fingerY - y)
            if (d < bestDistance) {
                bestDistance = d
                best = index
            }
        }
        return if (bestDistance <= max(arc.iconSizeDp * density, radius * 0.62f)) {
            best
        } else {
            -1
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val elapsed = System.currentTimeMillis() - openedAt
        val duration = arc.animationMs.coerceAtLeast(1f)
        val progress = (elapsed / duration).coerceIn(0f, 1f)
        val eased = 1f - (1f - progress) * (1f - progress)
        if (progress < 1f) postInvalidateOnAnimation()

        canvas.drawColor(Color.argb((110 * eased).toInt(), 0, 0, 0))

        // Guide de l'arc.
        val radius = arc.radiusDp * density * eased
        strokePaint.color = resolveColor(arc.colorArgb, accentColor, 45f)
        strokePaint.strokeWidth = 2.5f * density
        val oval = RectF(
            centerX - radius, centerYClamped - radius,
            centerX + radius, centerYClamped + radius,
        )
        val startAngle = if (arc.side == EdgeSide.LEFT) {
            -arc.openingAngleDeg / 2f
        } else {
            180f - arc.openingAngleDeg / 2f
        }
        canvas.drawArc(oval, startAngle, arc.openingAngleDeg, false, strokePaint)

        val iconRadius = arc.iconSizeDp * density / 2f
        arc.actions.forEachIndexed { index, choice ->
            val (x, y) = entryCenter(index, eased)
            val selected = index == selectedIndex
            val r = iconRadius * if (selected) 1.22f else 1f
            fillPaint.color = if (selected) {
                resolveColor(arc.colorArgb, accentColor, 100f)
            } else {
                Color.argb(235, 24, 24, 28)
            }
            canvas.drawCircle(x, y, r, fillPaint)
            strokePaint.color = resolveColor(
                arc.colorArgb, accentColor, if (selected) 100f else 55f,
            )
            strokePaint.strokeWidth = (if (selected) 3f else 1.6f) * density
            canvas.drawCircle(x, y, r, strokePaint)

            val icon = if (choice.action == GestureAction.OPEN_APP) {
                AppIconCache.icon(context, choice.packageName, (r * 1.25f).toInt())
            } else {
                null
            }
            if (icon != null) {
                val half = r * 0.62f
                canvas.drawBitmap(
                    icon, null,
                    RectF(x - half, y - half, x + half, y + half), null,
                )
            } else {
                drawOrbitIcon(
                    canvas, actionIconName(choice.action), x, y,
                    r * 1.05f, Color.WHITE,
                )
            }
            if (arc.showLabels) {
                labelPaint.textSize = 11f * density
                labelPaint.alpha = if (selected) 255 else 190
                val label = shortDockLabel(choice)
                canvas.drawText(label, x, y + r + 15f * density, labelPaint)
            }
        }

        // Centre : zone d'annulation, avec le nom de la sélection.
        fillPaint.color = Color.argb(220, 24, 24, 28)
        val centerRadius = 30f * density * eased
        val centerDrawX = if (arc.side == EdgeSide.LEFT) {
            centerRadius * 0.55f
        } else {
            screenWidth - centerRadius * 0.55f
        }
        canvas.drawCircle(centerDrawX, centerYClamped, centerRadius, fillPaint)
        drawOrbitIcon(
            canvas, "close", centerDrawX, centerYClamped,
            18f * density, Color.WHITE,
        )
        selectedChoice()?.let { choice ->
            labelPaint.textSize = 15f * density
            labelPaint.alpha = 255
            val labelX = if (arc.side == EdgeSide.LEFT) {
                radius + iconRadius + 26f * density
            } else {
                screenWidth - radius - iconRadius - 26f * density
            }
            canvas.drawText(
                choiceLabel(choice), labelX,
                centerYClamped - radius - iconRadius - 14f * density, labelPaint,
            )
        }
    }
}

/** Libellés courts du dock : jamais coupés au milieu d'un mot. */
private fun shortDockLabel(choice: ActionChoice): String =
    choice.label.ifBlank {
        when (choice.action) {
            GestureAction.RECENTS -> "Applications"
            GestureAction.NOTIFICATIONS -> "Notifications"
            GestureAction.QUICK_SETTINGS -> "Réglages"
            GestureAction.SCREENSHOT -> "Capture"
            GestureAction.LOCK_SCREEN -> "Verrouiller"
            GestureAction.MEDIA_PLAY_PAUSE -> "Lecture"
            GestureAction.FLASHLIGHT -> "Torche"
            else -> choice.action.label
        }
    }

/** Libellé sur 2 lignes maximum, coupé aux espaces seulement. */
private fun DockPanelView.drawDockLabel(
    canvas: Canvas, label: String, centerX: Float, top: Float, cellWidth: Float,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        alpha = 220
        textSize = 10.5f * density
    }
    val maxWidth = cellWidth - 8f * density
    val words = label.split(" ").filter { it.isNotBlank() }
    val lines = mutableListOf<String>()
    var current = ""
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= maxWidth || current.isEmpty()) {
            current = candidate
        } else {
            lines.add(current)
            current = word
        }
        if (lines.size == 2) break
    }
    if (current.isNotEmpty() && lines.size < 2) lines.add(current)
    lines.take(2).forEachIndexed { index, line ->
        canvas.drawText(line, centerX, top + (14f + index * 12f) * density, paint)
    }
}

/**
 * Panneau du dock : grille d'entrées + curseurs volume/luminosité.
 * Tap extérieur, choix d'une entrée ou délai écoulé : fermeture selon
 * les réglages.
 */
private class DockPanelView(
    context: Context,
    private val dock: DockSettings,
    private val accentColor: Int,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val onSelect: (ActionChoice) -> Unit,
    private val onDismiss: () -> Unit,
    private val onInteract: () -> Unit,
) : View(context) {

    internal val density = resources.displayMetrics.density
    private val openedAt = System.currentTimeMillis()
    private val columns = dock.columns.toInt().coerceIn(2, 4)
    private val rows = max(1, (dock.actions.size + columns - 1) / columns)
    private val cellDp = dock.iconSizeDp + 40f
    private val panelWidth = dock.panelWidthDp * density
    private val slidersHeightDp =
        (if (dock.volumeSlider) 52f else 0f) +
            (if (dock.brightnessSlider) 52f else 0f)
    private val panelHeight = (rows * cellDp + slidersHeightDp + 30f) * density
    private val panelTop = (dock.positionYPercent / 100f *
        (screenHeight - panelHeight)).coerceIn(
        8f * density, max(8f * density, screenHeight - panelHeight - 8f * density),
    )

    private var volumeFraction = currentVolumeFraction()
    private var brightnessFraction = currentBrightnessFraction()
    private var draggingSlider: String? = null
    private var pressedIndex = -1

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = Color.WHITE
    }

    private fun panelLeft(progress: Float): Float {
        val hidden = if (dock.side == EdgeSide.LEFT) -panelWidth else screenWidth.toFloat()
        val shown = if (dock.side == EdgeSide.LEFT) {
            10f * density
        } else {
            screenWidth - panelWidth - 10f * density
        }
        return hidden + (shown - hidden) * progress
    }

    private fun progress(): Float {
        val elapsed = System.currentTimeMillis() - openedAt
        return (elapsed / 200f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }
    }

    private fun entryCenter(index: Int, left: Float): Pair<Float, Float> {
        val column = index % columns
        val row = index / columns
        val cellWidth = panelWidth / columns
        return (left + cellWidth * (column + 0.5f)) to
            (panelTop + (16f + cellDp * row + dock.iconSizeDp / 2f) * density)
    }

    private fun sliderRect(kind: String, left: Float): RectF? {
        var topDp = 16f + rows * cellDp + 8f
        if (dock.volumeSlider) {
            if (kind == "volume") {
                return RectF(
                    left + 44f * density, panelTop + (topDp + 14f) * density,
                    left + panelWidth - 18f * density,
                    panelTop + (topDp + 30f) * density,
                )
            }
            topDp += 52f
        }
        if (dock.brightnessSlider && kind == "brightness") {
            return RectF(
                left + 44f * density, panelTop + (topDp + 14f) * density,
                left + panelWidth - 18f * density,
                panelTop + (topDp + 30f) * density,
            )
        }
        return null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val progress = progress()
        if (progress < 1f) postInvalidateOnAnimation()
        canvas.drawColor(Color.argb((70 * progress).toInt(), 0, 0, 0))
        val left = panelLeft(progress)
        val panelRect = RectF(left, panelTop, left + panelWidth, panelTop + panelHeight)
        fillPaint.color = if (dock.panelColorArgb != 0L) {
            resolveColor(dock.panelColorArgb, accentColor, dock.panelOpacityPercent)
        } else {
            Color.argb(
                (dock.panelOpacityPercent / 100f * 255f).toInt(), 16, 16, 20,
            )
        }
        val corner = dock.cornerRadiusDp * density
        canvas.drawRoundRect(panelRect, corner, corner, fillPaint)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * density
            color = resolveColor(dock.colorArgb, accentColor, 55f)
        }
        canvas.drawRoundRect(panelRect, corner, corner, stroke)

        val iconRadius = dock.iconSizeDp * density / 2f
        dock.actions.forEachIndexed { index, choice ->
            val (x, y) = entryCenter(index, left)
            fillPaint.color = if (index == pressedIndex) {
                resolveColor(dock.colorArgb, accentColor, 100f)
            } else {
                Color.argb(255, 38, 38, 44)
            }
            canvas.drawCircle(x, y, iconRadius, fillPaint)
            val icon = if (choice.action == GestureAction.OPEN_APP) {
                AppIconCache.icon(
                    context, choice.packageName, (iconRadius * 1.25f).toInt(),
                )
            } else {
                null
            }
            if (icon != null) {
                val half = iconRadius * 0.62f
                canvas.drawBitmap(
                    icon, null, RectF(x - half, y - half, x + half, y + half), null,
                )
            } else {
                drawOrbitIcon(
                    canvas, actionIconName(choice.action), x, y,
                    iconRadius * 1.05f, Color.WHITE,
                )
            }
            labelPaint.textSize = 10.5f * density
            labelPaint.alpha = 220
            drawDockLabel(canvas, shortDockLabel(choice), x, y + iconRadius, panelWidth / columns)
        }

        drawSlider(canvas, left, "volume", "volume", volumeFraction)
        drawSlider(canvas, left, "brightness", "brightness", brightnessFraction)
    }

    private fun drawSlider(
        canvas: Canvas,
        left: Float,
        kind: String,
        glyph: String,
        fraction: Float,
    ) {
        val rect = sliderRect(kind, left) ?: return
        drawOrbitIcon(
            canvas, glyph, left + 24f * density, rect.centerY(),
            20f * density, Color.WHITE,
        )
        val track = RectF(rect.left, rect.centerY() - 3f * density, rect.right,
            rect.centerY() + 3f * density)
        fillPaint.color = Color.argb(90, 255, 255, 255)
        canvas.drawRoundRect(track, 3f * density, 3f * density, fillPaint)
        val filled = RectF(
            track.left, track.top,
            track.left + track.width() * fraction.coerceIn(0f, 1f), track.bottom,
        )
        fillPaint.color = resolveColor(dock.colorArgb, accentColor, 100f)
        canvas.drawRoundRect(filled, 3f * density, 3f * density, fillPaint)
        canvas.drawCircle(filled.right, rect.centerY(), 9f * density, fillPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        onInteract()
        val left = panelLeft(1f)
        val panelRect = RectF(left, panelTop, left + panelWidth, panelTop + panelHeight)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!panelRect.contains(event.x, event.y)) {
                    if (dock.closeOnOutsideTap) onDismiss()
                    return true
                }
                draggingSlider = listOf("volume", "brightness").firstOrNull { kind ->
                    sliderRect(kind, left)?.let { rect ->
                        RectF(
                            rect.left - 12f * density, rect.top - 14f * density,
                            rect.right + 12f * density, rect.bottom + 14f * density,
                        ).contains(event.x, event.y)
                    } == true
                }
                if (draggingSlider != null) {
                    applySlider(draggingSlider!!, event.x, left)
                } else {
                    pressedIndex = entryAt(event.x, event.y, left)
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                draggingSlider?.let { applySlider(it, event.x, left) }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                val slider = draggingSlider
                draggingSlider = null
                if (slider == null) {
                    val index = entryAt(event.x, event.y, left)
                    if (index >= 0 && index == pressedIndex) {
                        performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        onSelect(dock.actions[index])
                    }
                }
                pressedIndex = -1
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                draggingSlider = null
                pressedIndex = -1
                invalidate()
            }
        }
        return true
    }

    private fun entryAt(x: Float, y: Float, left: Float): Int {
        val iconRadius = dock.iconSizeDp * density / 2f + 8f * density
        return dock.actions.indices.firstOrNull { index ->
            val (cx, cy) = entryCenter(index, left)
            hypot(x - cx, y - cy) <= iconRadius
        } ?: -1
    }

    private fun applySlider(kind: String, x: Float, left: Float) {
        val rect = sliderRect(kind, left) ?: return
        val fraction = ((x - rect.left) / rect.width()).coerceIn(0f, 1f)
        if (kind == "volume") {
            volumeFraction = fraction
            val audio = context.getSystemService(AudioManager::class.java) ?: return
            val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            runCatching {
                audio.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    (fraction * maxVolume).toInt().coerceIn(0, maxVolume),
                    0,
                )
            }
        } else {
            brightnessFraction = fraction
            if (!Settings.System.canWrite(context)) {
                // Aucune permission déclarée : accès spécial « modifier les
                // réglages système », accordé par l'utilisateur s'il le veut.
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }
                onDismiss()
                return
            }
            runCatching {
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
                Settings.System.putInt(
                    context.contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    (fraction * 255f).toInt().coerceIn(1, 255),
                )
            }
        }
    }

    private fun currentVolumeFraction(): Float {
        val audio = context.getSystemService(AudioManager::class.java) ?: return 0.5f
        val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        if (maxVolume <= 0) return 0.5f
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume
    }

    private fun currentBrightnessFraction(): Float = runCatching {
        Settings.System.getInt(
            context.contentResolver, Settings.System.SCREEN_BRIGHTNESS,
        ) / 255f
    }.getOrDefault(0.5f).coerceIn(0f, 1f)
}
