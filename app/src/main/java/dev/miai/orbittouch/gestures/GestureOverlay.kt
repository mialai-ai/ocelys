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
import dev.miai.orbittouch.model.ActivationAnimation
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
            val hasAction = zone.hasAnyAction()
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

/**
 * Vue tactile d'une zone : glisser (vers l'intérieur), glisser long,
 * glissement directionnel, tap et appui long.
 *
 * Priorités quand plusieurs déclencheurs se recouvrent :
 * - une direction précise non dirigée vers l'intérieur gagne dès la
 *   distance normale ;
 * - vers l'intérieur, si un glisser long est assigné, le glisser normal
 *   attend le relâchement (ou la distance longue, qui déclenche le
 *   glisser long) ; sinon il se déclenche dès la distance normale,
 *   comme avant la 0.3.1 ;
 * - une action directionnelle vers l'intérieur remplace le glisser
 *   normal à distance normale, le glisser long garde la priorité à
 *   distance longue.
 */
private class GestureZoneView(
    context: Context,
    private val zone: ZoneSettings,
    private val settings: GestureSettings,
    private val accentColor: Int,
    private val onGesture: (ZoneSettings, Trigger) -> Unit,
) : View(context) {

    private val density = resources.displayMetrics.density
    private val thresholdPx = settings.thresholdDp * density
    private val longThresholdPx =
        max(settings.longSwipeThresholdDp, settings.thresholdDp + 20f) * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var downY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var downTime = 0L
    private var triggered = false
    private var progress = 0f
    private var progressLong = false
    private var holdAnchorX = 0f
    private var holdAnchorY = 0f
    private var holdStartTime = 0L
    private var holdArmed = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Empêche la navigation gestuelle du système de voler le glisser
        // qui commence sur la zone (retour arrière système, etc.).
        systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(holdRunnable)
        super.onDetachedFromWindow()
    }

    /**
     * Glissé long en temps : après le glissement, maintenir le doigt
     * relativement immobile pendant la durée réglée. Le retour visuel se
     * remplit ; relâcher trop tôt annule (repli sur l'action normale).
     */
    private val holdRunnable = object : Runnable {
        override fun run() {
            if (triggered || !holdArmed) return
            val elapsed = System.currentTimeMillis() - holdStartTime
            val duration = settings.swipeHoldMs.toLong().coerceIn(250L, 2000L)
            progress = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            progressLong = true
            invalidate()
            if (elapsed >= duration) {
                triggered = true
                holdArmed = false
                handler.removeCallbacks(longPressRunnable)
                fire(Trigger.SWIPE_HOLD)
            } else {
                handler.postDelayed(this, 50L)
            }
        }
    }

    private fun armHold(x: Float, y: Float) {
        holdAnchorX = x
        holdAnchorY = y
        holdStartTime = System.currentTimeMillis()
        if (!holdArmed) {
            holdArmed = true
            handler.removeCallbacks(holdRunnable)
            handler.postDelayed(holdRunnable, 50L)
        }
    }

    private fun disarmHold() {
        holdArmed = false
        handler.removeCallbacks(holdRunnable)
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
            canvas.drawRoundRect(
                RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint,
            )
        }
        if (settings.activationAnimation != ActivationAnimation.NONE && progress > 0f) {
            // Pilule de progression le long du bord : elle grandit avec le
            // glisser et change d'intensité quand la distance longue est
            // atteinte, pour distinguer glisser et glisser long.
            paint.alpha = if (progressLong) 255 else 190
            val maxReach = max(width, height).toFloat()
            val reach = maxReach * progress
            val rect = when (zone.edge) {
                Edge.LEFT, Edge.RIGHT -> RectF(
                    0f, height / 2f - reach / 2, width.toFloat(), height / 2f + reach / 2,
                )
                Edge.BOTTOM, Edge.TOP -> RectF(
                    width / 2f - reach / 2, 0f, width / 2f + reach / 2, height.toFloat(),
                )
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
                downRawX = event.rawX
                downRawY = event.rawY
                downTime = event.eventTime
                triggered = false
                progress = 0f
                progressLong = false
                disarmHold()
                handler.postDelayed(
                    longPressRunnable,
                    settings.longPressMs.toLong().coerceIn(150L, 1500L),
                )
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (hypot(dx, dy) > TOUCH_SLOP_DP * density) {
                    handler.removeCallbacks(longPressRunnable)
                }
                updateProgress(dx, dy)
                if (!triggered && zone.swipeHold.action != GestureAction.NONE &&
                    hypot(dx, dy) >= thresholdPx
                ) {
                    if (!holdArmed) {
                        armHold(event.x, event.y)
                    } else if (
                        hypot(event.x - holdAnchorX, event.y - holdAnchorY) >
                        HOLD_STILL_DP * density
                    ) {
                        // Le doigt repart : le maintien recommence à zéro.
                        armHold(event.x, event.y)
                    }
                }
                if (!triggered) evaluateSwipe(dx, dy, released = false)
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                disarmHold()
                val dx = event.x - downX
                val dy = event.y - downY
                val duration = event.eventTime - downTime
                if (!triggered) evaluateSwipe(dx, dy, released = true)
                if (!triggered &&
                    zone.tap.action != GestureAction.NONE &&
                    duration < TAP_MAX_MS &&
                    hypot(dx, dy) < TOUCH_SLOP_DP * density
                ) {
                    triggered = true
                    fire(Trigger.TAP)
                }
                progress = 0f
                progressLong = false
                if (settings.activationAnimation != ActivationAnimation.NONE) invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                disarmHold()
                progress = 0f
                progressLong = false
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateProgress(dx: Float, dy: Float) {
        val distance = hypot(dx, dy)
        val hasLong = zone.swipeLong.action != GestureAction.NONE
        progress = if (hasLong) {
            (distance / longThresholdPx).coerceIn(0f, 1f)
        } else {
            (distance / thresholdPx).coerceIn(0f, 1f)
        }
        progressLong = hasLong && distance >= longThresholdPx
        if (settings.activationAnimation != ActivationAnimation.NONE) invalidate()
    }

    private fun evaluateSwipe(dx: Float, dy: Float, released: Boolean) {
        val distance = hypot(dx, dy)
        if (distance < thresholdPx) return
        // Glissé long en temps configuré : on attend le maintien ou le
        // relâchement avant de décider, pour ne pas voler le geste.
        if (!released && zone.swipeHold.action != GestureAction.NONE) return
        val inward = inwardDistance(dx, dy)
        val along = alongDistance(dx, dy)
        val direction = directionOf(dx, dy)
        val inwardDirection = inwardTrigger()
        val directional = zone.choiceFor(direction)
        val hasLong = zone.swipeLong.action != GestureAction.NONE
        val mostlyInward = inward >= thresholdPx && inward > abs(along) * 0.6f

        when {
            // Glisser long : distance longue vers l'intérieur.
            hasLong && mostlyInward && inward >= longThresholdPx -> {
                triggered = true
                handler.removeCallbacks(longPressRunnable)
                fire(Trigger.SWIPE_LONG)
            }
            // Direction précise hors intérieur : dès la distance normale.
            direction != inwardDirection &&
                directional.action != GestureAction.NONE -> {
                triggered = true
                handler.removeCallbacks(longPressRunnable)
                fire(direction)
            }
            // Vers l'intérieur : si un glisser long existe, on attend le
            // relâchement pour laisser la chance d'aller plus loin.
            mostlyInward && (!hasLong || released) -> {
                val trigger = when {
                    directional.action != GestureAction.NONE -> direction
                    zone.swipe.action != GestureAction.NONE -> Trigger.SWIPE
                    else -> null
                }
                if (trigger != null) {
                    triggered = true
                    handler.removeCallbacks(longPressRunnable)
                    fire(trigger)
                }
            }
            // Relâchement après un long glissement non intérieur avec
            // seulement un glisser long assigné : on le déclenche quand
            // même si la distance longue est atteinte.
            released && hasLong && distance >= longThresholdPx &&
                directional.action == GestureAction.NONE -> {
                triggered = true
                fire(Trigger.SWIPE_LONG)
            }
        }
    }

    private fun directionOf(dx: Float, dy: Float): Trigger =
        if (abs(dx) >= abs(dy)) {
            if (dx >= 0) Trigger.SWIPE_RIGHT else Trigger.SWIPE_LEFT
        } else {
            if (dy >= 0) Trigger.SWIPE_DOWN else Trigger.SWIPE_UP
        }

    private fun inwardTrigger(): Trigger = when (zone.edge) {
        Edge.LEFT -> Trigger.SWIPE_RIGHT
        Edge.RIGHT -> Trigger.SWIPE_LEFT
        Edge.BOTTOM -> Trigger.SWIPE_UP
        Edge.TOP -> Trigger.SWIPE_DOWN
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
        ActivationFeedback.showEdge(
            context, zone.edge, downRawX, downRawY, accentColor,
            settings.activationAnimation,
        )
        onGesture(zone, trigger)
    }

    companion object {
        private const val TAP_MAX_MS = 300L
        private const val TOUCH_SLOP_DP = 14f
        private const val HOLD_STILL_DP = 30f
    }
}
