/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-075 : panneau de défilement à poignée déportée du bord (la
 * barre de défilement de l'application, collée au bord droit, était
 * interceptée par les zones de gestes). Ordre essayé, à la demande
 * de Miai :
 * 1. vraie barre de l'application : glissement injecté au bord par
 *    dispatchGesture (capacité canPerformGestures déclarée, utilisée
 *    seulement pendant un glissement explicite dans ce panneau,
 *    opt-in désactivé par défaut) ;
 * 2. si l'injection est refusée/annulée ou ne déplace rien de
 *    mesurable : repli proportionnel par nœuds d'accessibilité
 *    (scroll-to-position, set-progress, sinon pas de défilement).
 * La position affichée est estimée depuis les informations de
 * défilement exposées (collection/range), sinon « Position
 * inconnue » : jamais un pourcentage inventé.
 *
 * Bug signalé par Miai le 2026-12-27 après la 1.12.0 : « Sitôt
 * que je clique sur la barre de défilement, elle se ferme. »
 * Cause : le glissement injecté au bord droit tombe HORS du
 * panneau déporté, Android le livre donc en ACTION_OUTSIDE au
 * panneau, qui se fermait avant même le relâchement. Le tap
 * extérieur ne ferme plus pendant un glissement, un geste
 * injecté en cours/en attente, ni dans la courte grâce qui suit
 * une injection ; croix, re-déclenchement et fermeture auto
 * restent inchangés.
 *
 * Garde-fous tactiles : une seule fenêtre bornée, déportée du bord,
 * non focalisable, fermeture croix/extérieur/re-déclenchement/auto
 * 30 s, urgence et écran éteint coupent tout. Aucun sondage : l'arbre
 * n'est parcouru qu'à l'ouverture et pendant le glissement actif.
 *
 * Principe de flux tactile inspiré de Halo (Yogesh Paliyal, MIT,
 * aucun code ni asset repris) : le panneau reçoit ACTION_DOWN et
 * garde donc tout le flux, même si le doigt sort de sa fenêtre ;
 * pendant le glissement, un rail/curseur est seulement dessiné hors
 * panneau, au bord droit, dans une seconde fenêtre plein écran
 * FLAG_NOT_TOUCHABLE. Elle ne reçoit aucun toucher, ne donne le
 * geste à aucune zone voisine, et disparaît au relâchement, à
 * l'annulation, à la fermeture ou après un délai maximal.
 */

package com.agupta07505.smartisland.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.ToolsSettings
import kotlin.math.abs
import kotlin.math.roundToInt

