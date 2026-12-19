/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Mode une main (1.3.0, prototype) : un petit pavé flottant en bas de
 * l'écran déplace un curseur visible en haut, pour toucher sans
 * changer de prise. Garde-fous tactiles (BUG-005, tactile totalement
 * bloqué) : deux fenêtres seulement, chacune bornée à sa surface —
 * le pavé (tactile, FLAG_NOT_FOCUSABLE + FLAG_NOT_TOUCH_MODAL) et le
 * curseur (FLAG_NOT_TOUCHABLE, il ne peut intercepter aucun toucher).
 * Jamais de fenêtre plein écran. Sorties évidentes : bouton fermer du
 * pavé, re-déclencher l'action du catalogue, fermeture automatique
 * après inactivité (sauf persistance opt-in), désactivation du
 * réglage, exception « panneaux interdits » de l'app au premier plan,
 * arrêt d'urgence Haut-Bas-Haut-Bas et arrêt du service.
 *
 * Limite franche, dite dans l'app : le service d'accessibilité
 * existant n'a pas la capacité « effectuer des gestes »
 * (canPerformGestures absent de sa configuration, et on n'ajoute
 * aucune capacité ni autorisation nouvelle pour ce prototype).
 * dispatchGesture est donc impossible. Variante sûre retenue : le
 * clic vise le nœud d'accessibilité déjà exposé sous le curseur
 * (ACTION_CLICK / ACTION_LONG_CLICK, canRetrieveWindowContent déjà
 * accordé pour l'île). Les zones dessinées sans nœud (certains jeux,
 * canvas, cartes), le défilement et le glisser dans l'app cible ne
 * sont pas possibles ainsi ; les champs mot de passe ne sont jamais
 * cliqués. Aucun réseau, aucun polling, rien n'est lu ni conservé :
 * l'arbre n'est parcouru qu'au moment du clic, de façon bornée.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.OneHandSide
import com.agupta07505.smartisland.model.ToolsSettings
import kotlin.math.abs
import kotlin.math.max
import com.agupta07505.smartisland.util.OcelysMessage

