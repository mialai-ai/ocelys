/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages 1.6.0 : gestes composés (idée 33), motifs haptiques
 * (idée 37) et tiroir d'applications (idée 50). Un seul endroit par
 * réglage, dans Macros et panneaux ; tout optionnel et désactivé
 * par défaut, global + exceptions pour les motifs.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.AppDrawerLaunchMode
import com.agupta07505.smartisland.model.CompoundGesture
import com.agupta07505.smartisland.model.CompoundGestureMatcher
import com.agupta07505.smartisland.model.CompoundStepKey
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.model.HapticEvent
import com.agupta07505.smartisland.model.HapticPattern
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.service.RecentAppsStore
import com.agupta07505.smartisland.service.sendDemoAction
import com.agupta07505.smartisland.util.OcelysMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.util.HapticPatterns
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled

@Composable
internal fun compoundTriggerLabel(trigger: GestureTrigger): String =
    stringResource(
        when (trigger) {
            GestureTrigger.SWIPE -> R.string.gesture_trigger_swipe
            GestureTrigger.SWIPE_LONG -> R.string.gesture_trigger_swipe_long
            GestureTrigger.SWIPE_HOLD -> R.string.gesture_trigger_swipe_hold
            GestureTrigger.SWIPE_HOLD_LEFT -> R.string.gesture_trigger_swipe_hold_left
            GestureTrigger.SWIPE_HOLD_RIGHT -> R.string.gesture_trigger_swipe_hold_right
            GestureTrigger.SWIPE_HOLD_UP -> R.string.gesture_trigger_swipe_hold_up
            GestureTrigger.SWIPE_HOLD_DOWN -> R.string.gesture_trigger_swipe_hold_down
            GestureTrigger.SWIPE_LEFT -> R.string.gesture_dir_left
            GestureTrigger.SWIPE_RIGHT -> R.string.gesture_dir_right
            GestureTrigger.SWIPE_UP -> R.string.gesture_dir_up
            GestureTrigger.SWIPE_DOWN -> R.string.gesture_dir_down
            GestureTrigger.TAP -> R.string.gesture_trigger_tap
            GestureTrigger.LONG_PRESS -> R.string.gesture_trigger_long_press
            GestureTrigger.DOUBLE_TAP -> R.string.gesture_trigger_double_tap
        }
    )

@Composable
internal fun compoundZoneLabel(edge: GestureEdge, segment: Int): String {
    val edgeLabel = stringResource(
        when (edge) {
            GestureEdge.LEFT -> R.string.gesture_zone_left
            GestureEdge.RIGHT -> R.string.gesture_zone_right
            GestureEdge.BOTTOM -> R.string.gesture_zone_bottom
            GestureEdge.TOP -> R.string.gesture_zone_top
        }
    )
    val segmentRes = when (edge) {
        GestureEdge.LEFT, GestureEdge.RIGHT -> listOf(
            R.string.gesture_segment_top,
            R.string.gesture_segment_middle,
            R.string.gesture_segment_bottom
        )[segment.coerceIn(0, 2)]
        GestureEdge.BOTTOM, GestureEdge.TOP -> listOf(
            R.string.gesture_segment_left,
            R.string.gesture_segment_middle,
            R.string.gesture_segment_right
        )[segment.coerceIn(0, 2)]
    }
    return "$edgeLabel · ${stringResource(segmentRes)}"
}

