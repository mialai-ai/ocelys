/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Zones de gestes de bord réintégrées depuis Orbit Touch 0.9.0
 * (1.0.0-refonte.4), hébergées par le service d'accessibilité du clone :
 * un seul service. Acquis conservés : taille physique complète
 * (maximumWindowMetrics), exclusion des gestes système, cache d'état
 * anti-recréation des fenêtres, aucun polling.
 */

package com.agupta07505.smartisland.service

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.FrameLayout
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.EdgeGestureSettings
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.model.GestureZone
import com.agupta07505.smartisland.model.DoubleTapAnimation
import com.agupta07505.smartisland.model.EdgeGestureDecision
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.BatteryDiagnostics
import com.agupta07505.smartisland.util.BatterySurface
import com.agupta07505.smartisland.util.SystemAnimScale
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class EdgeGestureOverlayController(
    private val context: Context,
    private val onGesture: (GestureZone, GestureTrigger) -> Unit,
    /** Action deux doigts reconnue sur une zone (idée 34). */
    private val onTwoFingerAction:
        (com.agupta07505.smartisland.model.GestureActionChoice) -> Unit = {}
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val views = mutableListOf<View>()

    var activeZoneCount: Int = 0
        private set

    private var lastState: List<Any?>? = null

    fun update(
        settings: EdgeGestureSettings,
        accentColor: Int,
        visible: Boolean,
        compoundKeys: Set<String> = emptySet(),
        // Actions deux doigts armées par clé de surface (idée 34) ;
        // vide = second doigt ignoré comme avant.
        twoFingerActions: Map<String, Map<
            com.agupta07505.smartisland.model.TwoFingerGesture,
            com.agupta07505.smartisland.model.GestureActionChoice>> = emptyMap()
    ) {
        val metrics = context.resources.displayMetrics
        // 1.8.0 : clé structurée (égalité de data classes) au lieu du
        // toString complet des réglages construit à chaque refresh.
        val state = listOf<Any?>(
            settings, accentColor, visible,
            metrics.widthPixels, metrics.heightPixels,
            compoundKeys, twoFingerActions
        )
        if (state == lastState) return
        lastState = state
        // Retrait interne seulement : le cache d'état vient d'être posé
        // et doit survivre, sinon chaque refresh reconstruirait les
        // zones (saccades, tactile interrompu, batterie).
        removeViews()
        activeZoneCount = 0
        if (!settings.enabled || !visible) return

        // Taille physique complète : displayMetrics exclut la barre de
        // navigation, ce qui laissait les zones du bas trop hautes.
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        val screenWidth = bounds?.width() ?: metrics.widthPixels
        val screenHeight = bounds?.height() ?: metrics.heightPixels
        val density = metrics.density
        val thicknessPx = (settings.thicknessDp * density).toInt().coerceAtLeast(8)

        settings.zones.filter { it.enabled }.forEach { zone ->
            // Gestes composés (idée 33) : une zone sans action directe
            // existe quand même si une étape d'enchaînement l'utilise.
            val compoundTriggers = compoundKeys.mapNotNull { key ->
                val zoneKey = com.agupta07505.smartisland.model
                    .CompoundStepKey.edgeZone(key)
                if (zoneKey == (zone.edge to zone.segment)) {
                    com.agupta07505.smartisland.model
                        .CompoundStepKey.triggerOf(key)
                } else {
                    null
                }
            }.toSet()
            val zoneTwoFingerActions = twoFingerActions[
                com.agupta07505.smartisland.model.TwoFingerSurfaceKey.edge(zone)
            ].orEmpty()
            if (!zone.hasAnyAction() && !settings.showZones &&
                compoundTriggers.isEmpty() && zoneTwoFingerActions.isEmpty()
            ) {
                return@forEach
            }
            val params = layoutParams(
                zone = zone,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                thicknessPx = thicknessPx,
                segmentLengthPercent = settings.segmentLengthPercent,
                insetPx = (settings.edgeInsetDp * density).toInt(),
                offsetXPx = (settings.offsetXDp * density).toInt(),
                offsetYPx = (settings.offsetYDp * density).toInt(),
                topCornerExclusionPx =
                    (settings.topCornerExclusionDp * density).toInt()
            ) ?: return@forEach
            val view = GestureZoneView(
                context, zone, settings, accentColor, onGesture, compoundTriggers,
                zoneTwoFingerActions, onTwoFingerAction
            )
            runCatching { windowManager.addView(view, params) }
                .onSuccess {
                    views.add(view)
                    activeZoneCount = views.size
                    BatteryDiagnostics.registerWindow(view, BatterySurface.GestureZones, params)
                }
        }
    }

    /** Force la recréation au prochain update (rotation, reprise). */
    fun invalidate() {
        lastState = null
    }

    /**
     * BUG-024 (gestes morts après urgence) : le retrait externe
     * (urgence Haut-Bas-Haut-Bas, écran éteint, arrêt du service,
     * capture épingles) doit aussi oublier le cache d'état. Sans
     * cela, le refresh suivant retrouvait exactement le même état
     * (mêmes réglages, même visibilité), concluait « rien à faire »
     * et ne recréait jamais les zones : réactiver les overlays ne
     * réactivait pas les gestes, et l'écran éteint/allumé les
     * tuait de la même façon. Éléments et épingles réinitialisaient
     * déjà leur cache ici ; les gestes étaient l'exception.
     */
    fun removeAll() {
        lastState = null
        // Retours visuels coupés aussi : rien ne reste écran éteint.
        GestureFollowFeedback.dismiss(context)
        EdgeGestureFeedback.dismissNow(context)
        removeViews()
    }

    private fun removeViews() {
        views.forEach { view ->
            BatteryDiagnostics.unregisterWindow(view)
            runCatching { windowManager.removeView(view) }
        }
        views.clear()
        activeZoneCount = 0
    }

    private fun layoutParams(
        zone: GestureZone,
        screenWidth: Int,
        screenHeight: Int,
        thicknessPx: Int,
        segmentLengthPercent: Float,
        insetPx: Int,
        offsetXPx: Int,
        offsetYPx: Int,
        topCornerExclusionPx: Int = 0
    ): WindowManager.LayoutParams? {
        val vertical = zone.edge == GestureEdge.LEFT || zone.edge == GestureEdge.RIGHT
        val edgeLength = if (vertical) screenHeight else screenWidth
        val third = edgeLength / 3f
        val segmentLength = (third * segmentLengthPercent / 100f).toInt()
            .coerceAtLeast(thicknessPx)
        val segmentStart = (third * zone.segment + (third - segmentLength) / 2f).toInt()

        var width = if (vertical) thicknessPx else segmentLength
        var height = if (vertical) segmentLength else thicknessPx
        var x = when (zone.edge) {
            GestureEdge.LEFT -> insetPx
            GestureEdge.RIGHT -> screenWidth - thicknessPx - insetPx
            else -> segmentStart
        } + offsetXPx
        var y = when (zone.edge) {
            GestureEdge.TOP -> insetPx
            GestureEdge.BOTTOM -> screenHeight - thicknessPx - insetPx
            else -> segmentStart
        } + offsetYPx

        // BUG-075 : coin haut exclu, en coordonnées écran absolues
        // (garantie même avec offsets négatifs). Les deux coins
        // hauts : zones latérales hautes rognées par le haut, zones
        // du haut rognées côté coin. Bas et milieu intacts. Une zone
        // entièrement dans le coin disparaît (null), jamais
        // ressuscitée par un minimum de taille.
        if (topCornerExclusionPx > 0) {
            when {
                vertical && zone.segment == 0 -> {
                    val newY = max(y, topCornerExclusionPx)
                    height -= newY - y
                    y = newY
                }
                zone.edge == GestureEdge.TOP && zone.segment == 0 -> {
                    val newX = max(x, topCornerExclusionPx)
                    width -= newX - x
                    x = newX
                }
                zone.edge == GestureEdge.TOP && zone.segment == 2 -> {
                    width = min(width, screenWidth - topCornerExclusionPx - x)
                }
            }
            if (width <= 0 || height <= 0) return null
        }

        return WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            this.x = x
            this.y = y
        }
    }
}

/**
 * Vue tactile d'une zone. Priorités (acquis 0.9.0) : une direction précise
 * non dirigée vers l'intérieur gagne dès la distance normale ; vers
 * l'intérieur, si un glisser long (distance) est assigné, le glisser
 * normal attend le relâchement ; le glissé long (temps) attend le
 * maintien ou le relâchement.
 */
