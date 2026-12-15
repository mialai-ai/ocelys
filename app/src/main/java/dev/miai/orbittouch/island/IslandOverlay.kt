// Attention : Code généré par IA
package dev.miai.orbittouch.island

import android.animation.ValueAnimator
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import dev.miai.orbittouch.model.IslandSettings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private enum class IslandKind { TIMER, NOTIFICATION, MEDIA, CHARGING, TORCH, IDLE }

private enum class IslandControl(val glyph: String) {
    TIMER_PAUSE_RESUME("⏯"),
    TIMER_RESET("↺"),
    NOTIFICATION_OPEN("↗"),
    NOTIFICATION_DISMISS("✕"),
    MEDIA_PREVIOUS("⏮"),
    MEDIA_PLAY_PAUSE("⏯"),
    MEDIA_NEXT("⏭"),
    TORCH_TOGGLE("⚡"),
    OPEN_SETTINGS("⚙"),
}

private data class IslandContent(
    val kind: IslandKind,
    val glyph: String,
    val title: String,
    val subtitle: String,
    val controls: List<IslandControl>,
    val compactWidthDp: Float,
)

/**
 * Pilule Smart Island en superposition, hébergée par le service
 * d'accessibilité comme les autres overlays. Tap : déployer/replier.
 *
 * Priorité d'affichage : minuteur > notification > média > charge >
 * torche allumée > état au repos (horloge et batterie).
 */
