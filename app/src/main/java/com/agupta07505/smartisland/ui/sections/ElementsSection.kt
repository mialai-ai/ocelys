/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Écran Éléments (1.0.0-refonte.9, modes DEMANDE-024) : éléments
 * libres (bouton/barre/bulle orbitale) et poignées de bord
 * (arc/dock), plusieurs exemplaires, tout
 * désactivé par défaut. Déclencheurs et entrées de menu (sous-menus
 * inclus) assignés via le sélecteur d'actions mutualisé.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.FeedbackFamily
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.ElementEdge
import com.agupta07505.smartisland.model.ElementPreset
import com.agupta07505.smartisland.model.ElementInteractionMode
import com.agupta07505.smartisland.model.ElementHandleMode
import com.agupta07505.smartisland.model.ElementDisplayMode
import com.agupta07505.smartisland.model.ElementIcon
import com.agupta07505.smartisland.model.ElementMenuEntry
import com.agupta07505.smartisland.model.ElementMenuStyle
import com.agupta07505.smartisland.model.ElementMenuTrigger
import com.agupta07505.smartisland.model.ElementShape
import com.agupta07505.smartisland.model.ElementType
import com.agupta07505.smartisland.model.ElementsSettings
import com.agupta07505.smartisland.model.FloatingElement
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureAnimation
import com.agupta07505.smartisland.model.DoubleTapAnimation
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.search.searchAnchor
import java.util.Locale
import kotlin.math.roundToInt

private val ELEMENT_COLORS = listOf(
    0xFF101418L, 0xFF000000L, 0xFF1D4ED8L, 0xFF0E7490L, 0xFF15803DL,
    0xFFB45309L, 0xFFB91C1CL, 0xFF7C3AEDL, 0xFFDB2777L, 0xFFF8FAFCL
)

internal fun elementIconVector(icon: ElementIcon): ImageVector = when (icon) {
    ElementIcon.Bolt -> Icons.Rounded.Bolt
    ElementIcon.Home -> Icons.Rounded.Home
    ElementIcon.Apps -> Icons.Rounded.Apps
    ElementIcon.Flashlight -> Icons.Rounded.FlashlightOn
    ElementIcon.Volume -> Icons.Rounded.VolumeUp
    ElementIcon.Play -> Icons.Rounded.PlayCircle
    ElementIcon.Back -> Icons.AutoMirrored.Rounded.ArrowBack
    ElementIcon.Notifications -> Icons.Rounded.Notifications
    ElementIcon.Settings -> Icons.Rounded.Settings
    ElementIcon.Star -> Icons.Rounded.Star
    ElementIcon.Camera -> Icons.Rounded.CameraAlt
    ElementIcon.Lock -> Icons.Rounded.Lock
}

@Composable
internal fun elementIconLabel(icon: ElementIcon): String = stringResource(
    when (icon) {
        ElementIcon.Bolt -> R.string.elements_icon_bolt
        ElementIcon.Home -> R.string.elements_icon_home
        ElementIcon.Apps -> R.string.elements_icon_apps
        ElementIcon.Flashlight -> R.string.elements_icon_flashlight
        ElementIcon.Volume -> R.string.elements_icon_volume
        ElementIcon.Play -> R.string.elements_icon_play
        ElementIcon.Back -> R.string.elements_icon_back
        ElementIcon.Notifications -> R.string.elements_icon_notifications
        ElementIcon.Settings -> R.string.elements_icon_settings
        ElementIcon.Star -> R.string.elements_icon_star
        ElementIcon.Camera -> R.string.elements_icon_camera
        ElementIcon.Lock -> R.string.elements_icon_lock
    }
)

@Composable
internal fun elementTypeLabel(element: FloatingElement): String =
    stringResource(
        when {
            element.isHandle -> R.string.elements_type_handle
            element.isOrbitBubble -> R.string.elements_type_orbit
            element.isBar -> R.string.elements_type_bar
            else -> R.string.elements_type_button
        }
    )

@Composable
private fun elementPresetDescription(preset: ElementPreset): String =
    stringResource(
        when (preset) {
            ElementPreset.Button -> R.string.elements_preset_button_desc
            ElementPreset.Bar -> R.string.elements_preset_bar_desc
            ElementPreset.EdgeHandle -> R.string.elements_preset_handle_desc
            ElementPreset.OrbitBubble -> R.string.elements_preset_orbit_desc
        }
    )

