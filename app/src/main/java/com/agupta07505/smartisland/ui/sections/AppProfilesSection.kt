/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-015 : personnalisation par application, fusionnée dans
 * l'écran Applications unique (fiche d'une app, titre dépliant).
 * Modèle global + exception : badge « Suit le global » /
 * « Exception », valeur effective affichée, retour au global par le
 * choix « Suit le global ».
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.AppIslandMode
import com.agupta07505.smartisland.model.AppProfileOverride
import com.agupta07505.smartisland.model.AppProfilesSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem

@Composable
internal fun AppProfileOverrides(
    app: LaunchableApp,
    settings: SmartIslandSettings,
    profiles: AppProfilesSettings,
    onSaveOverride: (AppProfileOverride) -> Unit
) {
    val gestures by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    val override = profiles.storedOverrideFor(app.packageName)
        ?: AppProfileOverride(packageName = app.packageName)

    // Valeur globale de l'île pour cette app, exclusions existantes comprises.
    val globalIslandMode = when {
        app.packageName in settings.islandExemptApps ||
            app.packageName in settings.islandExemptAppsLandscape -> AppIslandMode.Hidden
        app.packageName in settings.islandExemptAppsStatic -> AppIslandMode.Static
        else -> AppIslandMode.Visible
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!profiles.enabled) {
            SettingsDescription(stringResource(R.string.app_profiles_master_off_note))
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                IslandModeRow(
                    value = override.islandMode,
                    globalValue = globalIslandMode,
                    onChange = { onSaveOverride(override.copy(islandMode = it)) }
                )
                BoolOverrideRow(
                    title = stringResource(R.string.app_profiles_auto_expand),
                    description = stringResource(R.string.app_profiles_auto_expand_desc),
                    value = override.autoExpand,
                    globalValue = settings.autoExpandOnNotification,
                    onChange = { onSaveOverride(override.copy(autoExpand = it)) }
                )
                BoolOverrideRow(
                    title = stringResource(R.string.app_profiles_gestures),
                    description = null,
                    value = override.gestures,
                    globalValue = gestures.enabled,
                    onChange = { onSaveOverride(override.copy(gestures = it)) }
                )
                BoolOverrideRow(
                    title = stringResource(R.string.app_profiles_elements),
                    description = null,
                    value = override.elements,
                    globalValue = elements.enabled,
                    onChange = { onSaveOverride(override.copy(elements = it)) }
                )
                PanelsOverrideRow(
                    value = override.panels,
                    onChange = { onSaveOverride(override.copy(panels = it)) }
                )
                PanelOpacityRow(
                    value = override.panelOpacityPercent,
                    globalValue = tools.globalPanelOpacityPercent,
                    onChange = { onSaveOverride(override.copy(panelOpacityPercent = it)) }
                )
            }
        }

        if (!override.isEmpty) {
            OutlinedButton(
                onClick = { onSaveOverride(AppProfileOverride(packageName = app.packageName)) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.app_profiles_reset_all))
            }
        }
    }
}

@Composable
private fun islandModeLabel(mode: AppIslandMode): String = stringResource(
    when (mode) {
        AppIslandMode.Visible -> R.string.app_profiles_island_visible
        AppIslandMode.Hidden -> R.string.app_profiles_island_hidden
        AppIslandMode.Static -> R.string.app_profiles_island_static
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IslandModeRow(
    value: AppIslandMode?,
    globalValue: AppIslandMode,
    onChange: (AppIslandMode?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsGroupTitle(stringResource(R.string.app_profiles_island))
        ScopeBadge(
            isException = value != null,
            effectiveValue = islandModeLabel(value ?: globalValue)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == null,
                onClick = { onChange(null) },
                label = { Text(stringResource(R.string.scope_follows_global_badge)) }
            )
            AppIslandMode.entries.forEach { mode ->
                FilterChip(
                    selected = value == mode,
                    onClick = { onChange(mode) },
                    label = { Text(islandModeLabel(mode)) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BoolOverrideRow(
    title: String,
    description: String?,
    value: Boolean?,
    globalValue: Boolean,
    onChange: (Boolean?) -> Unit
) {
    val effective = value ?: globalValue
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsGroupTitle(title)
        if (description != null) SettingsDescription(description)
        ScopeBadge(
            isException = value != null,
            effectiveValue = stringResource(
                if (effective) R.string.app_profiles_on else R.string.app_profiles_off
            )
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == null,
                onClick = { onChange(null) },
                label = { Text(stringResource(R.string.scope_follows_global_badge)) }
            )
            FilterChip(
                selected = value == true,
                onClick = { onChange(true) },
                label = { Text(stringResource(R.string.app_profiles_on)) }
            )
            FilterChip(
                selected = value == false,
                onClick = { onChange(false) },
                label = { Text(stringResource(R.string.app_profiles_off)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelsOverrideRow(value: Boolean?, onChange: (Boolean?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsGroupTitle(stringResource(R.string.app_profiles_panels))
        SettingsDescription(stringResource(R.string.app_profiles_panels_global))
        ScopeBadge(
            isException = value != null,
            effectiveValue = when (value) {
                null -> stringResource(R.string.app_profiles_panels_global)
                true -> stringResource(R.string.app_profiles_panels_allowed)
                false -> stringResource(R.string.app_profiles_panels_forbidden_value)
            }
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == null,
                onClick = { onChange(null) },
                label = { Text(stringResource(R.string.scope_follows_global_badge)) }
            )
            FilterChip(
                selected = value == true,
                onClick = { onChange(true) },
                label = { Text(stringResource(R.string.app_profiles_panels_allowed)) }
            )
            FilterChip(
                selected = value == false,
                onClick = { onChange(false) },
                label = { Text(stringResource(R.string.app_profiles_panels_forbidden_value)) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PanelOpacityRow(
    value: Float?,
    globalValue: Float,
    onChange: (Float?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsGroupTitle(stringResource(R.string.app_profiles_panel_opacity))
        ScopeBadge(
            isException = value != null,
            effectiveValue = "${(value ?: globalValue).toInt()} %"
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = value == null,
                onClick = { onChange(null) },
                label = { Text(stringResource(R.string.scope_follows_global_badge)) }
            )
            FilterChip(
                selected = value != null,
                onClick = { if (value == null) onChange(globalValue) },
                label = { Text(stringResource(R.string.scope_exception_badge)) }
            )
        }
        if (value != null) {
            // Curseur partagé : annulation du changement incluse.
            SliderSettingItem(
                label = stringResource(R.string.app_profiles_panel_opacity),
                value = value,
                range = 40f..100f,
                onValueChange = { onChange(it) },
                suffix = "%",
                step = 1f
            )
        }
    }
}