class IslandOverlayController(
    private val context: Context,
    private val onSettingsChanged: (IslandSettings) -> Unit,
    private val onOpenSettings: () -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var view: IslandView? = null
    private var params: WindowManager.LayoutParams? = null
    private var settings: IslandSettings = IslandSettings()
    private var accentColor: Int = Color.DKGRAY
    private var foregroundPackage: String? = null
    private var expanded = false
    private var lastState: String? = null

    private var batteryPercent: Int? = null
    private var batteryCharging = false
    private var batteryReceiver: BroadcastReceiver? = null

    var activeCount: Int = 0
        private set

    private val runtimeListener: () -> Unit = { relayout(animate = true) }
    private val torchListener: () -> Unit = { relayout(animate = true) }

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (view == null) return
            relayout(animate = false)
            val delay = if (settings.timerRunning) 500L else 20_000L
            handler.postDelayed(this, delay)
        }
    }

    fun update(
        newSettings: IslandSettings,
        accent: Int,
        visible: Boolean,
        foreground: String?,
    ) {
        val metrics = context.resources.displayMetrics
        val state = "$newSettings|$accent|$visible|$foreground|" +
            "${metrics.widthPixels}x${metrics.heightPixels}"
        settings = newSettings
        accentColor = accent
        foregroundPackage = foreground
        if (state == lastState && view != null) return
        lastState = state
        removeViewOnly()
        activeCount = 0
        if (!newSettings.enabled || !visible) {
            stopObservers()
            return
        }
        startObservers()
        val islandView = IslandView(context)
        val layoutParams = overlayParams()
        view = islandView
        params = layoutParams
        applyGeometry(layoutParams, animate = false)
        runCatching { windowManager.addView(islandView, layoutParams) }
            .onSuccess { activeCount = 1 }
            .onFailure {
                view = null
                params = null
            }
    }

    fun removeAll() {
        lastState = null
        expanded = false
        removeViewOnly()
        stopObservers()
        activeCount = 0
    }

    private fun removeViewOnly() {
        handler.removeCallbacks(tickRunnable)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        params = null
    }

    private fun startObservers() {
        IslandRuntime.addListener(runtimeListener)
        TorchController.addListener(torchListener)
        TorchController.observe(context)
        if (batteryReceiver == null) {
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    readBattery(intent)
                    relayout(animate = true)
                }
            }
            val sticky = runCatching {
                context.registerReceiver(
                    receiver,
                    IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                )
            }.getOrNull()
            batteryReceiver = receiver
            readBattery(sticky)
        }
        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, 500L)
    }

    private fun stopObservers() {
        IslandRuntime.removeListener(runtimeListener)
        TorchController.removeListener(torchListener)
        batteryReceiver?.let { receiver ->
            runCatching { context.unregisterReceiver(receiver) }
        }
        batteryReceiver = null
    }

    private fun readBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) {
            batteryPercent = (level * 100f / scale).toInt().coerceIn(0, 100)
        }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        batteryCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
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

    private fun overlayParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            10, 10,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

    private fun relayout(animate: Boolean) {
        val currentParams = params ?: return
        val currentView = view ?: return
        applyGeometry(currentParams, animate)
        currentView.invalidate()
    }

    private fun applyGeometry(
        layoutParams: WindowManager.LayoutParams,
        animate: Boolean,
    ) {
        val density = context.resources.displayMetrics.density
        val (screenWidth, _) = screenSize()
        val content = currentContent()
        val scale = settings.sizePercent / 100f
        val widthDp = if (expanded) {
            min(360f, screenWidth / density - 24f)
        } else {
            content.compactWidthDp
        } * scale
        val heightDp = (if (expanded) 112f else 38f) * scale
        val widthPx = (widthDp * density).toInt().coerceAtLeast(48)
        val heightPx = (heightDp * density).toInt().coerceAtLeast(28)
        var x = (settings.positionXPercent / 100f * (screenWidth - widthPx)).toInt()
        var y = (settings.offsetYDp * density).toInt()
        if (settings.alignCamera && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val cutout = runCatching {
                windowManager.currentWindowMetrics.windowInsets.displayCutout
            }.getOrNull()
            val rect: Rect? = cutout?.boundingRects?.firstOrNull()
            if (rect != null && rect.width() > 0) {
                x = rect.centerX() - widthPx / 2
                y = max((4f * density).toInt(), rect.centerY() - heightPx / 2)
            }
        }
        x = x.coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
        y = y.coerceAtLeast(0)
        val currentView = view
        if (!animate || currentView == null || layoutParams.width <= 10) {
            layoutParams.width = widthPx
            layoutParams.height = heightPx
            layoutParams.x = x
            layoutParams.y = y
            runCatching { windowManager.updateViewLayout(currentView, layoutParams) }
            return
        }
        val startWidth = layoutParams.width
        val startHeight = layoutParams.height
        val startX = layoutParams.x
        val startY = layoutParams.y
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 180L
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                layoutParams.width = (startWidth + (widthPx - startWidth) * fraction).toInt()
                layoutParams.height =
                    (startHeight + (heightPx - startHeight) * fraction).toInt()
                layoutParams.x = (startX + (x - startX) * fraction).toInt()
                layoutParams.y = (startY + (y - startY) * fraction).toInt()
                runCatching { windowManager.updateViewLayout(currentView, layoutParams) }
            }
        }.start()
    }

    private fun currentContent(): IslandContent {
        val now = System.currentTimeMillis()
        if (settings.timerModule) {
            val remaining = settings.timerRemainingNow(now)
            if (remaining != null) {
                return if (remaining <= 0L) {
                    IslandContent(
                        IslandKind.TIMER, "◷", "Minuteur terminé",
                        "Touchez pour réinitialiser",
                        listOf(IslandControl.TIMER_RESET), 190f,
                    )
                } else {
                    IslandContent(
                        IslandKind.TIMER, "◷", formatDuration(remaining),
                        if (settings.timerRunning) "Minuteur en cours" else "Minuteur en pause",
                        listOf(
                            IslandControl.TIMER_PAUSE_RESUME,
                            IslandControl.TIMER_RESET,
                        ),
                        150f,
                    )
                }
            }
        }
        if (settings.notificationsModule) {
            val notification = IslandRuntime.notifications.firstOrNull {
                it.packageName != foregroundPackage
            }
            if (notification != null) {
                return IslandContent(
                    IslandKind.NOTIFICATION, "✉", notification.appLabel,
                    listOf(notification.title, notification.text)
                        .filter { it.isNotBlank() }.joinToString(" — "),
                    listOf(
                        IslandControl.NOTIFICATION_OPEN,
                        IslandControl.NOTIFICATION_DISMISS,
                    ),
                    230f,
                )
            }
        }
        if (settings.mediaModule) {
            val media = IslandRuntime.media
            if (media != null && media.packageName != foregroundPackage) {
                return IslandContent(
                    IslandKind.MEDIA,
                    if (media.isPlaying) "▶" else "⏸",
                    media.title,
                    media.artist.ifBlank { "Média" },
                    listOf(
                        IslandControl.MEDIA_PREVIOUS,
                        IslandControl.MEDIA_PLAY_PAUSE,
                        IslandControl.MEDIA_NEXT,
                    ),
                    230f,
                )
            }
        }
        if (settings.batteryModule && batteryCharging) {
            return IslandContent(
                IslandKind.CHARGING, "⚡",
                "Charge ${batteryPercent?.let { "$it %" } ?: ""}".trim(),
                "Batterie en charge",
                emptyList(), 160f,
            )
        }
        if (settings.torchModule && TorchController.isOn) {
            return IslandContent(
                IslandKind.TORCH, "⚡", "Lampe allumée",
                "Touchez pour éteindre depuis l'île déployée",
                listOf(IslandControl.TORCH_TOGGLE), 180f,
            )
        }
        val clock = SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(now))
        return IslandContent(
            IslandKind.IDLE, "◎", clock,
            if (settings.batteryModule && batteryPercent != null) {
                "Batterie $batteryPercent %"
            } else {
                "Orbit Touch"
            },
            emptyList(), 150f,
        )
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = max(0L, (ms + 999L) / 1000L)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.FRANCE, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.FRANCE, "%02d:%02d", minutes, seconds)
        }
    }

    private fun expandedControls(content: IslandContent): List<IslandControl> {
        val controls = content.controls.toMutableList()
        if (settings.torchModule && IslandControl.TORCH_TOGGLE !in controls) {
            controls.add(IslandControl.TORCH_TOGGLE)
        }
        controls.add(IslandControl.OPEN_SETTINGS)
        return controls
    }

    private fun executeControl(control: IslandControl) {
        when (control) {
            IslandControl.TIMER_PAUSE_RESUME -> {
                val now = System.currentTimeMillis()
                val updated = if (settings.timerRunning) {
                    settings.copy(
                        timerRunning = false,
                        timerRemainingMs = max(0L, settings.timerEndEpochMs - now),
                        timerEndEpochMs = 0L,
                    )
                } else {
                    settings.copy(
                        timerRunning = true,
                        timerEndEpochMs = now + settings.timerRemainingMs,
                        timerRemainingMs = 0L,
                    )
                }
                settings = updated
                onSettingsChanged(updated)
            }
            IslandControl.TIMER_RESET -> {
                val updated = settings.copy(
                    timerRunning = false,
                    timerEndEpochMs = 0L,
                    timerRemainingMs = 0L,
                )
                settings = updated
                onSettingsChanged(updated)
            }
            IslandControl.NOTIFICATION_OPEN -> {
                val notification = IslandRuntime.notifications.firstOrNull {
                    it.packageName != foregroundPackage
                }
                runCatching { notification?.contentIntent?.send() }
                expanded = false
            }
            IslandControl.NOTIFICATION_DISMISS -> {
                IslandRuntime.notifications.firstOrNull {
                    it.packageName != foregroundPackage
                }?.let { IslandRuntime.dismissNotification(it.key) }
            }
            IslandControl.MEDIA_PREVIOUS -> IslandRuntime.mediaPrevious()
            IslandControl.MEDIA_PLAY_PAUSE -> IslandRuntime.mediaPlayPause()
            IslandControl.MEDIA_NEXT -> IslandRuntime.mediaNext()
            IslandControl.TORCH_TOGGLE -> TorchController.toggle(context)
            IslandControl.OPEN_SETTINGS -> {
                expanded = false
                onOpenSettings()
            }
        }
        relayout(animate = true)
    }

    private inner class IslandView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(190, 190, 200)
        }
        private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
        private var controlRects: List<Pair<RectF, IslandControl>> = emptyList()

        init {
            contentDescription = "Smart Island"
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val content = currentContent()
            val scale = settings.sizePercent / 100f
            val rect = RectF(0f, 0f, width.toFloat(), height.toFloat())
            val radius = if (expanded) 28f * density * scale else height / 2f
            backgroundPaint.color = Color.rgb(16, 16, 22)
            backgroundPaint.alpha =
                (settings.opacityPercent / 100f * 255).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(rect, radius, radius, backgroundPaint)

            val circleRadius = (if (expanded) 22f else 13f) * density * scale
            val circleCenterX = 12f * density * scale + circleRadius
            val circleCenterY = if (expanded) {
                14f * density * scale + circleRadius
            } else {
                height / 2f
            }
            accentPaint.color = accentColor
            accentPaint.alpha = 255
            canvas.drawCircle(circleCenterX, circleCenterY, circleRadius, accentPaint)
            glyphPaint.textSize = circleRadius * 1.05f
            drawCenteredText(canvas, content.glyph, circleCenterX, circleCenterY, glyphPaint)

            val textLeft = circleCenterX + circleRadius + 10f * density * scale
            val textRight = width - 14f * density * scale
            titlePaint.textSize = (if (expanded) 17f else 15f) * density * scale
            titlePaint.isFakeBoldText = true
            subtitlePaint.textSize = 13f * density * scale
            if (expanded) {
                drawEllipsized(
                    canvas, content.title, textLeft,
                    circleCenterY - 2f * density * scale, textRight - textLeft, titlePaint,
                )
                drawEllipsized(
                    canvas, content.subtitle, textLeft,
                    circleCenterY + 18f * density * scale, textRight - textLeft, subtitlePaint,
                )
                controlRects = computeControlRects(expandedControls(content), scale)
                controlRects.forEach { (controlRect, control) ->
                    accentPaint.color = Color.rgb(42, 42, 54)
                    canvas.drawCircle(
                        controlRect.centerX(), controlRect.centerY(),
                        controlRect.width() / 2f, accentPaint,
                    )
                    glyphPaint.textSize = 17f * density * scale
                    drawCenteredText(
                        canvas, control.glyph,
                        controlRect.centerX(), controlRect.centerY(), glyphPaint,
                    )
                }
            } else {
                controlRects = emptyList()
                val baseline = height / 2f -
                    (titlePaint.descent() + titlePaint.ascent()) / 2f
                drawEllipsized(
                    canvas, content.title, textLeft, baseline,
                    textRight - textLeft, titlePaint,
                )
            }
        }

        private fun computeControlRects(
            controls: List<IslandControl>,
            scale: Float,
        ): List<Pair<RectF, IslandControl>> {
            if (controls.isEmpty()) return emptyList()
            val diameter = 42f * density * scale
            val gap = 12f * density * scale
            val totalWidth = controls.size * diameter + (controls.size - 1) * gap
            var left = (width - totalWidth) / 2f
            val top = height - diameter - 12f * density * scale
            return controls.map { control ->
                val rect = RectF(left, top, left + diameter, top + diameter)
                left += diameter + gap
                rect to control
            }
        }

        private fun drawCenteredText(
            canvas: Canvas,
            text: String,
            centerX: Float,
            centerY: Float,
            paint: Paint,
        ) {
            val baseline = centerY - (paint.descent() + paint.ascent()) / 2f
            canvas.drawText(text, centerX, baseline, paint)
        }

        private fun drawEllipsized(
            canvas: Canvas,
            text: String,
            x: Float,
            baseline: Float,
            maxWidth: Float,
            paint: Paint,
        ) {
            if (maxWidth <= 0f) return
            val count = paint.breakText(text, true, maxWidth, null)
            val shown = if (count < text.length) {
                text.take(max(0, count - 1)).trimEnd() + "…"
            } else {
                text
            }
            canvas.drawText(shown, x, baseline, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_UP) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                if (expanded) {
                    val hit = controlRects.firstOrNull { (rect, _) ->
                        rect.contains(event.x, event.y)
                    }
                    if (hit != null) {
                        executeControl(hit.second)
                        return true
                    }
                }
                expanded = !expanded
                relayout(animate = true)
                return true
            }
            return event.actionMasked == MotionEvent.ACTION_DOWN
        }
    }
}
