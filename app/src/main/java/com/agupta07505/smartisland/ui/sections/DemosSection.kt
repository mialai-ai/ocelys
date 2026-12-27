/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Menu Démonstrations (1.0.0-refonte.8) : les cartes d'exemple de l'île
 * (héritées de Smart Island, autrefois cachées derrière les options
 * développeur) redeviennent accessibles depuis Île et l'accueil.
 * Île et Apparence restent des aperçus simulés ; Actions et Outils
 * exécutent réellement, pour tester (confirmation pour le sensible).
 * Onglets Gestes et Éléments retirés en refonte.11, sans intérêt.
 * Seule la catégorie affichée est composée, pour ne pas alourdir le
 * défilement des paramètres.
 */

package com.agupta07505.smartisland.ui.sections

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.INotificationRepository
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.data.VisualAutomationStore
import com.agupta07505.smartisland.model.VisualActionKind
import com.agupta07505.smartisland.model.VisualAutomationPolicy
import com.agupta07505.smartisland.model.VisualConfirmMode
import com.agupta07505.smartisland.model.VisualMatchMode
import com.agupta07505.smartisland.model.VisualRule
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.ActionCatalogBrowser
import com.agupta07505.smartisland.ui.actions.ActionPickerItem
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.service.sendDemoAction
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow

private enum class DemoCategory { Island, Actions, Tools, Automation, Appearance, Emergency }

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
                                    DemoCategory.Actions -> R.string.demos_cat_actions
                                    DemoCategory.Tools -> R.string.demos_cat_tools
                                    DemoCategory.Automation -> R.string.demos_cat_automation
                                    DemoCategory.Appearance -> R.string.demos_cat_appearance
                                    DemoCategory.Emergency -> R.string.demos_cat_emergency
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
            DemoCategory.Actions -> ActionDemoCard()
            DemoCategory.Tools -> Column(
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ToolsDemoCard()
                OneHandDemoCard()
            }
            DemoCategory.Automation -> VisualAutomationDemoCard()
            DemoCategory.Appearance -> AppearanceDemoCard(settings)
            // BUG-005 : test du raccourci d'urgence, touches en direct.
            DemoCategory.Emergency -> EmergencyDiagnosticCard()
        }
    }
}


/**
 * BUG-055 : tester depuis la démo sans aller activer ailleurs.
 * Si la fonctionnalité de l'action est désactivée, la démo propose
 * « Activer et tester » sur place ; l'activation est explicite,
 * le réglage reste ensuite modifiable dans son menu. Null = déjà
 * actif ou pas d'interrupteur simple (épingles, gravité : leur
 * consentement propre reste dans leur menu, dit à l'exécution).
 */
private fun demoEnableUpdate(
    context: android.content.Context,
    action: GestureAction
): com.agupta07505.smartisland.model.ToolsSettings? {
    val tools = ToolsStore.load(context)
    val updated = when (action) {
        GestureAction.RUN_MACRO ->
            if (tools.macrosEnabled) null else tools.copy(macrosEnabled = true)
        GestureAction.CLIPBOARD_PANEL ->
            if (tools.clipboardEnabled) null else tools.copy(clipboardEnabled = true)
        GestureAction.SWITCH_PROFILE ->
            if (tools.profilesEnabled) null else tools.copy(profilesEnabled = true)
        GestureAction.TASKS_PANEL ->
            if (tools.tasksPanelEnabled) null else tools.copy(tasksPanelEnabled = true)
        GestureAction.NOTES_PANEL ->
            if (tools.notesPanelEnabled) null else tools.copy(notesPanelEnabled = true)
        GestureAction.VOLUME_PANEL ->
            if (tools.volumePanelEnabled) null else tools.copy(volumePanelEnabled = true)
        GestureAction.BRIGHTNESS_PANEL ->
            if (tools.brightnessPanelEnabled) null
            else tools.copy(brightnessPanelEnabled = true)
        GestureAction.AGENDA_PANEL ->
            if (tools.agendaPanelEnabled) null else tools.copy(agendaPanelEnabled = true)
        // DEMANDE-009 : les deux anciennes actions activent le
        // panneau Applications unique (les deux anciens champs).
        GestureAction.RECENTS_PANEL ->
            if (tools.appsPanelEnabled) null
            else tools.withAppsPanelEnabled(true)
        GestureAction.BREEZY_PANEL ->
            if (tools.breezyPanelEnabled) null else tools.copy(breezyPanelEnabled = true)
        GestureAction.REMINDER_PANEL ->
            if (tools.reminderEnabled) null else tools.copy(reminderEnabled = true)
        GestureAction.HISTORY_PANEL ->
            if (tools.historyPanelEnabled) null else tools.copy(historyPanelEnabled = true)
        GestureAction.ISLAND_CONTROL_PANEL ->
            if (tools.islandControlPanelEnabled) null
            else tools.copy(islandControlPanelEnabled = true)
        GestureAction.APP_DRAWER_PANEL ->
            if (tools.appsPanelEnabled) null
            else tools.withAppsPanelEnabled(true)
        GestureAction.INTERNAL_SHORTCUTS_PANEL ->
            if (tools.internalShortcutsPanelEnabled) null
            else tools.copy(internalShortcutsPanelEnabled = true)
        GestureAction.UTILITY_TOOLS_PANEL ->
            if (tools.utilityToolsPanelEnabled) null
            else tools.copy(utilityToolsPanelEnabled = true)
        GestureAction.OCR_SCREEN ->
            if (tools.ocrEnabled) null
            else tools.copy(ocrEnabled = true)
        GestureAction.CAFFEINE ->
            if (tools.caffeineEnabled) null else tools.copy(caffeineEnabled = true)
        GestureAction.ONE_HAND_TOGGLE ->
            if (tools.oneHandEnabled) null else tools.copy(oneHandEnabled = true)
        GestureAction.SCROLL_PANEL ->
            if (tools.scrollPanelEnabled) null
            else tools.copy(scrollPanelEnabled = true)
        GestureAction.GESTURE_MEMO_PANEL ->
            if (tools.gestureMemoPanelEnabled) null
            else tools.copy(gestureMemoPanelEnabled = true)
        GestureAction.SCREEN_FILTER_TOGGLE ->
            if (tools.screenFilter.enabled) null
            else tools.copy(
                screenFilter = tools.screenFilter.copy(enabled = true)
            )
        else -> null
    }
    return updated
}

