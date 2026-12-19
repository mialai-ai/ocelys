/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Épingles capture d'écran (1.3.0) : capturer l'écran au premier
 * plan, choisir une zone, garder la miniature flottante.
 *
 * Consentement et garde-fous (voir model/Pins.kt) : la capacité
 * canTakeScreenshot est déclarée pour le service entier, mais ce
 * code ne capture que si l'interrupteur Épingles est actif, le
 * consentement explicite donné, et l'action déclenchée par
 * l'utilisateur. Image locale uniquement, aucun réseau, aucune
 * permission nouvelle. Fenêtres sécurisées : Android refuse ou
 * rend noir, on le dit, on ne contourne rien. Après mise à jour,
 * Android/MIUI peut exiger de réactiver le service d'accessibilité
 * pour reconnaître la capacité : l'échec « pas d'accès » le dit.
 *
 * Tactile (BUG-005) : le sélecteur de zone est une fenêtre bornée
 * à sa carte (jamais plein écran), temporaire, fermeture
 * automatique, annulation évidente, coupée par l'urgence
 * Haut-Bas-Haut-Bas via l'hôte. La capture elle-même ne crée
 * aucune fenêtre.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.PinImages
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.model.PinItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import com.agupta07505.smartisland.util.OcelysMessage

class ScreenshotPinController(
    private val service: AccessibilityService,
    /** Paquet au premier plan, pour nommer l'origine de la capture. */
    private val foregroundPackageProvider: () -> String?,
    /** Masque éléments/épingles le temps de la capture, puis restaure. */
    private val onBeforeCapture: () -> Unit,
    private val onAfterCapture: () -> Unit
) {
    private val windowManager =
        service.getSystemService(AccessibilityService.WINDOW_SERVICE)
            as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var selectorView: View? = null
    private var selectorBitmap: Bitmap? = null
    private var capturing = false
    private val autoClose = Runnable { closeSelector() }

    val isSelectorOpen: Boolean get() = selectorView != null

    /** Déclenchement manuel uniquement (action du catalogue). */
    fun start() {
        if (isSelectorOpen) {
            closeSelector()
            return
        }
        if (capturing) return
        if (EmergencyStop.isStopped(service)) return
        val pins = PinsStore.load(service)
        when {
            !pins.enabled -> {
                toast(service.getString(R.string.pins_disabled))
                return
            }
            !pins.consentGiven -> {
                toast(service.getString(R.string.pins_consent_needed))
                return
            }
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R -> {
                toast(service.getString(R.string.pins_capture_unsupported))
                return
            }
        }
        capturing = true
        onBeforeCapture()
        // Laisser le compositeur retirer nos fenêtres avant la prise.
        handler.postDelayed({ takeScreenshot() }, HIDE_DELAY_MS)
    }

    /** Urgence / arrêt du service : tout couper, rien ne reste. */
    fun cancel() {
        capturing = false
        handler.removeCallbacksAndMessages(null)
        closeSelector()
    }

    private fun takeScreenshot() {
        if (EmergencyStop.isStopped(service)) {
            capturing = false
            onAfterCapture()
            return
        }
        val callback = object : AccessibilityService.TakeScreenshotCallback {
            override fun onSuccess(
                result: AccessibilityService.ScreenshotResult
            ) {
                capturing = false
                val bitmap = runCatching {
                    val hardware = Bitmap.wrapHardwareBuffer(
                        result.hardwareBuffer, result.colorSpace
                    )
                    val copy = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    hardware?.recycle()
                    copy
                }.getOrNull()
                runCatching { result.hardwareBuffer.close() }
                onAfterCapture()
                if (bitmap == null) {
                    toast(service.getString(R.string.pins_capture_failed))
                    return
                }
                if (isMostlyBlack(bitmap)) {
                    // Fenêtre sécurisée ou protégée : Android rend
                    // noir. On le dit franchement, sans épingler du noir.
                    bitmap.recycle()
                    toast(service.getString(R.string.pins_capture_secure))
                    return
                }
                openSelector(bitmap)
            }

            override fun onFailure(errorCode: Int) {
                capturing = false
                onAfterCapture()
                toast(
                    service.getString(
                        when (errorCode) {
                            // ERROR_TAKE_SCREENSHOT_SECURE_WINDOW
                            5 -> R.string.pins_capture_secure
                            // ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT
                            3 -> R.string.pins_capture_too_fast
                            // ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS
                            2 -> R.string.pins_capture_no_access
                            else -> R.string.pins_capture_failed
                        }
                    )
                )
            }
        }
        runCatching {
            service.takeScreenshot(
                Display.DEFAULT_DISPLAY, service.mainExecutor, callback
            )
        }.onFailure {
            capturing = false
            onAfterCapture()
            toast(service.getString(R.string.pins_capture_no_access))
        }
    }

    /** Échantillon borné : capture quasi noire = contenu protégé. */
    private fun isMostlyBlack(bitmap: Bitmap): Boolean {
        val stepX = max(1, bitmap.width / 24)
        val stepY = max(1, bitmap.height / 24)
        var sampled = 0
        var dark = 0
        var y = stepY / 2
        while (y < bitmap.height) {
            var x = stepX / 2
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val luminance = (Color.red(pixel) * 3 +
                    Color.green(pixel) * 6 + Color.blue(pixel)) / 10
                if (luminance < 12) dark++
                sampled++
                x += stepX
            }
            y += stepY
        }
        return sampled > 0 && dark * 100 / sampled >= 98
    }

    private fun dp(value: Int): Int =
        (value * service.resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        OcelysMessage.show(service, message, long = false)
    }

    // ---------- Sélecteur de zone, fenêtre bornée et temporaire ----------

    private fun openSelector(bitmap: Bitmap) {
        closeSelector()
        selectorBitmap = bitmap
        val metrics = service.resources.displayMetrics
        val cardWidth = min((metrics.widthPixels * 0.94f).toInt(), dp(520))
        val imageMaxHeight = min((metrics.heightPixels * 0.58f).toInt(), dp(560))

        val card = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            elevation = dp(16).toFloat()
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                setColor(Color.argb(242, 16, 19, 24))
                setStroke(dp(1), Color.argb(38, 255, 255, 255))
            }
        }
        card.addView(TextView(service).apply {
            text = service.getString(R.string.pins_selector_title)
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        card.addView(TextView(service).apply {
            text = service.getString(R.string.pins_selector_desc)
            setTextColor(Color.argb(205, 255, 255, 255))
            textSize = 13f
            setPadding(0, dp(4), 0, dp(10))
        })
        val selector = ZoneSelectionView(service, bitmap, imageMaxHeight)
        card.addView(
            selector,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val actions = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        actions.addView(selectorButton(R.string.pins_selector_cancel) {
            closeSelector()
        })
        actions.addView(View(service), LinearLayout.LayoutParams(0, 1, 1f))
        actions.addView(selectorButton(R.string.pins_selector_whole) {
            confirmPin(bitmap, Rect(0, 0, bitmap.width, bitmap.height))
        })
        actions.addView(selectorButton(R.string.pins_selector_pin, primary = true) {
            val rect = selector.selectionInBitmap()
            if (rect == null || rect.width() < MIN_ZONE_PX ||
                rect.height() < MIN_ZONE_PX
            ) {
                toast(service.getString(R.string.pins_selector_too_small))
            } else {
                confirmPin(bitmap, rect)
            }
        })
        card.addView(actions)

        val root = object : android.widget.FrameLayout(service) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    closeSelector()
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            setPadding(dp(10), dp(10), dp(10), dp(10))
            addView(
                card,
                android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }
        runCatching { windowManager.addView(root, params) }
            .onSuccess {
                selectorView = root
                handler.removeCallbacks(autoClose)
                handler.postDelayed(autoClose, SELECTOR_AUTO_CLOSE_MS)
            }
            .onFailure {
                selectorBitmap = null
                bitmap.recycle()
                toast(service.getString(R.string.pins_capture_failed))
            }
    }

    private fun selectorButton(
        textRes: Int,
        primary: Boolean = false,
        onClick: () -> Unit
    ): Button = Button(service).apply {
        text = service.getString(textRes)
        isAllCaps = false
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        minWidth = 0
        minimumWidth = 0
        minHeight = 0
        minimumHeight = 0
        stateListAnimator = null
        elevation = 0f
        backgroundTintList = null
        setPadding(dp(14), dp(8), dp(14), dp(8))
        setTextColor(
            if (primary) Color.rgb(8, 47, 58)
            else Color.argb(238, 255, 255, 255)
        )
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(
                    if (primary) Color.rgb(103, 232, 249)
                    else Color.argb(36, 255, 255, 255)
                )
            },
            GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.WHITE)
            }
        )
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(6) }
        setOnClickListener { onClick() }
    }

    private fun confirmPin(bitmap: Bitmap, rect: Rect) {
        val safe = Rect(
            rect.left.coerceIn(0, bitmap.width - 1),
            rect.top.coerceIn(0, bitmap.height - 1),
            rect.right.coerceIn(1, bitmap.width),
            rect.bottom.coerceIn(1, bitmap.height)
        )
        if (safe.width() < MIN_ZONE_PX || safe.height() < MIN_ZONE_PX) {
            toast(service.getString(R.string.pins_selector_too_small))
            return
        }
        val cropped = runCatching {
            val raw = Bitmap.createBitmap(
                bitmap, safe.left, safe.top, safe.width(), safe.height()
            )
            downscale(raw, MAX_PIN_DIMENSION_PX)
        }.getOrNull()
        if (cropped == null) {
            toast(service.getString(R.string.pins_capture_failed))
            closeSelector()
            return
        }
        val id = UUID.randomUUID().toString()
        val fileName = PinImages.save(service, cropped, id)
        val width = cropped.width
        val height = cropped.height
        cropped.recycle()
        if (fileName == null) {
            toast(service.getString(R.string.pins_capture_failed))
            closeSelector()
            return
        }
        val current = PinsStore.load(service)
        val slot = current.pins.count { it.floating } %
            com.agupta07505.smartisland.model.PinsSettings.MAX_FLOATING
        val time = SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(Date())
        val pin = PinItem(
            id = id,
            title = service.getString(R.string.pins_capture_title_at, time),
            imageFile = fileName,
            imageWidthPx = width,
            imageHeightPx = height,
            sourcePackage = foregroundPackageProvider().orEmpty(),
            xPercent = 72f,
            yPercent = (26f + slot * 11f).coerceAtMost(78f)
        )
        PinsStore.save(
            service,
            current.copy(enabled = true).withPin(pin)
        )
        closeSelector()
        toast(service.getString(R.string.pins_added))
    }

    private fun downscale(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val scale = maxDimension.toFloat() / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).toInt()),
            max(1, (bitmap.height * scale).toInt()),
            true
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun closeSelector() {
        handler.removeCallbacks(autoClose)
        selectorView?.let { view ->
            if (view.parent != null) {
                runCatching { windowManager.removeView(view) }
            }
        }
        selectorView = null
        selectorBitmap?.recycle()
        selectorBitmap = null
    }

    private companion object {
        const val HIDE_DELAY_MS = 140L
        const val SELECTOR_AUTO_CLOSE_MS = 45_000L
        const val MIN_ZONE_PX = 24
        const val MAX_PIN_DIMENSION_PX = 1200
    }
}

