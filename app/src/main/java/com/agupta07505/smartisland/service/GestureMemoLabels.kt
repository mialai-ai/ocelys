/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Libellés du mémo « Mes gestes » (#20), partagés par le panneau
 * borné et l'écran des réglages : même texte des deux côtés, résolu
 * depuis les clés stables de GestureMemoBuilder et les chaînes
 * localisées. Lecture seule, aucun état.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.ElementsSettings
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureMemoEntry
import com.agupta07505.smartisland.model.GestureMemoSection
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.model.TwoFingerGesture
import com.agupta07505.smartisland.ui.actions.gestureActionLabelRes

internal object GestureMemoLabels {

    fun section(context: Context, section: GestureMemoSection): String =
        context.getString(
            when (section) {
                GestureMemoSection.EdgeZones ->
                    R.string.gesture_memo_section_edge
                GestureMemoSection.Elements ->
                    R.string.gesture_memo_section_elements
                GestureMemoSection.TwoFinger ->
                    R.string.gesture_memo_section_two_finger
                GestureMemoSection.Compound ->
                    R.string.gesture_memo_section_compound
            }
        )

    fun source(
        context: Context,
        entry: GestureMemoEntry,
        elements: ElementsSettings
    ): String {
        val raw = entry.source
        return when {
            raw.startsWith("edge:") -> zoneLabel(context, raw)
            raw == "twofinger:global" ->
                context.getString(R.string.gesture_memo_global)
            raw.startsWith("twofinger:edge:") ->
                zoneLabel(context, raw.removePrefix("twofinger:"))
            raw.startsWith("twofinger:element:") ->
                elementLabel(
                    context, raw.removePrefix("twofinger:element:"),
                    elements
                )
            raw.startsWith("element:") ->
                elementLabel(context, raw.removePrefix("element:"), elements)
            raw.startsWith("compound:") ->
                context.getString(R.string.gesture_memo_compound_unnamed)
            else -> raw
        }
    }

    fun gesture(context: Context, entry: GestureMemoEntry): String {
        val raw = entry.gesture
        return when {
            raw.startsWith("trigger:") -> triggerLabel(
                context,
                GestureTrigger.entries.firstOrNull {
                    it.name == raw.removePrefix("trigger:")
                }
            )
            raw.startsWith("twofinger:") -> twoFingerLabel(
                context,
                TwoFingerGesture.entries.firstOrNull {
                    it.name == raw.removePrefix("twofinger:")
                }
            )
            raw.startsWith("menu:") -> {
                val label = raw.removePrefix("menu:")
                if (label == "menu" || label.isBlank()) {
                    context.getString(R.string.gesture_memo_menu_entry)
                } else {
                    context.getString(R.string.gesture_memo_menu_entry) +
                        " : " + label
                }
            }
            // Geste composé : noms de déclencheurs joints par « → ».
            else -> raw.split(" → ").joinToString(" → ") { part ->
                val trigger = GestureTrigger.entries
                    .firstOrNull { it.name == part }
                if (trigger != null) triggerLabel(context, trigger) else part
            }
        }
    }

    fun action(context: Context, choice: GestureActionChoice): String =
        when {
            choice.action == GestureAction.NONE ->
                context.getString(R.string.gesture_memo_none)
            choice.action == GestureAction.OPEN_WEBSITE &&
                choice.label.isNotBlank() ->
                context.getString(
                    R.string.gesture_open_website_named, choice.label
                )
            choice.label.isNotBlank() ->
                context.getString(gestureActionLabelRes(choice.action)) +
                    " : " + choice.label
            else -> context.getString(gestureActionLabelRes(choice.action))
        }

    private fun zoneLabel(context: Context, key: String): String {
        val parts = key.split(":")
        val edge = GestureEdge.entries.firstOrNull {
            it.name == parts.getOrNull(1)
        } ?: return key
        val segment = parts.getOrNull(2)?.toIntOrNull() ?: return key
        val edgeLabel = context.getString(
            when (edge) {
                GestureEdge.LEFT -> R.string.gesture_zone_left
                GestureEdge.RIGHT -> R.string.gesture_zone_right
                GestureEdge.BOTTOM -> R.string.gesture_zone_bottom
                GestureEdge.TOP -> R.string.gesture_zone_top
            }
        )
        val segmentLabel = context.getString(
            when (segment) {
                0 -> if (edge == GestureEdge.LEFT ||
                    edge == GestureEdge.RIGHT
                ) {
                    R.string.gesture_segment_top
                } else {
                    R.string.gesture_segment_left
                }
                2 -> if (edge == GestureEdge.LEFT ||
                    edge == GestureEdge.RIGHT
                ) {
                    R.string.gesture_segment_bottom
                } else {
                    R.string.gesture_segment_right
                }
                else -> R.string.gesture_segment_middle
            }
        )
        return "$edgeLabel · $segmentLabel"
    }

    private fun elementLabel(
        context: Context,
        elementId: String,
        elements: ElementsSettings
    ): String {
        val element = elements.elements.firstOrNull { it.id == elementId }
        return element?.name?.ifBlank { null }
            ?: context.getString(R.string.gesture_memo_element_unnamed)
    }

    private fun triggerLabel(
        context: Context,
        trigger: GestureTrigger?
    ): String = context.getString(
        when (trigger) {
            GestureTrigger.SWIPE -> R.string.gesture_trigger_swipe
            GestureTrigger.SWIPE_LONG -> R.string.gesture_trigger_swipe_long
            GestureTrigger.SWIPE_HOLD -> R.string.gesture_trigger_swipe_hold
            GestureTrigger.SWIPE_HOLD_LEFT ->
                R.string.gesture_trigger_swipe_hold_left
            GestureTrigger.SWIPE_HOLD_RIGHT ->
                R.string.gesture_trigger_swipe_hold_right
            GestureTrigger.SWIPE_HOLD_UP ->
                R.string.gesture_trigger_swipe_hold_up
            GestureTrigger.SWIPE_HOLD_DOWN ->
                R.string.gesture_trigger_swipe_hold_down
            GestureTrigger.SWIPE_LEFT -> R.string.gesture_preview_dir_left
            GestureTrigger.SWIPE_RIGHT -> R.string.gesture_preview_dir_right
            GestureTrigger.SWIPE_UP -> R.string.gesture_preview_dir_up
            GestureTrigger.SWIPE_DOWN -> R.string.gesture_preview_dir_down
            GestureTrigger.TAP -> R.string.gesture_trigger_tap
            GestureTrigger.LONG_PRESS -> R.string.gesture_trigger_long_press
            GestureTrigger.DOUBLE_TAP -> R.string.gesture_trigger_double_tap
            null -> R.string.gesture_trigger_swipe
        }
    )

    private fun twoFingerLabel(
        context: Context,
        gesture: TwoFingerGesture?
    ): String = context.getString(
        when (gesture) {
            TwoFingerGesture.SwipeUp -> R.string.two_finger_swipe_up
            TwoFingerGesture.SwipeDown -> R.string.two_finger_swipe_down
            TwoFingerGesture.SwipeLeft -> R.string.two_finger_swipe_left
            TwoFingerGesture.SwipeRight -> R.string.two_finger_swipe_right
            TwoFingerGesture.Tap, null -> R.string.two_finger_tap
        }
    )
}