class ScrollPanelOverlayController(
    private val service: AccessibilityService,
    private val onOpenChanged: (Boolean) -> Unit = {}
) {
    private val windowManager =
        service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())

    private var settings: ToolsSettings = ToolsSettings.Default
    private var allowed: Boolean = true
    private var panelView: View? = null
    private var haloRailView: HaloRailView? = null
    private var trackView: TrackView? = null
    private var positionLabel: TextView? = null
    private var modeLabel: TextView? = null

    private var fraction: Float = 0.5f
    private var positionKnown: Boolean = false
    private var lastInjectedFraction: Float = 0.5f
    private var lastInjectMs: Long = 0L
    private var dragging: Boolean = false
    // Issue #25 : un seul geste injecté à la fois. Avant, le
    // glissement injectait toutes les 110 ms des gestes de 90 à
    // 300 ms : chacun annulait le précédent, le repli partait en
    // rafale et la poignée semblait morte. La dernière cible
    // demandée pendant un geste en cours est gardée et injectée
    // à sa fin, jamais en parallèle.
    private var injectInFlight: Boolean = false
    private var pendingFraction: Float? = null
    private var injectGeneration: Int = 0
    private var lastInjectFinishedMs: Long = 0L
    private var cursorRevealed: Boolean = false
    private val pendingFlush = Runnable {
        val pending = pendingFraction ?: return@Runnable
        if (isOpen && !injectInFlight) requestInject(pending)
    }

    val isOpen: Boolean get() = panelView != null

    private val autoClose = Runnable { close() }
    private val haloRailTimeout = Runnable { hideHaloRail() }

    fun toggle() {
        if (isOpen) {
            close()
            return
        }
        settings = ToolsStore.load(service)
        when {
            !settings.scrollPanelEnabled ->
                toast(service.getString(R.string.scroll_panel_disabled))
            EmergencyStop.isStopped(service) || !allowed ->
                toast(service.getString(R.string.scroll_panel_blocked))
            else -> open()
        }
    }

    fun onSettingsChanged(updated: ToolsSettings, allowedNow: Boolean) {
        settings = updated
        allowed = allowedNow
        if (isOpen && (!updated.scrollPanelEnabled || !allowedNow ||
                EmergencyStop.isStopped(service))
        ) {
            close()
        } else if (!updated.scrollPanelHaloRailEnabled) {
            hideHaloRail()
        }
    }

    fun invalidate() = close()

    fun removeAll() = close()

    fun close() {
        hideHaloRail()
        handler.removeCallbacks(autoClose)
        handler.removeCallbacks(pendingFlush)
        injectGeneration++
        injectInFlight = false
        pendingFraction = null
        dragging = false
        val view = panelView ?: return
        panelView = null
        cursorRevealed = false
        onOpenChanged(false)
        trackView = null
        positionLabel = null
        modeLabel = null
        runCatching { windowManager.removeView(view) }
    }

    private fun open() {
        // Position estimée lue avant l'ouverture, fenêtre de l'app
        // encore active (même patron que copier le texte).
        val estimate = estimatePosition()
        positionKnown = estimate != null
        fraction = (estimate ?: 0.5f).coerceIn(0f, 1f)
        lastInjectedFraction = fraction
        cursorRevealed = false

        val density = service.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()
        val metrics = service.resources.displayMetrics
        val screenWidth = metrics.widthPixels
        val screenHeight = metrics.heightPixels
        val width = dp(84)
        val height = (screenHeight * 0.55f).toInt().coerceAtLeast(dp(240))

        val title = TextView(service).apply {
            text = service.getString(R.string.scroll_panel_title)
            setTextColor(Color.WHITE)
            textSize = 13f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        val position = TextView(service).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            gravity = Gravity.CENTER
        }
        val mode = TextView(service).apply {
            setTextColor(Color.argb(200, 255, 255, 255))
            textSize = 10f
            gravity = Gravity.CENTER
            text = service.getString(R.string.scroll_panel_mode_edge)
        }
        val track = TrackView(service) { newFraction, released, fingerX, fingerY ->
            onDrag(newFraction, released, fingerX, fingerY)
        }.apply {
            contentDescription =
                service.getString(R.string.scroll_panel_track_desc)
        }
        val closeButton = TextView(service).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            // Cible tactile franche (issue #25) : 48 dp minimum.
            minHeight = dp(48)
            contentDescription =
                service.getString(R.string.scroll_panel_close)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            setOnClickListener { close() }
        }
        val root = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(24).toFloat()
                setColor(Color.argb(238, 18, 18, 22))
            }
            setPadding(dp(8), dp(10), dp(8), dp(6))
            addView(title)
            addView(position)
            addView(mode)
            addView(
                track,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
                )
            )
            addView(closeButton)
        }
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Poignée déportée : marge franche depuis le bord droit,
            // hors des zones de gestes qui volaient la vraie barre.
            x = (screenWidth - width - dp(56)).coerceAtLeast(0)
            y = (screenHeight * 0.22f).toInt()
        }
        root.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                // Le geste injecté au bord est « extérieur » pour
                // ce panneau déporté : ne jamais fermer sur notre
                // propre injection (bug Miai 2026-12-27). Un vrai
                // tap extérieur hors interaction ferme toujours.
                if (ScrollPanelOutsideTouchPolicy.shouldClose(
                        dragging = dragging,
                        injectInFlight = injectInFlight,
                        hasPending = pendingFraction != null,
                        msSinceInjectActivity =
                            System.currentTimeMillis() -
                                maxOf(lastInjectMs, lastInjectFinishedMs)
                    )
                ) {
                    close()
                } else {
                    resetAutoClose()
                }
                true
            } else {
                false
            }
        }
        runCatching { windowManager.addView(root, params) }
            .onSuccess {
                panelView = root
                trackView = track
                positionLabel = position
                modeLabel = mode
                track.fraction = fraction
                updatePositionLabel()
                resetAutoClose()
                // Les zones de bord sont retirées tant que le
                // panneau est ouvert : notre geste injecté au bord
                // ne doit jamais déclencher un geste de bord.
                onOpenChanged(true)
            }
            .onFailure {
                toast(service.getString(R.string.scroll_panel_blocked))
            }
    }

    private fun resetAutoClose() {
        handler.removeCallbacks(autoClose)
        handler.postDelayed(autoClose, AUTO_CLOSE_MS)
    }

    private fun updatePositionLabel() {
        positionLabel?.text = if (positionKnown) {
            service.getString(
                R.string.scroll_panel_position_approx,
                (fraction * 100f).roundToInt()
            )
        } else {
            service.getString(R.string.scroll_panel_position_unknown)
        }
    }

    /**
     * Dessin seul, hors panneau : fenêtre plein écran non tactile,
     * créée au premier toucher du panneau et retirée dès la fin du
     * flux. Aucun minuteur de dessin, invalidation bornée au rail.
     */
    private fun showHaloRail(targetFraction: Float, fingerX: Float, fingerY: Float) {
        handler.removeCallbacks(haloRailTimeout)
        handler.postDelayed(haloRailTimeout, HALO_RAIL_MAX_MS)
        val existing = haloRailView
        if (existing != null) {
            existing.update(targetFraction, fingerX, fingerY, positionKnown)
            return
        }
        val view = HaloRailView(service).apply {
            update(targetFraction, fingerX, fingerY, positionKnown)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (runCatching { windowManager.addView(view, params) }.isSuccess) {
            haloRailView = view
        } else {
            handler.removeCallbacks(haloRailTimeout)
        }
    }

    private fun hideHaloRail() {
        handler.removeCallbacks(haloRailTimeout)
        val view = haloRailView ?: return
        haloRailView = null
        runCatching { windowManager.removeView(view) }
    }

    private fun onDrag(
        newFraction: Float,
        released: Boolean,
        fingerX: Float,
        fingerY: Float
    ) {
        dragging = !released
        fraction = newFraction.coerceIn(0f, 1f)
        trackView?.fraction = fraction
        if (released) {
            hideHaloRail()
        } else if (ScrollPanelHaloRailGeometry.shouldShow(
                enabled = settings.scrollPanelHaloRailEnabled,
                panelOpen = isOpen,
                dragging = dragging
            )
        ) {
            showHaloRail(fraction, fingerX, fingerY)
        }
        if (positionKnown) updatePositionLabel()
        resetAutoClose()
        val now = System.currentTimeMillis()
        if (!released && now - lastInjectMs < INJECT_THROTTLE_MS) {
            // Cible gardée et minuteur de reprise : sans lui, un
            // glissement lent dont les MOVE arrivent en rafale
            // pouvait garder sa cible indéfiniment si aucun geste
            // injecté ne se terminait pour la relancer.
            pendingFraction = fraction
            handler.removeCallbacks(pendingFlush)
            handler.postDelayed(pendingFlush, INJECT_THROTTLE_MS)
            return
        }
        requestInject(fraction)
    }

    /** Injecte vers [target], ou garde la cible si un geste court. */
    private fun requestInject(target: Float) {
        if (injectInFlight) {
            pendingFraction = target
            return
        }
        val delta = target - lastInjectedFraction
        if (abs(delta) < MIN_DELTA) {
            pendingFraction = null
            return
        }
        pendingFraction = null
        handler.removeCallbacks(pendingFlush)
        lastInjectMs = System.currentTimeMillis()
        val from = lastInjectedFraction
        // Ne pas prétendre la cible atteinte avant la fin du
        // geste : en glissement, chaque segment suivant partait
        // d'une position supposée ; si le premier segment ne
        // déplaçait rien, tous les suivants rataient le curseur.
        // lastInjectedFraction n'avance qu'au succès mesuré ou
        // au repli absolu réussi.
        injectInFlight = true
        if (!cursorRevealed) {
            cursorRevealed = true
            revealCursorThenDrag(from, target, delta)
        } else {
            injectEdgeDrag(from, target, delta)
        }
    }

    /**
     * Fin d'un geste injecté (terminé, annulé ou refusé) : libère
     * la voie et injecte la dernière cible gardée si elle diffère
     * encore de la position atteinte.
     */
    private fun onInjectFinished(generation: Int) {
        if (generation != injectGeneration) return
        injectInFlight = false
        lastInjectFinishedMs = System.currentTimeMillis()
        val pending = pendingFraction ?: return
        pendingFraction = null
        if (isOpen) requestInject(pending)
    }

    /**
     * Glissement intuitif demandé par Miai : d'abord un petit
     * défilement dans le contenu pour faire apparaître le curseur
     * de l'application, puis seulement le déplacement
     * proportionnel du curseur au bord. Un seul geste à la fois ;
     * les zones de bord sont retirées pendant toute l'ouverture.
     */
    private fun revealCursorThenDrag(from: Float, to: Float, delta: Float) {
        val metrics = service.resources.displayMetrics
        val density = metrics.density
        // Centre-droit du contenu, loin du panneau et des bords.
        val x = metrics.widthPixels * 0.42f
        val centerY = metrics.heightPixels * 0.52f
        val travel = 56f * density
        val direction = if (delta >= 0f) -1f else 1f
        val path = Path().apply {
            moveTo(x, centerY)
            lineTo(x, centerY + direction * travel)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 160L))
            .build()
        val generation = injectGeneration
        val dispatched = runCatching {
            service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (generation != injectGeneration || !isOpen) return
                        // Laisser le curseur apparaître, puis le
                        // déplacer proportionnellement.
                        handler.postDelayed({
                            if (generation == injectGeneration && isOpen) {
                                injectEdgeDrag(from, to, delta)
                            }
                        }, 90L)
                    }
                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (generation != injectGeneration || !isOpen) return
                        injectEdgeDrag(from, to, delta)
                    }
                },
                handler
            )
        }.getOrDefault(false)
        if (!dispatched) injectEdgeDrag(from, to, delta)
    }

    /**
     * Essai n°1 : glissement injecté sur le bord droit, là où vit la
     * vraie barre de défilement de l'application (éditeur test.txt de
     * la capture BUG-075). Départ à la hauteur estimée du curseur,
     * arrivée à la hauteur visée par la poignée déportée.
     */
    private fun injectEdgeDrag(from: Float, to: Float, delta: Float) {
        val metrics = service.resources.displayMetrics
        val density = metrics.density
        val x = metrics.widthPixels - 6f * density
        fun yFor(f: Float): Float =
            metrics.heightPixels * (0.08f + 0.84f * f.coerceIn(0f, 1f))
        val before = estimatePosition()
        val path = Path().apply {
            moveTo(x, yFor(from))
            lineTo(x, yFor(to))
        }
        val duration = (90f + abs(delta) * 400f).toLong().coerceIn(90L, 300L)
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, duration))
            .build()
        val generation = injectGeneration
        val dispatched = runCatching {
            service.dispatchGesture(
                gesture,
                object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (generation != injectGeneration || !isOpen) return
                        val after = estimatePosition()
                        // Issue #25 : avant, une position non mesurable
                        // (avant ou après null, le cas fréquent) était
                        // prise pour un succès et le repli ne partait
                        // jamais : la poignée ne défilait rien. Non
                        // vérifiable = repli proportionnel, dont les
                        // actions absolues (position/progression) sont
                        // sans danger même si le bord avait marché.
                        val moved = before != null && after != null &&
                            abs(after - before) >= 0.005f
                        if (!moved) {
                            val fallbackDone = fallbackProportional(
                                to, delta, absoluteOnly = !dragging
                            )
                            if (fallbackDone) {
                                lastInjectedFraction = to
                            }
                        } else {
                            positionKnown = true
                            if (!dragging && pendingFraction == null) {
                                fraction = after
                                lastInjectedFraction = after
                                trackView?.fraction = after
                            }
                            updatePositionLabel()
                            modeLabel?.text = service.getString(
                                R.string.scroll_panel_mode_edge
                            )
                        }
                        onInjectFinished(generation)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (generation != injectGeneration || !isOpen) return
                        if (fallbackProportional(
                                to, delta, absoluteOnly = !dragging
                            )
                        ) {
                            lastInjectedFraction = to
                        }
                        onInjectFinished(generation)
                    }
                },
                handler
            )
        }.getOrDefault(false)
        if (!dispatched) {
            if (fallbackProportional(to, delta, absoluteOnly = !dragging)) {
                lastInjectedFraction = to
            }
            onInjectFinished(generation)
        }
    }

    /**
     * Repli proportionnel par nœuds : position de collection, sinon
     * progression, sinon pas de défilement bornés. Dit dans le
     * panneau (« Repli proportionnel »), jamais silencieux.
     */
    private fun fallbackProportional(
        to: Float,
        delta: Float,
        absoluteOnly: Boolean = false
    ): Boolean {
        modeLabel?.text =
            service.getString(R.string.scroll_panel_mode_fallback)
        val target = resolveScrollableTarget() ?: return false
        val done = runCatching {
            val collection = target.collectionInfo
            val range = target.rangeInfo
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    collection != null && collection.rowCount > 0 &&
                    target.actionList.any {
                        it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_TO_POSITION.id
                    } -> {
                    val row = (to * (collection.rowCount - 1))
                        .roundToInt().coerceIn(0, collection.rowCount - 1)
                    target.performAction(
                        AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_TO_POSITION.id,
                        Bundle().apply {
                            putInt(
                                "android.view.accessibility.action.ARGUMENT_ROW_INT", row
                            )
                        }
                    )
                }
                range != null && range.max > range.min &&
                    target.actionList.any {
                        it.id == AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id
                    } -> {
                    target.performAction(
                        AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
                        Bundle().apply {
                            putFloat(
                                "android.view.accessibility.action.ARGUMENT_PROGRESS_VALUE",
                                range.min + to * (range.max - range.min)
                            )
                        }
                    )
                }
                absoluteOnly -> false
                else -> {
                    val steps = (delta * 12f).roundToInt()
                        .coerceIn(-6, 6)
                    val action = if (steps >= 0) {
                        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
                    } else {
                        AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    }
                    var ok = false
                    repeat(abs(steps).coerceAtLeast(1)) {
                        ok = target.performAction(action) || ok
                    }
                    ok
                }
            }
        }.getOrDefault(false)
        if (done) {
            handler.postDelayed({
                if (!isOpen || dragging || pendingFraction != null) return@postDelayed
                estimatePosition()?.let { after ->
                    positionKnown = true
                    fraction = after
                    lastInjectedFraction = after
                    trackView?.fraction = after
                    updatePositionLabel()
                }
            }, 250L)
        }
        return done
    }

    /** Position estimée 0..1, ou null si l'app ne la dit pas. */
    private fun estimatePosition(): Float? {
        val target = resolveScrollableTarget() ?: return null
        return runCatching {
            val range = target.rangeInfo
            if (range != null && range.max > range.min) {
                return@runCatching ((range.current - range.min) /
                    (range.max - range.min)).coerceIn(0f, 1f)
            }
            val collection = target.collectionInfo
            if (collection != null && collection.rowCount > 0) {
                var firstRow: Int? = null
                for (i in 0 until target.childCount) {
                    val child = target.getChild(i) ?: continue
                    val row = child.collectionItemInfo?.rowIndex
                    if (row != null && row >= 0) {
                        firstRow = row
                        break
                    }
                }
                if (firstRow != null) {
                    return@runCatching (firstRow.toFloat() /
                        collection.rowCount).coerceIn(0f, 1f)
                }
            }
            null
        }.getOrNull()
    }

    /**
     * Plus grande zone défilable visible de l'application au premier
     * plan, parcours borné, mots de passe exclus, jamais nos fenêtres.
     */
    private fun resolveScrollableTarget(): AccessibilityNodeInfo? {
        val root = runCatching {
            service.windows.firstOrNull {
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                    it.root?.packageName?.toString() != service.packageName
            }?.root
        }.getOrNull() ?: runCatching { service.rootInActiveWindow }.getOrNull()
            ?: return null
        if (root.packageName?.toString() == service.packageName) return null
        var best: AccessibilityNodeInfo? = null
        var bestArea = 0L
        var visited = 0
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.add(root to 0)
        val bounds = Rect()
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = stack.removeLast()
            visited++
            if (node.isScrollable && node.isVisibleToUser && !node.isPassword) {
                node.getBoundsInScreen(bounds)
                val area = bounds.width().toLong() * bounds.height().toLong()
                if (area > bestArea) {
                    bestArea = area
                    best = node
                }
            }
            if (depth < MAX_DEPTH) {
                for (i in node.childCount - 1 downTo 0) {
                    node.getChild(i)?.let { stack.add(it to depth + 1) }
                }
            }
        }
        return best
    }

    private fun toast(text: String) {
        Toast.makeText(service, text, Toast.LENGTH_SHORT).show()
    }

    /** Piste verticale + curseur estimé, saisissable au doigt. */
    private class TrackView(
        context: Context,
        private val onDrag: (Float, Boolean, Float, Float) -> Unit
    ) : View(context) {
        init {
            // Issue #25 : surface explicitement cliquable, le
            // toucher n'est jamais laissé à l'interprétation.
            isClickable = true
            isFocusable = false
        }

        var fraction: Float = 0.5f
            set(value) {
                field = value.coerceIn(0f, 1f)
                invalidate()
            }

        private val density = resources.displayMetrics.density
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            strokeWidth = 4f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val top = 18f * density
            val bottom = height - 18f * density
            if (bottom <= top) return
            canvas.drawLine(cx, top, cx, bottom, trackPaint)
            val cy = top + fraction * (bottom - top)
            canvas.drawCircle(cx, cy, 14f * density, thumbPaint)
        }

        // Prise de la poignée (précision Miai 2026-12-27 : « il
        // faut pouvoir glisser le curseur de défilement ») : un
        // appui près du curseur le saisit sans saut (décalage
        // doigt/curseur conservé), le glissement suit le doigt en
        // continu ; un appui loin sur la piste saute à la position
        // puis glisse de même. Relâchement et annulation envoient
        // la position finale une seule fois.
        private var grabOffsetY: Float = 0f
        private var activePointerId: Int = MotionEvent.INVALID_POINTER_ID

        private companion object {
            const val GRAB_RADIUS_DP = 36f
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    activePointerId = event.getPointerId(0)
                    val thumbY = yFor(fraction)
                    grabOffsetY = if (
                        kotlin.math.abs(event.y - thumbY) <=
                            GRAB_RADIUS_DP * density
                    ) {
                        event.y - thumbY
                    } else {
                        0f
                    }
                    onDrag(
                        fractionFor(event.y - grabOffsetY),
                        false,
                        event.rawX,
                        event.rawY
                    )
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val index = event.findPointerIndex(activePointerId)
                    if (index < 0) return true
                    parent?.requestDisallowInterceptTouchEvent(true)
                    onDrag(
                        fractionFor(event.getY(index) - grabOffsetY),
                        false,
                        event.rawX + event.getX(index) - event.x,
                        event.rawY + event.getY(index) - event.y
                    )
                    return true
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    val index = event.findPointerIndex(activePointerId)
                    if (index >= 0) {
                        if (event.actionMasked == MotionEvent.ACTION_UP) {
                            performClick()
                        }
                        onDrag(
                            fractionFor(event.getY(index) - grabOffsetY),
                            true,
                            event.rawX + event.getX(index) - event.x,
                            event.rawY + event.getY(index) - event.y
                        )
                    }
                    activePointerId = MotionEvent.INVALID_POINTER_ID
                    grabOffsetY = 0f
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN,
                MotionEvent.ACTION_POINTER_UP -> {
                    // Second doigt ignoré : le flux reste au pointeur
                    // ayant reçu ACTION_DOWN, sans saut de position.
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        private fun yFor(f: Float): Float {
            val top = 18f * density
            val bottom = height - 18f * density
            if (bottom <= top) return top
            return top + f.coerceIn(0f, 1f) * (bottom - top)
        }

        private fun fractionFor(y: Float): Float {
            val top = 18f * density
            val bottom = height - 18f * density
            if (bottom <= top) return fraction
            return ((y - top) / (bottom - top)).coerceIn(0f, 1f)
        }
    }

    /**
     * Rail dessiné au bord droit, hors du panneau tactile. Cette vue
     * vit dans une fenêtre FLAG_NOT_TOUCHABLE : elle ne peut ni
     * recevoir le flux commencé dans le panneau, ni le transmettre
     * aux zones de bord voisines.
     */
    private class HaloRailView(context: Context) : View(context) {
        private val density = resources.displayMetrics.density
        private var fraction: Float = 0.5f
        private var fingerX: Float = 0f
        private var fingerY: Float = 0f
        private var positionKnown: Boolean = false
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 255, 255, 255)
            strokeWidth = 4f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(64, 224, 255)
            strokeWidth = 4f * density
            strokeCap = Paint.Cap.ROUND
        }
        private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        private val thumbRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(64, 224, 255)
            style = Paint.Style.STROKE
            strokeWidth = 3f * density
        }
        private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 18, 18, 22)
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f * density
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        fun update(
            newFraction: Float,
            newFingerX: Float,
            newFingerY: Float,
            known: Boolean
        ) {
            val oldY = ScrollPanelHaloRailGeometry.thumbY(
                fraction, height.toFloat()
            )
            fraction = newFraction.coerceIn(0f, 1f)
            fingerX = newFingerX
            fingerY = newFingerY
            positionKnown = known
            if (width <= 0 || height <= 0) {
                invalidate()
                return
            }
            val newY = ScrollPanelHaloRailGeometry.thumbY(
                fraction, height.toFloat()
            )
            val pad = (56f * density).toInt()
            invalidate(
                Rect(
                    (minOf(width - 112f * density, fingerX - pad)).toInt()
                        .coerceAtLeast(0),
                    (minOf(oldY, newY, fingerY) - pad).toInt()
                        .coerceAtLeast(0),
                    width,
                    (maxOf(oldY, newY, fingerY) + pad).toInt()
                )
            )
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (width <= 0 || height <= 0) return
            val railX = width - 18f * density
            val top = ScrollPanelHaloRailGeometry.railTop(height.toFloat())
            val bottom = ScrollPanelHaloRailGeometry.railBottom(height.toFloat())
            val thumbY = ScrollPanelHaloRailGeometry.thumbY(
                fraction, height.toFloat()
            )
            canvas.drawLine(railX, top, railX, bottom, trackPaint)
            canvas.drawLine(railX, top, railX, thumbY, progressPaint)
            canvas.drawCircle(railX, thumbY, 13f * density, thumbPaint)
            canvas.drawCircle(railX, thumbY, 13f * density, thumbRingPaint)

            canvas.drawCircle(fingerX, fingerY, 24f * density, thumbRingPaint)
            canvas.drawCircle(fingerX, fingerY, 5f * density, thumbPaint)

            val bubbleCenterY = ScrollPanelHaloRailGeometry.bubbleCenterY(
                fingerY, height.toFloat(), density
            )
            val bubbleWidth = 72f * density
            val bubbleHeight = 40f * density
            val bubbleRight = railX - 24f * density
            val bubble = RectF(
                bubbleRight - bubbleWidth,
                bubbleCenterY - bubbleHeight / 2f,
                bubbleRight,
                bubbleCenterY + bubbleHeight / 2f
            )
            canvas.drawRoundRect(
                bubble, 20f * density, 20f * density, bubblePaint
            )
            val label = if (positionKnown) {
                "≈ ${(fraction * 100f).roundToInt()} %"
            } else {
                "?"
            }
            val textY = bubbleCenterY -
                (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(label, bubble.centerX(), textY, textPaint)
        }
    }

    companion object {
        private const val AUTO_CLOSE_MS = 30_000L
        private const val HALO_RAIL_MAX_MS = 15_000L
        private const val INJECT_THROTTLE_MS = 110L
        private const val MIN_DELTA = 0.003f
        private const val MAX_NODES = 800
        private const val MAX_DEPTH = 40
    }
}