/**
 * Image capturée + rectangle de sélection au doigt. La vue est
 * bornée à la carte du sélecteur ; les coordonnées sont converties
 * vers les pixels de la capture.
 */
private class ZoneSelectionView(
    context: android.content.Context,
    private val bitmap: Bitmap,
    private val maxHeightPx: Int
) : View(context) {

    private val imageRect = RectF()
    private var selection: RectF? = null
    private var downX = 0f
    private var downY = 0f

    private val dimPaint = Paint().apply {
        color = Color.argb(150, 0, 0, 0)
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint().apply {
        color = Color.rgb(103, 232, 249)
        style = Paint.Style.STROKE
        strokeWidth = 3f * resources.displayMetrics.density
        isAntiAlias = true
    }
    private val bitmapPaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
    }

    init {
        contentDescription =
            context.getString(R.string.pins_selector_desc)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val ratio = if (bitmap.width > 0) {
            bitmap.height.toFloat() / bitmap.width.toFloat()
        } else 1f
        val height = min(maxHeightPx, max(120, (width * ratio).toInt()))
        setMeasuredDimension(width, height)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val scale = min(
            w.toFloat() / bitmap.width.toFloat(),
            h.toFloat() / bitmap.height.toFloat()
        )
        val drawnWidth = bitmap.width * scale
        val drawnHeight = bitmap.height * scale
        imageRect.set(
            (w - drawnWidth) / 2f,
            (h - drawnHeight) / 2f,
            (w + drawnWidth) / 2f,
            (h + drawnHeight) / 2f
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawBitmap(bitmap, null, imageRect, bitmapPaint)
        val sel = selection ?: return
        // Assombrir hors sélection, bordure accent sur la zone.
        canvas.drawRect(imageRect.left, imageRect.top, imageRect.right, sel.top, dimPaint)
        canvas.drawRect(imageRect.left, sel.bottom, imageRect.right, imageRect.bottom, dimPaint)
        canvas.drawRect(imageRect.left, sel.top, sel.left, sel.bottom, dimPaint)
        canvas.drawRect(sel.right, sel.top, imageRect.right, sel.bottom, dimPaint)
        canvas.drawRoundRect(sel, 12f, 12f, borderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(imageRect.left, imageRect.right)
        val y = event.y.coerceIn(imageRect.top, imageRect.bottom)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                selection = RectF(x, y, x, y)
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                selection = RectF(
                    min(downX, x), min(downY, y),
                    max(downX, x), max(downY, y)
                )
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (selection != null &&
                    (abs(selection!!.width()) < 8f ||
                        abs(selection!!.height()) < 8f)
                ) {
                    selection = null
                }
                invalidate()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    /** Sélection convertie en pixels de la capture, ou null. */
    fun selectionInBitmap(): Rect? {
        val sel = selection ?: return null
        if (imageRect.width() <= 0f || imageRect.height() <= 0f) return null
        val scaleX = bitmap.width / imageRect.width()
        val scaleY = bitmap.height / imageRect.height()
        return Rect(
            ((sel.left - imageRect.left) * scaleX).toInt(),
            ((sel.top - imageRect.top) * scaleY).toInt(),
            ((sel.right - imageRect.left) * scaleX).toInt(),
            ((sel.bottom - imageRect.top) * scaleY).toInt()
        )
    }
}
