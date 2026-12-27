/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import com.agupta07505.smartisland.util.HapticKind
import com.agupta07505.smartisland.util.HapticStrength
import com.agupta07505.smartisland.util.IslandHaptics
import com.agupta07505.smartisland.util.SystemAnimScale
import kotlin.coroutines.coroutineContext

/** Fenêtre pendant laquelle un toucher explique encore le buzz. */
private const val USER_TOUCH_WINDOW_MS = 2_000L

/**
 * Expand / collapse buzz. Issue #44 (vibrations orphelines) : il ne
 * part que si un toucher récent sur l'île l'explique. Une carte qui
 * s'ouvre toute seule, une fermeture automatique ou un retour
 * système ne vibrent plus dans le vide ; la décision est notée
 * dans l'historique diagnostic des vibrations.
 */
@Composable
internal fun ExpandCollapseHapticEffect(
    expanded: Boolean,
    wiring: IslandWiring,
    launcherOpen: Boolean = false,
    lastUserTouchMs: () -> Long = { System.currentTimeMillis() }
) {
    val hapticContext = LocalContext.current
    var hapticExpandedSeen by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded != hapticExpandedSeen) {
            hapticExpandedSeen = expanded
            // the app-shortcuts launcher opens silently (it is not a card expanding)
            if (expanded && launcherOpen) return@LaunchedEffect
            if (System.currentTimeMillis() - lastUserTouchMs() > USER_TOUCH_WINDOW_MS) {
                com.agupta07505.smartisland.util.VibrationHistory.recordSuppressed(
                    if (expanded) "île Expand" else "île Collapse",
                    "automatique sans toucher"
                )
                return@LaunchedEffect
            }
            IslandHaptics.play(
                hapticContext,
                HapticStrength.fromId(wiring.view.settings.hapticStrength),
                if (expanded) HapticKind.Expand else HapticKind.Collapse
            )
        }
    }
}

/** Finds out once whether Compose already scales its animations by the system animator scale. */
@Composable
internal fun AnimScaleProbeEffect() {
    // Does Compose already carry the system animator scale into its animations?
    LaunchedEffect(Unit) {
        val carried = coroutineContext[MotionDurationScale]
        SystemAnimScale.composeAppliesScale = carried != null
    }
}

@Composable
internal fun MergeTouchHapticEffect(
    layout: IslandLayout,
    secondary: IslandSecondary,
    wiring: IslandWiring,
    lastUserTouchMs: () -> Long = { System.currentTimeMillis() }
) {
    val hapticContext = LocalContext.current
    // light tick when the merging cutouts first touch, follows the haptic strength setting
    val mergeSecondary by rememberUpdatedState(secondary)
    val mergeLayout by rememberUpdatedState(layout)
    LaunchedEffect(Unit) {
        var previous = 0f
        snapshotFlow { mergeSecondary.merge.anim.value }.collect { now ->
            // BUG-020 (1.11.61) : non gaté pendant un gel (le tick
            // de fusion doit rester), émissions comptées en
            // diagnostic pour l'écarter ou le nommer proprement.
            com.agupta07505.smartisland.util.BatteryDiagnostics
                .onSnapshotFlowEmission(
                    com.agupta07505.smartisland.util
                        .SnapshotFlowProbe.MergeHaptic
                )
            val contact = mergeContactFraction(
                (mergeLayout.animatedXOffset - mergeSecondary.offsets.state.value).value,
                mergeLayout.safeWidth.value,
                mergeSecondary.anims.bubbleWidth.value.value
            )
            // Issue #44 : le tick de fusion ne part que sous le
            // doigt ; une fusion automatique ne vibre pas seule.
            if (!wiring.view.expanded && !SystemAnimScale.animationsOff() &&
                System.currentTimeMillis() - lastUserTouchMs() <= USER_TOUCH_WINDOW_MS &&
                mergeTouchCrossed(previous, now, contact)
            ) {
                IslandHaptics.play(hapticContext, HapticStrength.fromId(wiring.view.settings.hapticStrength),
                    HapticKind.Merge)
            }
            previous = now
        }
    }
}
