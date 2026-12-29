/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Écran Macros et panneaux (1.0.0-refonte.11, idées 3 à 7 et 59) :
 * macros éditables, presse-papiers opt-in, profils à priorité explicite,
 * panneaux flottants et caféine. Tout optionnel, désactivé par défaut.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Vibration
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.service.ReminderNotifications
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.MacroStep
import com.agupta07505.smartisland.model.OcelysMacro
import com.agupta07505.smartisland.model.OneHandSide
import com.agupta07505.smartisland.model.OcelysProfile
import com.agupta07505.smartisland.model.ProfileCondition
import com.agupta07505.smartisland.model.ProfileOrientation
import com.agupta07505.smartisland.model.SavedText
import com.agupta07505.smartisland.model.ScreenFilterSettings
import com.agupta07505.smartisland.model.ScreenFilterTint
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.search.searchAnchor
import com.agupta07505.smartisland.service.sendDemoAction
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import java.util.Calendar
import java.util.Locale
import com.agupta07505.smartisland.util.OcelysMessage

/** Actions qui demandent de choisir une cible (macro, profil, texte). */
internal fun actionNeedsToolTarget(action: GestureAction): Boolean =
    action == GestureAction.RUN_MACRO ||
        action == GestureAction.SWITCH_PROFILE ||
        action == GestureAction.PASTE_TEXT ||
        action == GestureAction.RUN_SEQUENCE ||
        // #53 : l'adresse du site se saisit et se valide ici, comme
        // les autres cibles ; tous les écrans qui choisissent une
        // action (gestes, éléments, deux doigts, composés, macros,
        // démos, automatisation) passent par ce même dialogue.
        action == GestureAction.OPEN_WEBSITE

