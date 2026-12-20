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
            text = service.getString(R.string.pins_selector_desc_v2)
            setTextColor(Color.argb(205, 255, 255, 255))
            textSize = 13f
            setPadding(0, dp(4), 0, dp(10))
        })
        val selector = ZoneSelectionView(service, bitmap, imageMaxHeight)
        val modes = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, dp(8))
        }
        fun modeButton(res: Int, mode: PinDrawMode) =
            selectorButton(res, weighted = true) { selector.mode = mode }
        modes.addView(modeButton(R.string.pins_mode_rectangle, PinDrawMode.Rectangle))
        modes.addView(modeButton(R.string.pins_mode_freehand, PinDrawMode.Freehand))
        modes.addView(modeButton(R.string.pins_mode_arrow, PinDrawMode.Arrow))
        modes.addView(modeButton(R.string.pins_mode_blur, PinDrawMode.Blur))
        modes.addView(modeButton(R.string.pins_mode_marker, PinDrawMode.Marker))
        card.addView(modes)
        card.addView(
            selector,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        // BUG-068 : deux rangées pondérées. Avant, quatre boutons
        // en largeur libre dépassaient la carte et le bouton
        // bleu « Épingler » était coupé au bord droit, hors
        // d'atteinte. Chaque bouton prend une part égale de la
        // largeur, aucun ne peut plus sortir de la carte.
        fun actionRow(topPad: Int) = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(topPad), 0, 0)
        }
        val actionsTop = actionRow(12)
        actionsTop.addView(
            selectorButton(R.string.pins_selector_cancel, weighted = true) {
                closeSelector()
            }
        )
        actionsTop.addView(
            selectorButton(R.string.pins_undo_annotation, weighted = true) {
                selector.undoAnnotation()
            }
        )
        card.addView(actionsTop)
        val actionsBottom = actionRow(8)
        actionsBottom.addView(
            selectorButton(R.string.pins_selector_whole, weighted = true) {
                confirmPin(bitmap, Rect(0, 0, bitmap.width, bitmap.height))
            }
        )
        actionsBottom.addView(
            selectorButton(
                R.string.pins_selector_pin, primary = true, weighted = true
            ) {
                val rendered = selector.renderResult()
                if (rendered == null) {
                    toast(service.getString(R.string.pins_selector_too_small))
                } else {
                    confirmRendered(rendered)
                }
            }
        )
        card.addView(actionsBottom)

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
        weighted: Boolean = false,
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
        setPadding(dp(8), dp(8), dp(8), dp(8))
        maxLines = 1
        ellipsize = android.text.TextUtils.TruncateAt.END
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
        layoutParams = if (weighted) {
            LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
        } else {
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(6) }
        }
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

    /** Épingle déjà rendue (zone dessinée + annotations appliquées). */
    private fun confirmRendered(rendered: Bitmap) {
        val cropped = downscale(rendered, MAX_PIN_DIMENSION_PX)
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
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        PinsStore.save(
            service,
            current.copy(enabled = true).withPin(
                PinItem(
                    id = id,
                    title = service.getString(R.string.pins_capture_title_at, time),
                    imageFile = fileName,
                    imageWidthPx = width,
                    imageHeightPx = height,
                    sourcePackage = foregroundPackageProvider().orEmpty(),
                    xPercent = 72f,
                    yPercent = (26f + slot * 11f).coerceAtMost(78f)
                )
            )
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

/** Modes du sélecteur d'épingle (idée 61). */
enum class PinDrawMode { Rectangle, Freehand, Arrow, Blur, Marker }

private data class PinAnnotation(
    val mode: PinDrawMode,
    val points: List<Pair<Float, Float>>
)

/**
 * Image capturée + zone dessinée au doigt et annotations simples
 * (idée 61) : rectangle ou forme libre, puis flèche, flou au doigt
 * ou marqueur, annulables trait par trait. Vue bornée à la carte
 * du sélecteur ; tout est rendu localement dans l'image épinglée.
 * Pas de texte libre : il faudrait le clavier dans cette fenêtre
 * non focalisable, risque tactile écarté volontairement.
 */
private class ZoneSelectionView(
    context: android.content.Context,
    private val bitmap: Bitmap,
    private val maxHeightPx: Int
) : View(context) {

    var mode: PinDrawMode = PinDrawMode.Rectangle
    private val imageRect = RectF()
    private var selection: RectF? = null
    private var freehand: MutableList<Pair<Float, Float>>? = null
    private val annotations = mutableListOf<PinAnnotation>()
    private var currentStroke: MutableList<Pair<Float, Float>>? = null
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
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val bitmapPaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
    }

    init {
        contentDescription = context.getString(R.string.pins_selector_desc_v2)
    }

    fun undoAnnotation() {
        if (annotations.isNotEmpty()) annotations.removeAt(annotations.lastIndex)
        invalidate()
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

    private fun pathOf(points: List<Pair<Float, Float>>): android.graphics.Path {
        val path = android.graphics.Path()
        points.forEachIndexed { index, (x, y) ->
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        return path
    }

    private fun drawAnnotation(
        canvas: Canvas,
        annotation: PinAnnotation,
        transform: (Float, Float) -> Pair<Float, Float>,
        scale: Float,
        source: Bitmap?
    ) {
        val points = annotation.points.map { (x, y) -> transform(x, y) }
        if (points.size < 2) return
        val density = resources.displayMetrics.density
        when (annotation.mode) {
            PinDrawMode.Marker -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(170, 250, 204, 21)
                    style = Paint.Style.STROKE
                    strokeWidth = 14f * density * scale
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(pathOf(points), paint)
            }
            PinDrawMode.Arrow -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(244, 114, 182)
                    style = Paint.Style.STROKE
                    strokeWidth = 4f * density * scale
                    strokeCap = Paint.Cap.ROUND
                }
                val (x1, y1) = points.first()
                val (x2, y2) = points.last()
                canvas.drawLine(x1, y1, x2, y2, paint)
                val angle = kotlin.math.atan2(y2 - y1, x2 - x1)
                val head = 18f * density * scale
                for (offset in listOf(2.6f, -2.6f)) {
                    canvas.drawLine(
                        x2, y2,
                        x2 + head * kotlin.math.cos(angle + offset),
                        y2 + head * kotlin.math.sin(angle + offset),
                        paint
                    )
                }
            }
            PinDrawMode.Blur -> {
                // Flou par pixelisation le long du trait, borné.
                if (source == null) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(160, 148, 163, 184)
                        style = Paint.Style.STROKE
                        strokeWidth = 26f * density * scale
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    canvas.drawPath(pathOf(points), paint)
                } else {
                    val small = Bitmap.createScaledBitmap(
                        source,
                        max(1, source.width / 24),
                        max(1, source.height / 24),
                        true
                    )
                    canvas.save()
                    val clip = android.graphics.Path()
                    val strokePaint = Paint().apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 26f * density * scale
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    strokePaint.getFillPath(pathOf(points), clip)
                    canvas.clipPath(clip)
                    canvas.drawBitmap(
                        small, null,
                        RectF(0f, 0f, source.width.toFloat(), source.height.toFloat()),
                        bitmapPaint
                    )
                    canvas.restore()
                    small.recycle()
                }
            }
            else -> Unit
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawBitmap(bitmap, null, imageRect, bitmapPaint)
        val sel = selection
        if (sel != null) {
            canvas.drawRect(imageRect.left, imageRect.top, imageRect.right, sel.top, dimPaint)
            canvas.drawRect(imageRect.left, sel.bottom, imageRect.right, imageRect.bottom, dimPaint)
            canvas.drawRect(imageRect.left, sel.top, sel.left, sel.bottom, dimPaint)
            canvas.drawRect(sel.right, sel.top, imageRect.right, sel.bottom, dimPaint)
            canvas.drawRoundRect(sel, 12f, 12f, borderPaint)
        }
        freehand?.takeIf { it.size > 1 }?.let { points ->
            val path = pathOf(points).apply { close() }
            canvas.save()
            canvas.clipOutPath(path)
            canvas.drawRect(imageRect, dimPaint)
            canvas.restore()
            canvas.drawPath(path, borderPaint)
        }
        val all = annotations + listOfNotNull(
            currentStroke?.takeIf { it.size > 1 }
                ?.let { PinAnnotation(mode, it.toList()) }
        )
        for (annotation in all) {
            drawAnnotation(canvas, annotation, { x, y -> x to y }, 1f, null)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x.coerceIn(imageRect.left, imageRect.right)
        val y = event.y.coerceIn(imageRect.top, imageRect.bottom)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                when (mode) {
                    PinDrawMode.Rectangle -> {
                        freehand = null
                        selection = RectF(x, y, x, y)
                    }
                    PinDrawMode.Freehand -> {
                        selection = null
                        freehand = mutableListOf(x to y)
                    }
                    else -> currentStroke = mutableListOf(x to y)
                }
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                when (mode) {
                    PinDrawMode.Rectangle -> selection = RectF(
                        min(downX, x), min(downY, y),
                        max(downX, x), max(downY, y)
                    )
                    PinDrawMode.Freehand -> freehand?.add(x to y)
                    else -> currentStroke?.add(x to y)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                when (mode) {
                    PinDrawMode.Rectangle -> {
                        if (selection != null &&
                            (abs(selection!!.width()) < 8f ||
                                abs(selection!!.height()) < 8f)
                        ) selection = null
                    }
                    PinDrawMode.Freehand -> {
                        val points = freehand
                        if (points == null || points.size < 8) freehand = null
                    }
                    else -> {
                        currentStroke?.takeIf { it.size > 1 }?.let {
                            if (annotations.size < 40) {
                                annotations += PinAnnotation(mode, it.toList())
                            }
                        }
                        currentStroke = null
                    }
                }
                invalidate()
                performClick()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean = super.performClick()

    /** Bornes de la zone en coordonnées vue, ou null. */
    private fun selectionBounds(): RectF? {
        selection?.let { return RectF(it) }
        val points = freehand ?: return null
        if (points.size < 8) return null
        return RectF(
            points.minOf { it.first }, points.minOf { it.second },
            points.maxOf { it.first }, points.maxOf { it.second }
        )
    }

    /** Image finale : zone recadrée, hors forme assombri, annotations. */
    fun renderResult(): Bitmap? {
        val bounds = selectionBounds() ?: return null
        if (imageRect.width() <= 0f || imageRect.height() <= 0f) return null
        val scaleX = bitmap.width / imageRect.width()
        val scaleY = bitmap.height / imageRect.height()
        val left = ((bounds.left - imageRect.left) * scaleX).toInt()
            .coerceIn(0, bitmap.width - 1)
        val top = ((bounds.top - imageRect.top) * scaleY).toInt()
            .coerceIn(0, bitmap.height - 1)
        val right = ((bounds.right - imageRect.left) * scaleX).toInt()
            .coerceIn(left + 1, bitmap.width)
        val bottom = ((bounds.bottom - imageRect.top) * scaleY).toInt()
            .coerceIn(top + 1, bitmap.height)
        if (right - left < 24 || bottom - top < 24) return null
        val result = Bitmap.createBitmap(
            bitmap, left, top, right - left, bottom - top
        ).copy(Bitmap.Config.ARGB_8888, true) ?: return null
        val canvas = Canvas(result)
        fun transform(x: Float, y: Float): Pair<Float, Float> =
            ((x - imageRect.left) * scaleX - left) to
                ((y - imageRect.top) * scaleY - top)
        freehand?.let { points ->
            val path = pathOf(points.map { (x, y) -> transform(x, y) })
                .apply { close() }
            canvas.save()
            canvas.clipOutPath(path)
            canvas.drawRect(
                0f, 0f, result.width.toFloat(), result.height.toFloat(),
                Paint().apply { color = Color.rgb(10, 12, 16) }
            )
            canvas.restore()
        }
        for (annotation in annotations) {
            drawAnnotation(canvas, annotation, ::transform, scaleX, result)
        }
        return result
    }
}