/** Libellé lisible d'une étape, avec son action directe éventuelle. */
@Composable
private fun compoundStepLabel(key: String): String {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ElementsStore.load(context)
    }
    val gestures by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    val trigger = CompoundStepKey.triggerOf(key)
    val triggerText = trigger?.let { compoundTriggerLabel(it) }.orEmpty()
    val zoneKey = CompoundStepKey.edgeZone(key)
    if (zoneKey != null && trigger != null) {
        val zone = gestures.zone(zoneKey.first, zoneKey.second)
        val direct = zone.choiceFor(trigger)
        val directText = if (direct.action == GestureAction.NONE) {
            stringResource(R.string.compound_step_pure)
        } else {
            stringResource(
                R.string.compound_step_direct_action,
                direct.label.ifBlank { gestureActionLabel(direct.action) }
            )
        }
        return "${compoundZoneLabel(zoneKey.first, zoneKey.second)} · " +
            "$triggerText — $directText"
    }
    val elementId = CompoundStepKey.elementIdOf(key)
    val element = elements.elements.firstOrNull { it.id == elementId }
    if (element == null || trigger == null) {
        return stringResource(R.string.compound_step_unknown_element)
    }
    val direct = when (trigger) {
        GestureTrigger.TAP -> element.tap
        GestureTrigger.DOUBLE_TAP -> element.doubleTap
        GestureTrigger.LONG_PRESS -> element.longPress
        GestureTrigger.SWIPE_UP -> element.swipeUp
        GestureTrigger.SWIPE_DOWN -> element.swipeDown
        GestureTrigger.SWIPE_LEFT -> element.swipeLeft
        GestureTrigger.SWIPE_RIGHT -> element.swipeRight
        GestureTrigger.SWIPE_LONG -> element.swipeLong
        GestureTrigger.SWIPE_HOLD -> element.swipeHold
        GestureTrigger.SWIPE_HOLD_LEFT -> element.swipeHoldLeft
        GestureTrigger.SWIPE_HOLD_RIGHT -> element.swipeHoldRight
        GestureTrigger.SWIPE_HOLD_UP -> element.swipeHoldUp
        GestureTrigger.SWIPE_HOLD_DOWN -> element.swipeHoldDown
        GestureTrigger.SWIPE -> GestureActionChoice()
    }
    val directText = if (direct.action == GestureAction.NONE) {
        stringResource(R.string.compound_step_pure)
    } else {
        stringResource(
            R.string.compound_step_direct_action,
            direct.label.ifBlank { gestureActionLabel(direct.action) }
        )
    }
    val name = element.name.ifBlank {
        stringResource(R.string.compound_step_source_element)
    }
    return "$name · $triggerText — $directText"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompoundGesturesCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    var stepPickerFor by remember { mutableStateOf<String?>(null) }
    var actionPickerFor by remember { mutableStateOf<String?>(null) }
    var pendingTarget by remember {
        mutableStateOf<Pair<String, GestureAction>?>(null)
    }

    fun updateGesture(gesture: CompoundGesture) {
        update(tools.copy(compoundGestures = tools.compoundGestures.map {
            if (it.id == gesture.id) gesture else it
        }))
    }

    CollapsibleCard(
        title = stringResource(R.string.compound_title),
        stateKey = "tools.compound",
        searchKeyPrefix = "tools.compound",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.compound_enable),
                subtitle = stringResource(R.string.compound_desc),
                checked = tools.compoundGesturesEnabled,
                onCheckedChange = {
                    update(tools.copy(compoundGesturesEnabled = it))
                },
                searchKey = "tools.compound"
            )
            SettingsDescription(stringResource(R.string.compound_how))
            SettingsDescription(stringResource(R.string.compound_needs_gestures))
            if (tools.compoundGestures.isEmpty()) {
                SettingsDescription(stringResource(R.string.compound_empty))
            }
            tools.compoundGestures.forEachIndexed { index, gesture ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = gesture.name,
                            onValueChange = {
                                updateGesture(gesture.copy(name = it.take(80)))
                            },
                            label = {
                                Text(
                                    gesture.name.ifBlank {
                                        stringResource(R.string.compound_unnamed) +
                                            " ${index + 1}"
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            update(tools.copy(
                                compoundGestures = tools.compoundGestures
                                    .filterNot { it.id == gesture.id }
                            ))
                        }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(
                                    R.string.compound_delete
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    AppSwitchRow(
                        title = stringResource(R.string.compound_enabled),
                        checked = gesture.enabled,
                        onCheckedChange = {
                            updateGesture(gesture.copy(enabled = it))
                        }
                    )
                    Text(
                        text = stringResource(R.string.compound_steps),
                        style = MaterialTheme.typography.labelLarge
                    )
                    gesture.steps.forEachIndexed { stepIndex, key ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${stepIndex + 1}. " +
                                    compoundStepLabel(key),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (stepIndex > 0) {
                                        val steps = gesture.steps.toMutableList()
                                        val moved = steps.removeAt(stepIndex)
                                        steps.add(stepIndex - 1, moved)
                                        updateGesture(gesture.copy(steps = steps))
                                    }
                                },
                                enabled = stepIndex > 0
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = stringResource(
                                        R.string.tools_macro_move_up
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (stepIndex < gesture.steps.lastIndex) {
                                        val steps = gesture.steps.toMutableList()
                                        val moved = steps.removeAt(stepIndex)
                                        steps.add(stepIndex + 1, moved)
                                        updateGesture(gesture.copy(steps = steps))
                                    }
                                },
                                enabled = stepIndex < gesture.steps.lastIndex
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(
                                        R.string.tools_macro_move_down
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = {
                                updateGesture(gesture.copy(
                                    steps = gesture.steps
                                        .filterIndexed { i, _ -> i != stepIndex }
                                ))
                            }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(
                                        R.string.tools_delete
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { stepPickerFor = gesture.id },
                        enabled = gesture.steps.size < CompoundGesture.MAX_STEPS,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(stringResource(R.string.compound_add_step))
                    }
                    SliderSettingItem(
                        label = stringResource(R.string.compound_window),
                        value = gesture.windowMs,
                        range = CompoundGesture.MIN_WINDOW_MS..
                            CompoundGesture.MAX_WINDOW_MS,
                        onValueChange = { value ->
                            updateGesture(gesture.copy(windowMs = value))
                        },
                        suffix = "ms",
                        step = 100f
                    )
                    OutlinedButton(
                        onClick = { actionPickerFor = gesture.id },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                R.string.compound_final_action,
                                gesture.choice.label.ifBlank {
                                    gestureActionLabel(gesture.choice.action)
                                }
                            )
                        )
                    }
                    if (!gesture.isUsable && gesture.enabled) {
                        SettingsDescription(
                            stringResource(R.string.compound_incomplete)
                        )
                    }
                }
            }
            Button(
                onClick = {
                    if (tools.compoundGestures.size <
                        ToolsSettings.MAX_COMPOUND_GESTURES
                    ) {
                        update(tools.copy(
                            compoundGestures =
                                tools.compoundGestures + CompoundGesture()
                        ))
                    }
                },
                enabled = tools.compoundGestures.size <
                    ToolsSettings.MAX_COMPOUND_GESTURES,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(stringResource(R.string.compound_add))
            }
            CompoundDemo(tools)
        }
    }

    stepPickerFor?.let { gestureId ->
        CompoundStepPickerDialog(
            onDismiss = { stepPickerFor = null },
            onSelect = { key ->
                stepPickerFor = null
                val gesture = tools.compoundGestures
                    .firstOrNull { it.id == gestureId }
                if (gesture != null &&
                    gesture.steps.size < CompoundGesture.MAX_STEPS
                ) {
                    updateGesture(gesture.copy(steps = gesture.steps + key))
                }
            }
        )
    }
    actionPickerFor?.let { gestureId ->
        val entries = ActionCatalog.entries.filter {
            val action = it.gestureAction
            action != null && action.supported &&
                action != GestureAction.NONE &&
                action != GestureAction.RECORD_SEQUENCE &&
                action != GestureAction.RUN_SEQUENCE &&
                action != GestureAction.OPEN_FILE &&
                action != GestureAction.OPEN_FOLDER &&
                action != GestureAction.OPEN_SETTING
        }
        SharedActionPickerDialog(
            title = stringResource(R.string.compound_choose_action),
            items = rememberCatalogItems(entries),
            currentId = null,
            onDismiss = { actionPickerFor = null },
            onSelect = { item ->
                actionPickerFor = null
                val action = item.entry.gestureAction ?: GestureAction.NONE
                if (actionNeedsToolTarget(action) ||
                    (action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING ||
                    action == GestureAction.OPEN_SPLIT_PAIR)
                ) {
                    pendingTarget = gestureId to action
                } else {
                    val gesture = tools.compoundGestures
                        .firstOrNull { it.id == gestureId }
                    if (gesture != null) {
                        updateGesture(gesture.copy(
                            choice = GestureActionChoice(action)
                        ))
                    }
                }
            }
        )
    }
    pendingTarget?.let { (gestureId, action) ->
        if (action == GestureAction.OPEN_SPLIT_PAIR) {
            SplitPairPickerDialog(
                onDismiss = { pendingTarget = null },
                onSelect = { choice ->
                    pendingTarget = null
                    val gesture = tools.compoundGestures
                        .firstOrNull { it.id == gestureId }
                    if (gesture != null) {
                        updateGesture(gesture.copy(choice = choice))
                    }
                }
            )
        } else if ((action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING)) {
            AppPickerDialog(
                onDismiss = { pendingTarget = null },
                onSelect = { app ->
                    pendingTarget = null
                    val gesture = tools.compoundGestures
                        .firstOrNull { it.id == gestureId }
                    if (gesture != null) {
                        updateGesture(gesture.copy(
                            choice = GestureActionChoice(
                                action, app.packageName, app.label
                            )
                        ))
                    }
                }
            )
        } else {
            ToolTargetPickerDialog(
                action = action,
                onDismiss = { pendingTarget = null },
                onSelect = { choice ->
                    pendingTarget = null
                    val gesture = tools.compoundGestures
                        .firstOrNull { it.id == gestureId }
                    if (gesture != null) {
                        updateGesture(gesture.copy(choice = choice))
                    }
                }
            )
        }
    }
}