private class GestureZoneView(
    context: Context,
    private val zone: GestureZone,
    private val settings: EdgeGestureSettings,
    private val accentColor: Int,
    private val onGesture: (GestureZone, GestureTrigger) -> Unit,
    /** Déclencheurs utilisés comme étapes d'un geste composé (idée 33),
     *  reconnus même sans action directe. */
    private val compoundTriggers: Set<GestureTrigger> = emptySet(),
    /** Actions deux doigts armées sur cette zone (idée 34). */
    private val twoFingerActions: Map<
        com.agupta07505.smartisland.model.TwoFingerGesture,
        com.agupta07505.smartisland.model.GestureActionChoice> = emptyMap(),
    private val onTwoFingerAction:
        (com.agupta07505.smartisland.model.GestureActionChoice) -> Unit = {}
) : View(context) {

    /** Vrai si ce déclencheur doit être reconnu : action directe ou étape composée. */
    private fun has(trigger: GestureTrigger): Boolean =
        EdgeGestureDecision.has(zone, compoundTriggers, trigger)

    private fun hasAnyHold(): Boolean =
        EdgeGestureDecision.hasAnyHold(zone, compoundTriggers)

    private fun holdTriggerFor(dx: Float, dy: Float): GestureTrigger =
        EdgeGestureDecision.holdTrigger(zone, compoundTriggers, dx, dy)

    private val density = resources.displayMetrics.density
    private val thresholdPx = settings.thresholdDp * density
    private val longThresholdPx =
        max(settings.longSwipeThresholdDp, settings.thresholdDp + 20f) * density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
    private val handler = Handler(Looper.getMainLooper())

    private var downX = 0f
    private var downY = 0f
    private var downRawX = 0f
    private var downRawY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f
    private var downTime = 0L
    private var triggered = false
    private var progress = 0f
    private var progressLong = false
    private var holdAnchorX = 0f
    private var holdAnchorY = 0f
    private var holdStartTime = 0L
    private var holdArmed = false
    /** Plus grande excursion du geste en cours (annulation sur zone). */
    private var maxDistancePx = 0f
    // DEMANDE-022 (aperçu et exploration, désactivé par défaut) :
    // contenu résolu de la bulle, re-résolu seulement quand l'action
    // affichée change ; armement et progression sont appliqués à
    // l'affichage sans re-résolution.
    private var previewContent: GesturePreviewBubble? = null
    private var previewKey: String? = null
    private var previewCandidateShown: GestureTrigger? = null
    private var previewChoiceShown:
        com.agupta07505.smartisland.model.GestureActionChoice? = null
    private var previewCompoundShown = false
    private var previewArmed = false
    private var previewProgress: Float? = null
    private var previewTools: ToolsSettings? = null
    /** Maintien arrivé à échéance en mode aperçu : armé, part au
     *  relâchement, annulable en revenant sur la zone. Bouger
     *  franchement après l'armement le désarme pour ce geste et
     *  réévalue le glissé affiché (la bulle dit toujours ce que le
     *  relâchement déclenchera). */
    private var holdReadyTrigger: GestureTrigger? = null
    private var holdConsumed = false
    /** Le compte à rebours du maintien est affiché dans la bulle. */
    private var holdCountingShown = false
    private var longPressPreviewActive = false
    /**
     * Batterie : style du retour de suivi résolu une fois par geste
     * (à l'appui), au lieu d'être relu et résolu à chaque
     * ACTION_MOVE et à chaque pas du maintien. Un changement de
     * style en plein geste vaut au geste suivant ; [fire] relit
     * toujours au déclenchement, comme avant.
     */
    private var followStyle: GestureAnimation? = null
    private var pendingTapAtMs = 0L
    private val pendingTapRunnable = Runnable {
        pendingTapAtMs = 0L
        if (has(GestureTrigger.TAP)) fire(GestureTrigger.TAP)
    }

    // Deux doigts (idée 34) : engagé seulement si rien n'a encore
    // déclenché et que le premier doigt n'a pas déjà glissé ; à
    // l'engagement, minuteurs un doigt coupés, retour de suivi fermé.
    private val twoFinger = TwoFingerTracker(
        density = resources.displayMetrics.density,
        actions = { twoFingerActions },
        onEngage = {
            handler.removeCallbacks(longPressRunnable)
            handler.removeCallbacks(longPressPreviewRunnable)
            handler.removeCallbacks(pendingTapRunnable)
            pendingTapAtMs = 0L
            longPressPreviewActive = false
            holdReadyTrigger = null
            holdCountingShown = false
            previewContent = null
            previewKey = null
            previewCandidateShown = null
            previewChoiceShown = null
            previewCompoundShown = false
            disarmHold()
            progress = 0f
            progressLong = false
            GestureFollowFeedback.dismiss(context)
            invalidate()
        },
        onRecognized = { _, choice -> fireTwoFinger(choice) }
    )

    private fun fireTwoFinger(
        choice: com.agupta07505.smartisland.model.GestureActionChoice
    ) {
        if (settings.vibration &&
            !com.agupta07505.smartisland.util.HapticPatterns.enabled(context)
        ) {
            com.agupta07505.smartisland.util.VibrationGate.perform(
                this, HapticFeedbackConstants.LONG_PRESS
            )
        }
        val loaded = EdgeGestureStore.load(context)
        val feedback = ToolsStore.load(context).visualFeedback
        EdgeGestureFeedback.showEdge(
            context, zone.edge, downRawX, downRawY, accentColor,
            feedback.resolve(
                FeedbackFamily.TwoFinger,
                legacy = loaded.animationFor(zone),
                specific = feedback.twoFingerSurfaceOverride(
                    com.agupta07505.smartisland.model.TwoFingerSurfaceKey
                        .edge(zone)
                )
            ),
            DoubleTapAnimation.Same
        )
        onTwoFingerAction(choice)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        // Empêche la navigation gestuelle du système de voler le glisser
        // qui commence sur la zone.
        systemGestureExclusionRects = listOf(Rect(0, 0, w, h))
    }

    override fun onDetachedFromWindow() {
        GestureFollowFeedback.dismiss(context)
        handler.removeCallbacks(longPressRunnable)
        handler.removeCallbacks(longPressPreviewRunnable)
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(pendingTapRunnable)
        super.onDetachedFromWindow()
    }

    private val holdRunnable = object : Runnable {
        override fun run() {
            if (triggered || !holdArmed) return
            val elapsed = System.currentTimeMillis() - holdStartTime
            val duration = settings.swipeHoldMs.toLong().coerceIn(80L, 2000L)
            progress = (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            progressLong = true
            if (settings.previewEnabled) {
                // DEMANDE-022 : progression dans la bulle pendant le
                // compte à rebours ; à l'échéance, le maintien est
                // armé et part au relâchement, annulable en revenant
                // sur la zone. Aucun minuteur nouveau : celui-ci.
                holdCountingShown = true
                if (elapsed >= duration) {
                    holdReadyTrigger =
                        holdTriggerFor(lastX - downX, lastY - downY)
                    holdArmed = false
                    holdCountingShown = false
                    handler.removeCallbacks(longPressRunnable)
                    handler.removeCallbacks(longPressPreviewRunnable)
                    longPressPreviewActive = false
                }
                updatePreview(lastX - downX, lastY - downY)
                showFollowFeedback()
                if (holdArmed) {
                    handler.postDelayed(
                        this, (duration / 8L).coerceIn(10L, 50L)
                    )
                }
                return
            }
            showFollowFeedback()
            if (elapsed >= duration) {
                triggered = true
                holdArmed = false
                handler.removeCallbacks(longPressRunnable)
                fire(holdTriggerFor(lastX - downX, lastY - downY))
            } else {
                // Retour visuel adapté aux durées courtes (BUG-019) :
                // environ huit pas de progression, 10 à 50 ms.
                handler.postDelayed(
                    this, (duration / 8L).coerceIn(10L, 50L)
                )
            }
        }
    }

    private fun armHold(x: Float, y: Float) {
        holdAnchorX = x
        holdAnchorY = y
        holdStartTime = System.currentTimeMillis()
        if (!holdArmed) {
            holdArmed = true
            handler.removeCallbacks(holdRunnable)
            val duration = settings.swipeHoldMs.toLong().coerceIn(80L, 2000L)
            handler.postDelayed(
                holdRunnable, (duration / 8L).coerceIn(10L, 50L)
            )
        }
    }

    private fun disarmHold() {
        holdArmed = false
        holdCountingShown = false
        handler.removeCallbacks(holdRunnable)
    }

    /**
     * DEMANDE-022 : aperçu de l'appui long avant l'échéance. Posté à
     * l'appui seulement si l'aperçu est actif et qu'une action
     * d'appui long existe ; premiers pas après un court délai
     * d'immobilité (pas de flash sur un tap), puis progression bornée
     * à la durée de l'appui long, pendant le geste seulement.
     * Relâcher ou glisser avant l'échéance annule, comme avant ; le
     * déclenchement à l'échéance est inchangé (il se fait sur la
     * zone, l'annulation par retour sur zone ne s'y applique pas).
     */
    private val longPressPreviewRunnable = object : Runnable {
        override fun run() {
            if (triggered || !settings.previewEnabled ||
                !has(GestureTrigger.LONG_PRESS) ||
                maxDistancePx > TOUCH_SLOP_DP * density
            ) {
                longPressPreviewActive = false
                return
            }
            longPressPreviewActive = true
            updatePreview(lastX - downX, lastY - downY)
            showFollowFeedback()
            val duration = settings.longPressMs.toLong().coerceIn(150L, 1500L)
            val elapsed = SystemClock.uptimeMillis() - downTime
            if (elapsed < duration) {
                handler.postDelayed(this, 50L)
            }
        }
    }

    private fun cancelLongPressPreview() {
        handler.removeCallbacks(longPressPreviewRunnable)
        longPressPreviewActive = false
    }

    /**
     * DEMANDE-022 : candidat affiché par la bulle, calculé par la
     * même décision que le déclenchement réel
     * ([EdgeGestureDecision]). Icône et nom ne sont re-résolus que
     * si l'action affichée change.
     */
    private fun updatePreview(dx: Float, dy: Float) {
        if (!settings.previewEnabled || triggered) {
            previewContent = null
            previewKey = null
            previewCandidateShown = null
            previewChoiceShown = null
            previewCompoundShown = false
            previewArmed = false
            previewProgress = null
            return
        }
        val candidate: GestureTrigger?
        when {
            holdReadyTrigger != null -> {
                candidate = holdReadyTrigger
                previewArmed = true
                previewProgress = null
            }
            longPressPreviewActive -> {
                candidate = GestureTrigger.LONG_PRESS
                previewArmed = false
                val duration =
                    settings.longPressMs.toLong().coerceIn(150L, 1500L)
                val elapsed = System.currentTimeMillis() - downTime
                previewProgress =
                    (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            }
            holdCountingShown && holdArmed -> {
                candidate = holdTriggerFor(dx, dy)
                previewArmed = false
                val duration =
                    settings.swipeHoldMs.toLong().coerceIn(80L, 2000L)
                val elapsed = System.currentTimeMillis() - holdStartTime
                previewProgress =
                    (elapsed.toFloat() / duration).coerceIn(0f, 1f)
            }
            hypot(dx, dy) <= TOUCH_SLOP_DP * density -> {
                previewContent = null
                previewKey = null
                previewArmed = false
                previewProgress = null
                return
            }
            else -> {
                candidate = EdgeGestureDecision.previewCandidate(
                    zone, compoundTriggers, dx, dy,
                    thresholdPx, longThresholdPx
                )
                previewArmed = EdgeGestureDecision.isArmed(
                    zone, compoundTriggers, candidate, dx, dy,
                    thresholdPx, longThresholdPx
                )
                previewProgress = null
            }
        }
        val choice = candidate?.let { zone.choiceFor(it) }
            ?.takeIf { it.action != GestureAction.NONE }
        val compoundOnly = candidate != null && choice == null &&
            candidate in compoundTriggers
        // Batterie : même candidat qu'au déplacement précédent, rien
        // à re-résoudre ni même à comparer en chaîne.
        if (candidate == previewCandidateShown &&
            choice === previewChoiceShown &&
            compoundOnly == previewCompoundShown &&
            previewContent != null
        ) {
            return
        }
        previewCandidateShown = candidate
        previewChoiceShown = choice
        previewCompoundShown = compoundOnly
        val key = listOf(
            candidate?.name, choice?.action?.name, choice?.target,
            choice?.label, compoundOnly, settings.previewDisplay.name
        ).joinToString("|")
        if (key != previewKey) {
            previewKey = key
            val tools = previewTools ?: ToolsStore.load(context)
                .also { previewTools = it }
            previewContent = GesturePreviewResolver.resolve(
                context = context,
                tools = tools,
                choice = choice,
                trigger = candidate,
                compoundOnly = compoundOnly,
                display = settings.previewDisplay
            )
        }
    }

    private val longPressRunnable = Runnable {
        if (!triggered && has(GestureTrigger.LONG_PRESS)) {
            triggered = true
            fire(GestureTrigger.LONG_PRESS)
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radius = min(width, height) / 2f
        if (settings.showZones) {
            paint.alpha = 70
            canvas.drawRoundRect(
                RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, paint
            )
        }
        paint.alpha = 255
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        // Deux doigts d'abord : consommé = la logique un doigt ne
        // voit rien (ni déclenchement, ni tap différé).
        val canEngageTwoFinger = !triggered &&
            hypot(lastX - downX, lastY - downY) < thresholdPx
        if (twoFinger.onTouch(event, canEngageTwoFinger)) {
            if (event.actionMasked == MotionEvent.ACTION_UP ||
                event.actionMasked == MotionEvent.ACTION_CANCEL
            ) {
                GestureFollowFeedback.dismiss(context)
                invalidate()
            }
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                downRawX = event.rawX
                downRawY = event.rawY
                lastRawX = event.rawX
                lastRawY = event.rawY
                lastX = event.x
                lastY = event.y
                downTime = event.eventTime
                triggered = false
                progress = 0f
                progressLong = false
                maxDistancePx = 0f
                holdReadyTrigger = null
                holdConsumed = false
                holdCountingShown = false
                longPressPreviewActive = false
                previewContent = null
                previewKey = null
                previewArmed = false
                previewProgress = null
                val tools = ToolsStore.load(context)
                previewTools = tools
                followStyle = tools.visualFeedback.resolve(
                    FeedbackFamily.Edge,
                    legacy = settings.animation,
                    specific = zone.animationOverride
                )
                disarmHold()
                handler.postDelayed(
                    longPressRunnable,
                    settings.longPressMs.toLong().coerceIn(150L, 1500L)
                )
                if (settings.previewEnabled && has(GestureTrigger.LONG_PRESS)) {
                    val longPressMs =
                        settings.longPressMs.toLong().coerceIn(150L, 1500L)
                    handler.postDelayed(
                        longPressPreviewRunnable,
                        min(180L, max(80L, longPressMs * 2L / 5L))
                    )
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                lastX = event.x
                lastY = event.y
                lastRawX = event.rawX
                lastRawY = event.rawY
                val dx = event.x - downX
                val dy = event.y - downY
                maxDistancePx = max(maxDistancePx, hypot(dx, dy))
                if (hypot(dx, dy) > TOUCH_SLOP_DP * density) {
                    handler.removeCallbacks(longPressRunnable)
                    cancelLongPressPreview()
                }
                updateProgress(dx, dy)
                if (!triggered && hasAnyHold() &&
                    hypot(dx, dy) >= thresholdPx
                ) {
                    when {
                        // DEMANDE-022 : maintien armé, bouger
                        // franchement le désarme pour ce geste et
                        // réévalue le glissé affiché.
                        settings.previewEnabled && holdReadyTrigger != null -> {
                            if (hypot(
                                    event.x - holdAnchorX,
                                    event.y - holdAnchorY
                                ) > HOLD_STILL_DP * density
                            ) {
                                holdReadyTrigger = null
                                holdConsumed = true
                                disarmHold()
                            }
                        }
                        settings.previewEnabled && holdConsumed -> Unit
                        !holdArmed -> armHold(event.x, event.y)
                        hypot(event.x - holdAnchorX, event.y - holdAnchorY) >
                            HOLD_STILL_DP * density -> {
                            holdCountingShown = false
                            armHold(event.x, event.y)
                        }
                    }
                }
                if (settings.previewEnabled) {
                    // DEMANDE-022 : rien ne part pendant le
                    // déplacement, la bulle montre le candidat et
                    // son armement ; le relâchement décide.
                    if (!triggered) {
                        updatePreview(dx, dy)
                        showFollowFeedback()
                    }
                } else if (!triggered) {
                    showFollowFeedback()
                    evaluateSwipe(dx, dy, released = false)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPressRunnable)
                cancelLongPressPreview()
                disarmHold()
                lastX = event.x
                lastY = event.y
                lastRawX = event.rawX
                lastRawY = event.rawY
                val dx = event.x - downX
                val dy = event.y - downY
                maxDistancePx = max(maxDistancePx, hypot(dx, dy))
                val duration = event.eventTime - downTime
                if (!triggered && settings.previewEnabled) {
                    // DEMANDE-022 : l'action armée part au
                    // relâchement, à la position de relâchement ;
                    // relâcher exactement sur la zone après un vrai
                    // glissé annule tout, tap en attente compris.
                    val insideZone = EdgeGestureDecision.releaseInsideZone(
                        event.x, event.y, width, height
                    )
                    val cancelled = EdgeGestureDecision
                        .cancelOnReleaseInsideZone(
                            insideZone, maxDistancePx,
                            TOUCH_SLOP_DP * density
                        )
                    when {
                        cancelled -> {
                            handler.removeCallbacks(pendingTapRunnable)
                            pendingTapAtMs = 0L
                            triggered = true
                        }
                        holdReadyTrigger != null && !insideZone -> {
                            val ready = holdReadyTrigger
                            holdReadyTrigger = null
                            triggered = true
                            if (ready != null) fire(ready)
                        }
                        !insideZone -> {
                            val candidate = EdgeGestureDecision.swipeTrigger(
                                zone, compoundTriggers, dx, dy,
                                thresholdPx, longThresholdPx,
                                released = true
                            )
                            if (candidate != null) {
                                triggered = true
                                fire(candidate)
                            } else if (maxDistancePx >
                                TOUCH_SLOP_DP * density
                            ) {
                                // Vrai glissé sans action au
                                // relâchement : le tap en attente
                                // d'un geste précédent ne doit pas
                                // partir après coup.
                                handler.removeCallbacks(pendingTapRunnable)
                                pendingTapAtMs = 0L
                                triggered = true
                            }
                        }
                    }
                    holdReadyTrigger = null
                } else if (!triggered) {
                    evaluateSwipe(dx, dy, released = true)
                }
                if (!triggered &&
                    duration < TAP_MAX_MS &&
                    hypot(dx, dy) < TOUCH_SLOP_DP * density &&
                    (has(GestureTrigger.TAP) || has(GestureTrigger.DOUBLE_TAP))
                ) {
                    triggered = true
                    val delayMs = settings.doubleTapDelayMs.toLong()
                        .coerceIn(180L, 600L)
                    if (has(GestureTrigger.DOUBLE_TAP) &&
                        pendingTapAtMs > 0L &&
                        event.eventTime - pendingTapAtMs <= delayMs
                    ) {
                        handler.removeCallbacks(pendingTapRunnable)
                        pendingTapAtMs = 0L
                        fire(GestureTrigger.DOUBLE_TAP)
                    } else if (has(GestureTrigger.DOUBLE_TAP)) {
                        // Attendre un éventuel second tap avant le tap simple.
                        pendingTapAtMs = event.eventTime
                        handler.removeCallbacks(pendingTapRunnable)
                        handler.postDelayed(pendingTapRunnable, delayMs)
                    } else {
                        fire(GestureTrigger.TAP)
                    }
                }
                progress = 0f
                progressLong = false
                GestureFollowFeedback.dismiss(context)
                invalidate()
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPressRunnable)
                cancelLongPressPreview()
                disarmHold()
                holdReadyTrigger = null
                previewContent = null
                previewKey = null
                progress = 0f
                progressLong = false
                GestureFollowFeedback.dismiss(context)
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateProgress(dx: Float, dy: Float) {
        val distance = hypot(dx, dy)
        val hasLong = has(GestureTrigger.SWIPE_LONG)
        progress = if (hasLong) {
            (distance / longThresholdPx).coerceIn(0f, 1f)
        } else {
            (distance / thresholdPx).coerceIn(0f, 1f)
        }
        progressLong = hasLong && distance >= longThresholdPx
    }

    /**
     * BUG-013 (barre des gestes, coins arrondis coupés) : le retour
     * pendant le geste était dessiné dans la fenêtre étroite du
     * segment, donc la petite barre qui suit le doigt à droite/gauche
     * était rognée par le bord du segment voisin. Il est maintenant
     * dessiné dans une fenêtre plein écran non tactile (même patron
     * que le retour d'activation), en coordonnées écran : les coins
     * arrondis restent entiers pendant tout le déplacement, sans
     * élargir la zone tactile du segment.
     */
    private fun showFollowFeedback() {
        // Résolu à l'appui ; le repli paresseux ne sert que si un
        // déplacement arrivait sans appui vu par cette zone.
        val style = followStyle ?: ToolsStore.load(context).visualFeedback
            .resolve(
                FeedbackFamily.Edge,
                legacy = settings.animation,
                specific = zone.animationOverride
            ).also { followStyle = it }
        // DEMANDE-022 : la bulle d'aperçu vit dans cette même
        // fenêtre non tactile, même si l'animation de suivi est
        // « Aucun » ou si la progression est encore nulle (appui
        // long). Aperçu désactivé : preview vaut null, rien ne
        // change.
        val preview = if (settings.previewEnabled) {
            previewContent?.copy(
                armed = previewArmed,
                progress = previewProgress
            )
        } else {
            null
        }
        if ((style == GestureAnimation.NONE || progress <= 0f) &&
            preview == null
        ) {
            // Batterie : pas de dismiss à chaque déplacement quand
            // aucune fenêtre de suivi n'existe (style aucun, ou
            // progression encore nulle en début de geste).
            if (GestureFollowFeedback.isShowing) {
                GestureFollowFeedback.dismiss(context)
            }
            return
        }
        val origin = IntArray(2)
        getLocationOnScreen(origin)
        GestureFollowFeedback.show(
            context = context,
            edge = zone.edge,
            style = style,
            color = accentColor,
            progress = progress,
            progressLong = progressLong,
            fingerX = lastRawX,
            fingerY = lastRawY,
            zoneLeft = origin[0].toFloat(),
            zoneTop = origin[1].toFloat(),
            zoneWidth = width.toFloat(),
            zoneHeight = height.toFloat(),
            preview = preview
        )
    }

    /**
     * Déclenchement dès la détection (aperçu désactivé, comportement
     * historique) : la décision est celle, partagée, de
     * [EdgeGestureDecision.swipeTrigger] — la même qui alimente la
     * bulle d'aperçu et le relâchement en mode exploration.
     */
    private fun evaluateSwipe(dx: Float, dy: Float, released: Boolean) {
        val trigger = EdgeGestureDecision.swipeTrigger(
            zone, compoundTriggers, dx, dy,
            thresholdPx, longThresholdPx, released
        ) ?: return
        triggered = true
        handler.removeCallbacks(longPressRunnable)
        fire(trigger)
    }

    private fun fire(trigger: GestureTrigger) {
        if (settings.previewEnabled) {
            cancelLongPressPreview()
            previewContent = null
            previewKey = null
            previewCandidateShown = null
            previewChoiceShown = null
            previewCompoundShown = false
            if (trigger == GestureTrigger.LONG_PRESS) {
                // L'appui long part doigt encore posé : la bulle ne
                // doit pas rester affichée après le déclenchement.
                GestureFollowFeedback.dismiss(context)
            }
        }
        if (trigger != GestureTrigger.TAP && trigger != GestureTrigger.DOUBLE_TAP) {
            handler.removeCallbacks(pendingTapRunnable)
            pendingTapAtMs = 0L
        }
        // Motifs haptiques actifs : l'exécuteur joue le motif de
        // l'action, pas de double vibration ici.
        if (settings.vibration &&
            !com.agupta07505.smartisland.util.HapticPatterns.enabled(context)
        ) {
            com.agupta07505.smartisland.util.VibrationGate.perform(
                this, HapticFeedbackConstants.LONG_PRESS
            )
        }
        // Relu au déclenchement : un changement de style vaut tout de
        // suite, sans redémarrage du service.
        val loaded = EdgeGestureStore.load(context)
        EdgeGestureFeedback.showEdge(
            context, zone.edge, downRawX, downRawY, accentColor,
            ToolsStore.load(context).visualFeedback.resolve(
                FeedbackFamily.Edge,
                legacy = loaded.animation,
                specific = zone.animationOverride
            ),
            // BUG-038 : style distinct seulement au double tap.
            if (trigger == GestureTrigger.DOUBLE_TAP) {
                loaded.doubleTapAnimationFor(zone)
            } else {
                DoubleTapAnimation.Same
            }
        )
        onGesture(zone, trigger)
    }

    companion object {
        private const val TAP_MAX_MS = 300L
        private const val TOUCH_SLOP_DP = 14f
        private const val HOLD_STILL_DP = 30f
    }
}

/**
 * Retour visuel d'activation (0.9.0) : fenêtre plein écran non tactile,
 * styles CLASSIC / HALO / BOUNCE, aperçu depuis les réglages inclus.
 */
object EdgeGestureFeedback {
    private var currentView: View? = null
    private val handler = Handler(Looper.getMainLooper())

    fun showEdge(
        context: Context,
        edge: GestureEdge,
        centerX: Float,
        centerY: Float,
        color: Int,
        style: GestureAnimation,
        doubleTapStyle: DoubleTapAnimation = DoubleTapAnimation.Same
    ) {
        if (style == GestureAnimation.NONE &&
            doubleTapStyle == DoubleTapAnimation.Same
        ) return
        show(context, centerX = centerX, centerY = centerY) { canvas, progress, width, height, density ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
            val eased = if (style == GestureAnimation.BOUNCE) {
                progress + 0.35f * sin(progress * Math.PI).toFloat() * (1f - progress)
            } else {
                progress
            }
            val thickness = if (style == GestureAnimation.CLASSIC) {
                14f * density
            } else {
                (10f + 26f * eased) * density
            }
            val length = if (style == GestureAnimation.CLASSIC) {
                (90f + 150f * eased) * density
            } else {
                (120f + 180f * eased) * density
            }
            val alpha = ((1f - progress) * 235).toInt().coerceIn(0, 255)
            val rect = when (edge) {
                GestureEdge.LEFT -> RectF(0f, centerY - length / 2, thickness, centerY + length / 2)
                GestureEdge.RIGHT -> RectF(
                    width - thickness, centerY - length / 2,
                    width.toFloat(), centerY + length / 2
                )
                GestureEdge.TOP -> RectF(centerX - length / 2, 0f, centerX + length / 2, thickness)
                GestureEdge.BOTTOM -> RectF(
                    centerX - length / 2, height - thickness,
                    centerX + length / 2, height.toFloat()
                )
            }
            paint.alpha = alpha
            val radius = min(rect.width(), rect.height()) / 2f
            canvas.drawRoundRect(rect, radius, radius, paint)
            when (style) {
                GestureAnimation.HALO -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = max(2f, (6f - 3f * progress) * density)
                    paint.alpha = min(255, alpha + 40)
                    canvas.drawCircle(
                        centerX, centerY, (16f + 34f * eased) * density, paint
                    )
                    paint.style = Paint.Style.FILL
                    canvas.drawCircle(centerX, centerY, 7f * density, paint)
                }
                GestureAnimation.WAVE -> {
                    paint.style = Paint.Style.STROKE
                    for (ring in 0..2) {
                        val local = ((progress - ring * 0.18f) / 0.64f)
                            .coerceIn(0f, 1f)
                        paint.strokeWidth =
                            max(2f, (5f - 3f * local) * density)
                        paint.alpha =
                            ((1f - local) * 255).toInt().coerceIn(0, 255)
                        canvas.drawCircle(
                            centerX, centerY,
                            (12f + 52f * local) * density, paint
                        )
                    }
                    paint.style = Paint.Style.FILL
                    paint.alpha = min(255, alpha + 40)
                    canvas.drawCircle(centerX, centerY, 6f * density, paint)
                }
                GestureAnimation.BOUNCE -> {
                    paint.alpha = min(255, alpha + 40)
                    for (i in 0 until 6) {
                        val angle = i * Math.PI / 3
                        val dist = (18f + 36f * eased) * density
                        canvas.drawCircle(
                            centerX + (dist * kotlin.math.cos(angle)).toFloat(),
                            centerY + (dist * kotlin.math.sin(angle)).toFloat(),
                            5f * density, paint
                        )
                    }
                }
                else -> Unit
            }
            drawDoubleTapMark(
                canvas, centerX, centerY, color, doubleTapStyle, progress, density
            )
        }
    }

    /** BUG-007 : retour d'activation d'un bouton/barre, centré sur lui. */
    fun showAt(
        context: Context,
        centerX: Float,
        centerY: Float,
        color: Int,
        style: GestureAnimation,
        doubleTapStyle: DoubleTapAnimation = DoubleTapAnimation.Same
    ) {
        if (style == GestureAnimation.NONE &&
            doubleTapStyle == DoubleTapAnimation.Same
        ) return
        show(context, centerX = centerX, centerY = centerY) { canvas, progress, _, _, density ->
            drawRing(canvas, centerX, centerY, 30f * density, color, style, progress, density)
            drawDoubleTapMark(
                canvas, centerX, centerY, color, doubleTapStyle, progress, density
            )
        }
    }

    /**
     * BUG-038 : marque du double tap, dessinée par-dessus le retour
     * habituel — deux anneaux concentriques décalés, deux impulsions
     * successives, ou un éclat de points. Fenêtre non tactile
     * existante, aucun coût au repos.
     */
    private fun drawDoubleTapMark(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        color: Int,
        style: DoubleTapAnimation,
        progress: Float,
        density: Float
    ) {
        if (style == DoubleTapAnimation.Same) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        when (style) {
            DoubleTapAnimation.DoubleRing -> {
                paint.style = Paint.Style.STROKE
                for (ring in 0..1) {
                    val local = ((progress - ring * 0.22f) / 0.78f)
                        .coerceIn(0f, 1f)
                    paint.strokeWidth = max(2f, (5f - 3f * local) * density)
                    paint.alpha = ((1f - local) * 255).toInt().coerceIn(0, 255)
                    canvas.drawCircle(
                        centerX, centerY,
                        (18f + 44f * local + ring * 14f) * density, paint
                    )
                }
            }
            DoubleTapAnimation.PulsePair -> {
                paint.style = Paint.Style.FILL
                for (pulse in 0..1) {
                    val local = ((progress - pulse * 0.35f) / 0.65f)
                        .coerceIn(0f, 1f)
                    paint.alpha = ((1f - local) * 200).toInt().coerceIn(0, 255)
                    canvas.drawCircle(
                        centerX, centerY,
                        (12f + 30f * local) * density, paint
                    )
                }
                paint.alpha = 255
                canvas.drawCircle(centerX, centerY, 6f * density, paint)
            }
            DoubleTapAnimation.Burst -> {
                paint.style = Paint.Style.FILL
                paint.alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
                for (i in 0 until 8) {
                    val angle = i * Math.PI / 4
                    val dist = (16f + 42f * progress) * density
                    canvas.drawCircle(
                        centerX + (dist * kotlin.math.cos(angle)).toFloat(),
                        centerY + (dist * kotlin.math.sin(angle)).toFloat(),
                        (5f - 2f * progress) * density, paint
                    )
                }
            }
            DoubleTapAnimation.Same -> Unit
        }
    }

    /** Aperçu du double tap depuis les réglages. */
    fun showDoubleTapPreview(
        context: Context,
        style: DoubleTapAnimation,
        color: Int
    ) {
        if (style == DoubleTapAnimation.Same) return
        val metrics = context.resources.displayMetrics
        val type = if (Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        show(context, type, metrics.widthPixels / 2f, metrics.heightPixels / 3f) { canvas, progress, _, _, density ->
            drawDoubleTapMark(
                canvas, metrics.widthPixels / 2f, metrics.heightPixels / 3f,
                color, style, progress, density
            )
        }
    }

    /** Aperçu depuis les réglages (correctif 0.8.0 : type de fenêtre selon la superposition). */
    fun showPreview(context: Context, style: GestureAnimation, color: Int) {
        if (style == GestureAnimation.NONE) return
        val metrics = context.resources.displayMetrics
        val type = if (Settings.canDrawOverlays(context)) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
        show(context, type, metrics.widthPixels / 2f, metrics.heightPixels / 3f) { canvas, progress, _, _, density ->
            drawRing(
                canvas, metrics.widthPixels / 2f, metrics.heightPixels / 3f,
                34f * density, color, style, progress, density
            )
        }
    }

    private fun drawRing(
        canvas: Canvas,
        centerX: Float,
        centerY: Float,
        startRadiusPx: Float,
        color: Int,
        style: GestureAnimation,
        progress: Float,
        density: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        if (style == GestureAnimation.CLASSIC) {
            val halfWidth = startRadiusPx + 34f * density * progress
            val halfHeight = startRadiusPx * (1f - 0.25f * progress)
            paint.alpha = ((1f - progress) * 200).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(
                RectF(
                    centerX - halfWidth, centerY - halfHeight,
                    centerX + halfWidth, centerY + halfHeight
                ),
                halfHeight, halfHeight, paint
            )
        } else {
            val eased = if (style == GestureAnimation.BOUNCE) {
                progress + 0.45f * sin(progress * Math.PI).toFloat() * (1f - progress)
            } else {
                progress
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = max(2f, (5f - 3f * progress) * density)
            paint.alpha = ((1f - progress) * 255).toInt().coerceIn(0, 255)
            canvas.drawCircle(centerX, centerY, startRadiusPx + 46f * density * eased, paint)
            paint.style = Paint.Style.FILL
            paint.alpha = ((1f - progress) * 110).toInt().coerceIn(0, 255)
            val innerScale = if (style == GestureAnimation.BOUNCE) {
                1f + 0.25f * sin(progress * Math.PI).toFloat()
            } else {
                1f
            }
            canvas.drawCircle(centerX, centerY, startRadiusPx * innerScale, paint)
            if (style == GestureAnimation.WAVE) {
                paint.style = Paint.Style.STROKE
                for (ring in 0..2) {
                    val local = ((progress - ring * 0.18f) / 0.64f)
                        .coerceIn(0f, 1f)
                    paint.strokeWidth = max(2f, (5f - 3f * local) * density)
                    paint.alpha =
                        ((1f - local) * 255).toInt().coerceIn(0, 255)
                    canvas.drawCircle(
                        centerX, centerY,
                        startRadiusPx * 0.5f + 62f * density * local, paint
                    )
                }
            } else if (style == GestureAnimation.HALO) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(2f, 9f * density * (1f - progress))
                paint.alpha = ((1f - progress) * 120).toInt().coerceIn(0, 255)
                canvas.drawCircle(
                    centerX, centerY,
                    startRadiusPx + 30f * density * eased, paint
                )
            } else {
                paint.style = Paint.Style.FILL
                paint.alpha = ((1f - progress) * 230).toInt().coerceIn(0, 255)
                for (i in 0 until 6) {
                    val angle = i * Math.PI / 3
                    val dist = startRadiusPx + 38f * density * eased
                    canvas.drawCircle(
                        centerX + (dist * kotlin.math.cos(angle)).toFloat(),
                        centerY + (dist * kotlin.math.sin(angle)).toFloat(),
                        5f * density * (1f - progress * 0.5f), paint
                    )
                }
            }
        }
    }

    private fun show(
        context: Context,
        windowType: Int = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        centerX: Float = -1f,
        centerY: Float = -1f,
        draw: (Canvas, Float, Int, Int, Float) -> Unit
    ) {
        // BUG-007 : TYPE_ACCESSIBILITY_OVERLAY exige le contexte du
        // service d'accessibilité ; applicationContext faisait échouer
        // l'ajout en silence, donc aucun retour réel (l'aperçu, lui,
        // passait par TYPE_APPLICATION_OVERLAY et fonctionnait).
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dismiss(windowManager)
        val view = object : View(context) {
            var progress: Float = 0f
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                draw(canvas, progress, width, height, resources.displayMetrics.density)
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        if (!runCatching { windowManager.addView(view, params) }.isSuccess) return
        currentView = view
        // Animations réduites du système : marque fixe brève, aucun
        // mouvement (BUG-038, et retour d'activation en général).
        // 1.8.0 : rectangle sale borné autour du retour (rayon large
        // couvrant anneaux/points/longueur) au lieu d'invalider la
        // fenêtre plein écran translucide à chaque frame. Fenêtre
        // toujours FLAG_NOT_TOUCHABLE, zones tactiles intactes.
        val density = context.resources.displayMetrics.density
        val dirty = if (centerX >= 0f && centerY >= 0f) {
            val r = (190f * density).toInt()
            Rect(
                (centerX - r).toInt().coerceAtLeast(0),
                (centerY - r).toInt().coerceAtLeast(0),
                (centerX + r).toInt(),
                (centerY + r).toInt()
            )
        } else {
            null
        }
        if (SystemAnimScale.animationsOff()) {
            view.progress = 0.35f
            if (dirty != null) view.invalidate(dirty) else view.invalidate()
            handler.postDelayed({ dismiss(windowManager) }, 160L)
            return
        }
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                view.progress = it.animatedValue as Float
                com.agupta07505.smartisland.util.BatteryDiagnostics.onFeedbackFrame()
                if (dirty != null) view.invalidate(dirty) else view.invalidate()
            }
        }.start()
        handler.postDelayed({ dismiss(windowManager) }, DURATION_MS + 60)
    }

    private fun dismiss(windowManager: WindowManager) {
        currentView?.let { runCatching { windowManager.removeView(it) } }
        currentView = null
    }

    /** Batterie : retrait immédiat (écran éteint/AOD, urgence, arrêt). */
    fun dismissNow(context: Context) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dismiss(windowManager)
    }

    private const val DURATION_MS = 650L
}

/**
 * BUG-013 : retour visuel pendant le geste, dans une fenêtre plein
 * écran NON tactile (FLAG_NOT_TOUCHABLE) : la barre/anneau/points
 * suivent le doigt en coordonnées écran sans jamais être rognés par
 * la fenêtre étroite du segment, et sans bloquer le tactile.
 * Fermeture garantie : relâchement, annulation, détachement de la
 * zone, ou délai maximal ci-dessous.
 */
internal object GestureFollowFeedback {
    private var currentView: FollowView? = null

    /** Vrai si la fenêtre de suivi existe (évite les dismiss à vide). */
    val isShowing: Boolean get() = currentView != null

    private val handler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null
    private const val MAX_SHOW_MS = 15_000L

    /**
     * Fenêtre de suivi : retour d'animation dessiné au Canvas comme
     * avant, plus, DEMANDE-022, la bulle d'aperçu en petit contenu
     * Compose par-dessus (les icônes vectorielles du catalogue ne se
     * rendent que par composition). Même fenêtre plein écran NON
     * tactile, fermeture garantie par [dismiss] et le délai maximal.
     * La composition ne vit que le temps du geste ; déplacer le
     * doigt ne fait que déplacer la vue bulle, sans recomposition.
     */
    private class FollowView(context: Context) : FrameLayout(context) {
        var edge: GestureEdge = GestureEdge.BOTTOM
        var style: GestureAnimation = GestureAnimation.CLASSIC
        var color: Int = 0
        var progress: Float = 0f
        var progressLong: Boolean = false
        var fingerX: Float = 0f
        var fingerY: Float = 0f
        var zoneLeft: Float = 0f
        var zoneTop: Float = 0f
        var zoneWidth: Float = 0f
        var zoneHeight: Float = 0f
        /** DEMANDE-022 : bulle d'aperçu, null si aperçu désactivé. */
        var preview: GesturePreviewBubble? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val owners = OverlayViewTreeOwners()
        private var bubbleState by
            mutableStateOf<Pair<GesturePreviewBubble, Int>?>(null)
        private val bubbleView = ComposeView(context)
        private val canvasView = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val density = resources.displayMetrics.density
                if (progress > 0f && style != GestureAnimation.NONE) {
                paint.color = color
                paint.alpha = if (progressLong) 255 else 210
                when (style) {
                    GestureAnimation.CLASSIC -> {
                        paint.style = Paint.Style.FILL
                        val vertical = edge == GestureEdge.LEFT || edge == GestureEdge.RIGHT
                        val thickness = if (vertical) zoneWidth else zoneHeight
                        val maxReach = max(zoneWidth, zoneHeight)
                        val reach = maxReach * progress
                        // Centre borné à l'écran : les deux coins arrondis
                        // restent entiers, même près d'un bord d'écran.
                        val rect = if (vertical) {
                            val cy = fingerY.coerceIn(reach / 2, max(reach / 2, height - reach / 2))
                            RectF(zoneLeft, cy - reach / 2, zoneLeft + thickness, cy + reach / 2)
                        } else {
                            val cx = fingerX.coerceIn(reach / 2, max(reach / 2, width - reach / 2))
                            RectF(cx - reach / 2, zoneTop, cx + reach / 2, zoneTop + thickness)
                        }
                        val radius = min(rect.width(), rect.height()) / 2f
                        canvas.drawRoundRect(rect, radius, radius, paint)
                    }
                    GestureAnimation.HALO -> {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = max(2f, 5f * density * (1f - progress * 0.5f))
                        canvas.drawCircle(fingerX, fingerY, (8f + 22f * progress) * density, paint)
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(fingerX, fingerY, 5f * density, paint)
                    }
                    GestureAnimation.BOUNCE -> {
                        paint.style = Paint.Style.FILL
                        val eased = progress + 0.45f *
                            sin(progress * Math.PI).toFloat() * (1f - progress)
                        canvas.drawCircle(
                            fingerX, fingerY,
                            7f * density * (1f + 0.35f * sin(progress * Math.PI).toFloat()),
                            paint
                        )
                        for (i in 0 until 6) {
                            val angle = i * Math.PI / 3
                            val dist = (10f + 24f * eased) * density
                            canvas.drawCircle(
                                fingerX + (dist * kotlin.math.cos(angle)).toFloat(),
                                fingerY + (dist * kotlin.math.sin(angle)).toFloat(),
                                4f * density, paint
                            )
                        }
                    }
                    GestureAnimation.WAVE -> {
                        paint.style = Paint.Style.STROKE
                        for (ring in 0..2) {
                            val local = (progress - ring * 0.22f)
                                .coerceIn(0f, 1f)
                            if (local <= 0f) continue
                            paint.strokeWidth =
                                max(2f, 4f * density * (1f - local * 0.5f))
                            paint.alpha = (210f * (1f - local * 0.6f)).toInt()
                                .coerceIn(0, 255)
                            canvas.drawCircle(
                                fingerX, fingerY,
                                (6f + 30f * local) * density, paint
                            )
                        }
                        paint.style = Paint.Style.FILL
                        paint.alpha = 230
                        canvas.drawCircle(fingerX, fingerY, 5f * density, paint)
                    }
                    GestureAnimation.NONE -> Unit
                }
                paint.style = Paint.Style.FILL
                paint.alpha = 255
                }
                }
            }
        }

        init {
            addView(
                canvasView,
                LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT
                )
            )
            bubbleView.setViewTreeLifecycleOwner(owners)
            bubbleView.setViewTreeViewModelStoreOwner(owners)
            bubbleView.setViewTreeSavedStateRegistryOwner(owners)
            bubbleView.visibility = GONE
            bubbleView.setContent {
                bubbleState?.let { (bubble, accent) ->
                    GesturePreviewBubbleContent(bubble, accent)
                }
            }
            addView(
                bubbleView,
                LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT
                )
            )
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            owners.resume()
        }

        override fun onDetachedFromWindow() {
            owners.pause()
            owners.destroy()
            super.onDetachedFromWindow()
        }

        fun invalidateCanvas(dirty: Rect) {
            canvasView.invalidate(dirty)
        }

        /**
         * Place la bulle décalée en diagonale vers l'intérieur,
         * alignée avec le doigt, bornée à l'écran. [preview] null :
         * bulle masquée, aperçu désactivé ou rien à montrer.
         */
        fun updateBubble(
            preview: GesturePreviewBubble?,
            accentColor: Int,
            atFingerX: Float,
            atFingerY: Float,
            density: Float,
            screenWidth: Int,
            screenHeight: Int
        ) {
            this.preview = preview
            if (preview == null) {
                bubbleState = null
                bubbleView.visibility = GONE
                return
            }
            val rect = GesturePreviewBubbleDrawer.bounds(
                preview, edge, atFingerX, atFingerY,
                if (width > 0) width else screenWidth,
                if (height > 0) height else screenHeight,
                density
            )
            val params = bubbleView.layoutParams as LayoutParams
            val newWidth = preview.widthPx.toInt()
            val newHeight = preview.heightPx.toInt()
            val newLeft = rect.left.toInt()
            val newTop = rect.top.toInt()
            if (params.width != newWidth || params.height != newHeight ||
                params.leftMargin != newLeft || params.topMargin != newTop
            ) {
                params.width = newWidth
                params.height = newHeight
                params.leftMargin = newLeft
                params.topMargin = newTop
                bubbleView.layoutParams = params
            }
            bubbleState = preview to accentColor
            bubbleView.visibility = VISIBLE
        }
    }

    fun show(
        context: Context,
        edge: GestureEdge,
        style: GestureAnimation,
        color: Int,
        progress: Float,
        progressLong: Boolean,
        fingerX: Float,
        fingerY: Float,
        zoneLeft: Float,
        zoneTop: Float,
        zoneWidth: Float,
        zoneHeight: Float,
        preview: GesturePreviewBubble? = null
    ) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        var view = currentView
        if (view == null) {
            view = FollowView(context)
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
            if (!runCatching { windowManager.addView(view, params) }.isSuccess) return
            currentView = view
        }
        // 1.8.0 : rectangle sale borné (union ancien/nouveau autour du
        // doigt et de la zone) au lieu d'invalider tout l'écran à
        // chaque déplacement du doigt.
        val density = context.resources.displayMetrics.density
        val r = (110f * density).toInt()
        fun bounds(x: Float, y: Float) = Rect(
            minOf((x - r).toInt(), zoneLeft.toInt()).coerceAtLeast(0),
            minOf((y - r).toInt(), zoneTop.toInt()).coerceAtLeast(0),
            maxOf((x + r).toInt(), (zoneLeft + zoneWidth).toInt()),
            maxOf((y + r).toInt(), (zoneTop + zoneHeight).toInt())
        )
        val dirty = bounds(view.fingerX, view.fingerY)
        dirty.union(bounds(fingerX, fingerY))
        view.edge = edge
        view.style = style
        view.color = color
        view.progress = progress
        view.progressLong = progressLong
        view.fingerX = fingerX
        view.fingerY = fingerY
        view.zoneLeft = zoneLeft
        view.zoneTop = zoneTop
        view.zoneWidth = zoneWidth
        view.zoneHeight = zoneHeight
        // DEMANDE-022 : bulle placée dans la même fenêtre non
        // tactile ; null quand l'aperçu est désactivé.
        val metrics = context.resources.displayMetrics
        view.updateBubble(
            preview, color, fingerX, fingerY, density,
            metrics.widthPixels, metrics.heightPixels
        )
        com.agupta07505.smartisland.util.BatteryDiagnostics.onFeedbackFrame()
                if (dirty != null) view.invalidate(dirty) else view.invalidate()
            }
        }.start()
        handler.postDelayed({ dismiss(windowManager) }, DURATION_MS + 60)
    }

    private fun dismiss(windowManager: WindowManager) {
        currentView?.let { runCatching { windowManager.removeView(it) } }
        currentView = null
    }

    /** Batterie : retrait immédiat (écran éteint/AOD, urgence, arrêt). */
    fun dismissNow(context: Context) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        dismiss(windowManager)
    }

    private const val DURATION_MS = 650L
}

