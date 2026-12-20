/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Fenêtres flottantes des épingles capture d'écran (1.3.0) :
 * miniatures d'images locales, déplaçables, réductibles, fermables. Garde-fous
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

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.PinImages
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
                    .append(':').append(pin.title).append(':').append(pin.imageFile).append(':').append(pin.widthDp)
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
        val newX = (screenWidth * pin.xPercent / 100f - width / 2f).toInt()
            .coerceIn(0, max(0, screenWidth - width))
        val newY = (screenHeight * pin.yPercent / 100f - height / 2f).toInt()
            .coerceIn(0, max(0, screenHeight - height))
        // Batterie : pas de relayout si la position n'a pas bougé
        // (refresh à chaque changement d'app, épingles immobiles).
        if (window.params.x == newX && window.params.y == newY) return
        window.params.x = newX
        window.params.y = newY
        if (window.view.parent != null) {
            runCatching { windowManager.updateViewLayout(window.view, window.params) }
        }
    }

    private fun addWindow(pin: PinItem, opacityPercent: Float, oledBlack: Boolean) {
        val (screenWidth, _) = screenSize()
        val width = if (pin.collapsed) dp(COLLAPSED_DP)
        else min(dp(pin.widthDp), (screenWidth * 0.92f).toInt())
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
        attachResizeHandle(window)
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
     * Glisser pour déplacer, toucher l'icône réduite pour déployer. Le toucher n'est consommé que sur la
     * surface de l'épingle elle-même (fenêtre bornée).
     */
    private fun attachDrag(window: PinWindow) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        var pinchDistance = 0f
        var pinchStartWidth = 0
        var pinching = false
        window.view.setOnTouchListener { _, event ->
            val (screenWidth, screenHeight) = screenSize()
            when (event.actionMasked) {
                MotionEvent.ACTION_POINTER_DOWN -> {
                    if (!window.pin.collapsed && event.pointerCount == 2) {
                        pinching = true
                        dragging = false
                        pinchDistance = pointerDistance(event)
                        pinchStartWidth = window.params.width
                    }
                    true
                }
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = window.params.x
                    startY = window.params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (pinching && event.pointerCount >= 2 && pinchDistance > 0f) {
                        val ratio = pointerDistance(event) / pinchDistance
                        resizeWindow(window, (pinchStartWidth * ratio).toInt())
                        return@setOnTouchListener true
                    }
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > dp(8) || abs(dy) > dp(8))) {
                        dragging = true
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
                MotionEvent.ACTION_POINTER_UP -> {
                    if (pinching) {
                        pinching = false
                        persistSize(window)
                        // Évite un saut de glisser avec le doigt restant.
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startX = window.params.x
                        startY = window.params.y
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (pinching) {
                        pinching = false
                        if (event.actionMasked == MotionEvent.ACTION_UP) {
                            persistSize(window)
                        }
                    } else if (dragging && event.actionMasked == MotionEvent.ACTION_UP) {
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
                    } else if (event.actionMasked == MotionEvent.ACTION_UP &&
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

    private fun pointerDistance(event: MotionEvent): Float {
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return kotlin.math.hypot(dx, dy)
    }

    /** Redimensionne dans les bornes, fenêtre toujours sur l'écran. */
    private fun resizeWindow(window: PinWindow, widthPx: Int) {
        val (screenWidth, screenHeight) = screenSize()
        val maxWidth = min(dp(PinItem.MAX_WIDTH_DP), (screenWidth * 0.92f).toInt())
        window.params.width = widthPx.coerceIn(dp(PinItem.MIN_WIDTH_DP), maxWidth)
        window.params.x = window.params.x
            .coerceIn(0, max(0, screenWidth - window.params.width))
        val height = window.view.height
        if (height > 0) {
            window.params.y = window.params.y
                .coerceIn(0, max(0, screenHeight - height))
        }
        if (window.view.parent != null) {
            runCatching { windowManager.updateViewLayout(window.view, window.params) }
        }
    }

    /** Mémorise taille et centre après pincement ou poignée. */
    private fun persistSize(window: PinWindow) {
        val (screenWidth, screenHeight) = screenSize()
        val widthDp = (window.params.width /
            context.resources.displayMetrics.density).toInt()
            .coerceIn(PinItem.MIN_WIDTH_DP, PinItem.MAX_WIDTH_DP)
        val height = window.view.height
        val resized = window.pin.copy(
            widthDp = widthDp,
            xPercent = if (screenWidth > 0) {
                ((window.params.x + window.params.width / 2f) * 100f /
                    screenWidth).coerceIn(0f, 100f)
            } else window.pin.xPercent,
            yPercent = if (screenHeight > 0 && height > 0) {
                ((window.params.y + height / 2f) * 100f /
                    screenHeight).coerceIn(0f, 100f)
            } else window.pin.yPercent
        )
        window.pin = resized
        onPinChanged(resized)
    }

    /** Poignée bas-droite : glisser horizontalement redimensionne. */
    private fun attachResizeHandle(window: PinWindow) {
        val handle = window.view.findViewWithTag<View>(RESIZE_HANDLE_TAG)
            ?: return
        var downRawX = 0f
        var startWidth = 0
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    startWidth = window.params.width
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    resizeWindow(
                        window,
                        startWidth + (event.rawX - downRawX).toInt()
                    )
                    true
                }
                MotionEvent.ACTION_UP -> {
                    persistSize(window)
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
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
                    pin.title.ifBlank { context.getString(R.string.pins_title) }
                )
            }
        }
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(9), dp(10), dp(9))
            background = cardBackground(opacityPercent, oledBlack, 24)
            elevation = dp(14).toFloat()
            contentDescription = pin.title.ifBlank {
                context.getString(R.string.pins_title)
            }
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
                text = pin.title.ifBlank {
                    context.getString(R.string.pins_title)
                }
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(glyphButton("−", R.string.pins_collapse) {
            onPinChanged(pin.copy(collapsed = true))
        })
        header.addView(glyphButton("✕", R.string.pins_hide) {
            onPinChanged(pin.copy(floating = false))
        })
        card.addView(header)
        // Miniature de la capture, décodée en échantillonnant.
        val bitmap = PinImages.decodeSampled(
            context, pin.imageFile, dp(pin.widthDp)
        )
        if (bitmap != null) {
            card.addView(
                ImageView(context).apply {
                    setImageBitmap(bitmap)
                    adjustViewBounds = true
                    maxHeight = dp((340f * pin.widthDp / EXPANDED_DP).toInt().coerceIn(160, 560))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = pin.title
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            )
        } else {
            card.addView(
                TextView(context).apply {
                    text = context.getString(R.string.pins_image_missing)
                    setTextColor(Color.argb(220, 255, 255, 255))
                    textSize = 13f
                    setPadding(0, dp(8), 0, dp(4))
                }
            )
        }
        if (!pin.collapsed) {
            card.addView(
                TextView(context).apply {
                    tag = RESIZE_HANDLE_TAG
                    text = "⤡"
                    setTextColor(Color.argb(200, 255, 255, 255))
                    textSize = 16f
                    gravity = Gravity.END
                    setPadding(dp(8), dp(2), dp(4), dp(2))
                    contentDescription =
                        context.getString(R.string.pins_resize)
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        return card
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
        const val RESIZE_HANDLE_TAG = "pins-resize-handle"
    }
}
