/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Idée 57 (1.9.0) : édition visuelle commune, en section BÊTA séparée.
 * Miai aime la configuration actuelle, gestes compris : rien n'est
 * remplacé ni retiré. Cette section écrit dans les mêmes réglages que
 * les sections actuelles (île, éléments, panneaux, bande), donc les
 * deux vues restent cohérentes et le choix de la section à garder se
 * fera plus tard, après essai. Canvas dans l'app, aucune fenêtre
 * overlay nouvelle : tactile et batterie inchangés hors de cet écran.
 * Glisser pour déplacer, pincer pour la taille, guides d'alignement
 * magnétiques, curseurs précis, annulation de session, défauts par
 * cible. Limites dites : taille des panneaux automatique (témoin
 * d'opacité), bande fine non tactile (bord/alignement/écarts).
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.FloatingElement
import com.agupta07505.smartisland.model.OneHandSide
import com.agupta07505.smartisland.model.StatsStripAlignment
import com.agupta07505.smartisland.model.StatsStripEdge
import com.agupta07505.smartisland.model.StatsStripSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SliderSettingItem
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed interface VisualTarget {
    data object Island : VisualTarget
    data class Element(val id: String) : VisualTarget
    data object Panels : VisualTarget
    data object Stats : VisualTarget
    data object IslandControl : VisualTarget
    data object OneHand : VisualTarget
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualEditorBetaSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository,
    editing: EditingProfile?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val islandSettings = editing?.settings ?: settings
    val islandRepository = editing?.repository ?: repository
    val landscape = editing?.mode?.landscape == true

    LaunchedEffect(Unit) {
        ElementsStore.load(context)
        ToolsStore.load(context)
    }
    val elementsSettings by ElementsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()

    var target by remember { mutableStateOf<VisualTarget>(VisualTarget.Island) }
    var snapped by remember { mutableStateOf(false) }

    // Instantané de session : le filet de sécurité de la bêta.
    val sessionIsland = remember { islandSettings }
    val sessionElements = remember { ElementsStore.load(context).elements }
    val sessionTools = remember { ToolsStore.load(context) }

    val selectedElement = (target as? VisualTarget.Element)?.let { chosen ->
        elementsSettings.elements.firstOrNull { it.id == chosen.id }
    }

    fun saveElement(element: FloatingElement) {
        ElementsStore.save(context, elementsSettings.withElement(element))
    }

    fun saveIsland(width: Float, height: Float, x: Float, y: Float) {
        scope.launch {
            if (landscape) {
                islandRepository.setLandscapePillGeometry(width, height, x, y)
            } else {
                islandRepository.setPosition(width, height, x, y)
            }
        }
    }

    val islandWidth = if (landscape) islandSettings.landscapeWidth else islandSettings.width
    val islandHeight = if (landscape) islandSettings.landscapeHeight else islandSettings.height
    val islandX = if (landscape) islandSettings.landscapeXOffset else islandSettings.xOffset
    val islandY = if (landscape) islandSettings.landscapeYOffset else islandSettings.yOffset
    val islandOpacity = if (landscape) islandSettings.landscapeOpacity else islandSettings.opacity

    fun applyTransform(panDp: Offset, zoom: Float, canvasWidthDp: Float, canvasHeightDp: Float) {
        snapped = false
        when (val current = target) {
            VisualTarget.Island -> {
                var nextX = (islandX + panDp.x).coerceIn(-300f, 300f)
                if (abs(nextX) < 5f) {
                    nextX = 0f
                    snapped = true
                }
                saveIsland(
                    (islandWidth * zoom).coerceIn(76f, 180f),
                    (islandHeight * zoom).coerceIn(24f, 60f),
                    nextX,
                    (islandY + panDp.y).coerceIn(0f, if (landscape) 240f else 80f)
                )
            }
            is VisualTarget.Element -> {
                val element = selectedElement ?: return
                var nextX = element.xPercent + panDp.x / canvasWidthDp * 100f
                var nextY = element.yPercent + panDp.y / canvasHeightDp * 100f
                if (abs(nextX - 50f) < 2f) {
                    nextX = 50f
                    snapped = true
                }
                if (abs(nextY - 50f) < 2f) {
                    nextY = 50f
                    snapped = true
                }
                saveElement(
                    element.copy(
                        xPercent = nextX.coerceIn(0f, 100f),
                        yPercent = nextY.coerceIn(0f, 100f),
                        widthDp = (element.widthDp * zoom).coerceIn(20f, 320f),
                        heightDp = (element.heightDp * zoom).coerceIn(20f, 320f)
                    )
                )
            }
            VisualTarget.Panels -> {
                if (zoom != 1f) {
                    ToolsStore.save(
                        context,
                        tools.copy(
                            globalPanelOpacityPercent =
                                (tools.globalPanelOpacityPercent * zoom).coerceIn(40f, 100f)
                        )
                    )
                }
            }
            VisualTarget.Stats -> {
                val strip = tools.statsStrip
                val nextEdgeOffset = (strip.edgeOffsetDp + when (strip.edge) {
                    StatsStripEdge.Top -> panDp.y
                    StatsStripEdge.Bottom -> -panDp.y
                }).coerceIn(0f, 240f)
                val alignment = when {
                    panDp.x < -6f -> StatsStripAlignment.Start
                    panDp.x > 6f -> StatsStripAlignment.End
                    else -> strip.alignment
                }
                ToolsStore.save(
                    context,
                    tools.copy(
                        statsStrip = strip.withoutFreePosition().copy(
                            edgeOffsetDp = nextEdgeOffset,
                            alignment = alignment,
                            textSizeSp = (strip.textSizeSp * zoom).coerceIn(9f, 16f)
                        )
                    )
                )
            }
            VisualTarget.IslandControl -> {
                val startX = if (tools.islandControlXPercent < 0f) 50f
                else tools.islandControlXPercent
                val startY = if (tools.islandControlYPercent < 0f) 88f
                else tools.islandControlYPercent
                var nextX = startX + panDp.x / canvasWidthDp * 100f
                if (abs(nextX - 50f) < 2f) {
                    nextX = 50f
                    snapped = true
                }
                ToolsStore.save(
                    context,
                    tools.copy(
                        islandControlXPercent = nextX.coerceIn(0f, 100f),
                        islandControlYPercent =
                            (startY + panDp.y / canvasHeightDp * 100f).coerceIn(0f, 100f)
                    )
                )
            }
            VisualTarget.OneHand -> {
                val startX = if (tools.oneHandPadXPercent < 0f) {
                    if (tools.oneHandSide == OneHandSide.Right) 82f else 18f
                } else {
                    tools.oneHandPadXPercent
                }
                val startY = if (tools.oneHandPadYPercent < 0f) 78f
                else tools.oneHandPadYPercent
                ToolsStore.save(
                    context,
                    tools.copy(
                        oneHandPadXPercent =
                            (startX + panDp.x / canvasWidthDp * 100f).coerceIn(0f, 100f),
                        oneHandPadYPercent =
                            (startY + panDp.y / canvasHeightDp * 100f).coerceIn(0f, 100f),
                        oneHandSizeDp = (tools.oneHandSizeDp * zoom).coerceIn(104f, 176f)
                    )
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SettingsDescription(stringResource(R.string.visual_editor_desc))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = target == VisualTarget.Island,
                onClick = { target = VisualTarget.Island },
                label = { Text(stringResource(R.string.visual_editor_target_island)) }
            )
            elementsSettings.elements.forEach { element ->
                FilterChip(
                    selected = (target as? VisualTarget.Element)?.id == element.id,
                    onClick = { target = VisualTarget.Element(element.id) },
                    label = {
                        Text(element.name.ifBlank { element.type.name })
                    }
                )
            }
            FilterChip(
                selected = target == VisualTarget.Panels,
                onClick = { target = VisualTarget.Panels },
                label = { Text(stringResource(R.string.visual_editor_target_panels)) }
            )
            FilterChip(
                selected = target == VisualTarget.Stats,
                onClick = { target = VisualTarget.Stats },
                label = { Text(stringResource(R.string.visual_editor_target_stats)) }
            )
            FilterChip(
                selected = target == VisualTarget.IslandControl,
                onClick = { target = VisualTarget.IslandControl },
                label = { Text(stringResource(R.string.visual_editor_target_control)) }
            )
            FilterChip(
                selected = target == VisualTarget.OneHand,
                onClick = { target = VisualTarget.OneHand },
                label = { Text(stringResource(R.string.visual_editor_target_onehand)) }
            )
        }
        if (elementsSettings.elements.isEmpty()) {
            SettingsDescription(stringResource(R.string.visual_editor_no_element))
        }

        // Canvas téléphone : aperçu de toutes les surfaces, cible
        // choisie déplaçable au doigt, guides au centre.
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (landscape) 1.7f else 0.52f)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(28.dp)
                )
        ) {
            val canvasWidthDp = maxWidth.value
            val canvasHeightDp = maxHeight.value
            val density = LocalDensity.current
            val scale = canvasWidthDp / 360f
            val apply by rememberUpdatedState(
                newValue = { pan: Offset, zoom: Float ->
                    applyTransform(
                        Offset(
                            pan.x / density.density / scale,
                            pan.y / density.density / scale
                        ),
                        zoom,
                        canvasWidthDp,
                        canvasHeightDp
                    )
                }
            )

            // Guides d'alignement.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(if (snapped) 2.dp else 1.dp)
                    .fillMaxHeight()
                    .background(
                        MaterialTheme.colorScheme.primary.copy(
                            alpha = if (snapped) 0.7f else 0.18f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .height(if (snapped) 2.dp else 1.dp)
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.primary.copy(
                            alpha = if (snapped) 0.7f else 0.18f
                        )
                    )
            )

            @Composable
            fun Shape(
                chosen: Boolean,
                centerXFraction: Float,
                centerYFraction: Float,
                widthDp: Float,
                heightDp: Float,
                label: String,
                alpha: Float = 1f,
                corner: Float = 16f
            ) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (centerXFraction * canvasWidthDp * density.density -
                                    widthDp * scale * density.density / 2f).roundToInt(),
                                (centerYFraction * canvasHeightDp * density.density -
                                    heightDp * scale * density.density / 2f).roundToInt()
                            )
                        }
                        .size((widthDp * scale).dp, (heightDp * scale).dp)
                        .alpha(alpha.coerceIn(0.15f, 1f))
                        .clip(RoundedCornerShape((corner * scale).dp))
                        .background(
                            if (chosen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            }
                        )
                        .border(
                            if (chosen) 2.dp else 1.dp,
                            if (chosen) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            RoundedCornerShape((corner * scale).dp)
                        )
                        .then(
                            if (chosen) {
                                Modifier.pointerInput(target) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        apply(pan, zoom)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }

            Shape(
                chosen = target == VisualTarget.Island,
                centerXFraction = 0.5f + islandX / 360f,
                centerYFraction = (islandY + islandHeight / 2f) / 800f,
                widthDp = islandWidth,
                heightDp = islandHeight,
                label = stringResource(R.string.visual_editor_target_island),
                alpha = islandOpacity,
                corner = islandSettings.cornerRadius
            )
            elementsSettings.elements.forEach { element ->
                Shape(
                    chosen = (target as? VisualTarget.Element)?.id == element.id,
                    centerXFraction = element.xPercent / 100f,
                    centerYFraction = element.yPercent / 100f,
                    widthDp = element.widthDp,
                    heightDp = element.heightDp,
                    label = element.name.ifBlank { element.type.name },
                    alpha = element.opacityPercent / 100f
                )
            }
            Shape(
                chosen = target == VisualTarget.Panels,
                centerXFraction = 0.5f,
                centerYFraction = 0.42f,
                widthDp = 300f,
                heightDp = 190f,
                label = stringResource(R.string.visual_editor_target_panels),
                alpha = tools.globalPanelOpacityPercent / 100f,
                corner = 28f
            )
            val strip = tools.statsStrip
            Shape(
                chosen = target == VisualTarget.Stats,
                centerXFraction = if (strip.hasFreePosition) {
                    0.12f + strip.freeXPercent / 100f * 0.76f
                } else when (strip.alignment) {
                    StatsStripAlignment.Start -> 0.22f
                    StatsStripAlignment.Center -> 0.5f
                    StatsStripAlignment.End -> 0.78f
                },
                centerYFraction = if (strip.hasFreePosition) {
                    0.03f + strip.freeYPercent / 100f * 0.94f
                } else when (strip.edge) {
                    StatsStripEdge.Top -> (strip.edgeOffsetDp + 14f) / 800f
                    StatsStripEdge.Bottom -> 1f - (strip.edgeOffsetDp + 14f) / 800f
                },
                widthDp = 190f,
                heightDp = 28f,
                label = stringResource(R.string.visual_editor_target_stats),
                corner = 14f
            )
            Shape(
                chosen = target == VisualTarget.IslandControl,
                centerXFraction = (if (tools.islandControlXPercent < 0f) 50f
                else tools.islandControlXPercent) / 100f,
                centerYFraction = (if (tools.islandControlYPercent < 0f) 88f
                else tools.islandControlYPercent) / 100f,
                widthDp = 240f,
                heightDp = 64f,
                label = stringResource(R.string.visual_editor_target_control),
                corner = 24f
            )
            Shape(
                chosen = target == VisualTarget.OneHand,
                centerXFraction = (if (tools.oneHandPadXPercent < 0f) {
                    if (tools.oneHandSide == OneHandSide.Right) 82f else 18f
                } else {
                    tools.oneHandPadXPercent
                }) / 100f,
                centerYFraction = (if (tools.oneHandPadYPercent < 0f) 78f
                else tools.oneHandPadYPercent) / 100f,
                widthDp = tools.oneHandSizeDp,
                heightDp = tools.oneHandSizeDp * 0.72f,
                label = stringResource(R.string.visual_editor_target_onehand),
                corner = 24f
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (val current = target) {
                        VisualTarget.Island -> {
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_width),
                                value = islandWidth,
                                range = 76f..180f,
                                onValueChange = {
                                    saveIsland(it, islandHeight, islandX, islandY)
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_height),
                                value = islandHeight,
                                range = 24f..60f,
                                onValueChange = {
                                    saveIsland(islandWidth, it, islandX, islandY)
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_x),
                                value = islandX,
                                range = -180f..180f,
                                onValueChange = {
                                    saveIsland(islandWidth, islandHeight, it, islandY)
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_y),
                                value = islandY,
                                range = 0f..(if (landscape) 240f else 80f),
                                onValueChange = {
                                    saveIsland(islandWidth, islandHeight, islandX, it)
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_opacity),
                                value = islandOpacity * 100f,
                                range = 20f..100f,
                                suffix = "%",
                                onValueChange = { percent ->
                                    scope.launch {
                                        if (landscape) {
                                            islandRepository.setLandscapeOpacity(percent / 100f)
                                        } else {
                                            islandRepository.setOpacity(percent / 100f)
                                        }
                                    }
                                }
                            )
                            if (!landscape) {
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_corner),
                                    value = islandSettings.cornerRadius,
                                    range = 8f..40f,
                                    onValueChange = { radius ->
                                        scope.launch {
                                            islandRepository.setCornerRadius(radius)
                                        }
                                    }
                                )
                            }
                        }
                        is VisualTarget.Element -> {
                            val element = selectedElement
                            if (element != null) {
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_width),
                                    value = element.widthDp,
                                    range = 20f..320f,
                                    onValueChange = {
                                        saveElement(element.copy(widthDp = it))
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_height),
                                    value = element.heightDp,
                                    range = 20f..320f,
                                    onValueChange = {
                                        saveElement(element.copy(heightDp = it))
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_x),
                                    value = element.xPercent,
                                    range = 0f..100f,
                                    suffix = "%",
                                    onValueChange = {
                                        saveElement(element.copy(xPercent = it))
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_y),
                                    value = element.yPercent,
                                    range = 0f..100f,
                                    suffix = "%",
                                    onValueChange = {
                                        saveElement(element.copy(yPercent = it))
                                    }
                                )
                                SliderSettingItem(
                                    label = stringResource(R.string.visual_editor_opacity),
                                    value = element.opacityPercent,
                                    range = 15f..100f,
                                    suffix = "%",
                                    onValueChange = {
                                        saveElement(element.copy(opacityPercent = it))
                                    }
                                )
                            }
                        }
                        VisualTarget.Panels -> {
                            SettingsDescription(
                                stringResource(R.string.visual_editor_panels_note)
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_opacity),
                                value = tools.globalPanelOpacityPercent,
                                range = 40f..100f,
                                suffix = "%",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(globalPanelOpacityPercent = it)
                                    )
                                }
                            )
                        }
                        VisualTarget.Stats -> {
                            SettingsDescription(
                                stringResource(R.string.visual_editor_stats_note)
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatsStripEdge.entries.forEach { edge ->
                                    FilterChip(
                                        selected = tools.statsStrip.edge == edge,
                                        onClick = {
                                            ToolsStore.save(
                                                context,
                                                tools.copy(
                                                    statsStrip = tools.statsStrip.copy(edge = edge)
                                                )
                                            )
                                        },
                                        label = { Text(edge.name) }
                                    )
                                }
                                StatsStripAlignment.entries.forEach { alignment ->
                                    FilterChip(
                                        selected = tools.statsStrip.alignment == alignment,
                                        onClick = {
                                            ToolsStore.save(
                                                context,
                                                tools.copy(
                                                    statsStrip = tools.statsStrip.copy(
                                                        alignment = alignment
                                                    )
                                                )
                                            )
                                        },
                                        label = { Text(alignment.name) }
                                    )
                                }
                            }
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_y),
                                value = tools.statsStrip.edgeOffsetDp,
                                range = 0f..240f,
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(
                                            statsStrip = tools.statsStrip.copy(edgeOffsetDp = it)
                                        )
                                    )
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_text_size),
                                value = tools.statsStrip.textSizeSp,
                                range = 9f..16f,
                                suffix = "sp",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(
                                            statsStrip = tools.statsStrip.copy(textSizeSp = it)
                                        )
                                    )
                                }
                            )
                        }
                        VisualTarget.IslandControl -> {
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_x),
                                value = if (tools.islandControlXPercent < 0f) 50f
                                else tools.islandControlXPercent,
                                range = 0f..100f,
                                suffix = "%",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(islandControlXPercent = it)
                                    )
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_y),
                                value = if (tools.islandControlYPercent < 0f) 88f
                                else tools.islandControlYPercent,
                                range = 0f..100f,
                                suffix = "%",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(islandControlYPercent = it)
                                    )
                                }
                            )
                        }
                        VisualTarget.OneHand -> {
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_width),
                                value = tools.oneHandSizeDp,
                                range = 104f..176f,
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(oneHandSizeDp = it)
                                    )
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_x),
                                value = if (tools.oneHandPadXPercent < 0f) {
                                    if (tools.oneHandSide == OneHandSide.Right) 82f else 18f
                                } else {
                                    tools.oneHandPadXPercent
                                },
                                range = 0f..100f,
                                suffix = "%",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(oneHandPadXPercent = it)
                                    )
                                }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.visual_editor_y),
                                value = if (tools.oneHandPadYPercent < 0f) 78f
                                else tools.oneHandPadYPercent,
                                range = 0f..100f,
                                suffix = "%",
                                onValueChange = {
                                    ToolsStore.save(
                                        context,
                                        tools.copy(oneHandPadYPercent = it)
                                    )
                                }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                when (target) {
                                    VisualTarget.Island ->
                                        saveIsland(islandWidth, islandHeight, 0f, islandY)
                                    is VisualTarget.Element -> selectedElement?.let {
                                        saveElement(it.copy(xPercent = 50f))
                                    }
                                    VisualTarget.IslandControl -> ToolsStore.save(
                                        context,
                                        tools.copy(islandControlXPercent = 50f)
                                    )
                                    VisualTarget.OneHand -> ToolsStore.save(
                                        context,
                                        tools.copy(oneHandPadXPercent = 50f)
                                    )
                                    VisualTarget.Stats -> ToolsStore.save(
                                        context,
                                        tools.copy(
                                            statsStrip = tools.statsStrip
                                                .withoutFreePosition().copy(
                                                    alignment =
                                                        StatsStripAlignment.Center
                                                )
                                        )
                                    )
                                    VisualTarget.Panels -> Unit
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.visual_editor_center)) }
                        OutlinedButton(
                            onClick = {
                                val defaults = SmartIslandSettings.Default
                                when (val current = target) {
                                    VisualTarget.Island -> {
                                        saveIsland(
                                            defaults.width, defaults.height,
                                            defaults.xOffset, defaults.yOffset
                                        )
                                        scope.launch {
                                            islandRepository.setOpacity(defaults.opacity)
                                            islandRepository.setCornerRadius(
                                                defaults.cornerRadius
                                            )
                                        }
                                    }
                                    is VisualTarget.Element -> selectedElement?.let { element ->
                                        val fresh = FloatingElement.newOfType(element.type)
                                        saveElement(
                                            element.copy(
                                                widthDp = fresh.widthDp,
                                                heightDp = fresh.heightDp,
                                                xPercent = fresh.xPercent,
                                                yPercent = fresh.yPercent,
                                                opacityPercent = fresh.opacityPercent
                                            )
                                        )
                                    }
                                    VisualTarget.Panels -> ToolsStore.save(
                                        context,
                                        tools.copy(
                                            globalPanelOpacityPercent = 96f,
                                            panelOpacityPercent = emptyMap()
                                        )
                                    )
                                    VisualTarget.Stats -> ToolsStore.save(
                                        context,
                                        tools.copy(
                                            statsStrip = StatsStripSettings.Default.copy(
                                                enabled = tools.statsStrip.enabled,
                                                items = tools.statsStrip.items
                                            )
                                        )
                                    )
                                    VisualTarget.IslandControl -> ToolsStore.save(
                                        context,
                                        tools.copy(
                                            islandControlXPercent = -1f,
                                            islandControlYPercent = -1f
                                        )
                                    )
                                    VisualTarget.OneHand -> ToolsStore.save(
                                        context,
                                        tools.copy(
                                            oneHandSizeDp = 136f,
                                            oneHandPadXPercent = -1f,
                                            oneHandPadYPercent = -1f
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.visual_editor_defaults)) }
                    }
                    OutlinedButton(
                        onClick = {
                            // Restaure la géométrie de session seulement,
                            // sans écraser le reste des réglages.
                            scope.launch {
                                if (landscape) {
                                    islandRepository.setLandscapePillGeometry(
                                        sessionIsland.landscapeWidth,
                                        sessionIsland.landscapeHeight,
                                        sessionIsland.landscapeXOffset,
                                        sessionIsland.landscapeYOffset
                                    )
                                    islandRepository.setLandscapeOpacity(
                                        sessionIsland.landscapeOpacity
                                    )
                                } else {
                                    islandRepository.setPosition(
                                        sessionIsland.width, sessionIsland.height,
                                        sessionIsland.xOffset, sessionIsland.yOffset
                                    )
                                    islandRepository.setOpacity(sessionIsland.opacity)
                                    islandRepository.setCornerRadius(
                                        sessionIsland.cornerRadius
                                    )
                                }
                            }
                            val restoredElements = elementsSettings.copy(
                                elements = elementsSettings.elements.map { element ->
                                    sessionElements.firstOrNull { it.id == element.id }
                                        ?.let { saved ->
                                            element.copy(
                                                widthDp = saved.widthDp,
                                                heightDp = saved.heightDp,
                                                xPercent = saved.xPercent,
                                                yPercent = saved.yPercent,
                                                opacityPercent = saved.opacityPercent
                                            )
                                        } ?: element
                                }
                            )
                            ElementsStore.save(context, restoredElements)
                            ToolsStore.save(
                                context,
                                tools.copy(
                                    globalPanelOpacityPercent =
                                        sessionTools.globalPanelOpacityPercent,
                                    panelOpacityPercent = sessionTools.panelOpacityPercent,
                                    statsStrip = sessionTools.statsStrip,
                                    islandControlXPercent =
                                        sessionTools.islandControlXPercent,
                                    islandControlYPercent =
                                        sessionTools.islandControlYPercent,
                                    oneHandSizeDp = sessionTools.oneHandSizeDp,
                                    oneHandPadXPercent = sessionTools.oneHandPadXPercent,
                                    oneHandPadYPercent = sessionTools.oneHandPadYPercent
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.visual_editor_undo_session)) }
                }
            }
        }
    }
}