/**
 * BUG-013 : retour visuel pendant le geste, dans une fenêtre plein
 * écran NON tactile (FLAG_NOT_TOUCHABLE) : la barre/anneau/points
 * suivent le doigt en coordonnées écran sans jamais être rognés par
 * la fenêtre étroite du segment, et sans bloquer le tactile.
 * Fermeture garantie : relâchement, annulation, détachement de la
 * zone, ou délai maximal ci-dessous.
 */
internal object GestureFollowFeedback {
    private var currentView: FollowView? = null

    /** Vrai si la fenêtre de suivi existe (évite les dismiss à vide). */
    val isShowing: Boolean get() = currentView != null

    private val handler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null
    private const val MAX_SHOW_MS = 15_000L

    /**
     * Fenêtre de suivi : retour d'animation dessiné au Canvas comme
     * avant, plus, DEMANDE-022, la bulle d'aperçu en petit contenu
     * Compose par-dessus (les icônes vectorielles du catalogue ne se
     * rendent que par composition). Même fenêtre plein écran NON
     * tactile, fermeture garantie par [dismiss] et le délai maximal.
     * La composition ne vit que le temps du geste ; déplacer le
     * doigt ne fait que déplacer la vue bulle, sans recomposition.
     */
    private class FollowView(context: Context) : FrameLayout(context) {
        var edge: GestureEdge = GestureEdge.BOTTOM
        var style: GestureAnimation = GestureAnimation.CLASSIC
        var color: Int = 0
        var progress: Float = 0f
        var progressLong: Boolean = false
        var fingerX: Float = 0f
        var fingerY: Float = 0f
        var zoneLeft: Float = 0f
        var zoneTop: Float = 0f
        var zoneWidth: Float = 0f
        var zoneHeight: Float = 0f
        /** DEMANDE-022 : bulle d'aperçu, null si aperçu désactivé. */
        var preview: GesturePreviewBubble? = null
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val owners = OverlayViewTreeOwners()
        private var bubbleState by
            mutableStateOf<Pair<GesturePreviewBubble, Int>?>(null)
        private val bubbleView = ComposeView(context)
        private val canvasView = object : View(context) {
            override fun onDraw(canvas: Canvas) {
                super.onDraw(canvas)
                val density = resources.displayMetrics.density
                if (progress > 0f && style != GestureAnimation.NONE) {
                paint.color = color
                paint.alpha = if (progressLong) 255 else 210
                when (style) {
                    GestureAnimation.CLASSIC -> {
                        paint.style = Paint.Style.FILL
                        val vertical = edge == GestureEdge.LEFT || edge == GestureEdge.RIGHT
                        val thickness = if (vertical) zoneWidth else zoneHeight
                        val maxReach = max(zoneWidth, zoneHeight)
                        val reach = maxReach * progress
                        // Centre borné à l'écran : les deux coins arrondis
                        // restent entiers, même près d'un bord d'écran.
                        val rect = if (vertical) {
                            val cy = fingerY.coerceIn(reach / 2, max(reach / 2, height - reach / 2))
                            RectF(zoneLeft, cy - reach / 2, zoneLeft + thickness, cy + reach / 2)
                        } else {
                            val cx = fingerX.coerceIn(reach / 2, max(reach / 2, width - reach / 2))
                            RectF(cx - reach / 2, zoneTop, cx + reach / 2, zoneTop + thickness)
                        }
                        val radius = min(rect.width(), rect.height()) / 2f
                        canvas.drawRoundRect(rect, radius, radius, paint)
                    }
                    GestureAnimation.HALO -> {
                        paint.style = Paint.Style.STROKE
                        paint.strokeWidth = max(2f, 5f * density * (1f - progress * 0.5f))
                        canvas.drawCircle(fingerX, fingerY, (8f + 22f * progress) * density, paint)
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(fingerX, fingerY, 5f * density, paint)
                    }
                    GestureAnimation.BOUNCE -> {
                        paint.style = Paint.Style.FILL
                        val eased = progress + 0.45f *
                            sin(progress * Math.PI).toFloat() * (1f - progress)
                        canvas.drawCircle(
                            fingerX, fingerY,
                            7f * density * (1f + 0.35f * sin(progress * Math.PI).toFloat()),
                            paint
                        )
                        for (i in 0 until 6) {
                            val angle = i * Math.PI / 3
                            val dist = (10f + 24f * eased) * density
                            canvas.drawCircle(
                                fingerX + (dist * kotlin.math.cos(angle)).toFloat(),
                                fingerY + (dist * kotlin.math.sin(angle)).toFloat(),
                                4f * density, paint
                            )
                        }
                    }
                    GestureAnimation.WAVE -> {
                        paint.style = Paint.Style.STROKE
                        for (ring in 0..2) {
                            val local = (progress - ring * 0.22f)
                                .coerceIn(0f, 1f)
                            if (local <= 0f) continue
                            paint.strokeWidth =
                                max(2f, 4f * density * (1f - local * 0.5f))
                            paint.alpha = (210f * (1f - local * 0.6f)).toInt()
                                .coerceIn(0, 255)
                            canvas.drawCircle(
                                fingerX, fingerY,
                                (6f + 30f * local) * density, paint
                            )
                        }
                        paint.style = Paint.Style.FILL
                        paint.alpha = 230
                        canvas.drawCircle(fingerX, fingerY, 5f * density, paint)
                    }
                    GestureAnimation.NONE -> Unit
                }
                paint.style = Paint.Style.FILL
                paint.alpha = 255
                }
                }
            }
        }