/** Démo sans exécution : même moteur que le service, étapes touchées ici. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompoundDemo(tools: ToolsSettings) {
    val usable = tools.compoundGestures.filter { it.isUsable }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf("") }
    var progressText by remember { mutableStateOf("") }
    val matcher = remember { CompoundGestureMatcher() }
    val gesture = usable.firstOrNull { it.id == selectedId } ?: usable.firstOrNull()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupTitle(stringResource(R.string.compound_demo_title))
        SettingsDescription(stringResource(R.string.compound_demo_desc))
        if (gesture == null) {
            SettingsDescription(stringResource(R.string.compound_demo_pick))
            return@Column
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            usable.forEach { candidate ->
                FilterChip(
                    selected = candidate.id == gesture.id,
                    onClick = {
                        selectedId = candidate.id
                        matcher.cancel()
                        result = ""
                        progressText = ""
                    },
                    label = {
                        Text(candidate.name.ifBlank {
                            stringResource(R.string.compound_unnamed)
                        })
                    }
                )
            }
        }
        gesture.steps.forEachIndexed { index, key ->
            OutlinedButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    val completed = matcher.onStep(listOf(gesture), key, now)
                    val progress = matcher.activeProgress(listOf(gesture), now)
                    result = when {
                        completed != null -> "done"
                        progress == null && index != 0 -> "cancelled"
                        else -> ""
                    }
                    progressText = progress?.let {
                        "${it.doneSteps}/${gesture.steps.size}"
                    }.orEmpty()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("${index + 1}. " + compoundStepLabel(key))
            }
        }
        if (progressText.isNotBlank()) {
            Text(
                text = progressText,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (result.isNotBlank()) {
            SettingsDescription(
                stringResource(
                    if (result == "done") R.string.compound_demo_done
                    else R.string.compound_demo_cancelled
                )
            )
        }
        TextButton(
            onClick = {
                matcher.cancel()
                result = ""
                progressText = ""
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.compound_demo_reset)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompoundStepPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ElementsStore.load(context) }
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    var sourceElement by remember { mutableStateOf(false) }
    var edge by remember { mutableStateOf(GestureEdge.LEFT) }
    var segment by remember { mutableStateOf(1) }
    var elementId by remember { mutableStateOf<String?>(null) }
    var trigger by remember { mutableStateOf(GestureTrigger.SWIPE) }
    val elementTriggers = listOf(
        GestureTrigger.TAP, GestureTrigger.DOUBLE_TAP,
        GestureTrigger.LONG_PRESS, GestureTrigger.SWIPE_UP,
        GestureTrigger.SWIPE_DOWN, GestureTrigger.SWIPE_LEFT,
        GestureTrigger.SWIPE_RIGHT, GestureTrigger.SWIPE_LONG,
        GestureTrigger.SWIPE_HOLD, GestureTrigger.SWIPE_HOLD_LEFT,
        GestureTrigger.SWIPE_HOLD_RIGHT, GestureTrigger.SWIPE_HOLD_UP,
        GestureTrigger.SWIPE_HOLD_DOWN
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compound_add_step)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !sourceElement,
                        onClick = {
                            sourceElement = false
                            trigger = GestureTrigger.SWIPE
                        },
                        label = {
                            Text(stringResource(R.string.compound_step_source_edge))
                        }
                    )
                    FilterChip(
                        selected = sourceElement,
                        onClick = {
                            sourceElement = true
                            trigger = GestureTrigger.TAP
                            elementId = elements.elements.firstOrNull()?.id
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.compound_step_source_element
                                )
                            )
                        }
                    )
                }
                if (!sourceElement) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GestureEdge.entries.forEach { candidate ->
                            FilterChip(
                                selected = edge == candidate,
                                onClick = { edge = candidate },
                                label = { Text(compoundZoneLabel(candidate, segment)) }
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (0..2).forEach { candidate ->
                            FilterChip(
                                selected = segment == candidate,
                                onClick = { segment = candidate },
                                label = { Text(compoundZoneLabel(edge, candidate)) }
                            )
                        }
                    }
                } else if (elements.elements.isEmpty()) {
                    Text(stringResource(R.string.compound_step_no_element))
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        elements.elements.forEach { element ->
                            FilterChip(
                                selected = elementId == element.id,
                                onClick = { elementId = element.id },
                                label = {
                                    Text(element.name.ifBlank {
                                        stringResource(
                                            R.string.compound_step_source_element
                                        )
                                    })
                                }
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.compound_step_trigger),
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val triggers = if (sourceElement) {
                        elementTriggers
                    } else {
                        GestureTrigger.entries
                    }
                    triggers.forEach { candidate ->
                        FilterChip(
                            selected = trigger == candidate,
                            onClick = { trigger = candidate },
                            label = { Text(compoundTriggerLabel(candidate)) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (sourceElement) {
                        elementId?.let {
                            onSelect(CompoundStepKey.element(it, trigger))
                        }
                    } else {
                        onSelect(
                            "edge:${edge.name}:$segment:${trigger.name}"
                        )
                    }
                },
                enabled = !sourceElement || elementId != null
            ) { Text(stringResource(R.string.compound_add_step)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

@Composable
internal fun hapticPatternLabel(pattern: HapticPattern): String =
    stringResource(
        when (pattern) {
            HapticPattern.Classic -> R.string.haptic_pattern_classic
            HapticPattern.Tick -> R.string.haptic_pattern_tick
            HapticPattern.DoubleTick -> R.string.haptic_pattern_double
            HapticPattern.TripleTick -> R.string.haptic_pattern_triple
            HapticPattern.LongPulse -> R.string.haptic_pattern_long
            HapticPattern.Rising -> R.string.haptic_pattern_rising
            HapticPattern.Falling -> R.string.haptic_pattern_falling
        }
    )

@Composable
private fun hapticEventLabel(event: HapticEvent): String = stringResource(
    when (event) {
        HapticEvent.IslandExpand -> R.string.haptic_event_island_expand
        HapticEvent.IslandCollapse -> R.string.haptic_event_island_collapse
        HapticEvent.IslandSwipe -> R.string.haptic_event_island_swipe
        HapticEvent.IslandHold -> R.string.haptic_event_island_hold
        HapticEvent.IslandMerge -> R.string.haptic_event_island_merge
        HapticEvent.IslandLock -> R.string.haptic_event_island_lock
        HapticEvent.Gesture -> R.string.haptic_event_gesture
        HapticEvent.Element -> R.string.haptic_event_element
        HapticEvent.CompoundStep -> R.string.haptic_event_compound_step
        HapticEvent.CompoundComplete -> R.string.haptic_event_compound_complete
        HapticEvent.AppDrawerLaunch -> R.string.haptic_event_drawer_launch
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HapticPatternChips(
    selected: HapticPattern?,
    intensityPercent: Float,
    includeLikeGlobal: Boolean,
    onSelect: (HapticPattern?) -> Unit
) {
    val context = LocalContext.current
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (includeLikeGlobal) {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text(stringResource(R.string.haptic_like_global)) }
            )
        }
        HapticPattern.entries.forEach { pattern ->
            FilterChip(
                selected = selected == pattern,
                onClick = {
                    onSelect(pattern)
                    HapticPatterns.preview(context, pattern, intensityPercent)
                },
                label = { Text(hapticPatternLabel(pattern)) }
            )
        }
    }
}

@Composable
internal fun HapticPatternsCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    var actionPickerOpen by remember { mutableStateOf(false) }

    CollapsibleCard(
        title = stringResource(R.string.haptic_patterns_title),
        stateKey = "tools.haptics",
        searchKeyPrefix = "tools.haptics",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.haptic_patterns_enable),
                subtitle = stringResource(R.string.haptic_patterns_desc),
                checked = tools.hapticPatternsEnabled,
                onCheckedChange = {
                    update(tools.copy(hapticPatternsEnabled = it))
                },
                searchKey = "tools.haptics"
            )
            SettingsDescription(stringResource(R.string.haptic_patterns_silent))
            SettingsGroupTitle(stringResource(R.string.scope_global_section))
            ScopeBadge(
                isException = null,
                effectiveValue = hapticPatternLabel(tools.hapticGlobalPattern)
            )
            Text(
                text = stringResource(R.string.haptic_global),
                style = MaterialTheme.typography.labelLarge
            )
            HapticPatternChips(
                selected = tools.hapticGlobalPattern,
                intensityPercent = tools.hapticIntensityPercent,
                includeLikeGlobal = false,
                onSelect = { pattern ->
                    if (pattern != null) {
                        update(tools.copy(hapticGlobalPattern = pattern))
                    }
                }
            )
            SliderSettingItem(
                label = stringResource(R.string.haptic_intensity),
                value = tools.hapticIntensityPercent,
                range = 20f..150f,
                onValueChange = { value ->
                    update(tools.copy(hapticIntensityPercent = value))
                },
                suffix = "%",
                step = 5f
            )
            OutlinedButton(
                onClick = {
                    HapticPatterns.preview(
                        context,
                        tools.hapticGlobalPattern,
                        tools.hapticIntensityPercent
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.haptic_preview)) }

            SettingsGroupTitle(
                stringResource(R.string.haptic_exceptions_events)
            )
            SettingsDescription(stringResource(R.string.haptic_exceptions_desc))
            HapticEvent.entries.forEach { event ->
                val exception = HapticPattern.entries.firstOrNull {
                    it.name == tools.hapticEventPatterns[event.name]
                }
                Text(
                    text = hapticEventLabel(event),
                    style = MaterialTheme.typography.bodyMedium
                )
                ScopeBadge(
                    isException = exception != null,
                    effectiveValue = hapticPatternLabel(
                        tools.hapticPatternFor(event)
                    )
                )
                HapticPatternChips(
                    selected = exception,
                    intensityPercent = tools.hapticIntensityPercent,
                    includeLikeGlobal = true,
                    onSelect = { pattern ->
                        update(tools.copy(
                            hapticEventPatterns = if (pattern == null) {
                                tools.hapticEventPatterns - event.name
                            } else {
                                tools.hapticEventPatterns +
                                    (event.name to pattern.name)
                            }
                        ))
                    }
                )
            }

            SettingsGroupTitle(
                stringResource(R.string.haptic_exceptions_actions)
            )
            tools.hapticActionPatterns.entries
                .sortedBy { it.key }
                .forEach { (actionName, patternName) ->
                    val action = GestureAction.entries
                        .firstOrNull { it.name == actionName }
                    val pattern = HapticPattern.entries
                        .firstOrNull { it.name == patternName }
                    if (action != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = gestureActionLabel(action),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                update(tools.copy(
                                    hapticActionPatterns =
                                        tools.hapticActionPatterns - actionName
                                ))
                            }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(
                                        R.string.tools_delete
                                    ),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        ScopeBadge(
                            isException = true,
                            effectiveValue = pattern?.let {
                                hapticPatternLabel(it)
                            }
                        )
                        HapticPatternChips(
                            selected = pattern,
                            intensityPercent = tools.hapticIntensityPercent,
                            includeLikeGlobal = true,
                            onSelect = { selected ->
                                update(tools.copy(
                                    hapticActionPatterns = if (selected == null) {
                                        tools.hapticActionPatterns - actionName
                                    } else {
                                        tools.hapticActionPatterns +
                                            (actionName to selected.name)
                                    }
                                ))
                            }
                        )
                    }
                }
            OutlinedButton(
                onClick = { actionPickerOpen = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(stringResource(R.string.haptic_add_action_exception))
            }
        }
    }

    if (actionPickerOpen) {
        val entries = ActionCatalog.entries.filter {
            val action = it.gestureAction
            action != null && action.supported &&
                action != GestureAction.NONE
        }
        SharedActionPickerDialog(
            title = stringResource(R.string.haptic_add_action_exception),
            items = rememberCatalogItems(entries),
            currentId = null,
            onDismiss = { actionPickerOpen = false },
            onSelect = { item ->
                actionPickerOpen = false
                val action = item.entry.gestureAction
                if (action != null &&
                    action.name !in tools.hapticActionPatterns
                ) {
                    update(tools.copy(
                        hapticActionPatterns = tools.hapticActionPatterns +
                            (action.name to tools.hapticGlobalPattern.name)
                    ))
                    HapticPatterns.preview(
                        context,
                        tools.hapticGlobalPattern,
                        tools.hapticIntensityPercent
                    )
                }
            }
        )
    }
}

@Composable
private fun AppDrawerLaunchModeRow(
    title: String,
    selected: AppDrawerLaunchMode,
    onSelect: (AppDrawerLaunchMode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppDrawerLaunchMode.entries.forEach { mode ->
                FilterChip(
                    selected = selected == mode,
                    onClick = { onSelect(mode) },
                    label = {
                        Text(
                            stringResource(
                                when (mode) {
                                    AppDrawerLaunchMode.Fullscreen ->
                                        R.string.app_drawer_launch_fullscreen
                                    AppDrawerLaunchMode.Floating ->
                                        R.string.app_drawer_launch_floating
                                }
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
internal fun AppDrawerCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    var favoritePickerOpen by remember { mutableStateOf(false) }
    CollapsibleCard(
        title = stringResource(R.string.app_drawer_title),
        stateKey = "tools.appDrawer",
        searchKeyPrefix = "tools.appDrawer",
        searchKeyPrefixes = listOf("tools.recents"),
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // DEMANDE-009 : un seul panneau Applications, un seul
            // interrupteur. Il écrit les deux anciens champs
            // (récentes + tiroir) : migration et import sans perte.
            AppSwitchRow(
                title = stringResource(R.string.app_drawer_enable),
                subtitle = stringResource(R.string.app_drawer_desc),
                checked = tools.appsPanelEnabled,
                onCheckedChange = {
                    update(tools.withAppsPanelEnabled(it))
                },
                searchKey = "tools.appDrawer"
            )
            // Issue #43 : clic principal et clic secondaire
            // (appui long ou bouton à côté de l'étoile), chacun
            // plein écran ou fenêtre flottante.
            SettingsDescription(
                stringResource(R.string.app_drawer_click_desc)
            )
            AppDrawerLaunchModeRow(
                title = stringResource(R.string.app_drawer_primary_click),
                selected = tools.appDrawerPrimaryLaunch,
                onSelect = {
                    update(tools.copy(appDrawerPrimaryLaunch = it))
                }
            )
            AppDrawerLaunchModeRow(
                title = stringResource(R.string.app_drawer_secondary_click),
                selected = tools.appDrawerSecondaryLaunch,
                onSelect = {
                    update(tools.copy(appDrawerSecondaryLaunch = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.app_drawer_show_favorites),
                checked = tools.appDrawerShowFavorites,
                onCheckedChange = {
                    update(tools.copy(appDrawerShowFavorites = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.app_drawer_show_recents),
                subtitle = stringResource(
                    R.string.app_drawer_show_recents_desc
                ),
                checked = tools.appDrawerShowRecents,
                onCheckedChange = {
                    update(tools.copy(appDrawerShowRecents = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_recents_tracking),
                subtitle = stringResource(R.string.tools_recents_tracking_desc),
                checked = tools.recentsTrackingEnabled,
                onCheckedChange = {
                    update(tools.copy(recentsTrackingEnabled = it))
                    RecentAppsStore.onTrackingChanged(context, it)
                },
                searchKey = "tools.recents"
            )
            // Transparence (BUG-017) : mécanisme exact, limites et
            // effacement, là où le suivi s'active.
            SettingsDescription(stringResource(R.string.tools_recents_how))
            if (tools.recentsTrackingEnabled) {
                val since = RecentAppsStore.trackingSinceMs(context)
                if (since > 0L) {
                    SettingsDescription(stringResource(
                        R.string.tools_recents_since,
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                            .format(Date(since))
                    ))
                }
            }
            OutlinedButton(
                onClick = { RecentAppsStore.clear(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.tools_recents_clear)) }
            // Applications favorites (BUG-041) : en tête du panneau,
            // indépendantes du suivi ; ajout ici ou par l'étoile du
            // panneau, retrait ici ou dans le panneau.
            SettingsGroupTitle(stringResource(R.string.tools_favorites_title))
            SettingsDescription(stringResource(R.string.tools_favorites_desc))
            if (tools.favoriteApps.isEmpty()) {
                SettingsDescription(stringResource(R.string.tools_favorites_empty))
            }
            val favoriteLabels = remember(tools.favoriteApps) {
                tools.favoriteApps.map { pkg ->
                    pkg to (runCatching {
                        context.packageManager.getApplicationLabel(
                            context.packageManager.getApplicationInfo(pkg, 0)
                        ).toString()
                    }.getOrNull() ?: pkg)
                }
            }
            favoriteLabels.forEach { (pkg, appLabel) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appLabel,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    IconButton(
                        onClick = {
                            update(
                                tools.copy(
                                    favoriteApps = tools.favoriteApps - pkg
                                )
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = stringResource(
                                R.string.tools_recents_favorite_remove, appLabel
                            )
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { favoritePickerOpen = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.tools_favorites_add)) }
            if (favoritePickerOpen) {
                AppPickerDialog(
                    onDismiss = { favoritePickerOpen = false },
                    onSelect = { app ->
                        favoritePickerOpen = false
                        when {
                            app.packageName in tools.favoriteApps -> Unit
                            tools.favoriteApps.size >=
                                ToolsSettings.MAX_FAVORITE_APPS ->
                                OcelysMessage.show(context, R.string.tools_favorites_full, long = false)
                            else -> update(
                                tools.copy(
                                    favoriteApps =
                                        tools.favoriteApps + app.packageName
                                )
                            )
                        }
                    }
                )
            }
            OutlinedButton(
                onClick = {
                    if (!tools.appsPanelEnabled) {
                        update(tools.withAppsPanelEnabled(true))
                    }
                    if (context.isOverlayAccessibilityServiceEnabled()) {
                        sendDemoAction(
                            context,
                            GestureActionChoice(GestureAction.APP_DRAWER_PANEL)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.app_drawer_try)) }
            SettingsDescription(stringResource(R.string.app_drawer_close_hint))
        }
    }
}
