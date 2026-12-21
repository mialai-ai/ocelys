/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-075 : compte à rebours visible de la pause des gestes (10 s).
 * Pilule bornée en bas de l'écran, jamais plein écran, entièrement
 * non tactile (FLAG_NOT_TOUCHABLE) : un toucher dessus atteint
 * l'application dessous. Aucun minuteur ici : l'hôte possède le
 * temps et met le texte à jour chaque seconde.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import com.agupta07505.smartisland.R

object GesturePauseFeedback {
    private var currentView: View? = null
    private var labelView: TextView? = null

    fun show(context: Context, seconds: Int) {
        val text = context.getString(R.string.gesture_pause_countdown, seconds)
        val existing = labelView
        if (currentView != null && existing != null) {
            existing.text = text
            return
        }
        dismiss(context)
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val label = TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.argb(235, 18, 18, 22))
            }
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val width = minOf(
            (context.resources.displayMetrics.widthPixels * 0.92f).toInt(),
            dp(360)
        )
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(96)
        }
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.addView(label, params) }
            .onSuccess {
                currentView = label
                labelView = label
            }
    }

    fun dismiss(context: Context) {
        val view = currentView ?: return
        currentView = null
        labelView = null
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(view) }
    }
}
