/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Automatisation visuelle (1.2.0, phase 3) : « quand je vois ce
 * bouton, appuie dessus ». Règles locales sur les nœuds
 * d'accessibilité déjà accordés, aucune autorisation en plus, aucun
 * réseau, aucune capture d'image. Interrupteur général désactivé par
 * défaut (créer une règle ne l'active pas), activation par règle,
 * confirmation forcée pour le sensible, journal local effaçable et
 * jamais exporté. Création assistée : les textes de la dernière
 * capture « Épingler le texte de l'écran » sont proposés en choix.
 */

package com.agupta07505.smartisland.ui.sections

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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.VisualAutomationStore
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.VisualActionKind
import com.agupta07505.smartisland.model.VisualAutomationPolicy
import com.agupta07505.smartisland.model.VisualAutomationSettings
import com.agupta07505.smartisland.model.VisualConfirmMode
import com.agupta07505.smartisland.model.VisualLogEntry
import com.agupta07505.smartisland.model.VisualLogOutcome
import com.agupta07505.smartisland.model.VisualMatchMode
import com.agupta07505.smartisland.model.VisualRule
import com.agupta07505.smartisland.service.ScreenTextCaptureStore
import com.agupta07505.smartisland.service.sendVisualRuleTest
import com.agupta07505.smartisland.service.sendRecordSequence
import com.agupta07505.smartisland.service.sendRunSequence
import com.agupta07505.smartisland.model.RecordedSequence
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.agupta07505.smartisland.util.OcelysMessage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisualAutomationSection() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { VisualAutomationStore.load(context) }
    val settings by VisualAutomationStore.settings.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<VisualRule?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var confirmClearLog by rememberSaveable { mutableStateOf(false) }
    var testResult by rememberSaveable { mutableStateOf("") }

    fun save(next: VisualAutomationSettings) =
        VisualAutomationStore.save(context, next)

    fun toast(message: String) =
        OcelysMessage.show(context, message, long = true)

    fun testRule(rule: VisualRule) {
        // Vérification immédiate sur la dernière capture d'écran texte,
        // si elle est récente et de la bonne app.
        val capture = ScreenTextCaptureStore.last
        val fresh = capture != null &&
            System.currentTimeMillis() - capture.capturedAtMs < 5 * 60_000L &&
            (rule.packageName.isBlank() || rule.packageName == capture.packageName)
        val seenInCapture = fresh && capture != null &&
            (capture.candidates + listOfNotNull(capture.selection)).any {
                VisualAutomationPolicy.matches(rule.query, it, rule.matchMode)
            }
        if (!context.isOverlayAccessibilityServiceEnabled()) {
            testResult = context.getString(R.string.visual_test_needs_service)
            return
        }
        // Test réel armé dans le service : il signale l'élément vu dans
        // l'autre app, sans jamais exécuter l'action.
        sendVisualRuleTest(context, rule.id)
        testResult = if (seenInCapture) {
            context.getString(R.string.visual_test_capture_seen)
        } else {
            context.getString(R.string.visual_test_instructions)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.visual_desc))

        // BUG-039 : distinguer clairement macro manuelle,
        // automatisation visuelle et séquence enregistrée.
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(R.string.visual_distinction_title)
                )
                SettingsDescription(
                    stringResource(R.string.visual_distinction_macro)
                )
                SettingsDescription(
                    stringResource(R.string.visual_distinction_rule)
                )
                SettingsDescription(
                    stringResource(R.string.visual_distinction_sequence)
                )
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.visual_master),
                    subtitle = stringResource(R.string.visual_master_desc),
                    checked = settings.enabled,
                    onCheckedChange = { save(settings.copy(enabled = it)) },
                    icon = Icons.Rounded.Visibility
                )
                Text(
                    text = stringResource(R.string.visual_limits),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.visual_guards),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Liste claire du sensible et de l'exclu, avant toute création.
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.visual_sensitive_title))
                Text(
                    text = stringResource(
                        R.string.visual_sensitive_list,
                        VisualAutomationPolicy.SENSITIVE_ACTIONS
                            .map { gestureActionLabel(it) }
                            .joinToString(", ")
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.visual_excluded_list,
                        VisualAutomationPolicy.EXCLUDED_ACTIONS
                            .filter { it != GestureAction.NONE }
                            .map { gestureActionLabel(it) }
                            .joinToString(", ")
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.visual_destructive_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (creating || editing != null) {
            VisualRuleEditor(
                initial = editing ?: VisualRule(),
                isNew = creating,
                onCancel = {
                    creating = false
                    editing = null
                },
                onSave = { rule ->
                    val current = VisualAutomationStore.load(context)
                    if (creating &&
                        current.rules.size >= VisualAutomationSettings.MAX_RULES
                    ) {
                        toast(
                            context.getString(
                                R.string.visual_rules_cap,
                                VisualAutomationSettings.MAX_RULES
                            )
                        )
                    } else {
                        // Créer ne coche pas l'interrupteur général :
                        // l'activation reste un geste explicite.
                        save(current.withRule(rule))
                        creating = false
                        editing = null
                        toast(context.getString(R.string.visual_rule_saved))
                    }
                }
            )
        } else {
            SettingsCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SettingsGroupTitle(stringResource(R.string.visual_rules_title))
                    if (settings.rules.isEmpty()) {
                        Text(
                            text = stringResource(R.string.visual_rules_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    settings.rules.forEach { rule ->
                        VisualRuleRow(
                            rule = rule,
                            onToggle = { enabled ->
                                save(
                                    VisualAutomationStore.load(context)
                                        .withRule(rule.copy(enabled = enabled))
                                )
                            },
                            onEdit = { editing = rule },
                            onTest = { testRule(rule) },
                            onDelete = {
                                save(
                                    VisualAutomationStore.load(context)
                                        .withoutRule(rule.id)
                                )
                            }
                        )
                    }
                    if (testResult.isNotBlank()) {
                        Text(
                            text = testResult,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = { creating = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.visual_rule_create))
                    }
                    Text(
                        text = stringResource(
                            R.string.visual_rules_cap,
                            VisualAutomationSettings.MAX_RULES
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // BUG-039 : séquences de clics enregistrées.
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.recorder_title))
                SettingsDescription(stringResource(R.string.recorder_desc))
                AppSwitchRow(
                    title = stringResource(R.string.recorder_enable),
                    subtitle = stringResource(R.string.recorder_enable_desc),
                    checked = settings.recorderEnabled,
                    onCheckedChange = {
                        save(
                            VisualAutomationStore.load(context)
                                .copy(recorderEnabled = it)
                        )
                    },
                    searchKey = "visual.recorder"
                )
                Button(
                    onClick = { sendRecordSequence(context) },
                    enabled = settings.recorderEnabled &&
                        context.isOverlayAccessibilityServiceEnabled(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.recorder_start))
                }
                SettingsDescription(
                    stringResource(R.string.recorder_start_hint)
                )
                if (settings.sequences.isEmpty()) {
                    SettingsDescription(
                        stringResource(R.string.sequence_empty_list)
                    )
                }
                settings.sequences.forEachIndexed { index, sequence ->
                    SequenceRow(
                        sequence = sequence,
                        index = index,
                        onToggle = { enabled ->
                            save(
                                VisualAutomationStore.load(context)
                                    .withSequence(
                                        sequence.copy(enabled = enabled)
                                    )
                            )
                        },
                        onRename = { name ->
                            save(
                                VisualAutomationStore.load(context)
                                    .withSequence(
                                        sequence.copy(name = name.take(80))
                                    )
                            )
                        },
                        onRun = { sendRunSequence(context, sequence.id) },
                        onDelete = {
                            save(
                                VisualAutomationStore.load(context)
                                    .withoutSequence(sequence.id)
                            )
                        }
                    )
                }
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.visual_log_title))
                Text(
                    text = stringResource(R.string.visual_log_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (settings.log.isEmpty()) {
                    Text(
                        text = stringResource(R.string.visual_log_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                settings.log.take(30).forEach { entry ->
                    VisualLogRow(entry)
                }
                if (settings.log.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { confirmClearLog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.visual_log_clear))
                    }
                }
            }
        }
    }

    if (confirmClearLog) {
        AlertDialog(
            onDismissRequest = { confirmClearLog = false },
            title = { Text(stringResource(R.string.visual_log_clear)) },
            text = { Text(stringResource(R.string.visual_log_clear_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    save(VisualAutomationStore.load(context).copy(log = emptyList()))
                    confirmClearLog = false
                }) { Text(stringResource(R.string.visual_log_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearLog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun VisualRuleRow(
    rule: VisualRule,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    val actionLabel = when (rule.actionKind) {
        VisualActionKind.ClickElement -> stringResource(R.string.visual_action_click)
        VisualActionKind.Catalog ->
            rule.choice.label.ifBlank { gestureActionLabel(rule.choice.action) }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        AppSwitchRow(
            title = rule.name.ifBlank { rule.query },
            subtitle = stringResource(
                R.string.visual_rule_summary,
                rule.query,
                rule.packageLabel.ifBlank {
                    stringResource(R.string.visual_app_all)
                },
                actionLabel
            ),
            checked = rule.enabled,
            onCheckedChange = onToggle,
            icon = Icons.Rounded.Visibility
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = onTest) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.visual_rule_test)
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.visual_rule_edit)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.tools_delete)
                )
            }
        }
    }
}

@Composable
private fun VisualLogRow(entry: VisualLogEntry) {
    val outcome = stringResource(
        when (entry.outcome) {
            VisualLogOutcome.Executed -> R.string.visual_outcome_executed
            VisualLogOutcome.Confirmed -> R.string.visual_outcome_confirmed
            VisualLogOutcome.Refused -> R.string.visual_outcome_refused
            VisualLogOutcome.ConfirmationExpired -> R.string.visual_outcome_expired
            VisualLogOutcome.ClickFailed -> R.string.visual_outcome_failed
            VisualLogOutcome.Test -> R.string.visual_outcome_test
            VisualLogOutcome.Recorded -> R.string.visual_outcome_recorded
            VisualLogOutcome.SequenceExecuted ->
                R.string.visual_outcome_sequence_executed
            VisualLogOutcome.SequenceRefused ->
                R.string.visual_outcome_sequence_refused
            VisualLogOutcome.SequenceFailed ->
                R.string.visual_outcome_sequence_failed
        }
    )
    val time = remember(entry.atMs) {
        SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            .format(Date(entry.atMs))
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(
                R.string.visual_log_entry,
                time,
                entry.ruleName,
                outcome
            ),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(
                R.string.visual_log_detail,
                entry.matchedText,
                entry.actionLabel,
                entry.packageName
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VisualRuleEditor(
    initial: VisualRule,
    isNew: Boolean,
    onCancel: () -> Unit,
    onSave: (VisualRule) -> Unit
) {
    val context = LocalContext.current
    var name by rememberSaveable(initial.id) { mutableStateOf(initial.name) }
    var query by rememberSaveable(initial.id) { mutableStateOf(initial.query) }
    var matchMode by remember(initial.id) { mutableStateOf(initial.matchMode) }
    var packageName by rememberSaveable(initial.id) {
        mutableStateOf(initial.packageName)
    }
    var packageLabel by rememberSaveable(initial.id) {
        mutableStateOf(initial.packageLabel)
    }
    var actionKind by remember(initial.id) { mutableStateOf(initial.actionKind) }
    var choice by remember(initial.id) { mutableStateOf(initial.choice) }
    var confirmMode by remember(initial.id) { mutableStateOf(initial.confirmMode) }
    var repeat by rememberSaveable(initial.id) {
        mutableStateOf(initial.repeatWhilePresent)
    }
    var cooldown by rememberSaveable(initial.id) {
        mutableStateOf(initial.cooldownSeconds)
    }
    var maxPerHour by rememberSaveable(initial.id) {
        mutableStateOf(initial.maxPerHour)
    }
    var showActionPicker by rememberSaveable { mutableStateOf(false) }
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    var pendingToolTarget by remember { mutableStateOf<GestureAction?>(null) }
    var pendingAppTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingSettingTarget by rememberSaveable { mutableStateOf(false) }

    val capture = remember { ScreenTextCaptureStore.last }
    val captureFresh = capture != null &&
        System.currentTimeMillis() - capture.capturedAtMs < 30 * 60_000L &&
        capture.candidates.isNotEmpty()

    val allowedEntries = remember {
        ActionCatalog.entries.filter { entry ->
            entry.gestureAction?.let { VisualAutomationPolicy.isAllowed(it) } == true
        }
    }
    val catalogItems = rememberCatalogItems(allowedEntries)

    val forcedConfirm = actionKind == VisualActionKind.Catalog &&
        VisualAutomationPolicy.isSensitive(choice.action)
    val canSave = query.isNotBlank() &&
        (actionKind == VisualActionKind.ClickElement ||
            VisualAutomationPolicy.isAllowed(choice.action))

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(
                stringResource(
                    if (isNew) R.string.visual_rule_create
                    else R.string.visual_rule_edit
                )
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(120) },
                label = { Text(stringResource(R.string.visual_field_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(VisualRule.MAX_QUERY_CHARS) },
                label = { Text(stringResource(R.string.visual_field_query)) },
                supportingText = {
                    Text(stringResource(R.string.visual_field_query_help))
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = matchMode == VisualMatchMode.Contains,
                    onClick = { matchMode = VisualMatchMode.Contains },
                    label = { Text(stringResource(R.string.visual_match_contains)) }
                )
                FilterChip(
                    selected = matchMode == VisualMatchMode.Exact,
                    onClick = { matchMode = VisualMatchMode.Exact },
                    label = { Text(stringResource(R.string.visual_match_exact)) }
                )
            }

            // Création assistée : textes vus lors de la dernière capture
            // « Épingler le texte de l'écran » (même lecture, réutilisée).
            if (captureFresh && capture != null) {
                Text(
                    text = stringResource(R.string.visual_assisted_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    capture.candidates.take(12).forEach { candidate ->
                        FilterChip(
                            selected = query == candidate,
                            onClick = {
                                query = candidate.take(VisualRule.MAX_QUERY_CHARS)
                                if (capture.packageName.isNotBlank() &&
                                    capture.packageName != context.packageName
                                ) {
                                    packageName = capture.packageName
                                    packageLabel = runCatching {
                                        val info = context.packageManager
                                            .getApplicationInfo(capture.packageName, 0)
                                        context.packageManager
                                            .getApplicationLabel(info).toString()
                                    }.getOrDefault(capture.packageName)
                                }
                            },
                            label = {
                                Text(
                                    candidate.take(40),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.visual_assisted_help),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = stringResource(R.string.visual_field_app),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = packageName.isBlank(),
                    onClick = {
                        packageName = ""
                        packageLabel = ""
                    },
                    label = { Text(stringResource(R.string.visual_app_all)) }
                )
                FilterChip(
                    selected = packageName.isNotBlank(),
                    onClick = { showAppPicker = true },
                    label = {
                        Text(
                            packageLabel.ifBlank {
                                stringResource(R.string.visual_app_pick)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            Text(
                text = stringResource(R.string.visual_field_action),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = actionKind == VisualActionKind.ClickElement,
                    onClick = { actionKind = VisualActionKind.ClickElement },
                    label = { Text(stringResource(R.string.visual_action_click)) }
                )
                FilterChip(
                    selected = actionKind == VisualActionKind.Catalog,
                    onClick = {
                        actionKind = VisualActionKind.Catalog
                        showActionPicker = true
                    },
                    label = {
                        Text(
                            if (VisualAutomationPolicy.isAllowed(choice.action)) {
                                choice.label.ifBlank {
                                    gestureActionLabel(choice.action)
                                }
                            } else {
                                stringResource(R.string.visual_action_catalog)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
            if (forcedConfirm) {
                Text(
                    text = stringResource(R.string.visual_confirm_forced),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = stringResource(R.string.visual_field_confirm),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = confirmMode == VisualConfirmMode.Never,
                    onClick = { confirmMode = VisualConfirmMode.Never },
                    label = { Text(stringResource(R.string.visual_confirm_never)) }
                )
                FilterChip(
                    selected = confirmMode == VisualConfirmMode.Always,
                    onClick = { confirmMode = VisualConfirmMode.Always },
                    label = { Text(stringResource(R.string.visual_confirm_always)) }
                )
            }

            AppSwitchRow(
                title = stringResource(R.string.visual_repeat),
                subtitle = stringResource(R.string.visual_repeat_desc),
                checked = repeat,
                onCheckedChange = { repeat = it }
            )

            Text(
                text = stringResource(R.string.visual_field_cooldown),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 30, 120, 600).forEach { seconds ->
                    FilterChip(
                        selected = cooldown == seconds,
                        onClick = { cooldown = seconds },
                        label = {
                            Text(
                                stringResource(
                                    R.string.visual_cooldown_value, seconds
                                )
                            )
                        }
                    )
                }
            }
            Text(
                text = stringResource(R.string.visual_field_max_per_hour),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 20, 60).forEach { cap ->
                    FilterChip(
                        selected = maxPerHour == cap,
                        onClick = { maxPerHour = cap },
                        label = { Text(cap.toString()) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                    Text(stringResource(android.R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            initial.copy(
                                name = name.trim(),
                                query = query.trim(),
                                matchMode = matchMode,
                                packageName = packageName,
                                packageLabel = packageLabel,
                                actionKind = actionKind,
                                choice = choice,
                                confirmMode = confirmMode,
                                repeatWhilePresent = repeat,
                                cooldownSeconds = cooldown,
                                maxPerHour = maxPerHour
                            )
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.visual_rule_save))
                }
            }
        }
    }

    if (showActionPicker) {
        SharedActionPickerDialog(
            title = stringResource(R.string.visual_field_action),
            items = catalogItems,
            currentId = ActionCatalog.idOf(choice.action),
            onDismiss = { showActionPicker = false },
            onSelect = { item ->
                showActionPicker = false
                val action = item.entry.gestureAction ?: return@SharedActionPickerDialog
                when {
                    actionNeedsToolTarget(action) -> pendingToolTarget = action
                    action == GestureAction.OPEN_APP ||
                        action == GestureAction.OPEN_APP_FLOATING ||
                        action == GestureAction.OPEN_SPLIT_PAIR ->
                        pendingAppTarget = action.name
                    action == GestureAction.OPEN_SETTING ->
                        pendingSettingTarget = true
                    else -> choice = GestureActionChoice(action, label = item.label)
                }
            }
        )
    }
    if (showAppPicker) {
        // Portée de la règle : Ocelys est exclu délibérément, le
        // moteur n'observe jamais notre propre fenêtre (expliqué
        // dans le dialogue). L'action « ouvrir une application »
        // ci-dessous, elle, propose Ocelys comme les autres.
        AppPickerDialog(
            onDismiss = { showAppPicker = false },
            onSelect = { app ->
                showAppPicker = false
                packageName = app.packageName
                packageLabel = app.label
            },
            excludeOwnPackage = true
        )
    }
    pendingToolTarget?.let { action ->
        ToolTargetPickerDialog(
            action = action,
            onDismiss = { pendingToolTarget = null },
            onSelect = { picked ->
                pendingToolTarget = null
                choice = picked
            }
        )
    }
    pendingAppTarget?.let { pendingName ->
        if (pendingName == GestureAction.OPEN_SPLIT_PAIR.name) {
            SplitPairPickerDialog(
                onDismiss = { pendingAppTarget = null },
                onSelect = { picked ->
                    pendingAppTarget = null
                    choice = picked
                }
            )
        } else AppPickerDialog(
            onDismiss = { pendingAppTarget = null },
            onSelect = { app ->
                pendingAppTarget = null
                choice = GestureActionChoice(
                    GestureAction.fromName(pendingName),
                    app.packageName, app.label
                )
            }
        )
    }
    if (pendingSettingTarget) {
        SettingPickerDialog(
            onDismiss = { pendingSettingTarget = false },
            onSelect = { key, label ->
                pendingSettingTarget = false
                choice = GestureActionChoice(
                    GestureAction.OPEN_SETTING, key, label
                )
            }
        )
    }
}


@Composable
private fun SequenceRow(
    sequence: RecordedSequence,
    index: Int,
    onToggle: (Boolean) -> Unit,
    onRename: (String) -> Unit,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = sequence.name,
                onValueChange = onRename,
                label = {
                    Text(
                        sequence.name.ifBlank {
                            stringResource(R.string.sequence_unnamed, index + 1)
                        }
                    )
                },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            IconButton(onClick = onRun) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.sequence_run)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.sequence_delete)
                )
            }
        }
        Text(
            text = stringResource(
                R.string.sequence_steps_summary,
                sequence.steps.size,
                sequence.steps.joinToString(", ") { it.label }
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        AppSwitchRow(
            title = stringResource(R.string.sequence_run),
            checked = sequence.enabled,
            onCheckedChange = onToggle
        )
    }
}