@Composable
private fun elementDescription(element: FloatingElement): String =
    stringResource(
        when {
            element.isHandle -> R.string.elements_preset_handle_desc
            element.isOrbitBubble -> R.string.elements_preset_orbit_desc
            element.isBar -> R.string.elements_preset_bar_desc
            else -> R.string.elements_preset_button_desc
        }
    )

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementsSection(onOpenVibrations: () -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        ElementsStore.load(context)
        ToolsStore.load(context)
    }
    val settings by ElementsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    // Idée 36 : style effectif de la famille éléments.
    val feedback = tools.visualFeedback
    val elementsFamilyStyle = feedback.resolve(
        FeedbackFamily.Elements, legacy = settings.activationAnimation
    )
    fun update(updated: ElementsSettings) = ElementsStore.save(context, updated)
    fun updateElement(element: FloatingElement) = update(settings.withElement(element))

    var selectedId by remember { mutableStateOf<String?>(null) }
    var pickerCallback by remember { mutableStateOf<((GestureActionChoice) -> Unit)?>(null) }
    var pickerCurrent by remember { mutableStateOf<GestureActionChoice?>(null) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }
    var pendingCallback by remember { mutableStateOf<((GestureActionChoice) -> Unit)?>(null) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val callback = pendingCallback
        pendingCallback = null
        if (uri != null && callback != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            callback(
                GestureActionChoice(
                    GestureAction.OPEN_FILE,
                    uri.toString(),
                    documentDisplayName(context, uri)
                )
            )
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        val callback = pendingCallback
        pendingCallback = null
        if (uri != null && callback != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            callback(
                GestureActionChoice(
                    GestureAction.OPEN_FOLDER,
                    uri.toString(),
                    folderDisplayName(context, uri)
                )
            )
        }
    }

    fun pickAction(current: GestureActionChoice, callback: (GestureActionChoice) -> Unit) {
        pickerCurrent = current
        pickerCallback = callback
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.elements_desc))

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.elements_enable),
                    subtitle = stringResource(R.string.elements_enable_desc),
                    checked = settings.enabled,
                    onCheckedChange = { update(settings.copy(enabled = it)) },
                    searchKey = "elements.enable"
                )
                AppSwitchRow(
                    title = stringResource(R.string.elements_active_in_app),
                    checked = settings.activeInApp,
                    onCheckedChange = { update(settings.copy(activeInApp = it)) }
                )
                com.agupta07505.smartisland.ui.components.ClickableRowItem(
                    label = stringResource(R.string.vibrations_menu_title),
                    subtitle = stringResource(R.string.vibrations_menu_desc),
                    icon = androidx.compose.material.icons.Icons.Rounded.Vibration,
                    onClick = onOpenVibrations
                )
                AppSwitchRow(
                    title = stringResource(R.string.elements_magnetic),
                    subtitle = stringResource(R.string.elements_magnetic_desc),
                    checked = settings.magneticSnap,
                    onCheckedChange = { update(settings.copy(magneticSnap = it)) }
                )
                // #19 : aperçu des gestes d'éléments, désactivé par
                // défaut, même principe que les gestes de bord.
                AppSwitchRow(
                    title = stringResource(R.string.elements_preview),
                    subtitle = stringResource(
                        R.string.elements_preview_desc
                    ),
                    checked = settings.previewEnabled,
                    onCheckedChange = {
                        update(settings.copy(previewEnabled = it))
                    },
                    searchKey = "elements.preview"
                )
                SliderSettingItem(
                    label = stringResource(R.string.elements_double_tap_delay),
                    value = settings.doubleTapDelayMs,
                    range = 180f..600f,
                    onValueChange = { update(settings.copy(doubleTapDelayMs = it)) },
                    suffix = "ms",
                    step = 10f
                )
                GlobalAnimationChips(
                    selected = elementsFamilyStyle,
                    isException = when {
                        feedback.familyOverride(
                            FeedbackFamily.Elements
                        ) != null -> true
                        feedback.globalStyle != null -> false
                        else -> null
                    },
                    onFollowGlobal = if (
                        feedback.familyOverride(
                            FeedbackFamily.Elements
                        ) != null
                    ) {
                        {
                            ToolsStore.save(
                                context,
                                tools.copy(
                                    visualFeedback = feedback
                                        .withFamilyOverride(
                                            FeedbackFamily.Elements, null
                                        )
                                )
                            )
                        }
                    } else {
                        null
                    },
                    onSelect = { style ->
                        if (feedback.globalStyle == null &&
                            feedback.familyOverride(
                                FeedbackFamily.Elements
                            ) == null
                        ) {
                            update(settings.copy(activationAnimation = style))
                        } else {
                            ToolsStore.save(
                                context,
                                tools.copy(
                                    visualFeedback = feedback
                                        .withFamilyOverride(
                                            FeedbackFamily.Elements, style
                                        )
                                )
                            )
                        }
                    }
                )
                GlobalDoubleTapChips(
                    selected = settings.doubleTapAnimation,
                    onSelect = { update(settings.copy(doubleTapAnimation = it)) }
                )
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.elements_add_title))
                listOf(
                    ElementPreset.Button to R.string.elements_add_button,
                    ElementPreset.Bar to R.string.elements_add_bar,
                    ElementPreset.EdgeHandle to R.string.elements_add_handle,
                    ElementPreset.OrbitBubble to R.string.elements_add_orbit
                ).forEach { (preset, labelRes) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (settings.elements.size < ElementsSettings.MAX_ELEMENTS) {
                                    val created = FloatingElement.newOfPreset(preset)
                                    update(settings.copy(elements = settings.elements + created))
                                    selectedId = created.id
                                }
                            },
                            enabled = settings.elements.size < ElementsSettings.MAX_ELEMENTS,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(labelRes))
                        }
                        SettingsDescription(elementPresetDescription(preset))
                    }
                }
                if (settings.elements.size >= ElementsSettings.MAX_ELEMENTS) {
                    SettingsDescription(stringResource(R.string.elements_max_reached))
                }
                if (settings.elements.isEmpty()) {
                    SettingsDescription(stringResource(R.string.elements_empty))
                }
            }
        }

        settings.elements.forEachIndexed { index, element ->
            ElementCard(
                globalAnimation = elementsFamilyStyle,
                globalDoubleTapAnimation = settings.doubleTapAnimation,
                element = element,
                index = index,
                expanded = selectedId == element.id,
                onToggleExpanded = {
                    selectedId = if (selectedId == element.id) null else element.id
                },
                onUpdate = ::updateElement,
                onDelete = {
                    update(settings.copy(elements = settings.elements.filterNot { it.id == element.id }))
                    if (selectedId == element.id) selectedId = null
                },
                onPickAction = ::pickAction
            )
        }

        SettingsDescription(stringResource(R.string.elements_perm_note))
    }

    val callback = pickerCallback
    if (callback != null) {
        val entries = ActionCatalog.entries.filter { it.gestureAction?.supported == true }
        SharedActionPickerDialog(
            title = stringResource(R.string.gesture_action_picker_title),
            items = rememberCatalogItems(entries),
            currentId = pickerCurrent?.let { ActionCatalog.idOf(it.action) },
            onDismiss = { pickerCallback = null },
            onSelect = { item ->
                pickerCallback = null
                val action = item.entry.gestureAction ?: GestureAction.NONE
                when (action) {
                    GestureAction.OPEN_FILE -> {
                        pendingCallback = callback
                        filePicker.launch(arrayOf("*/*"))
                    }
                    GestureAction.OPEN_FOLDER -> {
                        pendingCallback = callback
                        folderPicker.launch(null)
                    }
                    GestureAction.OPEN_APP, GestureAction.OPEN_APP_FLOATING,
                    GestureAction.OPEN_SPLIT_PAIR,
                    GestureAction.OPEN_WEBSITE,
                    GestureAction.OPEN_SETTING,
                    GestureAction.RUN_MACRO, GestureAction.SWITCH_PROFILE,
                    GestureAction.PASTE_TEXT, GestureAction.RUN_SEQUENCE -> {
                        pendingCallback = callback
                        pendingAction = action
                    }
                    else -> callback(GestureActionChoice(action))
                }
            }
        )
    }

    pendingAction?.let { action ->
        if (actionNeedsToolTarget(action)) {
            ToolTargetPickerDialog(
                action = action,
                onDismiss = { pendingAction = null; pendingCallback = null },
                onSelect = { choice ->
                    pendingAction = null
                    pendingCallback?.invoke(choice)
                    pendingCallback = null
                }
            )
        } else if (action == GestureAction.OPEN_SPLIT_PAIR) {
            SplitPairPickerDialog(
                onDismiss = { pendingAction = null; pendingCallback = null },
                onSelect = { choice ->
                    pendingAction = null
                    pendingCallback?.invoke(choice)
                    pendingCallback = null
                }
            )
        } else if ((action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING)) {
            AppPickerDialog(
                onDismiss = { pendingAction = null; pendingCallback = null },
                onSelect = { app ->
                    pendingAction = null
                    pendingCallback?.invoke(
                        GestureActionChoice(action, app.packageName, app.label)
                    )
                    pendingCallback = null
                }
            )
        } else {
            SettingPickerDialog(
                onDismiss = { pendingAction = null; pendingCallback = null },
                onSelect = { key, label ->
                    pendingAction = null
                    pendingCallback?.invoke(GestureActionChoice(action, key, label))
                    pendingCallback = null
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementCard(
    globalAnimation: GestureAnimation,
    globalDoubleTapAnimation: DoubleTapAnimation,
    element: FloatingElement,
    index: Int,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onUpdate: (FloatingElement) -> Unit,
    onDelete: () -> Unit,
    onPickAction: (GestureActionChoice, (GestureActionChoice) -> Unit) -> Unit
) {
    val title = element.name.ifBlank {
        stringResource(R.string.elements_unnamed, elementTypeLabel(element), index + 1)
    }
    // Un mode peut imposer une géométrie : si le ratio est lié, il
    // est refixé sur cette nouvelle géométrie au lieu de la casser.
    fun updateMode(updated: FloatingElement) =
        onUpdate(updated.refreezeAspectRatioIfLocked())
    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(
                            when (element.shape) {
                                ElementShape.Circle, ElementShape.Pill -> CircleShape
                                else -> RoundedCornerShape(12.dp)
                            }
                        )
                        .background(Color(element.colorArgb))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = elementIconVector(element.icon),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = elementTypeLabel(element),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = elementDescription(element),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = onToggleExpanded) {
                    Text(stringResource(R.string.elements_edit))
                }
            }
            AppSwitchRow(
                title = stringResource(R.string.elements_enabled),
                checked = element.enabled,
                onCheckedChange = { onUpdate(element.copy(enabled = it)) }
            )

            if (expanded) {
                OutlinedTextField(
                    value = element.name,
                    onValueChange = { onUpdate(element.copy(name = it.take(80))) },
                    label = { Text(stringResource(R.string.elements_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SettingsGroupTitle(stringResource(R.string.elements_mode_title))
                SettingsDescription(
                    stringResource(
                        if (element.isHandle) {
                            R.string.elements_mode_desc_handle
                        } else {
                            R.string.elements_mode_desc_free
                        }
                    )
                )
                if (element.isHandle) {
                    SettingsGroupTitle(
                        stringResource(R.string.elements_mode_handle_title)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = element.handleMode == ElementHandleMode.Arc,
                            onClick = {
                                updateMode(
                                    element.copy(
                                        handleMode = ElementHandleMode.Arc,
                                        menuStyle = ElementMenuStyle.Radial,
                                        heightDp = if (element.heightDp < 72f) {
                                            96f
                                        } else {
                                            element.heightDp
                                        }
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_arc))
                            }
                        )
                        FilterChip(
                            selected = element.handleMode == ElementHandleMode.Dock,
                            onClick = {
                                updateMode(
                                    element.copy(
                                        handleMode = ElementHandleMode.Dock,
                                        menuStyle = ElementMenuStyle.Grid,
                                        heightDp = if (element.heightDp < 96f) {
                                            120f
                                        } else {
                                            element.heightDp
                                        }
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_dock))
                            }
                        )
                    }
                } else {
                    SettingsGroupTitle(
                        stringResource(R.string.elements_mode_display_title)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = element.displayMode == ElementDisplayMode.Button,
                            onClick = {
                                updateMode(
                                    element.copy(
                                        displayMode = ElementDisplayMode.Button,
                                        widthDp = if (element.widthDp > 80f) {
                                            56f
                                        } else {
                                            element.widthDp
                                        },
                                        heightDp = if (element.widthDp > 80f) {
                                            56f
                                        } else {
                                            element.heightDp
                                        },
                                        shape = if (element.widthDp > 80f) {
                                            ElementShape.Circle
                                        } else {
                                            element.shape
                                        }
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_button))
                            }
                        )
                        FilterChip(
                            selected = element.displayMode == ElementDisplayMode.Bar,
                            onClick = {
                                updateMode(
                                    element.copy(
                                        displayMode = ElementDisplayMode.Bar,
                                        widthDp = maxOf(element.widthDp, 132f),
                                        heightDp = if (element.heightDp > 72f) {
                                            52f
                                        } else {
                                            element.heightDp
                                        },
                                        shape = ElementShape.Pill
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_bar))
                            }
                        )
                    }
                    SettingsGroupTitle(
                        stringResource(R.string.elements_mode_interaction_title)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = element.interactionMode ==
                                ElementInteractionMode.Standard,
                            onClick = {
                                updateMode(
                                    element.copy(
                                        interactionMode =
                                            ElementInteractionMode.Standard
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_standard))
                            }
                        )
                        FilterChip(
                            selected = element.interactionMode ==
                                ElementInteractionMode.Orbit,
                            onClick = {
                                val preset = FloatingElement.newOfPreset(
                                    ElementPreset.OrbitBubble
                                )
                                updateMode(
                                    element.copy(
                                        interactionMode =
                                            ElementInteractionMode.Orbit,
                                        menuStyle = ElementMenuStyle.Radial,
                                        menuEntries = element.menuEntries
                                            .ifEmpty { preset.menuEntries },
                                        tap = if (
                                            element.tap.action ==
                                            GestureAction.NONE
                                        ) {
                                            preset.tap
                                        } else {
                                            element.tap
                                        },
                                        doubleTap = if (
                                            element.doubleTap.action ==
                                            GestureAction.NONE
                                        ) {
                                            preset.doubleTap
                                        } else {
                                            element.doubleTap
                                        }
                                    )
                                )
                            },
                            label = {
                                Text(stringResource(R.string.elements_mode_orbit))
                            }
                        )
                    }
                }

                SettingsGroupTitle(stringResource(R.string.elements_icon_title))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ElementIcon.entries.forEach { icon ->
                        FilterChip(
                            selected = element.icon == icon &&
                                element.customIconDrawableName.isBlank(),
                            onClick = {
                                onUpdate(
                                    element.copy(
                                        icon = icon,
                                        customIconPackPackage = "",
                                        customIconDrawableName = ""
                                    )
                                )
                            },
                            label = {
                                Icon(
                                    imageVector = elementIconVector(icon),
                                    contentDescription = elementIconLabel(icon),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                // Icônes personnalisées (idée 45) : icône précise du
                // pack global pour ce bouton/cette barre.
                if (!element.isHandle) {
                    val tools by ToolsStore.settings
                        .collectAsStateWithLifecycle()
                    var showPackPicker by remember {
                        mutableStateOf(false)
                    }
                    if (element.customIconDrawableName.isNotBlank()) {
                        SettingsDescription(
                            stringResource(
                                R.string.custom_icons_element_current,
                                element.customIconDrawableName
                            )
                        )
                        OutlinedButton(
                            onClick = {
                                onUpdate(
                                    element.copy(
                                        customIconPackPackage = "",
                                        customIconDrawableName = ""
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    R.string.custom_icons_element_reset
                                )
                            )
                        }
                    }
                    if (tools.customIconsEnabled &&
                        tools.customIconPackPackage.isNotBlank()
                    ) {
                        OutlinedButton(
                            onClick = { showPackPicker = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    R.string.custom_icons_element_pack
                                )
                            )
                        }
                    } else if (element.customIconDrawableName.isBlank()) {
                        SettingsDescription(
                            stringResource(
                                R.string.custom_icons_element_hint
                            )
                        )
                    }
                    if (showPackPicker) {
                        PackDrawablePickerDialog(
                            packPackage = tools.customIconPackPackage,
                            onPick = { drawableName ->
                                showPackPicker = false
                                onUpdate(
                                    element.copy(
                                        customIconPackPackage =
                                            tools.customIconPackPackage,
                                        customIconDrawableName =
                                            drawableName
                                    )
                                )
                            },
                            onDismiss = { showPackPicker = false }
                        )
                    }
                }

                SettingsGroupTitle(stringResource(R.string.elements_shape_title))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        ElementShape.Circle to R.string.elements_shape_circle,
                        ElementShape.Rounded to R.string.elements_shape_rounded,
                        ElementShape.Pill to R.string.elements_shape_pill,
                        ElementShape.Square to R.string.elements_shape_square
                    ).forEach { (shape, labelRes) ->
                        FilterChip(
                            selected = element.shape == shape,
                            onClick = { onUpdate(element.copy(shape = shape)) },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }

                SettingsGroupTitle(stringResource(R.string.elements_color_title))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ELEMENT_COLORS.forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(color))
                                .border(
                                    width = if (element.colorArgb == color) 3.dp else 1.dp,
                                    color = if (element.colorArgb == color) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = CircleShape
                                )
                                .clickable { onUpdate(element.copy(colorArgb = color)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onUpdate(
                                element.withAspectRatioLocked(
                                    !element.lockAspectRatio
                                )
                            )
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = element.lockAspectRatio,
                        onCheckedChange = {
                            onUpdate(element.withAspectRatioLocked(it))
                        }
                    )
                    Text(
                        text = stringResource(
                            R.string.elements_lock_aspect_ratio
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (element.lockAspectRatio) {
                    SettingsDescription(
                        stringResource(
                            R.string.elements_lock_aspect_ratio_desc,
                            String.format(
                                Locale.getDefault(), "%.2f",
                                element.effectiveAspectRatio
                            ),
                            element.widthDp.roundToInt(),
                            element.heightDp.roundToInt()
                        )
                    )
                } else {
                    SettingsDescription(
                        stringResource(
                            R.string.elements_size_effective,
                            element.widthDp.roundToInt(),
                            element.heightDp.roundToInt()
                        )
                    )
                }
                SliderSettingItem(
                    label = stringResource(R.string.elements_slider_width),
                    value = element.widthDp, range = 20f..320f,
                    onValueChange = { onUpdate(element.withWidthDp(it)) }
                )
                SliderSettingItem(
                    label = stringResource(R.string.elements_slider_height),
                    value = element.heightDp, range = 20f..320f,
                    onValueChange = { onUpdate(element.withHeightDp(it)) }
                )
                SliderSettingItem(
                    label = stringResource(R.string.elements_slider_opacity),
                    value = element.opacityPercent, range = 15f..100f, suffix = "%",
                    onValueChange = { onUpdate(element.copy(opacityPercent = it)) }
                )
                ElementAnimationChips(
                    selected = element.animationOverride,
                    globalAnimation = globalAnimation,
                    onSelect = { onUpdate(element.copy(animationOverride = it)) }
                )
                ElementDoubleTapChips(
                    selected = element.doubleTapAnimationOverride,
                    globalStyle = globalDoubleTapAnimation,
                    onSelect = {
                        onUpdate(element.copy(doubleTapAnimationOverride = it))
                    }
                )
                if (!element.isHandle) {
                    SliderSettingItem(
                        label = stringResource(R.string.elements_slider_x),
                        value = element.xPercent, range = 0f..100f, suffix = "%",
                        onValueChange = { onUpdate(element.copy(xPercent = it)) }
                    )
                }
                SliderSettingItem(
                    label = stringResource(R.string.elements_slider_y),
                    value = element.yPercent, range = 0f..100f, suffix = "%",
                    onValueChange = { onUpdate(element.copy(yPercent = it)) }
                )
                if (element.isOrbitBubble) {
                    SettingsDescription(
                        stringResource(R.string.elements_orbit_desc)
                    )
                    SliderSettingItem(
                        label = stringResource(
                            R.string.elements_slider_orbit_hold
                        ),
                        value = element.orbitHoldMs, range = 120f..800f,
                        suffix = "ms", step = 20f,
                        onValueChange = {
                            onUpdate(element.copy(orbitHoldMs = it))
                        }
                    )
                    if (element.movable) {
                        SliderSettingItem(
                            label = stringResource(
                                R.string.elements_slider_orbit_move_hold
                            ),
                            value = element.orbitMoveHoldMs,
                            range = 700f..2200f,
                            suffix = "ms", step = 50f,
                            onValueChange = {
                                onUpdate(element.copy(orbitMoveHoldMs = it))
                            }
                        )
                    }
                }
                if ((element.isHandle && element.handleMode == ElementHandleMode.Arc) || element.isOrbitBubble) {
                    SliderSettingItem(
                        label = stringResource(R.string.elements_slider_arc_radius),
                        value = element.arcRadiusDp, range = 72f..220f,
                        onValueChange = { onUpdate(element.copy(arcRadiusDp = it)) }
                    )
                }
                if (element.isHandle) {
                    SettingsGroupTitle(stringResource(R.string.elements_edge_title))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = element.edge == ElementEdge.Left,
                            onClick = { onUpdate(element.copy(edge = ElementEdge.Left)) },
                            label = { Text(stringResource(R.string.elements_edge_left)) }
                        )
                        FilterChip(
                            selected = element.edge == ElementEdge.Right,
                            onClick = { onUpdate(element.copy(edge = ElementEdge.Right)) },
                            label = { Text(stringResource(R.string.elements_edge_right)) }
                        )
                    }
                }
                AppSwitchRow(
                    title = stringResource(R.string.elements_movable),
                    checked = element.movable,
                    onCheckedChange = { onUpdate(element.copy(movable = it)) }
                )
                // BUG-006 : les deux effets d'origine, combinables.
                AppSwitchRow(
                    title = stringResource(R.string.elements_autohide_edge),
                    checked = element.autoHideEdge,
                    onCheckedChange = { onUpdate(element.copy(autoHideEdge = it)) }
                )
                AppSwitchRow(
                    title = stringResource(R.string.elements_autohide_fade),
                    checked = element.autoHideFade || element.autoHide,
                    onCheckedChange = {
                        onUpdate(element.copy(autoHideFade = it, autoHide = false))
                    }
                )
                if (element.autoHideEdge || element.autoHideFade || element.autoHide) {
                    SliderSettingItem(
                        label = stringResource(R.string.elements_slider_autohide_delay),
                        value = element.autoHideDelaySec, range = 2f..60f, suffix = "s",
                        onValueChange = { onUpdate(element.copy(autoHideDelaySec = it)) }
                    )
                }
                if (element.autoHideFade || element.autoHide) {
                    SliderSettingItem(
                        label = stringResource(R.string.elements_slider_autohide_opacity),
                        value = element.autoHideOpacityPercent, range = 5f..90f,
                        suffix = " %",
                        onValueChange = {
                            onUpdate(element.copy(autoHideOpacityPercent = it))
                        }
                    )
                }

                if (!element.isHandle) {
                    SettingsGroupTitle(stringResource(R.string.elements_triggers_title))
                    TriggerRow(R.string.elements_trigger_tap, element.tap, onPickAction) {
                        onUpdate(element.copy(tap = it))
                    }
                    TriggerRow(R.string.elements_trigger_double_tap, element.doubleTap, onPickAction) {
                        onUpdate(element.copy(doubleTap = it))
                    }
                    if (!element.isOrbitBubble) {
                    TriggerRow(R.string.elements_trigger_long, element.longPress, onPickAction) {
                        onUpdate(element.copy(longPress = it))
                    }
                    TriggerRow(R.string.elements_trigger_up, element.swipeUp, onPickAction) {
                        onUpdate(element.copy(swipeUp = it))
                    }
                    TriggerRow(R.string.elements_trigger_down, element.swipeDown, onPickAction) {
                        onUpdate(element.copy(swipeDown = it))
                    }
                    TriggerRow(R.string.elements_trigger_left, element.swipeLeft, onPickAction) {
                        onUpdate(element.copy(swipeLeft = it))
                    }
                    TriggerRow(R.string.elements_trigger_right, element.swipeRight, onPickAction) {
                        onUpdate(element.copy(swipeRight = it))
                    }
                    TriggerRow(
                        R.string.elements_trigger_swipe_long, element.swipeLong, onPickAction
                    ) {
                        onUpdate(element.copy(swipeLong = it))
                    }
                    TriggerRow(
                        R.string.elements_trigger_swipe_hold, element.swipeHold, onPickAction
                    ) {
                        onUpdate(element.copy(swipeHold = it))
                    }
                    TriggerRow(
                        R.string.gesture_trigger_swipe_hold_left,
                        element.swipeHoldLeft, onPickAction
                    ) { onUpdate(element.copy(swipeHoldLeft = it)) }
                    TriggerRow(
                        R.string.gesture_trigger_swipe_hold_right,
                        element.swipeHoldRight, onPickAction
                    ) { onUpdate(element.copy(swipeHoldRight = it)) }
                    TriggerRow(
                        R.string.gesture_trigger_swipe_hold_up,
                        element.swipeHoldUp, onPickAction
                    ) { onUpdate(element.copy(swipeHoldUp = it)) }
                    TriggerRow(
                        R.string.gesture_trigger_swipe_hold_down,
                        element.swipeHoldDown, onPickAction
                    ) { onUpdate(element.copy(swipeHoldDown = it)) }
                    }
                    if (!element.isOrbitBubble) {
                        SettingsDescription(
                            stringResource(R.string.elements_long_swipe_desc)
                        )
                    }
                }

                SettingsGroupTitle(stringResource(R.string.elements_menu_title))
                if (!element.isOrbitBubble) {
                    SettingsDescription(
                        stringResource(R.string.elements_menu_desc)
                    )
                }
                if (!element.isHandle && !element.isOrbitBubble) {
                    SettingsGroupTitle(
                        stringResource(R.string.elements_menu_trigger_title)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ElementMenuTrigger.Auto to R.string.elements_menu_trigger_auto,
                            ElementMenuTrigger.Tap to R.string.elements_trigger_tap,
                            ElementMenuTrigger.DoubleTap to
                                R.string.elements_trigger_double_tap,
                            ElementMenuTrigger.LongPress to R.string.elements_trigger_long,
                            ElementMenuTrigger.SwipeUp to R.string.elements_trigger_up,
                            ElementMenuTrigger.SwipeDown to R.string.elements_trigger_down,
                            ElementMenuTrigger.SwipeLeft to R.string.elements_trigger_left,
                            ElementMenuTrigger.SwipeRight to R.string.elements_trigger_right,
                            ElementMenuTrigger.SwipeLong to
                                R.string.elements_trigger_swipe_long,
                            ElementMenuTrigger.SwipeHold to
                                R.string.elements_trigger_swipe_hold
                        ).forEach { (trigger, labelRes) ->
                            FilterChip(
                                selected = element.menuTrigger == trigger,
                                onClick = {
                                    onUpdate(element.copy(menuTrigger = trigger))
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
                if (!element.isHandle && !element.isOrbitBubble) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ElementMenuStyle.None to R.string.elements_menu_style_none,
                            ElementMenuStyle.Radial to R.string.elements_menu_style_radial,
                            ElementMenuStyle.Grid to R.string.elements_menu_style_grid,
                            ElementMenuStyle.List to R.string.elements_menu_style_list
                        ).forEach { (style, labelRes) ->
                            FilterChip(
                                selected = element.menuStyle == style,
                                onClick = { onUpdate(element.copy(menuStyle = style)) },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                }
                element.menuEntries.forEach { entry ->
                    MenuEntryEditor(
                        entry = entry,
                        depth = 0,
                        onUpdate = { updated ->
                            onUpdate(
                                element.copy(
                                    menuEntries = element.menuEntries.map {
                                        if (it.id == entry.id) updated else it
                                    }
                                )
                            )
                        },
                        onDelete = {
                            onUpdate(
                                element.copy(
                                    menuEntries = element.menuEntries.filterNot { it.id == entry.id }
                                )
                            )
                        },
                        onPickAction = onPickAction
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (element.menuEntries.size < 16) {
                            onUpdate(
                                element.copy(
                                    menuEntries = element.menuEntries + ElementMenuEntry()
                                )
                            )
                        }
                    },
                    enabled = element.menuEntries.size < 16,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.elements_menu_add_entry))
                }

                OutlinedButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.elements_delete))
                }
            }
        }
    }
}

@Composable
private fun TriggerRow(
    labelRes: Int,
    choice: GestureActionChoice,
    onPickAction: (GestureActionChoice, (GestureActionChoice) -> Unit) -> Unit,
    onChosen: (GestureActionChoice) -> Unit
) {
    Button(
        onClick = { onPickAction(choice, onChosen) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("${stringResource(labelRes)} : ${choiceLabel(choice)}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MenuEntryEditor(
    entry: ElementMenuEntry,
    depth: Int,
    onUpdate: (ElementMenuEntry) -> Unit,
    onDelete: () -> Unit,
    onPickAction: (GestureActionChoice, (GestureActionChoice) -> Unit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = entry.label,
                onValueChange = { onUpdate(entry.copy(label = it.take(80))) },
                label = { Text(stringResource(R.string.elements_menu_entry_label)) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.elements_menu_delete_entry)
                )
            }
        }
        SettingsGroupTitle(
            stringResource(R.string.elements_menu_entry_label_mode)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !entry.iconOnlyLabel,
                onClick = { onUpdate(entry.copy(iconOnlyLabel = false)) },
                label = {
                    Text(stringResource(R.string.elements_menu_entry_label_text))
                }
            )
            FilterChip(
                selected = entry.iconOnlyLabel,
                onClick = { onUpdate(entry.copy(iconOnlyLabel = true)) },
                label = {
                    Text(
                        stringResource(
                            R.string.elements_menu_entry_label_icon_only
                        )
                    )
                }
            )
        }
        if (entry.iconOnlyLabel) {
            SettingsDescription(
                stringResource(R.string.elements_menu_entry_label_icon_desc)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ElementIcon.entries.forEach { icon ->
                    FilterChip(
                        selected = entry.labelIcon == icon &&
                            entry.labelIconDrawableName.isBlank(),
                        onClick = {
                            onUpdate(
                                entry.copy(
                                    labelIcon = icon,
                                    labelIconPackPackage = "",
                                    labelIconDrawableName = ""
                                )
                            )
                        },
                        label = {
                            Icon(
                                imageVector = elementIconVector(icon),
                                contentDescription = elementIconLabel(icon),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }
            val tools by ToolsStore.settings.collectAsStateWithLifecycle()
            var showPackPicker by remember(entry.id) { mutableStateOf(false) }
            if (entry.labelIconDrawableName.isNotBlank()) {
                SettingsDescription(
                    stringResource(
                        R.string.elements_menu_entry_icon_current,
                        entry.labelIconDrawableName
                    )
                )
                OutlinedButton(
                    onClick = {
                        onUpdate(
                            entry.copy(
                                labelIconPackPackage = "",
                                labelIconDrawableName = ""
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        stringResource(R.string.elements_menu_entry_icon_reset)
                    )
                }
            }
            if (tools.customIconsEnabled &&
                tools.customIconPackPackage.isNotBlank()
            ) {
                OutlinedButton(
                    onClick = { showPackPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.elements_menu_entry_icon_pack))
                }
            } else if (entry.labelIconDrawableName.isBlank()) {
                SettingsDescription(
                    stringResource(R.string.elements_menu_entry_icon_hint)
                )
            }
            if (showPackPicker) {
                PackDrawablePickerDialog(
                    packPackage = tools.customIconPackPackage,
                    onPick = { drawableName ->
                        showPackPicker = false
                        onUpdate(
                            entry.copy(
                                iconOnlyLabel = true,
                                labelIconPackPackage =
                                    tools.customIconPackPackage,
                                labelIconDrawableName = drawableName
                            )
                        )
                    },
                    onDismiss = { showPackPicker = false }
                )
            }
        }
        OutlinedButton(
            onClick = {
                onPickAction(entry.choice) { choice -> onUpdate(entry.copy(choice = choice)) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                stringResource(
                    R.string.elements_menu_entry_action,
                    choiceLabel(entry.choice)
                )
            )
        }
        if (depth == 0) {
            if (entry.children.isNotEmpty()) {
                SettingsGroupTitle(stringResource(R.string.elements_menu_sub_title))
            }
            entry.children.forEach { child ->
                MenuEntryEditor(
                    entry = child,
                    depth = 1,
                    onUpdate = { updated ->
                        onUpdate(
                            entry.copy(
                                children = entry.children.map {
                                    if (it.id == child.id) updated else it
                                }
                            )
                        )
                    },
                    onDelete = {
                        onUpdate(
                            entry.copy(
                                children = entry.children.filterNot { it.id == child.id }
                            )
                        )
                    },
                    onPickAction = onPickAction
                )
            }
            OutlinedButton(
                onClick = {
                    if (entry.children.size < 12) {
                        onUpdate(entry.copy(children = entry.children + ElementMenuEntry()))
                    }
                },
                enabled = entry.children.size < 12,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.elements_menu_add_sub))
            }
        }
    }
}

@Composable
private fun elementAnimationLabel(animation: GestureAnimation): String = stringResource(
    when (animation) {
        GestureAnimation.NONE -> R.string.gesture_animation_none
        GestureAnimation.CLASSIC -> R.string.gesture_animation_classic
        GestureAnimation.HALO -> R.string.gesture_animation_halo
        GestureAnimation.BOUNCE -> R.string.gesture_animation_bounce
        GestureAnimation.WAVE -> R.string.gesture_animation_wave
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlobalAnimationChips(
    selected: GestureAnimation,
    isException: Boolean? = null,
    onFollowGlobal: (() -> Unit)? = null,
    onSelect: (GestureAnimation) -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    SettingsGroupTitle(stringResource(R.string.elements_animation_global))
    ScopeBadge(isException = isException, effectiveValue = elementAnimationLabel(selected))
    SettingsDescription(stringResource(R.string.elements_animation_global_desc))
    if (onFollowGlobal != null) {
        SettingsDescription(stringResource(R.string.scope_back_to_global))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onFollowGlobal != null) {
            FilterChip(
                selected = false,
                onClick = onFollowGlobal,
                label = { Text(stringResource(R.string.like_global)) }
            )
        }
        GestureAnimation.entries.forEach { animation ->
            FilterChip(
                selected = selected == animation,
                onClick = {
                    onSelect(animation)
                    com.agupta07505.smartisland.service.EdgeGestureFeedback
                        .showPreview(context, animation, accent)
                },
                label = { Text(elementAnimationLabel(animation)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementAnimationChips(
    selected: GestureAnimation?,
    globalAnimation: GestureAnimation,
    onSelect: (GestureAnimation?) -> Unit
) {
    SettingsGroupTitle(stringResource(R.string.elements_animation_element))
    ScopeBadge(
        isException = selected != null,
        effectiveValue = elementAnimationLabel(selected ?: globalAnimation)
    )
    SettingsDescription(stringResource(R.string.elements_animation_element_desc))
    if (selected != null) {
        SettingsDescription(stringResource(R.string.scope_back_to_global))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.like_global)) }
        )
        GestureAnimation.entries.forEach { animation ->
            FilterChip(
                selected = selected == animation,
                onClick = { onSelect(animation) },
                label = { Text(elementAnimationLabel(animation)) }
            )
        }
    }
}


@Composable
private fun doubleTapStyleLabel(style: DoubleTapAnimation): String =
    stringResource(
        when (style) {
            DoubleTapAnimation.Same -> R.string.double_tap_animation_same
            DoubleTapAnimation.DoubleRing ->
                R.string.double_tap_animation_double_ring
            DoubleTapAnimation.PulsePair ->
                R.string.double_tap_animation_pulse_pair
            DoubleTapAnimation.Burst -> R.string.double_tap_animation_burst
        }
    )

/** BUG-038 : style global du double tap des éléments, avec aperçu. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlobalDoubleTapChips(
    selected: DoubleTapAnimation,
    onSelect: (DoubleTapAnimation) -> Unit
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    SettingsGroupTitle(stringResource(R.string.double_tap_animation_title))
    ScopeBadge(isException = null, effectiveValue = doubleTapStyleLabel(selected))
    SettingsDescription(stringResource(R.string.double_tap_animation_desc))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DoubleTapAnimation.entries.forEach { style ->
            FilterChip(
                selected = selected == style,
                onClick = {
                    onSelect(style)
                    com.agupta07505.smartisland.service.EdgeGestureFeedback
                        .showDoubleTapPreview(context, style, accent)
                },
                label = { Text(doubleTapStyleLabel(style)) }
            )
        }
    }
    OutlinedButton(
        onClick = {
            com.agupta07505.smartisland.service.EdgeGestureFeedback
                .showDoubleTapPreview(context, selected, accent)
        },
        enabled = selected != DoubleTapAnimation.Same,
        modifier = Modifier.fillMaxWidth()
    ) { Text(stringResource(R.string.double_tap_animation_preview)) }
}

/** BUG-038 : exception double tap par élément, retour au global évident. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ElementDoubleTapChips(
    selected: DoubleTapAnimation?,
    globalStyle: DoubleTapAnimation,
    onSelect: (DoubleTapAnimation?) -> Unit
) {
    SettingsGroupTitle(stringResource(R.string.double_tap_animation_element))
    ScopeBadge(
        isException = selected != null,
        effectiveValue = doubleTapStyleLabel(selected ?: globalStyle)
    )
    if (selected != null) {
        SettingsDescription(stringResource(R.string.scope_back_to_global))
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.like_global)) }
        )
        DoubleTapAnimation.entries.forEach { style ->
            FilterChip(
                selected = selected == style,
                onClick = { onSelect(style) },
                label = { Text(doubleTapStyleLabel(style)) }
            )
        }
    }
}