/** Dialogue de choix de cible, partagé par Gestes, Éléments et Macros. */
@Composable
internal fun ToolTargetPickerDialog(
    action: GestureAction,
    onDismiss: () -> Unit,
    onSelect: (GestureActionChoice) -> Unit
) {
    val context = LocalContext.current
    if (action == GestureAction.OPEN_WEBSITE) {
        WebsiteUrlDialog(onDismiss = onDismiss, onSelect = onSelect)
        return
    }
    LaunchedEffect(Unit) { ToolsStore.load(context) }
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        com.agupta07505.smartisland.data.VisualAutomationStore.load(context)
    }
    val visual by com.agupta07505.smartisland.data.VisualAutomationStore
        .settings.collectAsStateWithLifecycle()
    val options: List<Pair<String, String>> = when (action) {
        GestureAction.RUN_MACRO -> tools.macros.mapIndexed { index, macro ->
            macro.id to macro.name.ifBlank {
                context.getString(R.string.tools_macro_unnamed, index + 1)
            }
        }
        GestureAction.SWITCH_PROFILE -> tools.profiles.mapIndexed { index, profile ->
            profile.id to profile.name.ifBlank {
                context.getString(R.string.tools_profile_unnamed, index + 1)
            }
        }
        GestureAction.PASTE_TEXT -> tools.savedTexts.map { entry ->
            entry.id to entry.title.ifBlank { entry.text.take(60) }
        }
        GestureAction.RUN_SEQUENCE -> visual.sequences.mapIndexed { index, seq ->
            seq.id to seq.name.ifBlank {
                context.getString(R.string.sequence_unnamed, index + 1)
            }
        }
        else -> emptyList()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(gestureActionLabel(action)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (options.isEmpty()) {
                    Text(stringResource(R.string.tools_target_empty))
                }
                options.forEach { (id, label) ->
                    OutlinedButton(
                        onClick = { onSelect(GestureActionChoice(action, id, label)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

/**
 * #53 : saisie de l'adresse du site. Validation immédiate et
 * honnête : le bouton reste inactif tant que l'adresse n'est pas un
 * site http/https propre, l'erreur dit pourquoi. Aucune vérification
 * réseau (Ocelys n'en fait pas) : seule la forme est validée, la
 * page s'ouvrira dans le navigateur du système à l'exécution.
 */
@Composable
internal fun WebsiteUrlDialog(
    onDismiss: () -> Unit,
    onSelect: (GestureActionChoice) -> Unit
) {
    var text by remember { mutableStateOf("") }
    val normalized =
        com.agupta07505.smartisland.model.WebsiteUrl.normalize(text)
    val showError = text.isNotBlank() && normalized == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.website_url_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.website_url_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(2048) },
                    singleLine = true,
                    isError = showError,
                    placeholder = {
                        Text(stringResource(R.string.website_url_hint))
                    },
                    supportingText = if (showError) {
                        { Text(stringResource(R.string.website_url_invalid)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        autoCorrectEnabled = false
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = normalized != null,
                onClick = {
                    val url = normalized ?: return@TextButton
                    onSelect(
                        GestureActionChoice(
                            GestureAction.OPEN_WEBSITE, url,
                            com.agupta07505.smartisland.model.WebsiteUrl
                                .hostOf(url)
                        )
                    )
                }
            ) { Text(stringResource(R.string.website_url_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ToolsSection(onOpenVibrations: () -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ToolsStore.load(context) }
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    fun update(updated: ToolsSettings) = ToolsStore.save(context, updated)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // DEMANDE-003 : les panneaux vivent avec la configuration
        // des autres actions ; les macros ont rejoint
        // l'automatisation. Aucun réglage déplacé en stockage.
        SettingsDescription(stringResource(R.string.tools_desc))
        com.agupta07505.smartisland.ui.components.ClickableRowItem(
            label = stringResource(R.string.vibrations_menu_title),
            subtitle = stringResource(R.string.vibrations_menu_desc),
            icon = androidx.compose.material.icons.Icons.Rounded.Vibration,
            onClick = onOpenVibrations
        )
        EmergencyCard()
        CompoundGesturesCard(tools, ::update)
        TwoFingerGesturesCard(tools, ::update)
        VisualFeedbackCard(tools, ::update)
        AppDrawerCard(tools, ::update)
        CustomIconsCard(tools, ::update)
        ClipboardCard(tools, ::update)
        OneHandCard(tools, ::update)
        ScrollPanelCard(tools, ::update)
        ProfilesCard(tools, ::update)
        PanelsCard(tools, ::update)
        StatsStripCard(tools, ::update)
        CaffeineCard(tools, ::update)
        ScreenFilterCard(tools, ::update)
        StepCounterCard(tools, ::update)
        LyricsCard(tools, ::update)
    }
}

/**
 * DEMANDE-003 : macros affichées dans « Macros et automatisation »,
 * avec l'automatisation visuelle et les séquences. Même carte,
 * mêmes réglages stockés, recherche inchangée (tools.macros).
 */
@Composable
fun MacrosAutomationSection() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ToolsStore.load(context) }
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(
            stringResource(R.string.macros_automation_desc)
        )
        MacrosCard(tools) { updated -> ToolsStore.save(context, updated) }
    }
}

@Composable
private fun EmergencyCard() {
    val context = LocalContext.current
    val stopped by EmergencyStop.stopped.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { EmergencyStop.isStopped(context) }
    CollapsibleCard(
        title = stringResource(R.string.emergency_title),
        stateKey = "tools.emergency",
        initiallyExpanded = stopped
    ) {
        SettingsDescription(stringResource(R.string.emergency_desc))
        if (stopped) {
            SettingsDescription(stringResource(R.string.emergency_stopped))
        }
        Button(
            onClick = { EmergencyStop.requestReactivate(context) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.emergency_reactivate)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MacrosCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    var stepPickerFor by remember { mutableStateOf<String?>(null) }
    var pendingTarget by remember {
        mutableStateOf<Pair<String, GestureAction>?>(null)
    }

    fun updateMacro(macro: OcelysMacro) {
        update(tools.copy(macros = tools.macros.map {
            if (it.id == macro.id) macro else it
        }))
    }

    CollapsibleCard(
        title = stringResource(R.string.tools_macros_title),
        stateKey = "tools.macros",
        searchKeyPrefix = "tools.macros",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.tools_macros_enable),
                subtitle = stringResource(R.string.tools_macros_desc),
                checked = tools.macrosEnabled,
                onCheckedChange = { update(tools.copy(macrosEnabled = it)) },
                searchKey = "tools.macros"
            )
            SettingsDescription(stringResource(R.string.tools_macro_guard))
            // BUG-039 : macro manuelle vs automatisation/séquence.
            SettingsDescription(
                stringResource(R.string.tools_macros_distinction)
            )
            if (tools.macros.isEmpty()) {
                SettingsDescription(stringResource(R.string.tools_macro_empty))
            }
            tools.macros.forEachIndexed { index, macro ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = macro.name,
                            onValueChange = { updateMacro(macro.copy(name = it.take(80))) },
                            label = {
                                Text(
                                    macro.name.ifBlank {
                                        stringResource(
                                            R.string.tools_macro_unnamed, index + 1
                                        )
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            update(tools.copy(
                                macros = tools.macros.filterNot { it.id == macro.id }
                            ))
                        }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(
                                    R.string.tools_macro_delete
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    AppSwitchRow(
                        title = stringResource(R.string.tools_macro_run),
                        subtitle = stringResource(R.string.tools_macro_steps) +
                            " : ${macro.steps.size}",
                        checked = macro.enabled,
                        onCheckedChange = { updateMacro(macro.copy(enabled = it)) }
                    )
                    macro.steps.forEachIndexed { stepIndex, step ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${stepIndex + 1}. " +
                                    step.choice.label.ifBlank {
                                        gestureActionLabel(step.choice.action)
                                    },
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    if (stepIndex > 0) {
                                        val steps = macro.steps.toMutableList()
                                        val moved = steps.removeAt(stepIndex)
                                        steps.add(stepIndex - 1, moved)
                                        updateMacro(macro.copy(steps = steps))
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
                                    if (stepIndex < macro.steps.lastIndex) {
                                        val steps = macro.steps.toMutableList()
                                        val moved = steps.removeAt(stepIndex)
                                        steps.add(stepIndex + 1, moved)
                                        updateMacro(macro.copy(steps = steps))
                                    }
                                },
                                enabled = stepIndex < macro.steps.lastIndex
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
                                updateMacro(macro.copy(
                                    steps = macro.steps.filterNot { it.id == step.id }
                                ))
                            }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.tools_delete),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        SliderSettingItem(
                            label = stringResource(R.string.tools_macro_step_delay),
                            value = step.delayAfterMs,
                            range = 0f..5_000f,
                            onValueChange = { value ->
                                updateMacro(macro.copy(
                                    steps = macro.steps.map {
                                        if (it.id == step.id) {
                                            it.copy(delayAfterMs = value)
                                        } else {
                                            it
                                        }
                                    }
                                ))
                            },
                            suffix = "ms",
                            step = 50f
                        )
                    }
                    OutlinedButton(
                        onClick = { stepPickerFor = macro.id },
                        enabled = macro.steps.size < OcelysMacro.MAX_STEPS,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(stringResource(R.string.tools_macro_add_step))
                    }
                }
            }
            Button(
                onClick = {
                    if (tools.macros.size < ToolsSettings.MAX_MACROS) {
                        update(tools.copy(macros = tools.macros + OcelysMacro()))
                    }
                },
                enabled = tools.macros.size < ToolsSettings.MAX_MACROS,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(stringResource(R.string.tools_macro_add))
            }
        }
    }

    stepPickerFor?.let { macroId ->
        val entries = ActionCatalog.entries.filter {
            val action = it.gestureAction
            action != null && action.supported &&
                action != GestureAction.RUN_MACRO &&
                action != GestureAction.OPEN_APP &&
                action != GestureAction.OPEN_FILE &&
                action != GestureAction.OPEN_FOLDER &&
                action != GestureAction.OPEN_SETTING
        }
        SharedActionPickerDialog(
            title = stringResource(R.string.tools_macro_add_step),
            items = rememberCatalogItems(entries),
            currentId = null,
            onDismiss = { stepPickerFor = null },
            onSelect = { item ->
                stepPickerFor = null
                val action = item.entry.gestureAction ?: GestureAction.NONE
                if (actionNeedsToolTarget(action)) {
                    pendingTarget = macroId to action
                } else {
                    val macro = tools.macros.firstOrNull { it.id == macroId }
                    if (macro != null) {
                        updateMacro(macro.copy(
                            steps = macro.steps + MacroStep(
                                choice = GestureActionChoice(action)
                            )
                        ))
                    }
                }
            }
        )
    }
    pendingTarget?.let { (macroId, action) ->
        ToolTargetPickerDialog(
            action = action,
            onDismiss = { pendingTarget = null },
            onSelect = { choice ->
                pendingTarget = null
                val macro = tools.macros.firstOrNull { it.id == macroId }
                if (macro != null) {
                    updateMacro(macro.copy(
                        steps = macro.steps + MacroStep(choice = choice)
                    ))
                }
            }
        )
    }
}

@Composable
private fun ClipboardCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }

    CollapsibleCard(
        title = stringResource(R.string.tools_clipboard_title),
        stateKey = "tools.clipboard",
        searchKeyPrefix = "tools.clipboard",
        searchKeyPrefixes = listOf("tools.copyScreenText"),
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.tools_clipboard_enable),
                subtitle = stringResource(R.string.tools_clipboard_desc),
                checked = tools.clipboardEnabled,
                onCheckedChange = { update(tools.copy(clipboardEnabled = it)) },
                searchKey = "tools.clipboard"
            )
            AppSwitchRow(
                title = stringResource(R.string.copy_screen_enable),
                subtitle = stringResource(R.string.copy_screen_desc),
                checked = tools.copyScreenTextEnabled,
                onCheckedChange = {
                    update(tools.copy(copyScreenTextEnabled = it))
                },
                searchKey = "tools.copyScreenText"
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_clipboard_history_enable),
                subtitle = stringResource(R.string.tools_clipboard_history_desc),
                checked = tools.clipboardHistoryEnabled,
                onCheckedChange = {
                    update(tools.copy(clipboardHistoryEnabled = it))
                }
            )
            SettingsGroupTitle(stringResource(R.string.tools_clipboard_saved))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80) },
                label = { Text(stringResource(R.string.tools_text_title_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(4_000) },
                label = { Text(stringResource(R.string.tools_text_hint)) },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (text.isNotBlank() &&
                        tools.savedTexts.size < ToolsSettings.MAX_SAVED_TEXTS
                    ) {
                        update(tools.copy(
                            savedTexts = tools.savedTexts + SavedText(
                                title = title.trim(), text = text
                            )
                        ))
                        title = ""
                        text = ""
                    }
                },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.tools_text_add))
            }
            if (tools.savedTexts.isEmpty()) {
                SettingsDescription(stringResource(R.string.tools_text_empty))
            }
            tools.savedTexts.forEach { entry ->
                SavedTextRow(
                    entry = entry,
                    onCopy = { copyText(context, entry.text) },
                    onDelete = {
                        update(tools.copy(
                            savedTexts = tools.savedTexts.filterNot { it.id == entry.id }
                        ))
                    }
                )
            }
            if (tools.clipboardHistoryEnabled) {
                SettingsGroupTitle(stringResource(R.string.tools_clipboard_history))
                if (tools.clipboardHistory.isEmpty()) {
                    SettingsDescription(stringResource(R.string.tools_history_empty))
                }
                tools.clipboardHistory.forEach { entry ->
                    SavedTextRow(
                        entry = entry,
                        onCopy = { copyText(context, entry.text) },
                        onDelete = {
                            update(tools.copy(
                                clipboardHistory = tools.clipboardHistory
                                    .filterNot { it.id == entry.id }
                            ))
                        }
                    )
                }
                if (tools.clipboardHistory.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { update(tools.copy(clipboardHistory = emptyList())) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.tools_history_clear))
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedTextRow(entry: SavedText, onCopy: () -> Unit, onDelete: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title.ifBlank { entry.text },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2
            )
            if (entry.title.isNotBlank()) {
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
        TextButton(onClick = onCopy) { Text(stringResource(R.string.tools_copy)) }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.tools_delete),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun copyText(context: Context, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java)
    manager?.setPrimaryClip(ClipData.newPlainText("Ocelys", text))
    OcelysMessage.show(context, context.getString(R.string.tools_copied), long = false)
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OneHandCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val context = LocalContext.current
    var result by remember { mutableStateOf("") }
    val opacityOverride = tools.panelOpacityPercent[ToolsSettings.ONE_HAND_OPACITY_KEY]

    CollapsibleCard(
        title = stringResource(R.string.one_hand_title),
        stateKey = "tools.oneHand",
        searchKeyPrefix = "tools.oneHand",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.one_hand_enable),
                subtitle = stringResource(R.string.one_hand_desc),
                checked = tools.oneHandEnabled,
                onCheckedChange = { update(tools.copy(oneHandEnabled = it)) },
                searchKey = "tools.oneHand"
            )
            SettingsDescription(stringResource(R.string.one_hand_limit))
            Text(
                text = stringResource(R.string.one_hand_side),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OneHandSide.entries.forEach { side ->
                    FilterChip(
                        selected = tools.oneHandSide == side,
                        onClick = {
                            // Changer de côté replace le pavé de ce
                            // côté : la position manuelle est oubliée.
                            update(
                                tools.copy(
                                    oneHandSide = side,
                                    oneHandPadXPercent = -1f,
                                    oneHandPadYPercent = -1f
                                )
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    if (side == OneHandSide.Left) {
                                        R.string.one_hand_side_left
                                    } else {
                                        R.string.one_hand_side_right
                                    }
                                )
                            )
                        }
                    )
                }
            }
            SliderSettingItem(
                label = stringResource(R.string.one_hand_sensitivity),
                value = tools.oneHandSensitivity,
                range = 0.8f..3f,
                onValueChange = { update(tools.copy(oneHandSensitivity = it)) },
                suffix = "",
                step = 0.1f,
                valueText = {
                    String.format(Locale.getDefault(), "%.1f \u00d7", it)
                }
            )
            SliderSettingItem(
                label = stringResource(R.string.one_hand_size),
                value = tools.oneHandSizeDp,
                range = 104f..176f,
                onValueChange = { update(tools.copy(oneHandSizeDp = it)) },
                suffix = "dp",
                step = 4f
            )
            AppSwitchRow(
                title = stringResource(R.string.one_hand_title) + " \u2014 " +
                    stringResource(R.string.like_global),
                subtitle = if (opacityOverride == null) {
                    stringResource(
                        R.string.tools_panels_opacity_follows,
                        tools.oneHandOpacityPercent().toInt()
                    )
                } else {
                    stringResource(
                        R.string.tools_panels_opacity_exception,
                        opacityOverride.toInt()
                    )
                },
                checked = opacityOverride == null,
                onCheckedChange = { likeGlobal ->
                    update(
                        tools.copy(
                            panelOpacityPercent = if (likeGlobal) {
                                tools.panelOpacityPercent -
                                    ToolsSettings.ONE_HAND_OPACITY_KEY
                            } else {
                                tools.panelOpacityPercent +
                                    (ToolsSettings.ONE_HAND_OPACITY_KEY to
                                        tools.oneHandOpacityPercent())
                            }
                        )
                    )
                }
            )
            if (opacityOverride != null) {
                ScopeBadge(
                    isException = true,
                    effectiveValue = "${opacityOverride.toInt()} %"
                )
                SliderSettingItem(
                    label = stringResource(R.string.one_hand_title) + " \u2014 " +
                        stringResource(R.string.scope_exception_badge),
                    value = opacityOverride,
                    range = 40f..100f,
                    onValueChange = { value ->
                        update(
                            tools.copy(
                                panelOpacityPercent = tools.panelOpacityPercent +
                                    (ToolsSettings.ONE_HAND_OPACITY_KEY to value)
                            )
                        )
                    },
                    suffix = "%",
                    step = 1f
                )
            }
            AppSwitchRow(
                title = stringResource(R.string.one_hand_keep_open),
                subtitle = stringResource(R.string.one_hand_keep_open_desc),
                checked = tools.oneHandKeepOpen,
                onCheckedChange = { update(tools.copy(oneHandKeepOpen = it)) }
            )
            SettingsDescription(stringResource(R.string.one_hand_try_desc))
            Button(
                onClick = {
                    if (!context.isOverlayAccessibilityServiceEnabled()) {
                        result = context.getString(R.string.one_hand_needs_service)
                    } else {
                        result = ""
                        sendDemoAction(
                            context,
                            GestureActionChoice(GestureAction.ONE_HAND_TOGGLE)
                        )
                    }
                },
                enabled = tools.oneHandEnabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.one_hand_try))
            }
            if (result.isNotBlank()) {
                SettingsDescription(result)
            }
        }
    }
}


