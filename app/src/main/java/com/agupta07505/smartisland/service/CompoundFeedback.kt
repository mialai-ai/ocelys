/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Progression d'un geste composé (idée 33) : petite pilule bornée en
 * bas de l'écran, jamais plein écran, avec bouton d'annulation
 * évident. Elle disparaît à la fin du délai, à l'annulation, à la
 * réussite, à l'urgence et à l'écran éteint. Aucun minuteur au repos :
 * le délai n'existe que pendant un enchaînement commencé.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.CompoundProgress

object CompoundFeedback {
    private var currentView: View? = null
    private var labelView: TextView? = null
    private val handler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null

    fun show(
        context: Context,
        progress: CompoundProgress,
        onCancel: () -> Unit
    ) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val seconds = (progress.gesture.windowMs / 1000f)
        val secondsText = if (seconds == seconds.toInt().toFloat()) {
            seconds.toInt().toString()
        } else {
            String.format(java.util.Locale.FRENCH, "%.1f", seconds)
        }
        val name = progress.gesture.name.ifBlank {
            context.getString(R.string.compound_unnamed)
        }
        val text = context.getString(
            R.string.compound_progress,
            name,
            progress.doneSteps,
            progress.gesture.steps.size,
            secondsText
        )
        val existing = labelView
        if (currentView != null && existing != null) {
            existing.text = text
            scheduleDismiss(context, progress)
            return
        }
        dismiss(context)
        val label = TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER_VERTICAL
        }
        val cancel = TextView(context).apply {
            this.text = "✕"
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            contentDescription = context.getString(R.string.compound_cancel)
            isClickable = true
            isFocusable = true
            background = RippleDrawable(
                ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(40, 255, 255, 255))
                },
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.WHITE)
                }
            )
            setOnClickListener {
                dismiss(context)
                onCancel()
            }
        }
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(10), dp(10))
            elevation = dp(12).toFloat()
            background = GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.argb(242, 16, 19, 24))
                setStroke(dp(1), Color.argb(70, 103, 232, 249))
            }
            addView(
                label,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(12) }
            )
            addView(cancel, LinearLayout.LayoutParams(dp(36), dp(36)))
        }
        val metrics = context.resources.displayMetrics
        val params = WindowManager.LayoutParams(
            minOf(
                WindowManager.LayoutParams.WRAP_CONTENT,
                (metrics.widthPixels * 0.92f).toInt()
            ),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        if (!runCatching { windowManager.addView(root, params) }.isSuccess) {
            return
        }
        currentView = root
        labelView = label
        scheduleDismiss(context, progress)
    }

    private fun scheduleDismiss(context: Context, progress: CompoundProgress) {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        val delay = (progress.deadlineMs - System.currentTimeMillis())
            .coerceIn(0L, 10_000L)
        val runnable = Runnable { dismiss(context) }
        dismissRunnable = runnable
        handler.postDelayed(runnable, delay)
    }

    fun dismiss(context: Context) {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        val view = currentView ?: return
        currentView = null
        labelView = null
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(view) }
    }
}
