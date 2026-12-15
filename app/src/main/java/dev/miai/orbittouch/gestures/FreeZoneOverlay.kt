// Attention : Code généré par IA
package dev.miai.orbittouch.gestures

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
import dev.miai.orbittouch.model.FreeZone
import dev.miai.orbittouch.model.FreeZoneShape
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.Phase6Settings
import dev.miai.orbittouch.model.Trigger
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Zones de gestes libres hors bords (0.6.0).
 *
 * Chaque zone est une petite fenêtre d'accessibilité translucide. Elle ne
 * capte que les touches qui commencent dans son rectangle ; taille,
 * opacité et sensibilité sont réglables, et les applications exclues la
 * masquent entièrement. Aucune lecture du contenu de l'écran.
 */
class FreeZoneOverlayController(
    private val context: Context,
    private val onAction: (ActionChoice) -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<View>()
    private var lastState: String? = null

    var activeCount: Int = 0
        private set

    fun update(
        settings: Phase6Settings,
        accent: Int,
        visible: Boolean,
        foregroundPackage: String?,
    ) {
        val metrics = context.resources.displayMetrics
        val state = "$settings|$accent|$visible|$foregroundPackage|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        if (state == lastState) return
        lastState = state
        removeAll()
        if (!settings.freeZonesEnabled || !visible) return
        if (foregroundPackage != null && foregroundPackage in settings.excludedPackages) {
            return
        }
        val (screenWidth, screenHeight) = screenSize()
        settings.freeZones.filter { it.enabled }.take(12).forEach { zone ->
            val widthPx = (screenWidth * zone.widthPercent / 100f).toInt()
                .coerceAtLeast(36)
            val heightPx = (screenHeight * zone.heightPercent / 100f).toInt()
                .coerceAtLeast(36)
            val x = (zone.xPercent / 100f * (screenWidth - widthPx)).toInt()
                .coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
            val y = (zone.yPercent / 100f * (screenHeight - heightPx)).toInt()
                .coerceIn(0, (screenHeight - heightPx).coerceAtLeast(0))
            val view = FreeZoneView(context, zone, settings, accent, onAction)
            val params = WindowManager.LayoutParams(
                widthPx, heightPx,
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
            runCatching { windowManager.addView(view, params) }
                .onSuccess { views.add(view) }
        }
        activeCount = views.size
    }

    fun removeAll() {
        views.forEach { view -> runCatching { windowManager.removeView(view) } }
        views.clear()
        activeCount = 0
    }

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
}

private class FreeZoneView(
    context: Context,
    private val zone: FreeZone,
    private val settings: Phase6Settings,
    private val accent: Int,
    private val onAction: (ActionChoice) -> Unit,
) : View(context) {
    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var triggered = false
    private var holdProgress = 0f
    private var lastTapTime = 0L

    private val longPressRunnable = Runnable {
        if (!triggered) fire(Trigger.LONG_PRESS)
    }
    private val holdRunnable = object : Runnable {
        override fun run() {
            if (triggered) return
            val elapsed = System.currentTimeMillis() - holdStartMs
            holdProgress = (elapsed / settings.freeZoneSwipeHoldMs).coerceIn(0f, 1f)
            invalidate()
            if (holdProgress >= 1f) {
                fire(Trigger.SWIPE_HOLD)
            } else {
                handler.postDelayed(this, 40L)
            }
        }
    }
    private var holdStartMs = 0L
    private var holdArmed = false
    private val tapRunnable = Runnable {
        if (!triggered) fire(Trigger.TAP)
    }

    init {
        contentDescription = "Zone libre ${zone.name}"
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacksAndMessages(null)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!settings.freeZonesShow && holdProgress <= 0f) return
        val rect = RectF(2f * density, 2f * density, width - 2f * density, height - 2f * density)
        val radius = when (zone.shape) {
            FreeZoneShape.CIRCLE -> minOf(rect.width(), rect.height()) / 2f
            FreeZoneShape.BAND_HORIZONTAL, FreeZoneShape.BAND_VERTICAL ->
                minOf(rect.width(), rect.height()) / 2f
            FreeZoneShape.ROUNDED_RECT -> 22f * density
        }
        fillPaint.color = accent
        fillPaint.alpha = (zone.opacityPercent / 100f * 255).toInt().coerceIn(0, 255)
        if (zone.shape == FreeZoneShape.CIRCLE) {
            canvas.drawCircle(rect.centerX(), rect.centerY(), radius, fillPaint)
        } else {
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
        }
        strokePaint.color = accent
        strokePaint.alpha = 150
        strokePaint.strokeWidth = 1.4f * density
        if (zone.shape == FreeZoneShape.CIRCLE) {
            canvas.drawCircle(rect.centerX(), rect.centerY(), radius, strokePaint)
        } else {
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        if (settings.freeZonesShow) {
            textPaint.color = Color.WHITE
            textPaint.alpha = 220
            textPaint.textSize = 15f * density
            val baseline = rect.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText("◎", rect.centerX(), baseline, textPaint)
        }
        if (holdProgress > 0f) {
            strokePaint.color = Color.WHITE
            strokePaint.alpha = 235
            strokePaint.strokeWidth = 3f * density
            strokePaint.strokeCap = Paint.Cap.ROUND
            val arc = RectF(
                rect.centerX() - 18f * density, rect.centerY() - 18f * density,
                rect.centerX() + 18f * density, rect.centerY() + 18f * density,
            )
            canvas.drawArc(arc, -90f, 360f * holdProgress, false, strokePaint)
        }
    }

    private fun hasAction(trigger: Trigger): Boolean =
        zone.choiceFor(trigger).action != GestureAction.NONE

    private fun fire(trigger: Trigger) {
        val choice = zone.choiceFor(trigger)
        if (choice.action == GestureAction.NONE) return
        triggered = true
        holdProgress = 0f
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(tapRunnable)
        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        onAction(choice)
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                downTime = event.eventTime
                triggered = false
                holdArmed = false
                holdProgress = 0f
                if (hasAction(Trigger.LONG_PRESS)) {
                    handler.postDelayed(
                        longPressRunnable,
                        settings.freeZoneLongPressMs.toLong().coerceIn(250L, 1500L),
                    )
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (triggered) return true
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val distance = hypot(dx, dy)
                val threshold = settings.freeZoneThresholdDp * density
                if (distance > 14f * density) {
                    handler.removeCallbacks(longPressRunnable)
                    handler.removeCallbacks(tapRunnable)
                }
                // Glissé long en temps : glisser puis maintenir.
                if (hasAction(Trigger.SWIPE_HOLD) && distance >= threshold && !holdArmed) {
                    holdArmed = true
                    holdStartMs = System.currentTimeMillis()
                    handler.post(holdRunnable)
                }
                if (distance >= threshold * 2.4f && hasAction(Trigger.SWIPE_LONG)) {
                    fire(Trigger.SWIPE_LONG)
                    return true
                }
                if (distance >= threshold) {
                    val direction = when {
                        abs(dx) >= abs(dy) && dx < 0 -> Trigger.SWIPE_LEFT
                        abs(dx) >= abs(dy) -> Trigger.SWIPE_RIGHT
                        dy < 0 -> Trigger.SWIPE_UP
                        else -> Trigger.SWIPE_DOWN
                    }
                    // Le directionnel et le glisser normal attendent le
                    // relâchement si un glissé long (distance ou temps)
                    // peut encore les remplacer.
                    if (!hasAction(Trigger.SWIPE_LONG) && !hasAction(Trigger.SWIPE_HOLD)) {
                        fire(if (hasAction(direction)) direction else Trigger.SWIPE)
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                handler.removeCallbacks(holdRunnable)
                holdProgress = 0f
                invalidate()
                if (triggered) return true
                val dx = event.rawX - downX
                val dy = event.rawY - downY
                val distance = hypot(dx, dy)
                val threshold = settings.freeZoneThresholdDp * density
                val duration = event.eventTime - downTime
                when {
                    distance >= threshold -> {
                        val direction = when {
                            abs(dx) >= abs(dy) && dx < 0 -> Trigger.SWIPE_LEFT
                            abs(dx) >= abs(dy) -> Trigger.SWIPE_RIGHT
                            dy < 0 -> Trigger.SWIPE_UP
                            else -> Trigger.SWIPE_DOWN
                        }
                        fire(if (hasAction(direction)) direction else Trigger.SWIPE)
                    }
                    duration < 350L -> {
                        val now = System.currentTimeMillis()
                        if (hasAction(Trigger.DOUBLE_TAP) && now - lastTapTime < 380L) {
                            handler.removeCallbacks(tapRunnable)
                            lastTapTime = 0L
                            fire(Trigger.DOUBLE_TAP)
                        } else {
                            lastTapTime = now
                            if (hasAction(Trigger.DOUBLE_TAP)) {
                                handler.postDelayed(tapRunnable, 380L)
                            } else {
                                fire(Trigger.TAP)
                            }
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacksAndMessages(null)
                holdProgress = 0f
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