@Composable
private fun ScrollPanelCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val context = LocalContext.current
    CollapsibleCard(
        title = stringResource(R.string.scroll_panel_title),
        stateKey = "tools.scrollPanel",
        searchKeyPrefix = "tools.scrollPanel",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.scroll_panel_enable),
                subtitle = stringResource(R.string.scroll_panel_desc),
                checked = tools.scrollPanelEnabled,
                onCheckedChange = { update(tools.copy(scrollPanelEnabled = it)) },
                searchKey = "tools.scrollPanel"
            )
            AppSwitchRow(
                title = stringResource(R.string.scroll_panel_halo_rail),
                subtitle = stringResource(R.string.scroll_panel_halo_rail_desc),
                checked = tools.scrollPanelHaloRailEnabled,
                onCheckedChange = {
                    update(tools.copy(scrollPanelHaloRailEnabled = it))
                },
                searchKey = "tools.scrollPanel.haloRail"
            )
            Button(
                onClick = {
                    sendDemoAction(
                        context,
                        GestureActionChoice(GestureAction.SCROLL_PANEL)
                    )
                },
                enabled = tools.scrollPanelEnabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.scroll_panel_try))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfilesCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    var appPickerFor by remember { mutableStateOf<String?>(null) }

    fun updateProfile(profile: OcelysProfile) {
        update(tools.copy(profiles = tools.profiles.map {
            if (it.id == profile.id) profile else it
        }))
    }

    val calendar = Calendar.getInstance()
    val minuteOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 +
        calendar.get(Calendar.MINUTE)
    val active = tools.activeProfile(minuteOfDay, null, landscape = false)

    CollapsibleCard(
        title = stringResource(R.string.tools_profiles_title),
        stateKey = "tools.profiles",
        searchKeyPrefix = "tools.profiles",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.tools_profiles_enable),
                subtitle = stringResource(R.string.tools_profiles_desc),
                checked = tools.profilesEnabled,
                onCheckedChange = { update(tools.copy(profilesEnabled = it)) },
                searchKey = "tools.profiles"
            )
            SettingsDescription(
                if (active != null) {
                    stringResource(R.string.tools_profile_active, active.name)
                } else {
                    stringResource(R.string.tools_profile_none_active)
                }
            )
            if (tools.profiles.isEmpty()) {
                SettingsDescription(stringResource(R.string.tools_profile_empty))
            }
            tools.profiles.forEachIndexed { index, profile ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = profile.name,
                            onValueChange = {
                                updateProfile(profile.copy(name = it.take(80)))
                            },
                            label = {
                                Text(
                                    profile.name.ifBlank {
                                        stringResource(
                                            R.string.tools_profile_unnamed, index + 1
                                        )
                                    }
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = {
                            update(tools.copy(
                                profiles = tools.profiles.filterNot { it.id == profile.id },
                                manualProfileId = if (tools.manualProfileId == profile.id) {
                                    ""
                                } else {
                                    tools.manualProfileId
                                }
                            ))
                        }) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = stringResource(
                                    R.string.tools_profile_delete
                                ),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    AppSwitchRow(
                        title = profile.name.ifBlank {
                            stringResource(R.string.tools_profile_unnamed, index + 1)
                        },
                        checked = profile.enabled,
                        onCheckedChange = { updateProfile(profile.copy(enabled = it)) }
                    )
                    SliderSettingItem(
                        label = stringResource(R.string.tools_profile_priority),
                        value = profile.priority.toFloat(),
                        range = -10f..10f,
                        onValueChange = {
                            updateProfile(profile.copy(priority = it.toInt()))
                        },
                        suffix = ""
                    )
                    Text(
                        text = stringResource(R.string.tools_profile_condition),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ProfileCondition.entries.forEach { condition ->
                            FilterChip(
                                selected = profile.condition == condition,
                                onClick = {
                                    updateProfile(profile.copy(condition = condition))
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            when (condition) {
                                                ProfileCondition.Manual ->
                                                    R.string.tools_profile_manual
                                                ProfileCondition.Time ->
                                                    R.string.tools_profile_time
                                                ProfileCondition.App ->
                                                    R.string.tools_profile_app
                                                ProfileCondition.Orientation ->
                                                    R.string.tools_profile_orientation
                                            }
                                        )
                                    )
                                }
                            )
                        }
                    }
                    when (profile.condition) {
                        ProfileCondition.Manual -> {
                            OutlinedButton(
                                onClick = {
                                    update(tools.copy(
                                        manualProfileId = if (
                                            tools.manualProfileId == profile.id
                                        ) {
                                            ""
                                        } else {
                                            profile.id
                                        }
                                    ))
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.tools_profile_activate))
                            }
                        }
                        ProfileCondition.Time -> {
                            SliderSettingItem(
                                label = stringResource(R.string.tools_profile_start),
                                value = profile.startMinute.toFloat(),
                                range = 0f..1425f,
                                onValueChange = {
                                    updateProfile(profile.copy(startMinute = it.toInt()))
                                },
                                suffix = "",
                                step = 15f,
                                valueText = { minuteLabel(it.toInt()) }
                            )
                            SliderSettingItem(
                                label = stringResource(R.string.tools_profile_end),
                                value = profile.endMinute.toFloat(),
                                range = 0f..1425f,
                                onValueChange = {
                                    updateProfile(profile.copy(endMinute = it.toInt()))
                                },
                                suffix = "",
                                step = 15f,
                                valueText = { minuteLabel(it.toInt()) }
                            )
                        }
                        ProfileCondition.App -> {
                            OutlinedButton(
                                onClick = { appPickerFor = profile.id },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    profile.appLabel.ifBlank {
                                        stringResource(R.string.tools_profile_choose_app)
                                    }
                                )
                            }
                        }
                        ProfileCondition.Orientation -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ProfileOrientation.entries.forEach { orientation ->
                                    FilterChip(
                                        selected = profile.orientation == orientation,
                                        onClick = {
                                            updateProfile(
                                                profile.copy(orientation = orientation)
                                            )
                                        },
                                        label = {
                                            Text(
                                                stringResource(
                                                    if (orientation ==
                                                        ProfileOrientation.Portrait
                                                    ) {
                                                        R.string.tools_profile_portrait
                                                    } else {
                                                        R.string.tools_profile_landscape
                                                    }
                                                )
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    OverrideRow(
                        label = stringResource(R.string.tools_profile_gestures),
                        value = profile.gesturesOverride,
                        onChange = { updateProfile(profile.copy(gesturesOverride = it)) }
                    )
                    OverrideRow(
                        label = stringResource(R.string.tools_profile_elements),
                        value = profile.elementsOverride,
                        onChange = { updateProfile(profile.copy(elementsOverride = it)) }
                    )
                }
            }
            Button(
                onClick = {
                    if (tools.profiles.size < ToolsSettings.MAX_PROFILES) {
                        update(tools.copy(profiles = tools.profiles + OcelysProfile()))
                    }
                },
                enabled = tools.profiles.size < ToolsSettings.MAX_PROFILES,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Text(stringResource(R.string.tools_profile_add))
            }
        }
    }

    appPickerFor?.let { profileId ->
        AppPickerDialog(
            onDismiss = { appPickerFor = null },
            onSelect = { app ->
                appPickerFor = null
                val profile = tools.profiles.firstOrNull { it.id == profileId }
                if (profile != null) {
                    updateProfile(
                        profile.copy(packageName = app.packageName, appLabel = app.label)
                    )
                }
            }
        )
    }
}