        init {
            addView(
                canvasView,
                LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT
                )
            )
            bubbleView.setViewTreeLifecycleOwner(owners)
            bubbleView.setViewTreeViewModelStoreOwner(owners)
            bubbleView.setViewTreeSavedStateRegistryOwner(owners)
            bubbleView.visibility = GONE
            bubbleView.setContent {
                bubbleState?.let { (bubble, accent) ->
                    GesturePreviewBubbleContent(bubble, accent)
                }
            }
            addView(
                bubbleView,
                LayoutParams(
                    LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT
                )
            )
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            owners.resume()
        }

        override fun onDetachedFromWindow() {
            owners.pause()
            owners.destroy()
            super.onDetachedFromWindow()
        }

        fun invalidateCanvas(dirty: Rect) {
            canvasView.invalidate(dirty)
        }

        /**
         * Place la bulle décalée en diagonale vers l'intérieur,
         * alignée avec le doigt, bornée à l'écran. [preview] null :
         * bulle masquée, aperçu désactivé ou rien à montrer.
         */
        fun updateBubble(
            preview: GesturePreviewBubble?,
            accentColor: Int,
            atFingerX: Float,
            atFingerY: Float,
            density: Float,
            screenWidth: Int,
            screenHeight: Int
        ) {
            this.preview = preview
            if (preview == null) {
                bubbleState = null
                bubbleView.visibility = GONE
                return
            }
            val rect = GesturePreviewBubbleDrawer.bounds(
                preview, edge, atFingerX, atFingerY,
                if (width > 0) width else screenWidth,
                if (height > 0) height else screenHeight,
                density
            )
            val params = bubbleView.layoutParams as LayoutParams
            val newWidth = preview.widthPx.toInt()
            val newHeight = preview.heightPx.toInt()
            val newLeft = rect.left.toInt()
            val newTop = rect.top.toInt()
            if (params.width != newWidth || params.height != newHeight ||
                params.leftMargin != newLeft || params.topMargin != newTop
            ) {
                params.width = newWidth
                params.height = newHeight
                params.leftMargin = newLeft
                params.topMargin = newTop
                bubbleView.layoutParams = params
            }
            bubbleState = preview to accentColor
            bubbleView.visibility = VISIBLE
        }
    }

    fun show(
        context: Context,
        edge: GestureEdge,
        style: GestureAnimation,
        color: Int,
        progress: Float,
        progressLong: Boolean,
        fingerX: Float,
        fingerY: Float,
        zoneLeft: Float,
        zoneTop: Float,
        zoneWidth: Float,
        zoneHeight: Float,
        preview: GesturePreviewBubble? = null
    ) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        var view = currentView
        if (view == null) {
            view = FollowView(context)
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
            if (!runCatching { windowManager.addView(view, params) }.isSuccess) return
            currentView = view
        }
        // 1.8.0 : rectangle sale borné (union ancien/nouveau autour du
        // doigt et de la zone) au lieu d'invalider tout l'écran à
        // chaque déplacement du doigt.
        val density = context.resources.displayMetrics.density
        val r = (110f * density).toInt()
        fun bounds(x: Float, y: Float) = Rect(
            minOf((x - r).toInt(), zoneLeft.toInt()).coerceAtLeast(0),
            minOf((y - r).toInt(), zoneTop.toInt()).coerceAtLeast(0),
            maxOf((x + r).toInt(), (zoneLeft + zoneWidth).toInt()),
            maxOf((y + r).toInt(), (zoneTop + zoneHeight).toInt())
        )
        val dirty = bounds(view.fingerX, view.fingerY)
        dirty.union(bounds(fingerX, fingerY))
        // DEMANDE-022 : le rectangle sale couvre aussi la bulle
        // d'aperçu, à son ancienne et à sa nouvelle position.
        val metrics = context.resources.displayMetrics
        fun bubbleBounds(
            bubble: GesturePreviewBubble?,
            atX: Float,
            atY: Float
        ): Rect? {
            if (bubble == null) return null
            val rect = GesturePreviewBubbleDrawer.bounds(
                bubble, edge, atX, atY,
                metrics.widthPixels, metrics.heightPixels, density
            )
            val pad = (12f * density).toInt()
            return Rect(
                rect.left.toInt() - pad, rect.top.toInt() - pad,
                rect.right.toInt() + pad, rect.bottom.toInt() + pad
            )
        }
        bubbleBounds(view.preview, view.fingerX, view.fingerY)
            ?.let { dirty.union(it) }
        bubbleBounds(preview, fingerX, fingerY)?.let { dirty.union(it) }
        view.preview = preview
        view.edge = edge
        view.style = style
        view.color = color
        view.progress = progress
        view.progressLong = progressLong
        view.fingerX = fingerX
        view.fingerY = fingerY
        view.zoneLeft = zoneLeft
        view.zoneTop = zoneTop
        view.zoneWidth = zoneWidth
        view.zoneHeight = zoneHeight
        com.agupta07505.smartisland.util.BatteryDiagnostics.onFeedbackFrame()
        view.invalidateCanvas(dirty)
        // Garde-fou BUG-005 : jamais de fenêtre durable, même visuelle.
        dismissRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { dismiss(context) }
        dismissRunnable = runnable
        handler.postDelayed(runnable, MAX_SHOW_MS)
    }

    fun dismiss(context: Context) {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        val view = currentView ?: return
        currentView = null
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        runCatching { windowManager.removeView(view) }
    }
}
