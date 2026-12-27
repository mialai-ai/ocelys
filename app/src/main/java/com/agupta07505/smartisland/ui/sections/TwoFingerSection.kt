/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages des gestes deux doigts (idée 34), dans Panneaux et
 * actions à côté des gestes composés : interrupteur désactivé par
 * défaut, actions globales du catalogue mutualisé, exceptions par
 * surface (zone de bord ou élément flottant) avec badges de portée
 * et valeur effective, démo tactile sans exécution.
 */

package com.agupta07505.smartisland.ui.sections

import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GestureZone
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.model.TwoFingerGesture
import com.agupta07505.smartisland.model.TwoFingerSurfaceKey
import com.agupta07505.smartisland.service.TwoFingerTracker
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow

@Composable
private fun twoFingerGestureLabel(gesture: TwoFingerGesture): String =
    stringResource(
        when (gesture) {
            TwoFingerGesture.SwipeUp -> R.string.two_finger_swipe_up
            TwoFingerGesture.SwipeDown -> R.string.two_finger_swipe_down
            TwoFingerGesture.SwipeLeft -> R.string.two_finger_swipe_left
            TwoFingerGesture.SwipeRight -> R.string.two_finger_swipe_right
            TwoFingerGesture.Tap -> R.string.two_finger_tap
        }
    )

@Composable
private fun twoFingerChoiceLabel(choice: GestureActionChoice): String =
    choice.label.ifBlank { gestureActionLabel(choice.action) }

/**
 * Clé de sélecteur : `g:<geste>` pour le global,
 * `s:<surface>:<geste>` pour une exception de surface.
 */
private fun applyTwoFingerChoice(
    tools: ToolsSettings,
    pickerKey: String,
    choice: GestureActionChoice
): ToolsSettings {
    val gestureName = pickerKey.substringAfterLast(":")
    if (TwoFingerGesture.entries.none { it.name == gestureName }) return tools
    return if (pickerKey.startsWith("g:")) {
        tools.copy(
            twoFingerGlobalActions =
                tools.twoFingerGlobalActions + (gestureName to choice)
        )
    } else {
        val surface = pickerKey.removePrefix("s:")
            .substringBeforeLast(":")
        if (!TwoFingerSurfaceKey.isValid(surface)) return tools
        val current = tools.twoFingerSurfaceActions[surface].orEmpty()
        tools.copy(
            twoFingerSurfaceActions = tools.twoFingerSurfaceActions +
                (surface to (current + (gestureName to choice)))
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TwoFingerGesturesCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ElementsStore.load(context) }
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    var pickerFor by remember { mutableStateOf<String?>(null) }
    var pendingTarget by remember {
        mutableStateOf<Pair<String, GestureAction>?>(null)
    }
    var selectedSurface by remember {
        mutableStateOf(
            TwoFingerSurfaceKey.edge(GestureZone(GestureEdge.LEFT, 1))
        )
    }

    CollapsibleCard(
        title = stringResource(R.string.two_finger_title),
        stateKey = "tools.twoFinger",
        searchKeyPrefix = "tools.twoFinger",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.two_finger_enable),
                subtitle = stringResource(R.string.two_finger_desc),
                checked = tools.twoFingerEnabled,
                onCheckedChange = {
                    update(tools.copy(twoFingerEnabled = it))
                },
                searchKey = "tools.twoFinger"
            )
            // #19 : aperçu deux doigts, désactivé par défaut.
            AppSwitchRow(
                title = stringResource(R.string.two_finger_preview),
                subtitle = stringResource(R.string.two_finger_preview_desc),
                checked = tools.twoFingerPreviewEnabled,
                onCheckedChange = {
                    update(tools.copy(twoFingerPreviewEnabled = it))
                },
                searchKey = "tools.twoFingerPreview"
            )
            SettingsDescription(stringResource(R.string.two_finger_how))
            SettingsDescription(stringResource(R.string.two_finger_limits))

            SettingsGroupTitle(stringResource(R.string.two_finger_global))
            ScopeBadge(isException = null)
            TwoFingerGesture.entries.forEach { gesture ->
                val choice = tools.twoFingerGlobalActions[gesture.name]
                    ?: GestureActionChoice()
                OutlinedButton(
                    onClick = { pickerFor = "g:${gesture.name}" },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(
                            R.string.two_finger_action_row,
                            twoFingerGestureLabel(gesture),
                            twoFingerChoiceLabel(choice)
                        )
                    )
                }
            }

            SettingsGroupTitle(stringResource(R.string.two_finger_exceptions))
            SettingsDescription(
                stringResource(R.string.two_finger_exceptions_desc)
            )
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
                elements.elements.forEach { element ->
                    val key = TwoFingerSurfaceKey.element(element.id)
                    FilterChip(
                        selected = selectedSurface == key,
                        onClick = { selectedSurface = key },
                        label = {
                            Text(
                                element.name.ifBlank {
                                    stringResource(
                                        R.string.compound_step_source_element
                                    )
                                }
                            )
                        }
                    )
                }
            }
            if (elements.elements.isEmpty()) {
                SettingsDescription(
                    stringResource(R.string.two_finger_no_element)
                )
            }
            val surfaceExceptions =
                tools.twoFingerSurfaceActions[selectedSurface].orEmpty()
            TwoFingerGesture.entries.forEach { gesture ->
                val isException = gesture.name in surfaceExceptions
                // Valeur effective affichée même interrupteur coupé :
                // c'est ce qui s'appliquera une fois activé.
                val effective = if (isException) {
                    surfaceExceptions[gesture.name] ?: GestureActionChoice()
                } else {
                    tools.twoFingerGlobalActions[gesture.name]
                        ?: GestureActionChoice()
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = twoFingerGestureLabel(gesture),
                        style = MaterialTheme.typography.labelLarge
                    )
                    ScopeBadge(
                        isException = isException,
                        effectiveValue = twoFingerChoiceLabel(effective)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                pickerFor = "s:$selectedSurface:${gesture.name}"
                            }
                        ) {
                            Text(stringResource(R.string.two_finger_choose))
                        }
                        TextButton(
                            onClick = {
                                val remaining =
                                    surfaceExceptions - gesture.name
                                update(tools.copy(
                                    twoFingerSurfaceActions =
                                        if (remaining.isEmpty()) {
                                            tools.twoFingerSurfaceActions -
                                                selectedSurface
                                        } else {
                                            tools.twoFingerSurfaceActions +
                                                (selectedSurface to remaining)
                                        }
                                ))
                            },
                            enabled = isException
                        ) {
                            Text(stringResource(R.string.like_global))
                        }
                    }
                }
            }

            TwoFingerDemo(tools)
        }
    }

    pickerFor?.let { pickerKey ->
        val entries = ActionCatalog.entries.filter {
            val action = it.gestureAction
            action != null && action.supported &&
                action != GestureAction.RECORD_SEQUENCE &&
                action != GestureAction.RUN_SEQUENCE &&
                action != GestureAction.OPEN_FILE &&
                action != GestureAction.OPEN_FOLDER &&
                action != GestureAction.OPEN_SETTING
        }
        SharedActionPickerDialog(
            title = stringResource(R.string.two_finger_choose_action),
            items = rememberCatalogItems(entries),
            currentId = null,
            onDismiss = { pickerFor = null },
            onSelect = { item ->
                pickerFor = null
                val action = item.entry.gestureAction ?: GestureAction.NONE
                if (actionNeedsToolTarget(action) ||
                    action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING ||
                    action == GestureAction.OPEN_SPLIT_PAIR
                ) {
                    pendingTarget = pickerKey to action
                } else {
                    update(
                        applyTwoFingerChoice(
                            tools, pickerKey, GestureActionChoice(action)
                        )
                    )
                }
            }
        )
    }
    pendingTarget?.let { (pickerKey, action) ->
        if (action == GestureAction.OPEN_SPLIT_PAIR) {
            SplitPairPickerDialog(
                onDismiss = { pendingTarget = null },
                onSelect = { choice ->
                    pendingTarget = null
                    update(applyTwoFingerChoice(tools, pickerKey, choice))
                }
            )
        } else if (action == GestureAction.OPEN_APP ||
            action == GestureAction.OPEN_APP_FLOATING
        ) {
            AppPickerDialog(
                onDismiss = { pendingTarget = null },
                onSelect = { app ->
                    pendingTarget = null
                    update(
                        applyTwoFingerChoice(
                            tools, pickerKey,
                            GestureActionChoice(
                                action, app.packageName, app.label
                            )
                        )
                    )
                }
            )
        } else {
            ToolTargetPickerDialog(
                action = action,
                onDismiss = { pendingTarget = null },
                onSelect = { choice ->
                    pendingTarget = null
                    update(applyTwoFingerChoice(tools, pickerKey, choice))
                }
            )
        }
    }
}

