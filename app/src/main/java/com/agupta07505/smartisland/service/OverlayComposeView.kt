/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.graphics.Rect
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AbstractComposeView

/**
 * The island's window view. While the window is focusable (see BackStepRules.windowFocusable) the system sends it Back,
 * the key of a 3-button bar as much as the back gesture, and [onBack] says whether the island took it
 */
@Suppress("ViewConstructor")
internal class OverlayComposeView(
    context: Context,
    private val onBack: () -> Boolean
) : AbstractComposeView(context) {
    // ComposeView is final, so this is its own body: the same content slot over AbstractComposeView
    private var hostedContent by mutableStateOf<(@Composable () -> Unit)?>(null)

    @Composable
    override fun Content() {
        hostedContent?.invoke()
    }

    // like ComposeView, the composition starts once content is set
    override var shouldCreateCompositionOnAttachedToWindow: Boolean = false
        private set

    fun setContent(content: @Composable () -> Unit) {
        shouldCreateCompositionOnAttachedToWindow = true
        hostedContent = content
        if (isAttachedToWindow) createComposition()
    }

    override fun getAccessibilityClassName(): CharSequence = javaClass.name

    // BUG-020 (1.11.45) : invalidations directes de la racine de la
    // fenêtre île, comptées diagnostic activé seulement (un booléen
    // lu sinon, comportement inchangé). Aucun Choreographer ajouté :
    // un callback par frame créerait les frames qu'on mesure.
    override fun invalidate() {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onRootInvalidate()
        super.invalidate()
    }

    override fun invalidate(dirty: Rect?) {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onRootInvalidate()
        super.invalidate(dirty)
    }

    override fun invalidate(l: Int, t: Int, r: Int, b: Int) {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onRootInvalidate()
        super.invalidate(l, t, r, b)
    }

    override fun requestLayout() {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onRootRequestLayout()
        super.requestLayout()
    }

    /** Whether a fullscreen app hides the island: its touches go to [hiddenTouch] and never reach the Compose content. */
    var hiddenNow: () -> Boolean = { false }
    var hiddenTouch: ((MotionEvent) -> Unit)? = null

    /** Decided once per gesture at its first touch, a gesture that began on the island is not cut in the middle. */
    private var swallowing = false

    // BUG-021 (volet de notifications impossible à descendre) : en état
    // déployé/modale, la fenêtre visuelle pleine largeur capte le
    // glissement parti du bord haut. Un glissement franc vers le bas
    // commencé dans les 20 premiers dp de l'écran ouvre donc le volet
    // système (action globale) au lieu d'être avalé par l'île. Les
    // gestes de l'île commencent sur la pilule, plus bas : intacts.
    var onShadeSwipe: (() -> Unit)? = null

    /**
     * Retour visuel de l'île (idée 36) : observation seule d'un tap
     * bref (un doigt, quasi immobile, < 300 ms), jamais consommé et
     * jamais pendant un glissement volet ou un toucher masqué. Le
     * service décide du style ; sans style, rien ne s'affiche.
     */
    var onIslandTapFeedback: ((Float, Float) -> Unit)? = null
    private var tapDownRawX = 0f
    private var tapDownRawY = 0f
    private var tapDownTime = 0L
    private var tapCandidate = false
    private var shadeDownRawX = 0f
    private var shadeDownRawY = 0f
    private var shadeCandidate = false
    private var shadeSwallowing = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val density = resources.displayMetrics.density
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                shadeCandidate = onShadeSwipe != null && ev.rawY <= 20f * density
                shadeDownRawX = ev.rawX
                shadeDownRawY = ev.rawY
                shadeSwallowing = false
                tapCandidate = onIslandTapFeedback != null &&
                    ev.pointerCount == 1
                tapDownRawX = ev.rawX
                tapDownRawY = ev.rawY
                tapDownTime = ev.eventTime
            }
            MotionEvent.ACTION_POINTER_DOWN -> tapCandidate = false
            MotionEvent.ACTION_MOVE -> {
                if (shadeCandidate && !shadeSwallowing) {
                    val dy = ev.rawY - shadeDownRawY
                    val dx = kotlin.math.abs(ev.rawX - shadeDownRawX)
                    if (dy >= 56f * density && dy > dx * 1.5f) {
                        shadeSwallowing = true
                        shadeCandidate = false
                        val cancel = MotionEvent.obtain(ev).apply {
                            action = MotionEvent.ACTION_CANCEL
                        }
                        super.dispatchTouchEvent(cancel)
                        cancel.recycle()
                        onShadeSwipe?.invoke()
                        return true
                    }
                    if (dy < -12f * density || dx > 40f * density) shadeCandidate = false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val wasSwallowing = shadeSwallowing
                shadeCandidate = false
                shadeSwallowing = false
                if (wasSwallowing) {
                    tapCandidate = false
                    return true
                }
                if (ev.actionMasked == MotionEvent.ACTION_UP &&
                    tapCandidate && ev.pointerCount == 1 &&
                    ev.eventTime - tapDownTime < 300L &&
                    kotlin.math.hypot(
                        ev.rawX - tapDownRawX, ev.rawY - tapDownRawY
                    ) < 14f * density &&
                    !(hiddenTouch != null && hiddenNow())
                ) {
                    onIslandTapFeedback?.invoke(ev.rawX, ev.rawY)
                }
                tapCandidate = false
            }
        }
        if (shadeSwallowing) return true
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) swallowing = hiddenTouch != null && hiddenNow()
        if (swallowing) {
            hiddenTouch?.invoke(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
                swallowing = false
            }
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    /** The press of Back that went to the island, its repeats and its release go there too. */
    private var backTaken = false

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) backTaken = onBack()
            if (backTaken) {
                if (event.action == KeyEvent.ACTION_UP) backTaken = false
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
