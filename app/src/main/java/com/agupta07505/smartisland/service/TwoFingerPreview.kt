/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Bulle d'aperçu deux doigts (#19), partagée par les zones de bord
 * et les éléments flottants : même bulle que l'aperçu de bord, même
 * fenêtre non tactile, contenu re-résolu seulement quand le
 * candidat change (jamais à chaque déplacement). Désactivée par
 * défaut côté réglages ; sans candidat, la bulle se ferme.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GesturePreviewDisplay
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.model.TwoFingerGesture

internal class TwoFingerPreviewBubble(
    private val context: Context,
    private val accentColor: () -> Int,
    private val display: () -> GesturePreviewDisplay,
    private val screenWidth: () -> Int
) {
    private var bubble: GesturePreviewBubble? = null
    private var key: String? = null
    private var tools: ToolsSettings? = null

    fun onPreview(
        candidate: TwoFingerGesture?,
        choice: GestureActionChoice?,
        armed: Boolean,
        rawX: Float,
        rawY: Float
    ) {
        if (candidate == null) {
            dismiss()
            return
        }
        val display = display()
        val newKey = listOf(
            candidate.name, choice?.action?.name, choice?.target,
            choice?.label, display.name
        ).joinToString("|")
        if (newKey != key || bubble == null) {
            key = newKey
            val loadedTools = tools ?: ToolsStore.load(context)
                .also { tools = it }
            bubble = GesturePreviewResolver.resolve(
                context = context,
                tools = loadedTools,
                choice = choice?.takeIf {
                    it.action !=
                        com.agupta07505.smartisland.model.GestureAction.NONE
                },
                trigger = null,
                compoundOnly = false,
                display = display,
                subtitleOverride = context.getString(
                    when (candidate) {
                        TwoFingerGesture.SwipeUp ->
                            R.string.two_finger_swipe_up
                        TwoFingerGesture.SwipeDown ->
                            R.string.two_finger_swipe_down
                        TwoFingerGesture.SwipeLeft ->
                            R.string.two_finger_swipe_left
                        TwoFingerGesture.SwipeRight ->
                            R.string.two_finger_swipe_right
                        TwoFingerGesture.Tap -> R.string.two_finger_tap
                    }
                )
            )
        }
        val current = bubble ?: return
        GesturePreviewBubbleHost.show(
            context, current.copy(armed = armed), accentColor(),
            rawX, rawY, screenWidth()
        )
    }

    fun dismiss() {
        bubble = null
        key = null
        tools = null
        GesturePreviewBubbleHost.dismiss(context)
    }
}