private fun minuteLabel(minute: Int): String =
    "%02d:%02d".format(minute / 60, minute % 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OverrideRow(label: String, value: Boolean?, onChange: (Boolean?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelLarge)
        ScopeBadge(
            isException = value != null,
            effectiveValue = when (value) {
                null -> stringResource(R.string.tools_profile_unchanged)
                true -> stringResource(R.string.tools_profile_on)
                false -> stringResource(R.string.tools_profile_off)
            }
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == null,
                onClick = { onChange(null) },
                label = { Text(stringResource(R.string.tools_profile_unchanged)) }
            )
            FilterChip(
                selected = value == true,
                onClick = { onChange(true) },
                label = { Text(stringResource(R.string.tools_profile_on)) }
            )
            FilterChip(
                selected = value == false,
                onClick = { onChange(false) },
                label = { Text(stringResource(R.string.tools_profile_off)) }
            )
        }
    }
}

@Composable
private fun PanelsCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val context = LocalContext.current
    CollapsibleCard(
        title = stringResource(R.string.tools_panels_title),
        stateKey = "tools.panels",
        searchKeyPrefix = "tools.panels",
        searchKeyPrefixes = listOf("tools.reminder", "tools.historyPanel", "tools.islandControl", "tools.internalShortcuts", "tools.utilityTools", "tools.ocr", "tools.recents"),
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsDescription(stringResource(R.string.tools_panels_desc))
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_tasks),
                checked = tools.tasksPanelEnabled,
                onCheckedChange = { update(tools.copy(tasksPanelEnabled = it)) },
                searchKey = "tools.panels"
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_notes),
                checked = tools.notesPanelEnabled,
                onCheckedChange = { update(tools.copy(notesPanelEnabled = it)) }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_volume),
                checked = tools.volumePanelEnabled,
                onCheckedChange = { update(tools.copy(volumePanelEnabled = it)) }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_brightness),
                checked = tools.brightnessPanelEnabled,
                onCheckedChange = { update(tools.copy(brightnessPanelEnabled = it)) }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_agenda),
                subtitle = stringResource(R.string.tools_panel_agenda_desc),
                checked = tools.agendaPanelEnabled,
                onCheckedChange = { update(tools.copy(agendaPanelEnabled = it)) }
            )
            // Pense-bête par geste (BUG-034) : opt-in, explication
            // avant le choix, permission notifications déjà existante
            // demandée seulement sur appui explicite ci-dessous.
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_reminder),
                subtitle = stringResource(R.string.tools_panel_reminder_desc),
                checked = tools.reminderEnabled,
                onCheckedChange = { enabled ->
                    update(tools.copy(reminderEnabled = enabled))
                    // Activer ré-épingle les pense-bêtes gardés ;
                    // désactiver retire les notifications sans
                    // effacer les pense-bêtes (jamais de perte).
                    if (enabled) ReminderNotifications.postAll(context)
                    else ReminderNotifications.cancelAll(context)
                },
                searchKey = "tools.reminder"
            )
            SettingsDescription(stringResource(R.string.tools_reminder_how))
            if (tools.reminderEnabled &&
                !ReminderNotifications.canPost(context)
            ) {
                SettingsDescription(
                    stringResource(R.string.tools_reminder_permission_missing)
                )
                Button(
                    onClick = {
                        (context as? android.app.Activity)?.requestPermissions(
                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                            4219
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.tools_reminder_grant)) }
            }
            // Historique des notifications (BUG-037) : panneau
            // opt-in, l'enregistrement garde son propre réglage.
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_history),
                subtitle = stringResource(R.string.tools_panel_history_desc),
                checked = tools.historyPanelEnabled,
                onCheckedChange = {
                    update(tools.copy(historyPanelEnabled = it))
                },
                searchKey = "tools.historyPanel"
            )
            // BUG-043 : panneau bas de contrôle de l'île, opt-in.
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_island_control),
                subtitle = stringResource(
                    R.string.tools_panel_island_control_desc
                ),
                checked = tools.islandControlPanelEnabled,
                onCheckedChange = {
                    update(tools.copy(islandControlPanelEnabled = it))
                },
                searchKey = "tools.islandControl"
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_internal_shortcuts),
                subtitle = stringResource(
                    R.string.tools_panel_internal_shortcuts_desc
                ),
                checked = tools.internalShortcutsPanelEnabled,
                onCheckedChange = {
                    update(tools.copy(internalShortcutsPanelEnabled = it))
                },
                searchKey = "tools.internalShortcuts"
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_utility_tools),
                subtitle = stringResource(
                    R.string.tools_panel_utility_tools_desc
                ),
                checked = tools.utilityToolsPanelEnabled,
                onCheckedChange = {
                    update(tools.copy(utilityToolsPanelEnabled = it))
                },
                searchKey = "tools.utilityTools"
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_ocr_title),
                subtitle = stringResource(R.string.tools_ocr_desc),
                checked = tools.ocrEnabled,
                onCheckedChange = {
                    update(tools.copy(ocrEnabled = it))
                },
                searchKey = "tools.ocr"
            )
            if (tools.ocrEnabled) {
                OcrModelsSettings()
            }
            // #20 : panneau mémo « Mes gestes », opt-in. La liste
            // complète est aussi dans Gestes de bord > Mes gestes.
            AppSwitchRow(
                title = stringResource(R.string.gesture_memo_enable),
                subtitle = stringResource(
                    R.string.gesture_memo_enable_desc
                ),
                checked = tools.gestureMemoPanelEnabled,
                onCheckedChange = {
                    update(tools.copy(gestureMemoPanelEnabled = it))
                },
                searchKey = "tools.gestureMemo"
            )
            SettingsGroupTitle(stringResource(R.string.tools_panels_opacity))
            SettingsDescription(stringResource(R.string.tools_panels_opacity_global_desc))
            val panelLabels = listOf(
                com.agupta07505.smartisland.model.PanelKind.Clipboard to
                    R.string.tools_clipboard_title,
                com.agupta07505.smartisland.model.PanelKind.Tasks to
                    R.string.tools_panel_tasks,
                com.agupta07505.smartisland.model.PanelKind.Notes to
                    R.string.tools_panel_notes,
                com.agupta07505.smartisland.model.PanelKind.Volume to
                    R.string.tools_panel_volume,
                com.agupta07505.smartisland.model.PanelKind.Brightness to
                    R.string.tools_panel_brightness,
                com.agupta07505.smartisland.model.PanelKind.Agenda to
                    R.string.tools_panel_agenda,
                com.agupta07505.smartisland.model.PanelKind.Breezy to
                    R.string.tools_panel_breezy,
                com.agupta07505.smartisland.model.PanelKind.Pins to
                    R.string.pins_title,
                com.agupta07505.smartisland.model.PanelKind.ScreenTextCopy to
                    R.string.copy_screen_title,
                com.agupta07505.smartisland.model.PanelKind.Reminder to
                    R.string.tools_reminder_title,
                com.agupta07505.smartisland.model.PanelKind.History to
                    R.string.tools_history_title,
                com.agupta07505.smartisland.model.PanelKind.IslandControl to
                    R.string.tools_panel_island_control,
                com.agupta07505.smartisland.model.PanelKind.AppDrawer to
                    R.string.app_drawer_title,
                com.agupta07505.smartisland.model.PanelKind.InternalShortcuts to
                    R.string.tools_panel_internal_shortcuts,
                com.agupta07505.smartisland.model.PanelKind.UtilityTools to
                    R.string.tools_panel_utility_tools,
                com.agupta07505.smartisland.model.PanelKind.Ocr to
                    R.string.tools_ocr_title,
                com.agupta07505.smartisland.model.PanelKind.GestureMemo to
                    R.string.gesture_memo_title,
                com.agupta07505.smartisland.model.PanelKind.Steps to
                    R.string.step_counter_title
            )
            SettingsGroupTitle(stringResource(R.string.scope_global_section))
            ScopeBadge(
                isException = null,
                effectiveValue = "${tools.globalPanelOpacityPercent.toInt()} %"
            )
            SliderSettingItem(
                label = stringResource(R.string.tools_panels_opacity_global),
                value = tools.globalPanelOpacityPercent,
                range = 40f..100f,
                onValueChange = { value ->
                    update(tools.copy(globalPanelOpacityPercent = value))
                },
                suffix = "%",
                step = 1f
            )
            SettingsGroupTitle(
                stringResource(R.string.tools_panels_opacity_personal_section)
            )
            panelLabels.forEach { (kind, labelRes) ->
                // DEMANDE-009 : l'exception Applications peut venir
                // de l'ancien panneau récentes ; « comme le global »
                // retire les deux anciennes clés.
                val overrideKeys =
                    if (kind == com.agupta07505.smartisland.model.PanelKind.AppDrawer) {
                        listOf(
                            kind.name,
                            com.agupta07505.smartisland.model.PanelKind.Recents.name
                        )
                    } else {
                        listOf(kind.name)
                    }
                val override = overrideKeys.firstNotNullOfOrNull {
                    tools.panelOpacityPercent[it]
                }
                AppSwitchRow(
                    title = stringResource(labelRes) + " — " +
                        stringResource(R.string.like_global),
                    subtitle = if (override == null) {
                        stringResource(
                            R.string.tools_panels_opacity_follows,
                            tools.opacityFor(kind).toInt()
                        )
                    } else {
                        stringResource(
                            R.string.tools_panels_opacity_exception,
                            override.toInt()
                        )
                    },
                    checked = override == null,
                    onCheckedChange = { likeGlobal ->
                        update(
                            tools.copy(
                                panelOpacityPercent = if (likeGlobal) {
                                    tools.panelOpacityPercent - overrideKeys.toSet()
                                } else {
                                    tools.panelOpacityPercent +
                                        (kind.name to tools.opacityFor(kind))
                                }
                            )
                        )
                    }
                )
                if (override != null) {
                    ScopeBadge(
                        isException = true,
                        effectiveValue = "${override.toInt()} %"
                    )
                    SliderSettingItem(
                        label = stringResource(labelRes) + " — " +
                            stringResource(R.string.scope_exception_badge),
                        value = override,
                        range = 40f..100f,
                        onValueChange = { value ->
                            update(
                                tools.copy(
                                    panelOpacityPercent =
                                        tools.panelOpacityPercent + (kind.name to value)
                                )
                            )
                        },
                        suffix = "%",
                        step = 1f
                    )
                }
            }
            AppSwitchRow(
                title = stringResource(R.string.tools_panels_oled),
                subtitle = stringResource(R.string.tools_panels_oled_desc),
                checked = tools.panelOledBlack,
                onCheckedChange = { update(tools.copy(panelOledBlack = it)) },
                searchKey = "tools.panels.oled"
            )
        }
    }
}

