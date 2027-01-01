package com.agupta07505.smartisland.util

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R

/**
 * BUG-050 : les toasts Android/MIUI sont des bulles système affichées
 * par-dessus l'application au premier plan, quelle qu'elle soit, et
 * MIUI les tronque à deux lignes avec « … ». Un texte long y devient
 * illisible. Règle Ocelys : bulle seulement pour un texte court ;
 * au-delà, carte Ocelys bornée au texte complet (défilant si besoin),
 * fermable d'un toucher, disparition automatique. Dans l'application,
 * boîte de dialogue lisible. Aucune fenêtre plein écran.
 */
object OcelysMessage {
    private const val SHORT_LIMIT = 72
    private val handler = Handler(Looper.getMainLooper())
    private var current: View? = null
    private var currentManager: WindowManager? = null
    private var dismissRunnable: Runnable? = null

    fun show(context: Context, text: CharSequence, long: Boolean = false) {
        val message = text.toString().trim()
        if (message.isEmpty()) return
        if (message.length <= SHORT_LIMIT) {
            Toast.makeText(
                context, message,
                if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            ).show()
            return
        }
        handler.post {
            when {
                context is Activity -> showDialog(context, message)
                context is AccessibilityService -> showCard(context, message, accessibility = true)
                Settings.canDrawOverlays(context) -> showCard(context, message, accessibility = false)
                else -> {
                    // Dernier recours sans fenêtre possible : texte
                    // raccourci proprement plutôt que tronqué au hasard.
                    val short = message.take(SHORT_LIMIT - 1).trimEnd() + "…"
                    Toast.makeText(context, short, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun show(context: Context, resId: Int, long: Boolean = false) {
        show(context, context.getString(resId), long)
    }

    /** Urgence / écran éteint / arrêt : la carte ne survit jamais. */
    fun dismiss() {
        handler.post {
            dismissRunnable?.let { handler.removeCallbacks(it) }
            dismissRunnable = null
            val view = current
            val manager = currentManager
            current = null
            currentManager = null
            if (view != null && manager != null) {
                runCatching { manager.removeView(view) }
            }
        }
    }

    private fun showDialog(activity: Activity, message: String) {
        if (activity.isFinishing || activity.isDestroyed) return
        runCatching {
            AlertDialog.Builder(activity)
                .setMessage(message)
                .setPositiveButton(R.string.message_ok, null)
                .show()
        }.onFailure {
            Toast.makeText(activity, message.take(SHORT_LIMIT), Toast.LENGTH_LONG).show()
        }
    }

    private fun showCard(context: Context, message: String, accessibility: Boolean) {
        dismissNow()
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val manager = context.getSystemService(WindowManager::class.java) ?: return

        val textView = TextView(context).apply {
            text = message
            textSize = 15f
            setTextColor(Color.WHITE)
            setLineSpacing(0f, 1.15f)
        }
        val scroll = ScrollView(context).apply {
            // BUG-090 : même garde que les panneaux, pas de
            // barre native depuis un contexte service (drawable
            // possiblement absent, crash onDrawScrollBars).
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            addView(textView)
        }
        val close = TextView(context).apply {
            text = context.getString(R.string.message_close)
            textSize = 14f
            setTextColor(Color.rgb(0x8E, 0xC8, 0xFF))
            gravity = Gravity.END
            setPadding(dp(8), dp(10), dp(4), dp(2))
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(24).toFloat()
                setColor(Color.rgb(0x1C, 0x1C, 0x22))
                setStroke(dp(1), Color.argb(70, 255, 255, 255))
            }
            addView(
                scroll,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(close)
        }
        val width = minOf(dp(380), (context.resources.displayMetrics.widthPixels * 0.92f).toInt())
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (accessibility) {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(84)
        }
        // Hauteur bornée : le texte défile dans la carte, jamais
        // d'écran tactile plein.
        scroll.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        card.post {
            val maxHeight = dp(280)
            if (scroll.height > maxHeight) {
                scroll.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, maxHeight
                )
            }
        }
        val added = runCatching { manager.addView(card, params) }.isSuccess
        if (!added) {
            Toast.makeText(context, message.take(SHORT_LIMIT), Toast.LENGTH_LONG).show()
            return
        }
        current = card
        currentManager = manager
        card.setOnClickListener { dismiss() }
        val runnable = Runnable { dismiss() }
        dismissRunnable = runnable
        // Assez long pour lire, borné pour ne pas rester.
        val delay = (6000L + message.length * 45L).coerceIn(7000L, 16000L)
        handler.postDelayed(runnable, delay)
    }

    private fun dismissNow() {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        val view = current
        val manager = currentManager
        current = null
        currentManager = null
        if (view != null && manager != null) {
            runCatching { manager.removeView(view) }
        }
    }
}