/**
 * Décision pure tap extérieur du panneau de défilement, testable :
 * fermer seulement hors glissement, sans geste injecté en cours
 * ni cible en attente, et hors de la grâce qui suit une injection
 * (notre propre geste au bord arrive en ACTION_OUTSIDE).
 */
internal object ScrollPanelOutsideTouchPolicy {
    const val INJECT_GRACE_MS = 800L

    fun shouldClose(
        dragging: Boolean,
        injectInFlight: Boolean,
        hasPending: Boolean,
        msSinceInjectActivity: Long
    ): Boolean =
        !dragging && !injectInFlight && !hasPending &&
            msSinceInjectActivity >= INJECT_GRACE_MS
}

/**
 * Géométrie pure du rail dessiné hors panneau. Le rail suit les
 * mêmes bornes verticales que le glissement injecté au bord
 * (8 % à 92 % de la hauteur), la bulle suit le doigt sans sortir
 * de l'écran. Aucune fenêtre tactile n'est créée ici.
 */
internal object ScrollPanelHaloRailGeometry {
    fun shouldShow(enabled: Boolean, panelOpen: Boolean, dragging: Boolean): Boolean =
        enabled && panelOpen && dragging

    fun railTop(screenHeight: Float): Float = screenHeight * 0.08f

    fun railBottom(screenHeight: Float): Float = screenHeight * 0.92f

    fun thumbY(fraction: Float, screenHeight: Float): Float =
        railTop(screenHeight) +
            fraction.coerceIn(0f, 1f) *
            (railBottom(screenHeight) - railTop(screenHeight))

    fun bubbleCenterY(fingerY: Float, screenHeight: Float, density: Float): Float {
        val halfBubble = 24f * density
        return fingerY.coerceIn(
            halfBubble,
            maxOf(halfBubble, screenHeight - halfBubble)
        )
    }
}