/**
 * Démo sans exécution : même détecteur que le service, dans une
 * zone tactile de cette carte. Elle reconnaît les cinq gestes et
 * dit quelle action globale partirait, sans rien exécuter.
 */
@Composable
private fun TwoFingerDemo(tools: ToolsSettings) {
    var result by remember { mutableStateOf<TwoFingerGesture?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupTitle(stringResource(R.string.two_finger_demo_title))
        SettingsDescription(stringResource(R.string.two_finger_demo_desc))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.two_finger_demo_zone),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            AndroidView(
                factory = { viewContext ->
                    val tracker = TwoFingerTracker(
                        density = viewContext.resources.displayMetrics.density,
                        // Tous les gestes reconnus en démo, même sans
                        // action globale configurée.
                        actions = {
                            TwoFingerGesture.entries.associateWith {
                                GestureActionChoice()
                            }
                        },
                        onEngage = {},
                        onRecognized = { gesture, _ -> result = gesture }
                    )
                    View(viewContext).apply {
                        // Fond transparent : le texte d'aide reste visible.
                        contentDescription = viewContext.getString(
                            R.string.two_finger_demo_zone
                        )
                        setOnTouchListener { view, event ->
                            // La démo garde le tactile : pas de
                            // défilement des réglages pendant l'essai.
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                            tracker.onTouch(event, canEngage = true)
                            // Avaler aussi le premier doigt : la démo
                            // ne doit pas faire défiler les réglages.
                            true
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(150.dp)
            )
        }
        result?.let { gesture ->
            val choice = tools.twoFingerGlobalActions[gesture.name]
                ?: GestureActionChoice()
            SettingsDescription(
                stringResource(
                    R.string.two_finger_demo_result,
                    twoFingerGestureLabel(gesture),
                    twoFingerChoiceLabel(choice)
                )
            )
        }
    }
}