@Composable
private fun CaffeineCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    CollapsibleCard(
        title = stringResource(R.string.tools_caffeine_title),
        stateKey = "tools.caffeine",
        searchKeyPrefix = "tools.caffeine",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.tools_caffeine_enable),
                subtitle = stringResource(R.string.tools_caffeine_desc),
                checked = tools.caffeineEnabled,
                onCheckedChange = { update(tools.copy(caffeineEnabled = it)) },
                searchKey = "tools.caffeine"
            )
            SliderSettingItem(
                label = stringResource(R.string.tools_caffeine_minutes),
                value = tools.caffeineMinutes,
                range = 1f..240f,
                onValueChange = { update(tools.copy(caffeineMinutes = it)) },
                suffix = "min",
                step = 1f
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_caffeine_indicator),
                checked = tools.caffeineIndicator,
                onCheckedChange = { update(tools.copy(caffeineIndicator = it)) }
            )
        }
    }
}

/**
 * Filtre d'écran (#13), inspiré du mode Android « Encore moins
 * lumineux » : voile translucide non tactile par-dessus tout
 * l'affichage. Opt-in désactivé par défaut ; l'interrupteur
 * « voile affiché » et l'action du catalogue basculent l'état
 * courant. Intensité plafonnée à 80 % : l'écran reste lisible et
 * ces réglages utilisables pour éteindre le voile. Coupé par
 * l'arrêt d'urgence et l'écran éteint, comme les autres surfaces.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScreenFilterCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val filter = tools.screenFilter
    fun updateFilter(updated: ScreenFilterSettings) =
        update(tools.copy(screenFilter = updated))
    CollapsibleCard(
        title = stringResource(R.string.screen_filter_title),
        stateKey = "tools.screenFilter",
        searchKeyPrefix = "tools.screenFilter",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.screen_filter_enable),
                subtitle = stringResource(R.string.screen_filter_desc),
                checked = filter.enabled,
                onCheckedChange = { enabled ->
                    // Couper l'opt-in éteint aussi le voile courant :
                    // aucun état « actif mais interdit » ne survit.
                    updateFilter(
                        filter.copy(
                            enabled = enabled,
                            active = if (enabled) filter.active else false
                        )
                    )
                },
                searchKey = "tools.screenFilter"
            )
            if (filter.enabled) {
                AppSwitchRow(
                    title = stringResource(R.string.screen_filter_active),
                    subtitle = stringResource(R.string.screen_filter_active_desc),
                    checked = filter.active,
                    onCheckedChange = {
                        updateFilter(filter.copy(active = it))
                    }
                )
                SliderSettingItem(
                    label = stringResource(R.string.screen_filter_intensity),
                    value = filter.intensityPercent,
                    range = ScreenFilterSettings.MIN_INTENSITY_PERCENT..
                        ScreenFilterSettings.MAX_INTENSITY_PERCENT,
                    onValueChange = {
                        updateFilter(filter.copy(intensityPercent = it))
                    },
                    suffix = "%",
                    step = 1f
                )
                SettingsGroupTitle(
                    stringResource(R.string.screen_filter_tint)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = filter.tint == ScreenFilterTint.Black,
                        onClick = {
                            updateFilter(
                                filter.copy(tint = ScreenFilterTint.Black)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.screen_filter_tint_black))
                        }
                    )
                    FilterChip(
                        selected = filter.tint == ScreenFilterTint.Amber,
                        onClick = {
                            updateFilter(
                                filter.copy(tint = ScreenFilterTint.Amber)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.screen_filter_tint_amber))
                        }
                    )
                    FilterChip(
                        selected = filter.tint == ScreenFilterTint.NightRed,
                        onClick = {
                            updateFilter(
                                filter.copy(tint = ScreenFilterTint.NightRed)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.screen_filter_tint_night_red
                                )
                            )
                        }
                    )
                }
                SettingsDescription(
                    stringResource(R.string.screen_filter_how)
                )
            }
        }
    }
}

/**
 * Modèles OCR : récupération via Ocelys Downloader (bridge lecture
 * seule opt-in), espace occupé et suppression par modèle. Seule
 * l'extension portant le certificat stable épinglé dans
 * OcrModels est acceptée ; un échec s'affiche en dialogue lisible,
 * jamais en toast tronqué.
 */
