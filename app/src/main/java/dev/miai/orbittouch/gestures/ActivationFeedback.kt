// Attention : Code généré par IA
package dev.miai.orbittouch.gestures

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.Edge
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Retour visuel d'activation : fenêtre plein écran non tactile affichée
 * ~450 ms au déclenchement. Styles : CLASSIC (pilule pleine d'origine),
 * HALO (halo diffus / anneau), BOUNCE (dépassement élastique).
 */
object ActivationFeedback {
    private var currentView: View? = null
    private val handler = Handler(Looper.getMainLooper())

    fun showEdge(
        context: Context,
        edge: Edge,
        centerX: Float,
        centerY: Float,
        color: Int,
        style: ActivationAnimation,
    ) {
        if (style == ActivationAnimation.NONE) return
        show(context) { canvas, progress, width, height, density ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val eased = if (style == ActivationAnimation.BOUNCE) {
                progress + 0.35f * sin(progress * Math.PI).toFloat() * (1f - progress)
            } else {
                progress
            }
            val thickness = if (style == ActivationAnimation.CLASSIC) {
                14f * density
            } else {
                (10f + 26f * eased) * density
            }
            val length = if (style == ActivationAnimation.CLASSIC) {
                (90f + 150f * eased) * density
            } else {
                (120f + 180f * eased) * density
            }
            val alpha = ((1f - progress) * 235).toInt().coerceIn(0, 255)
            val rect = when (edge) {
                Edge.LEFT -> RectF(0f, centerY - length / 2, thickness, centerY + length / 2)
                Edge.RIGHT -> RectF(
                    width - thickness, centerY - length / 2,
                    width.toFloat(), centerY + length / 2,
                )
                Edge.TOP -> RectF(centerX - length / 2, 0f, centerX + length / 2, thickness)
                Edge.BOTTOM -> RectF(
                    centerX - length / 2, height - thickness,
                    centerX + length / 2, height.toFloat(),
                )
            }
            paint.alpha = alpha
            val radius = min(rect.width(), rect.height()) / 2f
            canvas.drawRoundRect(rect, radius, radius, paint)
            if (style != ActivationAnimation.CLASSIC) {
                paint.alpha = min(255, alpha + 40)
                canvas.drawCircle(centerX, centerY, (7f + 9f * eased) * density, paint)
            }
        }
    }

    fun showRing(
        context: Context,
        centerX: Float,
        centerY: Float,
        startRadiusPx: Float,
        color: Int,
        style: ActivationAnimation,
    ) {
        if (style == ActivationAnimation.NONE) return
        show(context) { canvas, progress, _, _, density ->
            drawRing(canvas, centerX, centerY, startRadiusPx, color, style, progress, density)
        }
    }

    private fun drawRing(
        canvas: Canvas, centerX: Float, centerY: Float, startRadiusPx: Float,
        color: Int, style: ActivationAnimation, progress: Float, density: Float,
    ) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            if (style == ActivationAnimation.CLASSIC) {
                val halfWidth = startRadiusPx + 34f * density * progress
                val halfHeight = startRadiusPx * (1f - 0.25f * progress)
                paint.alpha = ((1f - progress) * 200).toInt().coerceIn(0, 255)
                canvas.drawRoundRect(
                    RectF(
                        centerX - halfWidth, centerY - halfHeight,
                        centerX + halfWidth, centerY + halfHeight,
                    ),
                    halfHeight, halfHeight, paint,
                )
            } else {
                val eased = if (style == ActivationAnimation.BOUNCE) {
                    progress + 0.45f * sin(progress * Math.PI).toFloat() * (1f - progress)
                } else {
                    progress
                }
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, (5f - 3f * progress) * density)
                paint.alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
                canvas.drawCircle(centerX, centerY, startRadiusPx + 46f * density * eased, paint)
                paint.style = Paint.Style.FILL
                paint.alpha = ((1f - progress) * 110).toInt().coerceIn(0, 255)
                val innerScale = if (style == ActivationAnimation.BOUNCE) {
                    1f + 0.25f * sin(progress * Math.PI).toFloat()
                } else {
                    1f
                }
                canvas.drawCircle(centerX, centerY, startRadiusPx * innerScale, paint)
                if (style == ActivationAnimation.HALO) {
                    // Halo : second anneau diffus, bien distinct du rebond.
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(2f, 9f * density * (1f - progress))
                    paint.alpha = ((1f - progress) * 120).toInt().coerceIn(0, 255)
                    canvas.drawCircle(
                        centerX, centerY,
                        startRadiusPx + 30f * density * eased, paint,
                    )
                } else {
                    // Rebond : points élastiques autour du centre.
                    paint.style = Paint.Style.FILL
                    paint.alpha = ((1f - progress) * 230).toInt().coerceIn(0, 255)
                    for (i in 0 until 6) {
                        val angle = i * Math.PI / 3
                        val dist = startRadiusPx +
                            38f * density * eased
                        canvas.drawCircle(
                            centerX + (dist * kotlin.math.cos(angle)).toFloat(),
                            centerY + (dist * kotlin.math.sin(angle)).toFloat(),
                            5f * density * (1f - progress * 0.5f), paint,
                        )
                    }
                }
            }
    }

    /**
     * Aperçu depuis les réglages, au centre de l'écran. Bug corrigé en
     * 0.8.0 : l'aperçu passait par une fenêtre TYPE_ACCESSIBILITY_OVERLAY
     * créée depuis l'activité, refusée silencieusement quand le service
     * d'accessibilité n'est pas l'émetteur — le changement d'animation
     * semblait donc sans effet. On utilise TYPE_APPLICATION_OVERLAY si
     * la superposition est accordée, sinon la fenêtre d'accessibilité.
     */
    fun showPreview(context: Context, style: ActivationAnimation, color: Int) {
        if (style == ActivationAnimation.NONE) return
        val metrics = context.resources.displayMetrics
        val type = if (Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        show(context, type) { canvas, progress, _, _, density ->
            drawRing(
                canvas, metrics.widthPixels / 2f, metrics.heightPixels / 3f,
                34f * density, color, style, progress, density,
            )
        }
    }

    private fun show(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        draw: (Canvas, Float, Int, Int, Float) -> Unit,
    ) {
        val appContext = context.applicationContext
        val windowManager =
            appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dismiss(windowManager)
        val view = object : View(appContext) {
            var progress: Float = 0f
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                draw(canvas, progress, width, height, resources.displayMetrics.density)
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (!runCatching { windowManager.addView(view, params) }.isSuccess) return
        currentView = view
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                view.progress = it.animatedValue as Float
                view.invalidate()
            }
        }.start()
        handler.postDelayed({ dismiss(windowManager) }, DURATION_MS + 60)
    }

    private fun dismiss(windowManager: WindowManager) {
        currentView?.let { runCatching { windowManager.removeView(it) } }
        currentView = null
    }

    private const val DURATION_MS = 650L
}
