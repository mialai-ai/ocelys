/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Fenêtres flottantes des épingles (1.2.0, phase 2). Garde-fous
 * tactiles (BUG-005, tactile totalement bloqué) : chaque fenêtre est
 * bornée à la surface visible de son épingle (carte déployée ou icône
 * réduite), FLAG_NOT_FOCUSABLE + FLAG_NOT_TOUCH_MODAL en permanence —
 * aucun clavier ni toucher hors de l'épingle n'est intercepté, jamais
 * de fenêtre plein écran. Retrait immédiat et garanti : désactivation,
 * masquage, arrêt d'urgence Haut-Bas-Haut-Bas (via l'hôte) ou arrêt du
 * service suppriment toutes les fenêtres sans animation bloquante.
 * Les épingles survivent au changement d'application au premier plan,
 * sauf exception « panneaux interdits » de l'app (phase 1), appliquée
 * par l'hôte. Aucun polling.
 */

package com.agupta07505.smartisland.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.PinItem
import com.agupta07505.smartisland.model.PinsSettings
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class PinsOverlayController(
    private val context: Context,
    /** Persiste un changement d'épingle (position, réduction, masquage). */
    private val onPinChanged: (PinItem) -> Unit
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private class PinWindow(
        var pin: PinItem,
        val view: View,
        val params: WindowManager.LayoutParams
    )

    private val windows = mutableMapOf<String, PinWindow>()
    private val gravityAnimator = GravityAnimator(windowManager)
    private var lastKey: String? = null

    /**
     * Aligne les fenêtres sur les réglages. Un simple changement de
     * position (fin de glisser) ne reconstruit rien : les fenêtres sont
     * seulement replacées, sans clignotement.
     */
    fun update(
        settings: PinsSettings,
        visible: Boolean,
        opacityPercent: Float,
        oledBlack: Boolean
    ) {
        val metrics = context.resources.displayMetrics
        val floating = if (visible) settings.floatingPins else emptyList()
        val key = buildString {
            append(visible).append('|').append(opacityPercent).append('|')
            append(oledBlack).append('|')
            append(metrics.widthPixels).append('x').append(metrics.heightPixels)
            floating.forEach { pin ->
                append('|').append(pin.id).append(':').append(pin.collapsed)
                    .append(':').append(pin.title).append(':').append(pin.text.hashCode())
            }
        }
        if (key == lastKey) {
            floating.forEach { pin -> windows[pin.id]?.let { place(it, pin) } }
            return
        }
        lastKey = key
        gravityAnimator.cancel(restore = false)
        removeAllWindows()
        floating.forEach { pin -> addWindow(pin, opacityPercent, oledBlack) }
    }

    fun invalidate() {
        lastKey = null
    }

    /**
     * Gravité (1.3.0) : les épingles flottantes tombent,
     * rebondissent puis reviennent se ranger. Aucune fenêtre
     * nouvelle ; les positions enregistrées ne changent pas.
     */
    fun playGravity(
        style: com.agupta07505.smartisland.model.GravityStyle,
        intensityPercent: Float
    ) {
        val (screenWidth, screenHeight) = screenSize()
        val targets = windows.values.mapNotNull { window ->
            if (window.view.parent == null) null else GravityTarget(
                view = window.view,
                params = window.params,
                originX = window.params.x,
                originY = window.params.y,
                width = if (window.view.width > 0) window.view.width
                else window.params.width,
                height = if (window.view.height > 0) window.view.height
                else dp(if (window.pin.collapsed) COLLAPSED_DP else EXPANDED_ESTIMATE_DP)
            )
        }
        gravityAnimator.play(targets, style, intensityPercent, screenWidth, screenHeight)
    }

    fun cancelGravity() = gravityAnimator.cancel(restore = true)

    /** Retrait immédiat de toutes les fenêtres (urgence, arrêt, désactivation). */
    fun removeAll() {
        lastKey = null
        removeAllWindows()
    }

    private fun removeAllWindows() {
        gravityAnimator.cancel(restore = false)
        windows.values.forEach { window ->
            window.view.rotation = 0f
            window.view.animate().cancel()
            if (window.view.parent != null) {
                runCatching { windowManager.removeView(window.view) }
            }
        }
        windows.clear()
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun place(window: PinWindow, pin: PinItem) {
        window.pin = pin
        val (screenWidth, screenHeight) = screenSize()
        val width = window.params.width
        val height = if (window.view.height > 0) window.view.height
        else dp(if (pin.collapsed) COLLAPSED_DP else EXPANDED_ESTIMATE_DP)
        window.params.x = (screenWidth * pin.xPercent / 100f - width / 2f).toInt()
            .coerceIn(0, max(0, screenWidth - width))
        window.params.y = (screenHeight * pin.yPercent / 100f - height / 2f).toInt()
            .coerceIn(0, max(0, screenHeight - height))
        if (window.view.parent != null) {
            runCatching { windowManager.updateViewLayout(window.view, window.params) }
        }
    }

    private fun addWindow(pin: PinItem, opacityPercent: Float, oledBlack: Boolean) {
        val (screenWidth, _) = screenSize()
        val width = if (pin.collapsed) dp(COLLAPSED_DP)
        else min(dp(EXPANDED_DP), (screenWidth * 0.86f).toInt())
        val view = buildView(pin, opacityPercent, oledBlack)
        val params = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        val window = PinWindow(pin, view, params)
        attachDrag(window)
        view.alpha = 0f
        view.scaleX = 0.92f
        view.scaleY = 0.92f
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                windows[pin.id] = window
                place(window, pin)
                view.post {
                    // Hauteur réelle connue : recentrer dans les bornes.
                    if (windows[pin.id] === window) place(window, window.pin)
                    view.animate().alpha(1f).scaleX(1f).scaleY(1f)
                        .setDuration(180L).start()
                }
            }
    }

    /**
     * Glisser pour déplacer, toucher l'icône réduite pour déployer,
     * appui long pour copier. Le toucher n'est consommé que sur la
     * surface de l'épingle elle-même (fenêtre bornée).
     */
    private fun attachDrag(window: PinWindow) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var longPressed = false
        val longPress = Runnable {
            longPressed = true
            copy(window.pin)
        }
        window.view.setOnTouchListener { _, event ->
            val (screenWidth, screenHeight) = screenSize()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = window.params.x
                    startY = window.params.y
                    dragging = false
                    longPressed = false
                    handler.postDelayed(longPress, LONG_PRESS_MS)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragging = true
                        handler.removeCallbacks(longPress)
                    }
                    if (dragging) {
                        val width = window.view.width.coerceAtLeast(window.params.width)
                        val height = window.view.height
                        window.params.x = (startX + dx).toInt()
                            .coerceIn(0, max(0, screenWidth - width))
                        window.params.y = (startY + dy).toInt()
                            .coerceIn(0, max(0, screenHeight - height))
                        runCatching {
                            windowManager.updateViewLayout(window.view, window.params)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    if (dragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        val width = window.view.width.coerceAtLeast(window.params.width)
                        val height = window.view.height
                        val xPercent = if (screenWidth > 0) {
                            (window.params.x + width / 2f) * 100f / screenWidth
                        } else window.pin.xPercent
                        val yPercent = if (screenHeight > 0) {
                            (window.params.y + height / 2f) * 100f / screenHeight
                        } else window.pin.yPercent
                        val moved = window.pin.copy(
                            xPercent = xPercent.coerceIn(0f, 100f),
                            yPercent = yPercent.coerceIn(0f, 100f)
                        )
                        window.pin = moved
                        onPinChanged(moved)
                    } else if (!longPressed &&
                        event.actionMasked == MotionEvent.ACTION_UP &&
                        window.pin.collapsed
                    ) {
                        onPinChanged(window.pin.copy(collapsed = false))
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun copy(pin: PinItem) {
        val manager = context.getSystemService(ClipboardManager::class.java)
        manager?.setPrimaryClip(ClipData.newPlainText("Ocelys", pin.text))
        Toast.makeText(
            context, context.getString(R.string.tools_copied), Toast.LENGTH_SHORT
        ).show()
    }

    private fun openLink(pin: PinItem) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(pin.text.trim()))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(
                    context,
                    context.getString(R.string.pins_link_unavailable),
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun cardBackground(opacityPercent: Float, oledBlack: Boolean, radiusDp: Int) =
        GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            val alpha = (opacityPercent * 255f / 100f).toInt().coerceIn(0, 255)
            if (oledBlack) setColor(Color.argb(alpha, 0, 0, 0))
            else setColor(Color.argb(alpha, 16, 19, 24))
            setStroke(dp(1), Color.argb(46, 255, 255, 255))
        }

    private fun buildView(pin: PinItem, opacityPercent: Float, oledBlack: Boolean): View {
        if (pin.collapsed) {
            return ImageView(context).apply {
                setImageResource(R.drawable.ic_pin)
                imageTintList = ColorStateList.valueOf(ACCENT)
                setPadding(dp(13), dp(13), dp(13), dp(13))
                background = cardBackground(opacityPercent, oledBlack, 999)
                elevation = dp(10).toFloat()
                contentDescription = context.getString(
                    R.string.pins_collapsed_cd,
                    pin.title.ifBlank { PinItem.titleFrom(pin.text) }
                )
            }
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(11), dp(14), dp(10))
            background = cardBackground(opacityPercent, oledBlack, 24)
            elevation = dp(14).toFloat()
            contentDescription = pin.title.ifBlank { PinItem.titleFrom(pin.text) }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            ImageView(context).apply {
                setImageResource(R.drawable.ic_pin)
                imageTintList = ColorStateList.valueOf(ACCENT)
            },
            LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(7) }
        )
        header.addView(
            TextView(context).apply {
                text = pin.title.ifBlank { PinItem.titleFrom(pin.text) }
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        card.addView(header)
        card.addView(
            TextView(context).apply {
                text = pin.text
                setTextColor(Color.argb(235, 255, 255, 255))
                textSize = 13.5f
                maxLines = 7
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(6), 0, dp(2))
            }
        )
        val actions = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        actions.addView(smallButton(R.string.tools_copy) { copy(pin) })
        if (pin.isLink) {
            actions.addView(smallButton(R.string.pins_open_link) { openLink(pin) })
        }
        actions.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        actions.addView(glyphButton("−", R.string.pins_collapse) {
            onPinChanged(pin.copy(collapsed = true))
        })
        actions.addView(glyphButton("✕", R.string.pins_hide) {
            onPinChanged(pin.copy(floating = false))
        })
        card.addView(actions)
        return card
    }

    private fun smallButton(textRes: Int, onClick: () -> Unit): Button =
        Button(context).apply {
            text = context.getString(textRes)
            isAllCaps = false
            textSize = 12.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            elevation = 0f
            backgroundTintList = null
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setTextColor(Color.argb(238, 255, 255, 255))
            background = RippleDrawable(
                ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
                GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.argb(36, 255, 255, 255))
                },
                GradientDrawable().apply {
                    cornerRadius = dp(999).toFloat()
                    setColor(Color.WHITE)
                }
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(6) }
            setOnClickListener { onClick() }
        }

    private fun glyphButton(glyph: String, descriptionRes: Int, onClick: () -> Unit): Button =
        Button(context).apply {
            text = glyph
            contentDescription = context.getString(descriptionRes)
            isAllCaps = false
            textSize = 13f
            setTextColor(Color.argb(210, 255, 255, 255))
            minWidth = 0
            minimumWidth = 0
            minHeight = 0
            minimumHeight = 0
            stateListAnimator = null
            elevation = 0f
            backgroundTintList = null
            setPadding(0, 0, 0, 0)
            background = RippleDrawable(
                ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(26, 255, 255, 255))
                },
                GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.WHITE)
                }
            )
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                marginStart = dp(4)
            }
            setOnClickListener { onClick() }
        }

    private companion object {
        val ACCENT: Int = Color.rgb(103, 232, 249)
        const val COLLAPSED_DP = 52
        const val EXPANDED_DP = 248
        const val EXPANDED_ESTIMATE_DP = 170
        const val LONG_PRESS_MS = 450L
    }
}