@Composable
private fun OcrModelsSettings() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }
    fun fetch(model: com.agupta07505.smartisland.util.OcrModel) {
        busy = true
        Thread {
            val result = com.agupta07505.smartisland.util.OcrModels
                .fetch(context, model)
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                busy = false
                when (result) {
                    is com.agupta07505.smartisland.util.OcrModels
                        .FetchResult.Ok -> {
                        refresh++
                        toast(
                            context.getString(
                                R.string.tools_ocr_model_installed,
                                model.language
                            )
                        )
                    }
                    is com.agupta07505.smartisland.util.OcrModels
                        .FetchResult.Failed ->
                        errorMessage = result.message
                }
            }
        }.start()
    }
    val installedBytes = remember(refresh) {
        com.agupta07505.smartisland.util.OcrModels
            .installedBytes(context)
    }
    SettingsDescription(
        stringResource(
            R.string.tools_ocr_space,
            installedBytes / 1024
        )
    )
    com.agupta07505.smartisland.util.OcrModels.catalog.forEach { model ->
        val installed = remember(refresh) {
            com.agupta07505.smartisland.util.OcrModels
                .isInstalled(context, model)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(
                    if (model.language == "eng") {
                        R.string.tools_ocr_model_eng
                    } else {
                        R.string.tools_ocr_model_fra
                    }
                ) + " · " + (model.sizeBytes / 1024) + " Kio" +
                    if (installed) {
                        " · " + stringResource(
                            R.string.tools_ocr_model_present
                        )
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            if (installed) {
                OutlinedButton(
                    enabled = !busy,
                    onClick = {
                        com.agupta07505.smartisland.util.OcrModels
                            .delete(context, model)
                        refresh++
                    }
                ) {
                    Text(stringResource(R.string.tools_ocr_model_delete))
                }
            } else {
                Button(
                    enabled = !busy,
                    onClick = {
                        fetch(model)
                    }
                ) {
                    Text(stringResource(R.string.tools_ocr_model_fetch))
                }
            }
        }
    }
    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            title = {
                Text(stringResource(R.string.tools_ocr_fetch_failed_title))
            },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { errorMessage = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}