class OneHandOverlayController(
    private val service: AccessibilityService
) {
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var settings: ToolsSettings = ToolsSettings.Default
    private var allowed: Boolean = true
    private var padView: View? = null
    private var padParams: WindowManager.LayoutParams? = null
    private var cursorView: View? = null
    private var cursorParams: WindowManager.LayoutParams? = null
    private var cursorX: Float = 0f
    private var cursorY: Float = 0f
    private var visualKey: String = ""
    private var lastKeepOpen: Boolean = false

    val isOpen: Boolean get() = padView != null

    private val autoClose = Runnable { close() }

    /** Bascule depuis l'action du catalogue mutualisé. */
    fun toggle() {
        if (isOpen) {
            close()
            return
        }
        settings = ToolsStore.load(service)
        when {
            !settings.oneHandEnabled ->
                toast(service.getString(R.string.one_hand_disabled))
            EmergencyStop.isStopped(service) ->
                toast(service.getString(R.string.one_hand_blocked))
            !allowed ->
                toast(service.getString(R.string.one_hand_blocked_app))
            else -> open()
        }
    }

    /** Réglages ou contexte changés : fermer ou redessiner sans clignoter. */
    fun onSettingsChanged(updated: ToolsSettings, allowedNow: Boolean) {
        settings = updated
        allowed = allowedNow
        if (!isOpen) return
        if (!updated.oneHandEnabled || !allowedNow ||
            EmergencyStop.isStopped(service)
        ) {
            close()
            return
        }
        val keepOpenChanged = updated.oneHandKeepOpen != lastKeepOpen
        lastKeepOpen = updated.oneHandKeepOpen
        if (visualKeyOf(updated) != visualKey) {
            // Taille, opacité, OLED ou côté : reconstruire le pavé en
            // gardant le curseur ; la position suit le côté seulement
            // si aucune position manuelle n'est mémorisée.
            val keepPosition = updated.oneHandPadXPercent >= 0f
            val oldX = padParams?.x ?: 0
            val oldY = padParams?.y ?: 0
            removePadWindow()
            addPadWindow(if (keepPosition) oldX to oldY else null)
        }
        // Ne pas repousser la fermeture auto à chaque rafraîchissement
        // de l'hôte : seul un changement de persistance la recalcule.
        if (keepOpenChanged) resetAutoClose()
    }

    /** Rotation ou changement de configuration : tout reborner. */
    fun invalidate() {
        if (!isOpen) return
        clampCursor()
        updateCursorLayout()
        padParams?.let { params ->
            val (screenWidth, screenHeight) = screenSize()
            params.x = params.x.coerceIn(0, max(0, screenWidth - params.width))
            params.y = params.y.coerceIn(0, max(0, screenHeight - params.height))
            padView?.let { view ->
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
    }

    /** Retrait immédiat (urgence, arrêt du service, désactivation). */
    fun removeAll() = close()

    private fun open() {
        val (screenWidth, screenHeight) = screenSize()
        cursorX = screenWidth / 2f
        cursorY = screenHeight * 0.24f
        clampCursor()
        addCursorWindow()
        addPadWindow(null)
        if (!isOpen) {
            // Le pavé n'a pas pu être ajouté : ne pas laisser un
            // curseur orphelin, même non tactile.
            close()
            toast(service.getString(R.string.one_hand_blocked))
            return
        }
        lastKeepOpen = settings.oneHandKeepOpen
        resetAutoClose()
    }

    private fun close() {
        handler.removeCallbacks(autoClose)
        removePadWindow()
        cursorView?.let { view ->
            view.animate().cancel()
            if (view.parent != null) {
                runCatching { windowManager.removeView(view) }
            }
        }
        cursorView = null
        cursorParams = null
    }

    private fun removePadWindow() {
        padView?.let { view ->
            view.animate().cancel()
            if (view.parent != null) {
                runCatching { windowManager.removeView(view) }
            }
        }
        padView = null
        padParams = null
    }

    private fun resetAutoClose() {
        handler.removeCallbacks(autoClose)
        if (isOpen && !settings.oneHandKeepOpen) {
            handler.postDelayed(autoClose, AUTO_CLOSE_MS)
        }
    }

    private fun visualKeyOf(value: ToolsSettings): String = buildString {
        append(value.oneHandSizeDp).append('|')
        append(value.oneHandOpacityPercent()).append('|')
        append(value.panelOledBlack).append('|')
        append(value.oneHandSide)
    }

    private fun dp(value: Int): Int =
        (value * service.resources.displayMetrics.density).toInt()

    private fun screenSize(): Pair<Int, Int> {
        val metrics = service.resources.displayMetrics
        return metrics.widthPixels to metrics.heightPixels
    }

    private fun clampCursor() {
        val (screenWidth, screenHeight) = screenSize()
        val margin = dp(6).toFloat()
        cursorX = cursorX.coerceIn(margin, max(margin, screenWidth - margin))
        cursorY = cursorY.coerceIn(margin, max(margin, screenHeight - margin))
    }

    private fun addCursorWindow() {
        val size = dp(CURSOR_DP)
        val view = CursorView(service)
        val params = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            // Non tactile : le curseur ne peut bloquer aucun toucher,
            // ni celui de l'app dessous, ni le clavier, ni l'île.
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        cursorView = view
        cursorParams = params
        updateCursorLayout()
        runCatching { windowManager.addView(view, params) }
            .onFailure {
                cursorView = null
                cursorParams = null
            }
    }

    private fun updateCursorLayout() {
        val view = cursorView ?: return
        val params = cursorParams ?: return
        val half = dp(CURSOR_DP) / 2
        params.x = (cursorX - half).toInt()
        params.y = (cursorY - half).toInt()
        if (view.parent != null) {
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }

    private fun padSize(): Pair<Int, Int> {
        val width = dp(settings.oneHandSizeDp.toInt().coerceIn(104, 176))
        // En-tête + pavé tactile + boutons, proportions stables.
        // 18 de marges internes + en-tête 34 + 8 + boutons 42 + 8.
        val height = (width * 0.78f).toInt() + dp(110)
        return width to height
    }

    private fun defaultPadPosition(width: Int, height: Int): Pair<Int, Int> {
        val (screenWidth, screenHeight) = screenSize()
        val margin = dp(16)
        val x = if (settings.oneHandSide == OneHandSide.Left) {
            margin
        } else {
            screenWidth - width - margin
        }
        // Assez haut pour rester au-dessus de la barre de gestes,
        // assez bas pour le pouce.
        val y = screenHeight - height - dp(84)
        return x.coerceIn(0, max(0, screenWidth - width)) to
            y.coerceIn(0, max(0, screenHeight - height))
    }

    private fun addPadWindow(preservedPosition: Pair<Int, Int>?) {
        visualKey = visualKeyOf(settings)
        val (width, height) = padSize()
        val (screenWidth, screenHeight) = screenSize()
        val position = when {
            preservedPosition != null -> preservedPosition
            settings.oneHandPadXPercent >= 0f &&
                settings.oneHandPadYPercent >= 0f -> {
                val x = (screenWidth * settings.oneHandPadXPercent / 100f -
                    width / 2f).toInt()
                val y = (screenHeight * settings.oneHandPadYPercent / 100f -
                    height / 2f).toInt()
                x to y
            }
            else -> defaultPadPosition(width, height)
        }
        val view = buildPadView(width)
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = position.first.coerceIn(0, max(0, screenWidth - width))
            y = position.second.coerceIn(0, max(0, screenHeight - height))
        }
        padView = view
        padParams = params
        view.alpha = 0f
        view.scaleX = 0.94f
        view.scaleY = 0.94f
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                view.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(180L).start()
            }
            .onFailure {
                padView = null
                padParams = null
            }
    }

    private fun cardBackground(radiusDp: Int, inner: Boolean = false) =
        GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            if (inner) {
                setColor(Color.argb(38, 255, 255, 255))
                setStroke(dp(1), Color.argb(52, 255, 255, 255))
            } else {
                val alpha = (settings.oneHandOpacityPercent() * 255f / 100f)
                    .toInt().coerceIn(0, 255)
                if (settings.panelOledBlack) {
                    setColor(Color.argb(alpha, 0, 0, 0))
                } else {
                    setColor(Color.argb(alpha, 16, 19, 24))
                }
                setStroke(dp(1), Color.argb(52, 255, 255, 255))
            }
        }

    private fun buildPadView(width: Int): View {
        val pad = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = cardBackground(28)
            elevation = dp(16).toFloat()
            contentDescription = service.getString(R.string.one_hand_title)
        }

        // En-tête : poignée pour déplacer le pavé, fermer bien visible.
        val header = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            ImageView(service).apply {
                setImageResource(R.drawable.ic_one_hand)
                imageTintList = ColorStateList.valueOf(ACCENT)
                isClickable = false
                isFocusable = false
            },
            LinearLayout.LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(7) }
        )
        header.addView(
            TextView(service).apply {
                text = service.getString(R.string.one_hand_pad_title)
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                maxLines = 1
                isClickable = false
                isFocusable = false
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(
            ImageButton(service).apply {
                setImageResource(R.drawable.ic_close)
                imageTintList = ColorStateList.valueOf(
                    Color.argb(225, 255, 255, 255)
                )
                setPadding(dp(7), dp(7), dp(7), dp(7))
                background = RippleDrawable(
                    ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.argb(34, 255, 255, 255))
                    },
                    GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.WHITE)
                    }
                )
                contentDescription = service.getString(R.string.one_hand_close)
                setOnClickListener { close() }
            },
            LinearLayout.LayoutParams(dp(34), dp(34))
        )
        pad.addView(
            header,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
            )
        )
        attachPadDrag(header)

        // Pavé tactile : glisser déplace le curseur, toucher clique,
        // appui long sans bouger = appui long sous le curseur.
        val trackpad = FrameLayout(service).apply {
            background = cardBackground(20, inner = true)
            contentDescription = service.getString(R.string.one_hand_trackpad)
        }
        trackpad.addView(
            TrackpadDotsView(service).apply {
                isClickable = false
                isFocusable = false
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        trackpad.addView(
            TextView(service).apply {
                text = service.getString(R.string.one_hand_pad_hint)
                setTextColor(Color.argb(170, 255, 255, 255))
                textSize = 11f
                gravity = Gravity.CENTER
                isClickable = false
                isFocusable = false
                setPadding(dp(6), 0, dp(6), dp(7))
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        )
        pad.addView(
            trackpad,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (width * 0.78f).toInt()
            ).apply { topMargin = dp(8) }
        )
        attachTrackpad(trackpad)

        // Boutons explicites, pour cliquer sans viser un tap du pavé.
        val actions = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        actions.addView(
            actionButton(R.string.one_hand_click, primary = true) {
                performAtCursor(longClick = false)
            },
            LinearLayout.LayoutParams(0, dp(42), 1.25f).apply {
                marginEnd = dp(7)
            }
        )
        actions.addView(
            actionButton(R.string.one_hand_long_click, primary = false) {
                performAtCursor(longClick = true)
            },
            LinearLayout.LayoutParams(0, dp(42), 1f)
        )
        pad.addView(
            actions,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)
            ).apply { topMargin = dp(8) }
        )
        return pad
    }

    private fun actionButton(
        textRes: Int,
        primary: Boolean,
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
        setPadding(dp(8), 0, dp(8), 0)
        if (primary) {
            setCompoundDrawablesWithIntrinsicBounds(
                R.drawable.ic_one_hand, 0, 0, 0
            )
            compoundDrawablePadding = dp(5)
            compoundDrawableTintList = ColorStateList.valueOf(
                Color.rgb(8, 47, 58)
            )
        }
        setTextColor(
            if (primary) Color.rgb(8, 47, 58)
            else Color.argb(238, 255, 255, 255)
        )
        background = RippleDrawable(
            ColorStateList.valueOf(Color.argb(72, 255, 255, 255)),
            GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(if (primary) ACCENT else Color.argb(38, 255, 255, 255))
            },
            GradientDrawable().apply {
                cornerRadius = dp(999).toFloat()
                setColor(Color.WHITE)
            }
        )
        setOnClickListener { onClick() }
    }

    /** Glisser l'en-tête déplace le pavé ; la position est mémorisée. */
    private fun attachPadDrag(header: View) {
        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        header.setOnTouchListener { _, event ->
            val params = padParams ?: return@setOnTouchListener false
            val view = padView ?: return@setOnTouchListener false
            val (screenWidth, screenHeight) = screenSize()
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    resetAutoClose()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) dragging = true
                    if (dragging) {
                        params.x = (startX + dx).toInt()
                            .coerceIn(0, max(0, screenWidth - params.width))
                        params.y = (startY + dy).toInt()
                            .coerceIn(0, max(0, screenHeight - params.height))
                        runCatching {
                            windowManager.updateViewLayout(view, params)
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging && event.actionMasked == MotionEvent.ACTION_UP) {
                        persistPadPosition(params)
                    }
                    dragging = false
                    resetAutoClose()
                    true
                }
                else -> false
            }
        }
    }

    private fun persistPadPosition(params: WindowManager.LayoutParams) {
        val (screenWidth, screenHeight) = screenSize()
        if (screenWidth <= 0 || screenHeight <= 0) return
        val updated = ToolsStore.load(service).copy(
            oneHandPadXPercent =
                ((params.x + params.width / 2f) * 100f / screenWidth)
                    .coerceIn(0f, 100f),
            oneHandPadYPercent =
                ((params.y + params.height / 2f) * 100f / screenHeight)
                    .coerceIn(0f, 100f)
        )
        settings = updated
        ToolsStore.save(service, updated)
    }

    private fun attachTrackpad(trackpad: View) {
        var downRawX = 0f
        var downRawY = 0f
        var lastRawX = 0f
        var lastRawY = 0f
        var downAtMs = 0L
        var movedPx = 0f
        var longFired = false
        val longPress = Runnable {
            if (movedPx <= dp(10)) {
                longFired = true
                performAtCursor(longClick = true)
            }
        }
        trackpad.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    downAtMs = event.eventTime
                    movedPx = 0f
                    longFired = false
                    handler.postDelayed(longPress, LONG_PRESS_MS)
                    resetAutoClose()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastRawX
                    val dy = event.rawY - lastRawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    movedPx = max(
                        movedPx,
                        max(abs(event.rawX - downRawX), abs(event.rawY - downRawY))
                    )
                    if (movedPx > dp(10)) handler.removeCallbacks(longPress)
                    val sensitivity = settings.oneHandSensitivity
                        .coerceIn(0.8f, 3f)
                    cursorX += dx * sensitivity
                    cursorY += dy * sensitivity
                    clampCursor()
                    updateCursorLayout()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPress)
                    val isTap = event.actionMasked == MotionEvent.ACTION_UP &&
                        !longFired &&
                        movedPx <= dp(10) &&
                        event.eventTime - downAtMs < TAP_MAX_MS
                    if (isTap) {
                        performAtCursor(longClick = false)
                    }
                    resetAutoClose()
                    true
                }
                else -> false
            }
        }
    }

    /**
     * Clic sous le curseur, variante sûre sans dispatchGesture :
     * plus petit nœud cliquable visible contenant le point, parcours
     * borné, champs mot de passe jamais cliqués, rien n'est conservé.
     */
    private fun performAtCursor(longClick: Boolean) {
        resetAutoClose()
        val target = findTarget(longClick)
        if (target == null) {
            pulseCursor(success = false)
            toast(service.getString(R.string.one_hand_no_target))
            return
        }
        val action = if (longClick) {
            AccessibilityNodeInfo.ACTION_LONG_CLICK
        } else {
            AccessibilityNodeInfo.ACTION_CLICK
        }
        val done = runCatching { target.performAction(action) }
            .getOrDefault(false)
        pulseCursor(success = done)
        if (done) {
            padView?.let { view ->
                com.agupta07505.smartisland.util.VibrationGate.perform(
                    view, HapticFeedbackConstants.KEYBOARD_TAP
                )
            }
        } else {
            toast(service.getString(R.string.one_hand_no_target))
        }
    }

    private fun findTarget(longClick: Boolean): AccessibilityNodeInfo? {
        val root = runCatching { service.rootInActiveWindow }.getOrNull()
            ?: return null
        val pointX = cursorX.toInt()
        val pointY = cursorY.toInt()
        val bounds = Rect()
        var best: AccessibilityNodeInfo? = null
        var bestArea = Long.MAX_VALUE
        var bestDepth = -1
        // Parcours itératif borné : un arbre énorme ou cyclique ne
        // peut ni bloquer ni faire boucler le service.
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        var visited = 0
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = stack.removeLast()
            visited++
            runCatching {
                if (node.isPassword) return@runCatching
                node.getBoundsInScreen(bounds)
                val contains = bounds.width() > 0 && bounds.height() > 0 &&
                    pointX in bounds.left until bounds.right &&
                    pointY in bounds.top until bounds.bottom
                if (contains && node.isVisibleToUser && node.isEnabled) {
                    val actionable = if (longClick) {
                        node.isLongClickable || node.actionList.any {
                            it.id == AccessibilityNodeInfo.ACTION_LONG_CLICK
                        }
                    } else {
                        node.isClickable || node.actionList.any {
                            it.id == AccessibilityNodeInfo.ACTION_CLICK
                        }
                    }
                    if (actionable) {
                        val area = bounds.width().toLong() *
                            bounds.height().toLong()
                        if (area < bestArea ||
                            (area == bestArea && depth > bestDepth)
                        ) {
                            best = node
                            bestArea = area
                            bestDepth = depth
                        }
                    }
                }
                if (depth < MAX_DEPTH) {
                    for (i in node.childCount - 1 downTo 0) {
                        node.getChild(i)?.let { stack.addLast(it to depth + 1) }
                    }
                }
            }
        }
        return best
    }

    private fun pulseCursor(success: Boolean) {
        val view = cursorView ?: return
        view.animate().cancel()
        view.scaleX = 1f
        view.scaleY = 1f
        view.alpha = 1f
        if (success) {
            view.animate().scaleX(1.45f).scaleY(1.45f).alpha(0.55f)
                .setDuration(130L)
                .withEndAction {
                    view.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(160L).start()
                }
                .start()
        } else {
            view.animate().translationX(dp(5).toFloat())
                .setDuration(55L)
                .withEndAction {
                    view.animate().translationX((-dp(5)).toFloat())
                        .setDuration(55L)
                        .withEndAction {
                            view.animate().translationX(0f)
                                .setDuration(55L).start()
                        }
                        .start()
                }
                .start()
        }
    }

    private fun toast(message: String) {
        OcelysMessage.show(service, message, long = false)
    }

    /** Curseur : anneau cyan bordé de sombre, lisible sur fond clair. */
    private inner class CursorView(context: Context) : View(context) {
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(3).toFloat()
            color = ACCENT
        }
        private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(5).toFloat()
            color = Color.argb(190, 8, 20, 26)
        }
        private val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.WHITE
        }
        private val dotOutline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dp(2).toFloat()
            color = Color.argb(200, 8, 20, 26)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val centerX = width / 2f
            val centerY = height / 2f
            val radius = dp(14).toFloat()
            canvas.drawCircle(centerX, centerY, radius, outline)
            canvas.drawCircle(centerX, centerY, radius, ring)
            // Petite pointe en haut, comme un repère de visée.
            val pointer = Path().apply {
                moveTo(centerX, centerY - radius - dp(7))
                lineTo(centerX - dp(5), centerY - radius + dp(1))
                lineTo(centerX + dp(5), centerY - radius + dp(1))
                close()
            }
            canvas.drawPath(pointer, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = ACCENT
            })
            canvas.drawCircle(centerX, centerY, dp(4).toFloat(), dot)
            canvas.drawCircle(centerX, centerY, dp(4).toFloat(), dotOutline)
        }
    }

    /** Grille de points discrète du pavé, repère de glissement. */
    private inner class TrackpadDotsView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(72, 255, 255, 255)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val step = dp(22).toFloat()
            val radius = dp(2).toFloat()
            var y = step
            while (y < height - dp(18)) {
                var x = step
                while (x < width - dp(8)) {
                    canvas.drawCircle(x, y, radius, paint)
                    x += step
                }
                y += step
            }
        }
    }

    private companion object {
        val ACCENT: Int = Color.rgb(103, 232, 249)
        const val CURSOR_DP = 48
        const val AUTO_CLOSE_MS = 45_000L
        const val LONG_PRESS_MS = 550L
        const val TAP_MAX_MS = 350L
        const val MAX_NODES = 800
        const val MAX_DEPTH = 40
    }
}
