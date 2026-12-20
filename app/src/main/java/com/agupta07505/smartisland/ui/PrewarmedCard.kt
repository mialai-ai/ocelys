/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext

/** Composes and measures [content] whether or not it is shown. */
@Composable
internal fun PrewarmedCard(
    placed: () -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    SubcomposeLayout(modifier = modifier) { constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = subcompose(Unit, content).map { it.measure(loose) }
        val width = (placeables.maxOfOrNull { it.width } ?: 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            if (placed()) placeables.forEach { it.place(0, 0) }
        }
    }
}

internal val LocalCardShown = compositionLocalOf { true }

internal val LocalExpandedAlpha = compositionLocalOf<(() -> Float)?> { null }

internal val LocalSwapActionsAlpha = compositionLocalOf<(() -> Float)?> { null }

@Composable
internal fun rememberScreenInteractive(): Boolean {
    val context = LocalContext.current
    var on by remember {
        mutableStateOf(
            com.agupta07505.smartisland.util.ScreenPowerState
                .isInteractiveDisplay(context)
        )
    }
    DisposableEffect(context) {
        // Batterie (1.11.5) : état réel de l'affichage, AOD compris
        // (DOZE = non interactif), sans sondage.
        val watcher = com.agupta07505.smartisland.util.ScreenPowerWatcher(context) { interactive ->
            on = interactive
        }
        watcher.start()
        on = watcher.interactive
        onDispose { watcher.stop() }
    }
    return on
}
