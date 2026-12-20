/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Retour visuel au choix (idée 36), dans Panneaux et actions à côté
 * des gestes deux doigts et des motifs haptiques : style commun
 * optionnel (pilule classique, anneau halo, points rebond, onde,
 * aucun), aperçu animé de chaque style sans changer le réglage,
 * exceptions par famille et par surface deux doigts, badges de
 * portée et valeur effective. Sans style commun choisi, chaque
 * famille garde son réglage d'avant (migration sans perte).
 */

package com.agupta07505.smartisland.ui.sections

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureZone
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.model.TwoFingerSurfaceKey
import com.agupta07505.smartisland.service.EdgeGestureFeedback
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.search.searchAnchor
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun feedbackStyleLabel(style: GestureAnimation): String =
    stringResource(
        when (style) {
            GestureAnimation.NONE -> R.string.gesture_animation_none
            GestureAnimation.CLASSIC -> R.string.gesture_animation_classic
            GestureAnimation.HALO -> R.string.gesture_animation_halo
            GestureAnimation.BOUNCE -> R.string.gesture_animation_bounce
            GestureAnimation.WAVE -> R.string.gesture_animation_wave
        }
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VisualFeedbackCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ElementsStore.load(context)
    }
    val edgeSettings by EdgeGestureStore.settings
        .collectAsStateWithLifecycle()
    val elementsSettings by ElementsStore.settings
        .collectAsStateWithLifecycle()
    val feedback = tools.visualFeedback
    val accentColor = MaterialTheme.colorScheme.primary
    val accent = accentColor.toArgb()

    // Aperçu local : ne mute jamais l'état vivant.
    var previewStyle by remember {
        mutableStateOf(feedback.globalStyle ?: GestureAnimation.HALO)
    }
    var previewRun by remember { mutableIntStateOf(0) }
    val reducedMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) <= 0f
    }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(previewStyle, previewRun) {
        if (previewStyle == GestureAnimation.NONE) {
            progress.snapTo(0f)
        } else if (reducedMotion) {
            // Animations réduites du système : marque fixe, aucun mouvement.
            progress.snapTo(0.35f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(650))
        }
    }

    fun legacyFor(family: FeedbackFamily): GestureAnimation = when (family) {
        FeedbackFamily.Edge -> edgeSettings.animation
        FeedbackFamily.Elements -> elementsSettings.activationAnimation
        // Deux doigts : sans style commun, le style de la surface hôte.
        FeedbackFamily.TwoFinger -> edgeSettings.animation
        FeedbackFamily.Island -> GestureAnimation.NONE
    }

    CollapsibleCard(
        title = stringResource(R.string.visual_feedback_title),
        stateKey = "tools.visualFeedback",
        searchKeyPrefix = "tools.visualFeedback",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .searchAnchor("tools.visualFeedback"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsDescription(
                stringResource(R.string.visual_feedback_desc)
            )
            if (feedback.globalStyle == null) {
                SettingsDescription(
                    stringResource(R.string.visual_feedback_unset)
                )
            }

            SettingsGroupTitle(
                stringResource(R.string.visual_feedback_global)
            )
            ScopeBadge(
                isException = null,
                effectiveValue = feedback.globalStyle?.let {
                    feedbackStyleLabel(it)
                }
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GestureAnimation.entries.forEach { style ->
                    FilterChip(
                        selected = feedback.globalStyle == style,
                        onClick = {
                            update(
                                tools.copy(
                                    visualFeedback = feedback
                                        .withGlobalStyle(style)
                                )
                            )
                            previewStyle = style
                            previewRun++
                            EdgeGestureFeedback.showPreview(
                                context, style, accent
                            )
                        },
                        label = { Text(feedbackStyleLabel(style)) }
                    )
                }
            }
            if (feedback.globalStyle != null) {
                TextButton(
                    onClick = {
                        update(
                            tools.copy(
                                visualFeedback = feedback
                                    .withGlobalStyle(null)
                            )
                        )
                    }
                ) {
                    Text(
                        stringResource(
                            R.string.visual_feedback_clear_global
                        )
                    )
                }
            }

            SettingsGroupTitle(
                stringResource(R.string.visual_feedback_preview_title)
            )
            SettingsDescription(
                stringResource(R.string.visual_feedback_preview_desc)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GestureAnimation.entries.forEach { style ->
                    FilterChip(
                        selected = previewStyle == style,
                        onClick = {
                            previewStyle = style
                            previewRun++
                            EdgeGestureFeedback.showPreview(
                                context, style, accent
                            )
                        },
                        label = { Text(feedbackStyleLabel(style)) }
                    )
                }
            }
            Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val p = progress.value
                val alpha = (1f - p).coerceIn(0f, 1f)
                when (previewStyle) {
                    GestureAnimation.NONE -> drawCircle(
                        accentColor.copy(alpha = 0.35f),
                        10.dp.toPx(), Offset(cx, cy)
                    )
                    GestureAnimation.CLASSIC -> {
                        val halfW = (30f + 70f * p).dp.toPx()
                        val halfH = (16f - 4f * p).dp.toPx()
                        drawRoundRect(
                            accentColor.copy(alpha = alpha * 0.85f),
                            topLeft = Offset(cx - halfW, cy - halfH),
                            size = Size(halfW * 2, halfH * 2),
                            cornerRadius = CornerRadius(halfH, halfH)
                        )
                    }
                    GestureAnimation.HALO -> {
                        drawCircle(
                            accentColor.copy(alpha = alpha),
                            (14f + 26f * p).dp.toPx(), Offset(cx, cy),
                            style = Stroke(width = (5f - 3f * p).dp.toPx())
                        )
                        drawCircle(
                            accentColor.copy(alpha = alpha),
                            7.dp.toPx(), Offset(cx, cy)
                        )
                    }
                    GestureAnimation.BOUNCE -> {
                        val eased = p + 0.45f *
                            sin(p * Math.PI).toFloat() * (1f - p)
                        drawCircle(
                            accentColor.copy(alpha = alpha * 0.5f),
                            (14f * (1f + 0.25f *
                                sin(p * Math.PI).toFloat())).dp.toPx(),
                            Offset(cx, cy)
                        )
                        for (i in 0 until 6) {
                            val angle = i * Math.PI / 3
                            val dist = (18f + 30f * eased).dp.toPx()
                            drawCircle(
                                accentColor.copy(alpha = alpha),
                                5.dp.toPx(),
                                Offset(
                                    cx + (dist * cos(angle)).toFloat(),
                                    cy + (dist * sin(angle)).toFloat()
                                )
                            )
                        }
                    }
                    GestureAnimation.WAVE -> {
                        for (ring in 0..2) {
                            val local = ((p - ring * 0.18f) / 0.64f)
                                .coerceIn(0f, 1f)
                            drawCircle(
                                accentColor.copy(
                                    alpha = (1f - local) * 0.9f
                                ),
                                (8f + 30f * local).dp.toPx(),
                                Offset(cx, cy),
                                style = Stroke(
                                    width = (4f - 2f * local).dp.toPx()
                                )
                            )
                        }
                        drawCircle(
                            accentColor.copy(alpha = alpha),
                            6.dp.toPx(), Offset(cx, cy)
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    previewRun++
                    EdgeGestureFeedback.showPreview(
                        context, previewStyle, accent
                    )
                },
                enabled = previewStyle != GestureAnimation.NONE,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    stringResource(
                        R.string.visual_feedback_preview_replay
                    )
                )
            }

            SettingsGroupTitle(
                stringResource(R.string.visual_feedback_exceptions)
            )
            SettingsDescription(
                stringResource(R.string.visual_feedback_exceptions_desc)
            )
            FeedbackFamily.entries.forEach { family ->
                val override = feedback.familyOverride(family)
                val effective = feedback.resolve(
                    family, legacy = legacyFor(family)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(
                            when (family) {
                                FeedbackFamily.Edge ->
                                    R.string.visual_feedback_family_edge
                                FeedbackFamily.Elements ->
                                    R.string
                                        .visual_feedback_family_elements
                                FeedbackFamily.TwoFinger ->
                                    R.string
                                        .visual_feedback_family_two_finger
                                FeedbackFamily.Island ->
                                    R.string.visual_feedback_family_island
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                    ScopeBadge(
                        isException = override != null,
                        effectiveValue = if (
                            family == FeedbackFamily.TwoFinger &&
                            override == null &&
                            feedback.globalStyle == null
                        ) {
                            stringResource(
                                R.string.visual_feedback_like_surface
                            )
                        } else {
                            feedbackStyleLabel(effective)
                        }
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = override == null,
                            onClick = {
                                update(
                                    tools.copy(
                                        visualFeedback = feedback
                                            .withFamilyOverride(
                                                family, null
                                            )
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.like_global))
                            }
                        )
                        GestureAnimation.entries.forEach { style ->
                            FilterChip(
                                selected = override == style,
                                onClick = {
                                    update(
                                        tools.copy(
                                            visualFeedback = feedback
                                                .withFamilyOverride(
                                                    family, style
                                                )
                                        )
                                    )
                                    previewStyle = style
                                    previewRun++
                                    EdgeGestureFeedback.showPreview(
                                        context, style, accent
                                    )
                                },
                                label = { Text(feedbackStyleLabel(style)) }
                            )
                        }
                    }
                }
            }
            SettingsDescription(
                stringResource(R.string.visual_feedback_island_note)
            )

            TwoFingerSurfaceFeedback(
                tools = tools,
                update = update,
                legacy = legacyFor(FeedbackFamily.TwoFinger),
                elementNames = elementsSettings.elements.map {
                    it.id to it.name
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TwoFingerSurfaceFeedback(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit,
    legacy: GestureAnimation,
    elementNames: List<Pair<String, String>>
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    val feedback = tools.visualFeedback
    var expanded by remember { mutableStateOf(false) }
    var selectedSurface by remember {
        mutableStateOf(
            TwoFingerSurfaceKey.edge(GestureZone(GestureEdge.LEFT, 1))
        )
    }
    SettingsGroupTitle(
        stringResource(R.string.visual_feedback_two_finger_surfaces)
    )
    SettingsDescription(
        stringResource(
            R.string.visual_feedback_two_finger_surfaces_desc
        )
    )
    OutlinedButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            stringResource(
                if (expanded) {
                    R.string.visual_feedback_hide_surfaces
                } else {
                    R.string.visual_feedback_show_surfaces
                }
            )
        )
    }
    if (!expanded) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GestureEdge.entries.forEach { edge ->
            (0..2).forEach { segment ->
                val key = TwoFingerSurfaceKey.edge(
                    GestureZone(edge, segment)
                )
                FilterChip(
                    selected = selectedSurface == key,
                    onClick = { selectedSurface = key },
                    label = { Text(compoundZoneLabel(edge, segment)) }
                )
            }
        }
        elementNames.forEach { (id, name) ->
            val key = TwoFingerSurfaceKey.element(id)
            FilterChip(
                selected = selectedSurface == key,
                onClick = { selectedSurface = key },
                label = {
                    Text(
                        name.ifBlank {
                            stringResource(
                                R.string.compound_step_source_element
                            )
                        }
                    )
                }
            )
        }
    }
    if (elementNames.isEmpty()) {
        SettingsDescription(
            stringResource(R.string.two_finger_no_element)
        )
    }
    val override = feedback.twoFingerSurfaceOverride(selectedSurface)
    val effective = feedback.resolve(
        FeedbackFamily.TwoFinger,
        legacy = legacy,
        specific = override
    )
    ScopeBadge(
        isException = override != null,
        effectiveValue = feedbackStyleLabel(effective)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = override == null,
            onClick = {
                update(
                    tools.copy(
                        visualFeedback = feedback
                            .withTwoFingerSurfaceOverride(
                                selectedSurface, null
                            )
                    )
                )
            },
            label = { Text(stringResource(R.string.like_global)) }
        )
        GestureAnimation.entries.forEach { style ->
            FilterChip(
                selected = override == style,
                onClick = {
                    update(
                        tools.copy(
                            visualFeedback = feedback
                                .withTwoFingerSurfaceOverride(
                                    selectedSurface, style
                                )
                        )
                    )
                    EdgeGestureFeedback.showPreview(context, style, accent)
                },
                label = { Text(feedbackStyleLabel(style)) }
            )
        }
    }
}
