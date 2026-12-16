/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Menu Démonstrations (1.0.0-refonte.8) : les cartes d'exemple de l'île
 * (héritées de Smart Island, autrefois cachées derrière les options
 * développeur) redeviennent accessibles depuis Île et l'accueil, avec des
 * démos Gestes, Actions et Apparence. Tout est simulé en mémoire : aucun
 * réglage réel n'est modifié et aucune action sensible n'est exécutée.
 * Catégorie Éléments ajoutée en 1.0.0-refonte.9 (boutons/barres, arc,
 * dock). Seule la catégorie affichée est composée, pour ne pas
 * alourdir le défilement des paramètres.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.ElementMenuStyle
import com.agupta07505.smartisland.model.ElementType
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.ActionCatalogBrowser
import com.agupta07505.smartisland.ui.actions.ActionPickerItem
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow

private enum class DemoCategory { Island, Gestures, Elements, Actions, Appearance }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DemosSection(
    settings: SmartIslandSettings,
    notificationRepository: INotificationRepository?
) {
    var categoryName by rememberSaveable { mutableStateOf(DemoCategory.Island.name) }
    val category = DemoCategory.entries.firstOrNull { it.name == categoryName }
        ?: DemoCategory.Island

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.demos_desc))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DemoCategory.entries.forEach { entry ->
                FilterChip(
                    selected = entry == category,
                    onClick = { categoryName = entry.name },
                    label = {
                        Text(
                            stringResource(
                                when (entry) {
                                    DemoCategory.Island -> R.string.demos_cat_island
                                    DemoCategory.Gestures -> R.string.demos_cat_gestures
                                    DemoCategory.Elements -> R.string.demos_cat_elements
                                    DemoCategory.Actions -> R.string.demos_cat_actions
                                    DemoCategory.Appearance -> R.string.demos_cat_appearance
                                }
                            )
                        )
                    }
                )
            }
        }
        // Chargement paresseux : seule la démo affichée est composée.
        when (category) {
            DemoCategory.Island -> DemoSection(
                settings = settings,
                notificationRepository = notificationRepository
            )
            DemoCategory.Gestures -> GestureDemoCard()
            DemoCategory.Elements -> ElementsDemoCard()
            DemoCategory.Actions -> ActionDemoCard()
            DemoCategory.Appearance -> AppearanceDemoCard(settings)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GestureDemoCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { EdgeGestureStore.load(context) }
    val gestures by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    var edgeName by rememberSaveable { mutableStateOf(GestureEdge.LEFT.name) }
    var segment by rememberSaveable { mutableIntStateOf(1) }
    var triggerName by rememberSaveable { mutableStateOf(GestureTrigger.SWIPE.name) }
    var simulations by rememberSaveable { mutableIntStateOf(0) }
    val edge = GestureEdge.entries.firstOrNull { it.name == edgeName } ?: GestureEdge.LEFT
    val trigger = GestureTrigger.entries.firstOrNull { it.name == triggerName }
        ?: GestureTrigger.SWIPE
    val zone = gestures.zone(edge, segment)
    val choice = zone.choiceFor(trigger)

    // Aperçu local de l'animation d'activation configurée (aucune action
    // réelle n'est exécutée).
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(simulations) {
        if (simulations == 0) return@LaunchedEffect
        when (gestures.animation) {
            GestureAnimation.NONE -> Unit
            GestureAnimation.CLASSIC -> {
                pulse.snapTo(0.7f); pulse.animateTo(1f, tween(220))
            }
            GestureAnimation.HALO -> {
                pulse.snapTo(1f); pulse.animateTo(1.6f, tween(180)); pulse.animateTo(1f, tween(220))
            }
            GestureAnimation.BOUNCE -> {
                pulse.snapTo(0.6f); pulse.animateTo(1.25f, tween(140)); pulse.animateTo(1f, tween(180))
            }
        }
    }

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.demos_gestures_title))
            Text(
                text = stringResource(R.string.demos_gestures_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GestureEdge.entries.forEach { entry ->
                    FilterChip(
                        selected = entry == edge,
                        onClick = { edgeName = entry.name },
                        label = { Text(stringResource(edgeLabelRes(entry))) }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..2).forEach { entry ->
                    FilterChip(
                        selected = entry == segment,
                        onClick = { segment = entry },
                        label = { Text(stringResource(segmentLabelRes(edge, entry))) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GestureTrigger.entries.forEach { entry ->
                    FilterChip(
                        selected = entry == trigger,
                        onClick = { triggerName = entry.name },
                        label = { Text(stringResource(triggerLabelRes(entry))) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .scale(pulse.value)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .border(1.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${segment + 1}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (simulations == 0) {
                            stringResource(R.string.demos_gestures_ready)
                        } else {
                            stringResource(
                                R.string.demos_gestures_result,
                                choice.label.ifBlank { gestureActionLabel(choice.action) }
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!gestures.enabled || !zone.enabled) {
                        Text(
                            text = stringResource(R.string.demos_gestures_disabled_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            FilledTonalButton(
                onClick = { simulations++ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.demos_simulate))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementsDemoCard() {
    var typeName by rememberSaveable { mutableStateOf(ElementType.FloatingButton.name) }
    var styleName by rememberSaveable { mutableStateOf(ElementMenuStyle.Radial.name) }
    var simulated by rememberSaveable { mutableStateOf(false) }
    val type = ElementType.entries.firstOrNull { it.name == typeName }
        ?: ElementType.FloatingButton
    val style = ElementMenuStyle.entries.firstOrNull { it.name == styleName }
        ?: ElementMenuStyle.Radial

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.demos_elements_title))
            Text(
                text = stringResource(R.string.demos_elements_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElementType.entries.forEach { entry ->
                    FilterChip(
                        selected = entry == type,
                        onClick = { typeName = entry.name; simulated = false },
                        label = { Text(elementTypeLabel(entry)) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    ElementMenuStyle.Radial to R.string.elements_menu_style_radial,
                    ElementMenuStyle.Grid to R.string.elements_menu_style_grid,
                    ElementMenuStyle.List to R.string.elements_menu_style_list
                ).forEach { (entry, labelRes) ->
                    FilterChip(
                        selected = entry == style,
                        onClick = { styleName = entry.name; simulated = false },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }
            // Aperçu local de la forme, sans overlay réel.
            Box(
                modifier = Modifier.fillMaxWidth().height(110.dp),
                contentAlignment = Alignment.Center
            ) {
                val previewModifier = when (type) {
                    ElementType.FloatingButton -> Modifier.size(56.dp)
                    ElementType.FloatingBar -> Modifier.size(width = 150.dp, height = 52.dp)
                    ElementType.ArcMenu, ElementType.Dock ->
                        Modifier.size(width = 28.dp, height = 96.dp)
                }
                Box(
                    modifier = previewModifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xFF101418))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(28.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                }
            }
            if (simulated) {
                Text(
                    text = stringResource(
                        R.string.demos_elements_result,
                        elementTypeLabel(type),
                        stringResource(
                            when (style) {
                                ElementMenuStyle.Grid -> R.string.elements_menu_style_grid
                                ElementMenuStyle.List -> R.string.elements_menu_style_list
                                else -> R.string.elements_menu_style_radial
                            }
                        )
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            FilledTonalButton(
                onClick = { simulated = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.demos_simulate))
            }
        }
    }
}

@Composable
private fun ActionDemoCard() {
    val items = rememberCatalogItems()
    var selected by remember { mutableStateOf<ActionPickerItem?>(null) }
    var simulated by rememberSaveable { mutableStateOf(false) }

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.demos_actions_title))
            Text(
                text = stringResource(R.string.demos_actions_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ActionCatalogBrowser(
                items = items,
                currentId = selected?.id,
                onPick = {
                    selected = it
                    simulated = false
                },
                listHeightDp = 320
            )
            Text(
                text = when {
                    selected == null -> stringResource(R.string.demos_actions_pick)
                    simulated -> stringResource(
                        R.string.demos_actions_result, selected?.label.orEmpty()
                    )
                    else -> stringResource(
                        R.string.demos_actions_selected, selected?.label.orEmpty()
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FilledTonalButton(
                onClick = { simulated = true },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.demos_simulate))
            }
        }
    }
}

@Composable
private fun AppearanceDemoCard(settings: SmartIslandSettings) {
    // Aperçu local uniquement : l'interrupteur ne modifie pas le réglage réel.
    var oledPreview by rememberSaveable { mutableStateOf(settings.oledOptionsTheme) }
    val previewBackground = if (oledPreview) Color.Black
        else MaterialTheme.colorScheme.surfaceContainerLow
    val previewCard = if (oledPreview) Color.Black
        else MaterialTheme.colorScheme.surfaceContainer
    val previewText = if (oledPreview) Color.White
        else MaterialTheme.colorScheme.onSurface
    val previewMuted = if (oledPreview) Color(0xFFB8B8B8)
        else MaterialTheme.colorScheme.onSurfaceVariant
    val previewBorder = if (oledPreview) Color(0xFF5A5A5A)
        else MaterialTheme.colorScheme.outlineVariant

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.demos_appearance_title))
            Text(
                text = stringResource(R.string.demos_appearance_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            AppSwitchRow(
                title = stringResource(R.string.demos_appearance_oled),
                subtitle = stringResource(
                    if (settings.oledOptionsTheme) {
                        R.string.demos_appearance_current_on
                    } else {
                        R.string.demos_appearance_current_off
                    }
                ),
                checked = oledPreview,
                onCheckedChange = { oledPreview = it }
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(previewBackground)
                    .border(1.dp, previewBorder, RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.demos_appearance_sample_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = previewText
                )
                repeat(2) { index ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(previewCard)
                            .border(1.dp, previewBorder, RoundedCornerShape(16.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = stringResource(
                                if (index == 0) {
                                    R.string.demos_appearance_sample_card
                                } else {
                                    R.string.demos_appearance_sample_card2
                                }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = previewText
                        )
                        Text(
                            text = stringResource(R.string.demos_appearance_sample_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = previewMuted
                        )
                    }
                }
            }
        }
    }
}

private fun edgeLabelRes(edge: GestureEdge): Int = when (edge) {
    GestureEdge.LEFT -> R.string.demos_edge_left
    GestureEdge.RIGHT -> R.string.demos_edge_right
    GestureEdge.BOTTOM -> R.string.demos_edge_bottom
    GestureEdge.TOP -> R.string.demos_edge_top
}

private fun segmentLabelRes(edge: GestureEdge, segment: Int): Int = when (edge) {
    GestureEdge.LEFT, GestureEdge.RIGHT -> when (segment) {
        0 -> R.string.gesture_segment_top
        1 -> R.string.gesture_segment_middle
        else -> R.string.gesture_segment_bottom
    }
    GestureEdge.BOTTOM, GestureEdge.TOP -> when (segment) {
        0 -> R.string.gesture_segment_left
        1 -> R.string.gesture_segment_middle
        else -> R.string.gesture_segment_right
    }
}

private fun triggerLabelRes(trigger: GestureTrigger): Int = when (trigger) {
    GestureTrigger.SWIPE -> R.string.gesture_trigger_swipe
    GestureTrigger.SWIPE_LONG -> R.string.gesture_trigger_swipe_long
    GestureTrigger.SWIPE_HOLD -> R.string.gesture_trigger_swipe_hold
    GestureTrigger.SWIPE_LEFT -> R.string.demos_trigger_left
    GestureTrigger.SWIPE_RIGHT -> R.string.demos_trigger_right
    GestureTrigger.SWIPE_UP -> R.string.demos_trigger_up
    GestureTrigger.SWIPE_DOWN -> R.string.demos_trigger_down
    GestureTrigger.TAP -> R.string.gesture_trigger_tap
    GestureTrigger.LONG_PRESS -> R.string.gesture_trigger_long_press
}
