// Attention : Code généré par IA
package dev.miai.orbittouch.gestures

import android.content.Context
import android.os.Build
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.miai.orbittouch.model.Edge
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.GestureSettings
import dev.miai.orbittouch.model.Trigger
import dev.miai.orbittouch.model.ZoneSettings
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Crée et retire les fenêtres de zones de gestes sur les bords de l'écran.
 * Chaque zone est une petite fenêtre overlay non focusable : les touches
 * en dehors des zones vont normalement aux applications.
 */
class GestureOverlayController(
    private val context: Context,
    private val onGesture: (ZoneSettings, Trigger) -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<View>()

    /** Nombre de zones actuellement affichées (diagnostic dans les réglages). */
    var activeZoneCount: Int = 0
        private set

    private var lastState: String? = null

    fun update(settings: GestureSettings, accentColor: Int, visible: Boolean) {
        val metrics = context.resources.displayMetrics
        val state = "$settings|$accentColor|$visible|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        if (state == lastState) return
        lastState = state
        removeAll()
        activeZoneCount = 0
        if (!settings.enabled || !visible) return

        // Taille physique complète : displayMetrics exclut la barre de
        // navigation, ce qui laissait les zones du bas trop hautes.
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        val screenWidth = bounds?.width() ?: metrics.widthPixels
        val screenHeight = bounds?.height() ?: metrics.heightPixels
        val density = metrics.density
        val thicknessPx = (settings.thicknessDp * density).toInt().coerceAtLeast(8)

        settings.zones.filter { it.enabled }.forEach { zone ->
            val hasAction = listOf(zone.swipe, zone.tap, zone.longPress)
                .any { it.action != GestureAction.NONE }
            if (!hasAction && !settings.showZones) return@forEach

            val view = GestureZoneView(context, zone, settings, accentColor, onGesture)
            val params = layoutParams(
                zone = zone,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                thicknessPx = thicknessPx,
                segmentLengthPercent = settings.segmentLengthPercent,
                insetPx = (settings.edgeInsetDp * density).toInt(),
                offsetXPx = (settings.offsetXDp * density).toInt(),
                offsetYPx = (settings.offsetYDp * density).toInt(),
            )
            runCatching { windowManager.addView(view, params) }
                .onSuccess {
                    views.add(view)
                    activeZoneCount = views.size
                }
        }
    }

    fun removeAll() {
        views.forEach { view -> runCatching { windowManager.removeView(view) } }
        views.clear()
    }

    private fun layoutParams(
        zone: ZoneSettings,
        screenWidth: Int,
        screenHeight: Int,
        thicknessPx: Int,
        segmentLengthPercent: Float,
        insetPx: Int,
        offsetXPx: Int,
        offsetYPx: Int,
    ): WindowManager.LayoutParams {
        val vertical = zone.edge == Edge.LEFT || zone.edge == Edge.RIGHT
        val edgeLength = if (vertical) screenHeight else screenWidth
        val third = edgeLength / 3f
        val segmentLength = (third * segmentLengthPercent / 100f).toInt()
            .coerceAtLeast(thicknessPx)
        val segmentStart = (third * zone.segment + (third - segmentLength) / 2f).toInt()

        val width = if (vertical) thicknessPx else segmentLength
        val height = if (vertical) segmentLength else thicknessPx
        val x = when (zone.edge) {
            Edge.LEFT -> insetPx
            Edge.RIGHT -> screenWidth - thicknessPx - insetPx
            else -> segmentStart
        } + offsetXPx
        val y = when (zone.edge) {
            Edge.TOP -> insetPx
            Edge.BOTTOM -> screenHeight - thicknessPx - insetPx
            else -> segmentStart
        } + offsetYPx

        // Fenêtre d'accessibilité : le type prévu pour les services comme le
        // nôtre, plus fiable sur MIUI qu'une superposition classique.
        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
    }
}

/** Vue tactile d'une zone : reconnaît glisser, tap et appui long. */
private class GestureZoneView(
    context: Context,
    private val zone: ZoneSettings,
    private val settings: GestureSettings,
    private val accentColor: Int,
    private val onGesture: (ZoneSettings, Trigger) -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val thresholdPx = settings.thresholdDp * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var triggered = false
    private var progress = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Empêche la navigation gestuelle du système de voler le glisser
        // qui commence sur la zone (retour arrière système, etc.).
        systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
    }

    private val longPressRunnable = Runnable {
        if (!triggered && zone.longPress.action != GestureAction.NONE) {
            triggered = true
            fire(Trigger.LONG_PRESS)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = min(width, height) / 2f
        if (settings.showZones) {
            paint.alpha = 70
            canvas.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint)
        }
        if (settings.visualFeedback && progress > 0f) {
            paint.alpha = 220
            val maxReach = max(width, height) * 2.2f
            val reach = maxReach * progress
            val rect = when (zone.edge) {
                Edge.LEFT -> RectF(0f, height / 2f - radius, reach, height / 2f + radius)
                Edge.RIGHT -> RectF(width - reach, height / 2f - radius, width.toFloat(), height / 2f + radius)
                Edge.BOTTOM -> RectF(width / 2f - radius, height - reach, width / 2f + radius, height.toFloat())
                Edge.TOP -> RectF(width / 2f - radius, 0f, width / 2f + radius, reach)
            }
            canvas.drawRoundRect(rect, radius, radius, paint)
        }
        paint.alpha = 255
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downTime = event.eventTime
                triggered = false
                progress = 0f
                handler.postDelayed(longPressRunnable, LONG_PRESS_MS)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (hypot(dx, dy) > TOUCH_SLOP_DP * density) {
                    handler.removeCallbacks(longPressRunnable)
                }
                val inward = inwardDistance(dx, dy)
                val along = alongDistance(dx, dy)
                progress = (inward / thresholdPx).coerceIn(0f, 1f)
                if (settings.visualFeedback) invalidate()
                if (!triggered &&
                    zone.swipe.action != GestureAction.NONE &&
                    inward >= thresholdPx &&
                    inward > abs(along) * 0.6f
                ) {
                    triggered = true
                    handler.removeCallbacks(longPressRunnable)
                    fire(Trigger.SWIPE)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                val dx = event.x - downX
                val dy = event.y - downY
                val duration = event.eventTime - downTime
                if (!triggered &&
                    zone.tap.action != GestureAction.NONE &&
                    duration < TAP_MAX_MS &&
                    hypot(dx, dy) < TOUCH_SLOP_DP * density
                ) {
                    triggered = true
                    fire(Trigger.TAP)
                }
                progress = 0f
                if (settings.visualFeedback) invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                progress = 0f
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun inwardDistance(dx: Float, dy: Float): Float = when (zone.edge) {
        Edge.LEFT -> dx
        Edge.RIGHT -> -dx
        Edge.BOTTOM -> -dy
        Edge.TOP -> dy
    }

    private fun alongDistance(dx: Float, dy: Float): Float = when (zone.edge) {
        Edge.LEFT, Edge.RIGHT -> dy
        Edge.BOTTOM, Edge.TOP -> dx
    }

    private fun fire(trigger: Trigger) {
        if (settings.vibration) {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }
        onGesture(zone, trigger)
    }

    companion object {
        private const val LONG_PRESS_MS = 450L
        private const val TAP_MAX_MS = 300L
        private const val TOUCH_SLOP_DP = 14f
    }
}
