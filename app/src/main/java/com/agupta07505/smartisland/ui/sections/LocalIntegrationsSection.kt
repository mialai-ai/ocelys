/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Section « Intégrations locales » de l'écran Île (demande de Miai,
 * 2026-12-17) : Breezy Weather (LGPL-3.0) et Tasks.org (GPL-3.0)
 * au même niveau que les groupes d'événements, même style de carte
 * arrondie, icônes vectorielles soleil/nuage et liste avec coches.
 * Aucune logique dupliquée : les interrupteurs écrivent dans les
 * réglages existants (cartes de l'île et panneaux), les boutons
 * ouvrent leurs écrans de réglages. Opt-in, aucun réseau, aucune
 * permission nouvelle, projet indépendant non affilié.
 */
package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.OcelysIslandExtras
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.service.BreezyStore
import com.agupta07505.smartisland.service.TasksOrgReader
import com.agupta07505.smartisland.service.TasksOrgWriteState
import com.agupta07505.smartisland.service.TasksOrgWriter
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import kotlinx.coroutines.launch

@Composable
internal fun LocalIntegrationsSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository,
    onOpenExtras: () -> Unit,
    onOpenPanels: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = remember(settings.ocelysIslandExtrasJson) { settings.ocelysExtras() }
    var tools by remember { mutableStateOf(ToolsStore.load(context)) }

    fun updateExtras(next: OcelysIslandExtras) {
        scope.launch { repository.setOcelysIslandExtrasJson(next.toJson()) }
    }
    fun updateTools(next: ToolsSettings) {
        tools = next
        ToolsStore.save(context, next)
    }

    val breezyOn = extras.breezyCardEnabled || tools.breezyPanelEnabled
    val tasksOn = extras.tasksOrgCardEnabled || tools.tasksOrgPanelEnabled
    val onCount = listOf(breezyOn, tasksOn).count { it }

    val breezy = remember(breezyOn) { BreezyStore.load(context) }
    val breezyStatus = when {
        !BreezyStore.installed(context) ->
            stringResource(R.string.tools_breezy_absent)
        breezy?.tempCelsius == null ->
            stringResource(R.string.tools_breezy_waiting)
        else -> stringResource(
            R.string.integrations_breezy_status,
            breezy.tempCelsius.toString(),
            listOf(breezy.condition, breezy.location)
                .filter { it.isNotBlank() }.joinToString(" · ")
        )
    }
    val tasksStatus = remember(tasksOn) {
        when {
            !TasksOrgReader.installed(context) -> null
            !TasksOrgReader.hasPermission(context) -> null
            else -> TasksOrgReader.all(context)
        }
    }
    val tasksStatusText = when {
        !TasksOrgReader.installed(context) ->
            stringResource(R.string.tools_tasksorg_absent)
        !TasksOrgReader.hasPermission(context) ->
            stringResource(R.string.tools_tasksorg_permission)
        tasksStatus == null || tasksStatus.readError ->
            stringResource(R.string.tools_tasksorg_error)
        else -> stringResource(
            R.string.integrations_tasks_status,
            tasksStatus.tasks.count { !it.closed },
            tasksStatus.totalCount
        )
    }

    CollapsibleCard(
        title = stringResource(R.string.extras_integrations_title),
        stateKey = "island_local_integrations",
        summary = stringResource(R.string.integrations_on_count, onCount),
        icon = Icons.Rounded.Extension,
        initiallyExpanded = false,
        searchKeyPrefix = "integrations."
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SettingsDescription(stringResource(R.string.extras_integrations_desc))
            AppSwitchRow(
                title = "Breezy Weather",
                subtitle = breezyStatus,
                icon = Icons.Rounded.WbSunny,
                checked = breezyOn,
                onCheckedChange = { on ->
                    updateExtras(extras.copy(breezyCardEnabled = on))
                    updateTools(tools.copy(breezyPanelEnabled = on))
                },
                searchKey = "integrations.breezy"
            )
            AppSwitchRow(
                title = stringResource(R.string.extras_breezy_card),
                checked = extras.breezyCardEnabled,
                onCheckedChange = {
                    updateExtras(extras.copy(breezyCardEnabled = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_breezy),
                checked = tools.breezyPanelEnabled,
                onCheckedChange = {
                    updateTools(tools.copy(breezyPanelEnabled = it))
                }
            )
            AppSwitchRow(
                title = "Tasks.org",
                subtitle = tasksStatusText,
                icon = Icons.Rounded.Checklist,
                checked = tasksOn,
                onCheckedChange = { on ->
                    updateExtras(extras.copy(tasksOrgCardEnabled = on))
                    updateTools(tools.copy(tasksOrgPanelEnabled = on))
                },
                searchKey = "integrations.tasksorg"
            )
            AppSwitchRow(
                title = stringResource(R.string.extras_tasksorg_card),
                checked = extras.tasksOrgCardEnabled,
                onCheckedChange = {
                    updateExtras(extras.copy(tasksOrgCardEnabled = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.tools_panel_tasksorg),
                checked = tools.tasksOrgPanelEnabled,
                onCheckedChange = {
                    updateTools(tools.copy(tasksOrgPanelEnabled = it))
                }
            )
            if (tools.tasksOrgPanelEnabled) {
                // Même réglage que Macros et panneaux : écriture
                // opt-in, désactivée par défaut, permission demandée
                // seulement sur appui explicite du bouton.
                SettingsDescription(
                    stringResource(R.string.tools_tasksorg_write_desc)
                )
                AppSwitchRow(
                    title = stringResource(R.string.tools_tasksorg_write_enable),
                    checked = tools.tasksOrgWriteEnabled,
                    onCheckedChange = {
                        updateTools(tools.copy(tasksOrgWriteEnabled = it))
                    }
                )
                if (tools.tasksOrgWriteEnabled) {
                    when (TasksOrgWriter.state(context)) {
                        TasksOrgWriteState.Ready -> SettingsDescription(
                            stringResource(R.string.tools_tasksorg_write_granted)
                        )
                        TasksOrgWriteState.ApiUnavailable ->
                            SettingsDescription(
                                stringResource(
                                    R.string.tools_tasksorg_write_unavailable
                                )
                            )
                        else -> OutlinedButton(
                            onClick = {
                                (context as? android.app.Activity)
                                    ?.requestPermissions(
                                        arrayOf(TasksOrgReader.WRITE_PERMISSION),
                                        4218
                                    )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                stringResource(
                                    R.string.tools_tasksorg_write_grant
                                )
                            )
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onOpenExtras,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.integrations_open_extras)) }
            OutlinedButton(
                onClick = onOpenPanels,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.integrations_open_panels)) }
        }
    }
}
