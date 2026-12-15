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
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import dev.miai.orbittouch.model.Edge
import kotlin.math.max
import kotlin.math.min

/**
 * Retour visuel d'activation : une fenêtre plein écran non tactile,
 * affichée uniquement pendant ~450 ms au moment où un geste ou un bouton
 * se déclenche. Rien ne reste à l'écran en permanence.
 */
object ActivationFeedback {

    private var currentView: View? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Halo le long d'un bord, centré sur le point de départ du geste. */
    fun showEdge(
        context: Context,
        edge: Edge,
        centerX: Float,
        centerY: Float,
        color: Int,
    ) {
        show(context) { canvas, progress, width, height, density ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val thickness = (10f + 26f * progress) * density
            val length = (120f + 180f * progress) * density
            val alpha = ((1f - progress) * 230).toInt().coerceIn(0, 255)
            val rect = when (edge) {
                Edge.LEFT -> RectF(0f, centerY - length / 2, thickness, centerY + length / 2)
                Edge.RIGHT -> RectF(
                    width - thickness, centerY - length / 2, width.toFloat(), centerY + length / 2,
                )
                Edge.TOP -> RectF(centerX - length / 2, 0f, centerX + length / 2, thickness)
                Edge.BOTTOM -> RectF(
                    centerX - length / 2, height - thickness, centerX + length / 2, height.toFloat(),
                )
            }
            paint.alpha = alpha
            val radius = min(rect.width(), rect.height()) / 2f
            canvas.drawRoundRect(rect, radius, radius, paint)
            // Point lumineux au centre du halo.
            paint.alpha = min(255, alpha + 40)
            canvas.drawCircle(centerX, centerY, (7f + 9f * progress) * density, paint)
        }
    }

    /** Anneau qui s'étend autour d'un bouton flottant activé. */
    fun showRing(
        context: Context,
        centerX: Float,
        centerY: Float,
        startRadiusPx: Float,
        color: Int,
    ) {
        show(context) { canvas, progress, _, _, density ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                style = Paint.Style.STROKE
                strokeWidth = max(2f, (5f - 3f * progress) * density)
                alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
            }
            canvas.drawCircle(
                centerX,
                centerY,
                startRadiusPx + 46f * density * progress,
                paint,
            )
            paint.style = Paint.Style.FILL
            paint.alpha = ((1f - progress) * 110).toInt().coerceIn(0, 255)
            canvas.drawCircle(centerX, centerY, startRadiusPx, paint)
        }
    }

    private fun show(
        context: Context,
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
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

        val added = runCatching { windowManager.addView(view, params) }.isSuccess
        if (!added) return
        currentView = view

        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                view.progress = it.animatedValue as Float
                view.invalidate()
            }
        }
        animator.start()
        handler.postDelayed({ dismiss(windowManager) }, DURATION_MS + 60)
    }

    private fun dismiss(windowManager: WindowManager) {
        currentView?.let { view ->
            runCatching { windowManager.removeView(view) }
        }
        currentView = null
    }

    private const val DURATION_MS = 450L
}
