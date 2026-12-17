/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Personnalisation par application (1.2.0, phase 1) : liste des
 * applications installées avec recherche, écran de réglages par app.
 * Modèle global + exception (BUG-011) : badge « Suit le global » /
 * « Exception », valeur effective affichée, retour au global par le
 * choix « Suit le global ». Les exclusions d'île existantes font
 * partie du global et sont signalées comme telles.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import com.agupta07505.smartisland.data.AppProfilesStore
import com.agupta07505.smartisland.data.AppShortcutProvider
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
import com.agupta07505.smartisland.ui.components.AppSearchField
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppProfilesSection(settings: SmartIslandSettings) {
    val context = LocalContext.current
    val profiles by AppProfilesStore.settings.collectAsStateWithLifecycle()
    var selectedPackage by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }

    val installed by produceState(initialValue = emptyList<LaunchableApp>(), context) {
        value = withContext(Dispatchers.IO) {
            AppProfilesStore.load(context)
            EdgeGestureStore.load(context)
            ElementsStore.load(context)
            ToolsStore.load(context)
            // Ocelys compris (BUG-018) : on peut personnaliser
            // Ocelys lui-même, l'hôte applique déjà son exception.
            AppShortcutProvider.installedApps(context)
        }
    }
    // Les apps avec exception ou exclusion restent visibles même si
    // elles ne sont plus lançables (désinstallées, système…).
    val apps = remember(installed, profiles, settings) {
        val known = installed.map { it.packageName }.toSet()
        val extra = (profiles.overrides.map { it.packageName } +
            settings.islandExemptApps + settings.islandExemptAppsStatic +
            settings.islandExemptAppsLandscape)
            .filter { it !in known }
            .distinct()
            .map { LaunchableApp(packageName = it, label = it) }
        (installed + extra).sortedWith(
            compareByDescending<LaunchableApp> {
                profiles.storedOverrideFor(it.packageName) != null
            }.thenBy { it.label.lowercase() }
        )
    }

    fun save(next: AppProfilesSettings) = AppProfilesStore.save(context, next)

    fun saveOverride(override: AppProfileOverride) {
        val next = profiles.withOverride(override)
        // Choisir une exception active l'interrupteur général, sinon
        // elle resterait sans effet sans que ce soit évident.
        save(if (!override.isEmpty && !next.enabled) next.copy(enabled = true) else next)
    }

    val selected = apps.firstOrNull { it.packageName == selectedPackage }
    if (selected != null) {
        BackHandler { selectedPackage = null }
        AppProfileDetail(
            app = selected,
            settings = settings,
            profiles = profiles,
            onBack = { selectedPackage = null },
            onSaveOverride = ::saveOverride
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.app_profiles_master),
                    subtitle = stringResource(R.string.app_profiles_master_desc),
                    checked = profiles.enabled,
                    onCheckedChange = { save(profiles.copy(enabled = it)) }
                )
            }
        }
        AppSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.app_profiles_search),
            clearContentDescription = stringResource(R.string.cd_search_clear)
        )
        val shown = remember(apps, query) {
            if (query.isBlank()) apps
            else apps.filter {
                it.label.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
        }
        if (apps.isEmpty()) {
            Text(
                text = stringResource(R.string.app_profiles_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (shown.isEmpty()) {
            Text(
                text = stringResource(R.string.app_profiles_no_app),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(shown, key = { it.packageName }) { app ->
                    val override = profiles.storedOverrideFor(app.packageName)
                    val legacyExempt = app.packageName in settings.islandExemptApps ||
                        app.packageName in settings.islandExemptAppsStatic ||
                        app.packageName in settings.islandExemptAppsLandscape
                    SettingsCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPackage = app.packageName }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppAvatar(
                                packageName = app.packageName,
                                label = app.label,
                                size = 40.dp,
                                shape = RoundedCornerShape(12.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = app.label,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (legacyExempt) {
                                    Text(
                                        text = stringResource(R.string.app_profiles_legacy_exempt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ScopeBadge(
                                    isException = override != null,
                                    effectiveValue = override?.let {
                                        stringResource(
                                            R.string.app_profiles_exceptions_count,
                                            it.exceptionCount
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppProfileDetail(
    app: LaunchableApp,
    settings: SmartIslandSettings,
    profiles: AppProfilesSettings,
    onBack: () -> Unit,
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    modifier = Modifier.size(22.dp)
                )
            }
            AppAvatar(
                packageName = app.packageName,
                label = app.label,
                size = 44.dp,
                shape = RoundedCornerShape(13.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            ScopeBadge(isException = !override.isEmpty)
        }
        SettingsDescription(stringResource(R.string.app_profiles_detail_desc))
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