private val SENSITIVE_DEMO_ACTIONS = setOf(
    GestureAction.LOCK_SCREEN,
    GestureAction.POWER_MENU,
    GestureAction.DO_NOT_DISTURB,
    GestureAction.ROTATION_AUTO,
    GestureAction.SCREENSHOT,
    // #53 : la démo site web quitte Ocelys vers le navigateur,
    // confirmation explicite avec l'adresse affichée.
    GestureAction.OPEN_WEBSITE
)

@Composable
private fun ActionDemoCard() {
    val context = LocalContext.current
    val entries = remember {
        ActionCatalog.entries.filter {
            it.gestureAction?.supported == true &&
                it.gestureAction != GestureAction.NONE &&
                it.gestureAction != GestureAction.OPEN_FILE &&
                it.gestureAction != GestureAction.OPEN_FOLDER
        }
    }
    val items = rememberCatalogItems(entries)
    var selected by remember { mutableStateOf<ActionPickerItem?>(null) }
    var result by rememberSaveable { mutableStateOf("") }
    var confirmChoice by remember { mutableStateOf<GestureActionChoice?>(null) }
    var pendingTarget by remember { mutableStateOf<GestureAction?>(null) }
    var pendingPicker by remember { mutableStateOf<GestureAction?>(null) }
    var pendingEnable by remember { mutableStateOf<GestureActionChoice?>(null) }

    fun execute(choice: GestureActionChoice, afterEnable: Boolean = false) {
        if (!context.isOverlayAccessibilityServiceEnabled()) {
            result = context.getString(R.string.demos_execute_needs_service)
            return
        }
        if (!afterEnable && demoEnableUpdate(context, choice.action) != null) {
            pendingEnable = choice
            result = context.getString(R.string.demos_enable_first)
            return
        }
        pendingEnable = null
        sendDemoAction(context, choice)
        result = context.getString(
            R.string.demos_execute_sent,
            choice.label.ifBlank { selected?.label.orEmpty() }
        )
    }

    fun requestExecute(choice: GestureActionChoice) {
        if (choice.action in SENSITIVE_DEMO_ACTIONS) {
            confirmChoice = choice
        } else {
            execute(choice)
        }
    }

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
                    result = ""
                },
                listHeightDp = 320
            )
            Text(
                text = when {
                    result.isNotBlank() -> result
                    selected == null -> stringResource(R.string.demos_actions_pick)
                    else -> stringResource(
                        R.string.demos_actions_selected, selected?.label.orEmpty()
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            pendingEnable?.let { choice ->
                FilledTonalButton(
                    onClick = {
                        demoEnableUpdate(context, choice.action)?.let {
                            ToolsStore.save(context, it)
                        }
                        execute(choice, afterEnable = true)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.demos_enable_and_test))
                }
            }
            FilledTonalButton(
                onClick = {
                    val action = selected?.entry?.gestureAction ?: return@FilledTonalButton
                    when {
                        actionNeedsToolTarget(action) -> pendingTarget = action
                        action == GestureAction.OPEN_APP ||
                            action == GestureAction.OPEN_APP_FLOATING ||
                            action == GestureAction.OPEN_SPLIT_PAIR ||
                            action == GestureAction.OPEN_SETTING -> pendingPicker = action
                        else -> requestExecute(GestureActionChoice(action))
                    }
                },
                enabled = selected != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.demos_execute))
            }
        }
    }

    confirmChoice?.let { choice ->
        AlertDialog(
            onDismissRequest = { confirmChoice = null },
            title = { Text(stringResource(R.string.demos_execute_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.demos_execute_confirm_text,
                        choice.label.ifBlank { selected?.label.orEmpty() }
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmChoice = null
                    execute(choice)
                }) { Text(stringResource(R.string.demos_execute)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmChoice = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
    pendingTarget?.let { action ->
        ToolTargetPickerDialog(
            action = action,
            onDismiss = { pendingTarget = null },
            onSelect = { choice ->
                pendingTarget = null
                requestExecute(choice)
            }
        )
    }
    pendingPicker?.let { action ->
        if (action == GestureAction.OPEN_SPLIT_PAIR) {
            SplitPairPickerDialog(
                onDismiss = { pendingPicker = null },
                onSelect = { choice ->
                    pendingPicker = null
                    requestExecute(choice)
                }
            )
        } else if ((action == GestureAction.OPEN_APP ||
                    action == GestureAction.OPEN_APP_FLOATING)) {
            AppPickerDialog(
                onDismiss = { pendingPicker = null },
                onSelect = { app ->
                    pendingPicker = null
                    requestExecute(
                        GestureActionChoice(action, app.packageName, app.label)
                    )
                }
            )
        } else {
            SettingPickerDialog(
                onDismiss = { pendingPicker = null },
                onSelect = { key, label ->
                    pendingPicker = null
                    requestExecute(GestureActionChoice(action, key, label))
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsDemoCard() {
    val context = LocalContext.current
    var selectedAction by remember { mutableStateOf<GestureAction?>(null) }
    var selectedName by rememberSaveable { mutableStateOf("") }
    var result by rememberSaveable { mutableStateOf("") }
    var pendingTarget by remember { mutableStateOf<GestureAction?>(null) }
    var pendingEnable by remember { mutableStateOf<GestureActionChoice?>(null) }
    val options = listOf(
        GestureAction.RUN_MACRO to R.string.tools_macros_title,
        GestureAction.CLIPBOARD_PANEL to R.string.tools_clipboard_title,
        GestureAction.SWITCH_PROFILE to R.string.tools_profiles_title,
        GestureAction.TASKS_PANEL to R.string.tools_panel_tasks,
        GestureAction.NOTES_PANEL to R.string.tools_panel_notes,
        GestureAction.VOLUME_PANEL to R.string.tools_panel_volume,
        GestureAction.BRIGHTNESS_PANEL to R.string.tools_panel_brightness,
        GestureAction.AGENDA_PANEL to R.string.tools_panel_agenda,
        GestureAction.APP_DRAWER_PANEL to R.string.app_drawer_title,
        GestureAction.BREEZY_PANEL to R.string.tools_panel_breezy,
        GestureAction.REMINDER_PANEL to R.string.tools_panel_reminder,
        GestureAction.HISTORY_PANEL to R.string.tools_panel_history,
        GestureAction.CAFFEINE to R.string.tools_caffeine_title,
        GestureAction.PINS_PANEL to R.string.pins_title,
        GestureAction.PIN_SCREEN_TEXT to R.string.gesture_action_pin_screen_text,
        GestureAction.ONE_HAND_TOGGLE to R.string.one_hand_title,
        GestureAction.GRAVITY_TRIGGER to R.string.gravity_title,
        GestureAction.INTERNAL_SHORTCUTS_PANEL to
            R.string.tools_panel_internal_shortcuts,
        GestureAction.UTILITY_TOOLS_PANEL to
            R.string.tools_panel_utility_tools,
        GestureAction.OCR_SCREEN to R.string.tools_ocr_title,
        GestureAction.SCROLL_PANEL to R.string.scroll_panel_title,
        GestureAction.PAUSE_GESTURES_10S to
            R.string.gesture_action_pause_gestures_10s,
        GestureAction.GESTURE_MEMO_PANEL to R.string.gesture_memo_title,
        GestureAction.SCREEN_FILTER_TOGGLE to R.string.screen_filter_title,
        GestureAction.SCREEN_RECORD_SYSTEM to
            R.string.gesture_action_screen_record_system,
        GestureAction.STEP_COUNTER_PANEL to R.string.step_counter_title
    )

    fun execute(choice: GestureActionChoice, afterEnable: Boolean = false) {
        if (!context.isOverlayAccessibilityServiceEnabled()) {
            result = context.getString(R.string.demos_execute_needs_service)
            return
        }
        if (!afterEnable && demoEnableUpdate(context, choice.action) != null) {
            pendingEnable = choice
            result = context.getString(R.string.demos_enable_first)
            return
        }
        pendingEnable = null
        sendDemoAction(context, choice)
        result = context.getString(
            R.string.tools_demo_sent,
            choice.label.ifBlank { selectedName }
        )
    }

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.tools_demo_title))
            Text(
                text = stringResource(R.string.tools_demo_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { (action, labelRes) ->
                    val label = stringResource(labelRes)
                    FilterChip(
                        selected = selectedAction == action,
                        onClick = {
                            selectedAction = action
                            selectedName = label
                            result = ""
                        },
                        label = { Text(label) }
                    )
                }
            }
            if (result.isNotBlank()) {
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            pendingEnable?.let { choice ->
                FilledTonalButton(
                    onClick = {
                        demoEnableUpdate(context, choice.action)?.let {
                            ToolsStore.save(context, it)
                        }
                        execute(choice, afterEnable = true)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.demos_enable_and_test))
                }
            }
            FilledTonalButton(
                onClick = {
                    val action = selectedAction ?: return@FilledTonalButton
                    if (actionNeedsToolTarget(action)) {
                        pendingTarget = action
                    } else {
                        execute(GestureActionChoice(action))
                    }
                },
                enabled = selectedAction != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.tools_demo_execute))
            }
        }
    }

    pendingTarget?.let { action ->
        ToolTargetPickerDialog(
            action = action,
            onDismiss = { pendingTarget = null },
            onSelect = { choice ->
                pendingTarget = null
                execute(choice)
            }
        )
    }
}


/**
 * Démo mode une main (1.3.0) : activation explicite puis ouverture
 * réelle du pavé, pour juger le prototype sur place, ici puis dans
 * une autre application. Refermer par le bouton ci-dessous, le
 * bouton fermer du pavé, ou la fermeture automatique.
 */
@Composable
private fun OneHandDemoCard() {
    val context = LocalContext.current
    var result by rememberSaveable { mutableStateOf("") }

    fun toggle() {
        if (!context.isOverlayAccessibilityServiceEnabled()) {
            result = context.getString(R.string.one_hand_needs_service)
            return
        }
        result = ""
        sendDemoAction(
            context,
            GestureActionChoice(GestureAction.ONE_HAND_TOGGLE)
        )
    }

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.one_hand_demo_title))
            Text(
                text = stringResource(R.string.one_hand_demo_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = {
                    val current = ToolsStore.load(context)
                    if (!current.oneHandEnabled) {
                        ToolsStore.save(
                            context, current.copy(oneHandEnabled = true)
                        )
                    }
                    toggle()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.one_hand_demo_enable_try))
            }
            TextButton(
                onClick = { toggle() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.one_hand_demo_close))
            }
            if (result.isNotBlank()) {
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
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

/**
 * Démo automatisation visuelle (phase 3) : simulation honnête, car
 * l'écran d'Ocelys lui-même n'est jamais observé par le moteur. On
 * vérifie la correspondance et la confirmation forcée, puis on peut
 * créer la règle de démonstration (désactivée) à activer ensuite
 * dans l'écran Automatisation visuelle.
 */
@Composable
private fun VisualAutomationDemoCard() {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("Continuer") }
    var sample by rememberSaveable { mutableStateOf("Continuer sans compte") }
    var result by rememberSaveable { mutableStateOf("") }
    val matches = VisualAutomationPolicy.matches(
        query, sample, VisualMatchMode.Contains
    )
    val destructive = VisualAutomationPolicy.looksDestructive(sample)

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.visual_demo_title))
            Text(
                text = stringResource(R.string.visual_demo_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(VisualRule.MAX_QUERY_CHARS) },
                label = { Text(stringResource(R.string.visual_field_query)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = sample,
                onValueChange = { sample = it.take(VisualRule.MAX_QUERY_CHARS) },
                label = { Text(stringResource(R.string.visual_demo_sample)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Text(
                text = when {
                    query.isBlank() -> stringResource(R.string.visual_demo_no_match)
                    matches && destructive ->
                        stringResource(R.string.visual_demo_match_confirm)
                    matches -> stringResource(R.string.visual_demo_match)
                    else -> stringResource(R.string.visual_demo_no_match)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (matches) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            FilledTonalButton(
                onClick = {
                    val current = VisualAutomationStore.load(context)
                    val rule = VisualRule(
                        name = context.getString(R.string.visual_demo_rule_name),
                        enabled = false,
                        query = query.trim().ifBlank { "Continuer" },
                        actionKind = VisualActionKind.ClickElement,
                        confirmMode = VisualConfirmMode.Always
                    )
                    VisualAutomationStore.save(context, current.withRule(rule))
                    result = context.getString(R.string.visual_demo_created)
                },
                enabled = query.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.visual_demo_create))
            }
            if (result.isNotBlank()) {
                Text(
                    text = result,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
