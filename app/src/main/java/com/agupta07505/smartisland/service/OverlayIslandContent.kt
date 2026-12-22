/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.content.res.Configuration
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import com.agupta07505.smartisland.ui.IslandViewModel
import com.agupta07505.smartisland.ui.OverlayIsland
import com.agupta07505.smartisland.ui.expanded.LocalReorderPinnedApps
import com.agupta07505.smartisland.ui.islandTextFamily
import com.agupta07505.smartisland.util.CameraCutoutDetector
import com.agupta07505.smartisland.util.CutoutAdjust

/**
 * Compose content of the island window: the island's font, the fade and ring shown while a cutout slider is dragged
 * in settings, and [OverlayIsland] itself. Whatever the window's owner decides comes in as a parameter, so nothing
 * is read from the service. [statusBarHeight] is a function so it is read during composition, as it was when this
 * sat in the service
 */
@Composable
internal fun OverlayIslandContent(
    context: Context,
    viewModel: IslandViewModel,
    statusBarHeight: () -> Float,
    launcher: OverlayAppLauncher,
    onReorderPinnedApps: (List<String>) -> Unit,
    onOpenNotificationShade: () -> Unit,
) {
    // BUG-020 bissection coupure 10 (diagnostic seulement, 0 hors
    // diagnostic = comportement normal) : rien n'est composé dans la
    // fenêtre île et elle est forcée non tactile le temps de la
    // mesure, donc aucun blocage du tactile ni du retour aux
    // réglages (icône de l'app). Le drapeau n'est retiré que s'il a
    // été ajouté ici : au repos le service le pose déjà (relais).
    val cutWindowEmpty = com.agupta07505.smartisland.util.BatteryDiagnostics.bisectCuts() and
        com.agupta07505.smartisland.util.BisectCut.WindowEmpty.bit != 0
    val rootView = LocalView.current
    var addedNoTouch by remember { mutableStateOf(false) }
    SideEffect {
        val params = rootView.layoutParams as? WindowManager.LayoutParams
            ?: return@SideEffect
        val hasNoTouch = params.flags and
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
        val windowManager = context.getSystemService(
            Context.WINDOW_SERVICE) as? WindowManager ?: return@SideEffect
        when {
            cutWindowEmpty && !hasNoTouch -> {
                params.flags = params.flags or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                addedNoTouch = true
                rootView.post {
                    if (rootView.isAttachedToWindow) {
                        runCatching { windowManager.updateViewLayout(rootView, params) }
                    }
                }
            }
            !cutWindowEmpty && addedNoTouch && hasNoTouch -> {
                params.flags = params.flags and
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                addedNoTouch = false
                rootView.post {
                    if (rootView.isAttachedToWindow) {
                        runCatching { windowManager.updateViewLayout(rootView, params) }
                    }
                }
            }
        }
    }
    if (cutWindowEmpty) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }
    val fontSettings by viewModel.settings.collectAsState()
    val islandFont = remember(
        fontSettings.islandFont, fontSettings.fontMixEnabled,
        fontSettings.fontMixLight, fontSettings.fontMixRegular, fontSettings.fontMixMedium
    ) {
        // 1 font, or up to 3 mixed by weight (Settings > Island font > Mix fonts)
        islandTextFamily(context, fontSettings)
    }
    CompositionLocalProvider(LocalReorderPinnedApps provides onReorderPinnedApps) {
        ProvideTextStyle(TextStyle(fontFamily = islandFont)) {
            // settings screen: a cutout slider is dragged, the island fades and the hole is ringed
            val cutoutAdjusting by CutoutAdjust.dragging.collectAsState()
            val adjustAlpha by animateFloatAsState(
                if (cutoutAdjusting) CutoutAdjust.ISLAND_ALPHA else 1f, tween(150), label = "cutoutAdjust"
            )
            val adjustConfig = LocalConfiguration.current
            val adjustView = LocalView.current
            val adjustHole = if (cutoutAdjusting) {
                CameraCutoutDetector.areaFor(
                    fontSettings, CameraCutoutDetector.detect(context),
                    adjustConfig.orientation == Configuration.ORIENTATION_LANDSCAPE,
                    adjustConfig.screenWidthDp.toFloat(), assumeCentre = true
                )
            } else null
            Box(
                modifier = Modifier
                    .drawWithContent {
                        com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(
                            com.agupta07505.smartisland.util.IslandLayer.RootWindowDraw)
                        drawContent()
                        if (adjustHole != null) {
                            val origin = IntArray(2).also { adjustView.getLocationOnScreen(it) }
                            val d = density
                            val centre = Offset(
                                adjustConfig.screenWidthDp * d / 2f + adjustHole.centreXDp * d - origin[0],
                                (adjustHole.topDp + adjustHole.heightDp / 2f) * d - origin[1]
                            )
                            drawCircle(
                                color = Color(0xFF4FC3F7), radius = maxOf(adjustHole.widthDp,
                                    adjustHole.heightDp) / 2f * d + 3f * d,
                                center = centre, style = Stroke(width = 2f * d)
                            )
                        }
                    }
                    .graphicsLayer {
                        com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(
                            com.agupta07505.smartisland.util.IslandLayer.RootWindowLayer)
                        alpha = adjustAlpha
                    }
            ) {
                OverlayIsland(
                    viewModel = viewModel,
                    statusBarHeight = statusBarHeight(),
                    onOpenNotification = { notification -> launcher.openNotification(notification) },
                    onLaunchApp = { packageName -> launcher.launchApp(packageName) },
                    onAppAction = { packageName, action -> launcher.launchAppAction(packageName, action) },
                    onOpenFloatingWindow = { launcher.openCurrentNotificationInFloatingWindow() },
                    onOpenNotificationShade = onOpenNotificationShade,
                    // BUG-023 (île toujours décalée vers la droite,
                    // fusion de 2 activités suspectée) : la fenêtre
                    // visuelle est pleine largeur depuis la 1.1.4
                    // (correctif BUG-012 île réduite coupée), donc
                    // les offsets sont toujours relatifs au centre
                    // de l'écran. Avant, ils restaient relatifs au
                    // centre du groupe pilule + bulle quand la
                    // région tactile par réflexion était
                    // indisponible : dès qu'une seconde activité
                    // ajoutait la bulle, la pilule principale se
                    // décalait de (écart + cercle) / 2 à l'opposé
                    // de la bulle, fusionnée ou non, et le décalage
                    // x réglé était ignoré. La région tactile ne
                    // concerne plus que le relais borné (BUG-021),
                    // pas la géométrie dessinée.
                    isFullWidth = true
                )
            }
        }
    }
}
