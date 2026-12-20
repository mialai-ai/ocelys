/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages des icônes personnalisées (idée 45) : pack global
 * (Cuscon et autres packs standard), aperçu, exceptions par
 * application et par action, réinitialisation. Tout optionnel et
 * désactivé par défaut ; lecture des packs paresseuse et bornée,
 * seulement quand la carte est affichée et la fonction activée.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.AppShortcutProvider
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.BuiltInIcon
import com.agupta07505.smartisland.model.CustomIconChoice
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.gestureActionLabel
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.rememberCachedAppIcon
import com.agupta07505.smartisland.util.IconPackInfo
import com.agupta07505.smartisland.util.IconPacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun builtInIconLabel(icon: BuiltInIcon): String = stringResource(
    when (icon) {
        BuiltInIcon.Star -> R.string.custom_icon_builtin_star
        BuiltInIcon.Pin -> R.string.custom_icon_builtin_pin
        BuiltInIcon.Apps -> R.string.custom_icon_builtin_apps
        BuiltInIcon.History -> R.string.custom_icon_builtin_history
        BuiltInIcon.Reminder -> R.string.custom_icon_builtin_reminder
        BuiltInIcon.Translate -> R.string.custom_icon_builtin_translate
        BuiltInIcon.CopyText -> R.string.custom_icon_builtin_copy_text
        BuiltInIcon.OneHand -> R.string.custom_icon_builtin_one_hand
        BuiltInIcon.Check -> R.string.custom_icon_builtin_check
    }
)

@Composable
internal fun CustomIconsCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    var packs by remember { mutableStateOf<List<IconPackInfo>?>(null) }
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var showPerApp by remember { mutableStateOf(false) }
    var showPerAction by remember { mutableStateOf(false) }

    // Lecture paresseuse : seulement fonction activée et carte visible.
    LaunchedEffect(tools.customIconsEnabled) {
        if (tools.customIconsEnabled) {
            val (loadedPacks, loadedApps) = withContext(Dispatchers.IO) {
                IconPacks.invalidateIfChanged(
                    context, tools.customIconPackPackage
                )
                IconPacks.installedPacks(context) to
                    AppShortcutProvider.installedApps(context)
            }
            packs = loadedPacks
            apps = loadedApps
        }
    }

    CollapsibleCard(
        title = stringResource(R.string.custom_icons_title),
        stateKey = "tools.customIcons",
        searchKeyPrefix = "tools.customIcons",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.custom_icons_enable),
                subtitle = stringResource(R.string.custom_icons_desc),
                checked = tools.customIconsEnabled,
                onCheckedChange = {
                    update(tools.copy(customIconsEnabled = it))
                },
                searchKey = "tools.customIcons"
            )
            if (!tools.customIconsEnabled) return@Column

            SettingsGroupTitle(
                stringResource(R.string.custom_icons_pack_title)
            )
            PackRow(
                label = stringResource(R.string.custom_icons_pack_none),
                subtitle = stringResource(
                    R.string.custom_icons_pack_none_desc
                ),
                selected = tools.customIconPackPackage.isBlank()
            ) {
                update(tools.copy(customIconPackPackage = ""))
            }
            val loadedPacks = packs
            when {
                loadedPacks == null -> SettingsDescription(
                    stringResource(R.string.custom_icons_packs_loading)
                )
                loadedPacks.isEmpty() -> SettingsDescription(
                    stringResource(R.string.custom_icons_packs_empty)
                )
                else -> loadedPacks.forEach { pack ->
                    PackRow(
                        label = pack.label,
                        subtitle = pack.packageName,
                        selected =
                            tools.customIconPackPackage == pack.packageName
                    ) {
                        update(
                            tools.copy(
                                customIconPackPackage = pack.packageName
                            )
                        )
                    }
                }
            }
            if (tools.customIconPackPackage.isNotBlank() &&
                loadedPacks != null &&
                loadedPacks.none {
                    it.packageName == tools.customIconPackPackage
                }
            ) {
                SettingsDescription(
                    stringResource(
                        R.string.custom_icons_pack_missing,
                        tools.customIconPackPackage
                    )
                )
            }

            // Aperçu : favoris d'abord, sinon premières applications.
            val previewApps = remember(apps, tools.favoriteApps) {
                val byPackage = apps.associateBy { it.packageName }
                val favorites = tools.favoriteApps.mapNotNull {
                    byPackage[it]
                }
                (favorites.ifEmpty { apps }).take(6)
            }
            if (previewApps.isNotEmpty()) {
                SettingsGroupTitle(
                    stringResource(R.string.custom_icons_preview_title)
                )
                SettingsDescription(
                    stringResource(R.string.custom_icons_preview_desc)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    previewApps.forEach { app ->
                        Column(
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f)
                        ) {
                            val icon = rememberCachedAppIcon(app.packageName)
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { showPerApp = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.custom_icons_per_app)) }
            SettingsDescription(
                stringResource(R.string.custom_icons_per_app_desc)
            )
            OutlinedButton(
                onClick = { showPerAction = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.custom_icons_per_action)) }
            SettingsDescription(
                stringResource(R.string.custom_icons_per_action_desc)
            )
            OutlinedButton(
                onClick = {
                    update(
                        tools.copy(
                            customIconPackPackage = "",
                            appIconChoices = emptyMap(),
                            actionIconChoices = emptyMap()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.custom_icons_reset)) }
            SettingsDescription(
                stringResource(R.string.custom_icons_reset_desc)
            )
            SettingsDescription(
                stringResource(R.string.custom_icons_limits)
            )
        }
    }

    if (showPerApp) {
        PerAppIconDialog(
            tools = tools,
            apps = apps,
            onChoice = { packageName, encoded ->
                update(
                    tools.copy(
                        appIconChoices = if (encoded == null) {
                            tools.appIconChoices - packageName
                        } else {
                            tools.appIconChoices + (packageName to encoded)
                        }
                    )
                )
            },
            onDismiss = { showPerApp = false }
        )
    }
    if (showPerAction) {
        PerActionIconDialog(
            tools = tools,
            onChoice = { action, encoded ->
                update(
                    tools.copy(
                        actionIconChoices = if (encoded == null) {
                            // DEMANDE-009 : retirer aussi l'alias
                            // historique, sinon il réapparaît.
                            tools.actionIconChoices - action.name -
                                if (action == GestureAction.APP_DRAWER_PANEL) {
                                    GestureAction.RECENTS_PANEL.name
                                } else {
                                    action.name
                                }
                        } else {
                            tools.actionIconChoices +
                                (action.name to encoded)
                        }
                    )
                )
            },
            onDismiss = { showPerAction = false }
        )
    }
}

@Composable
private fun PackRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun PerAppIconDialog(
    tools: ToolsSettings,
    apps: List<LaunchableApp>,
    onChoice: (String, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<LaunchableApp?>(null) }
    val filtered = remember(apps, query) {
        val needle = query.trim().lowercase()
        apps.filter {
            needle.isBlank() ||
                it.label.lowercase().contains(needle) ||
                it.packageName.lowercase().contains(needle)
        }.take(60)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_icons_per_app)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = {
                        Text(
                            stringResource(
                                R.string.custom_icons_search_app
                            )
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp)
                ) {
                    items(filtered, key = { it.packageName }) { app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                                .clickable { editing = app }
                                .padding(vertical = 6.dp)
                        ) {
                            val icon =
                                rememberCachedAppIcon(app.packageName)
                            if (icon != null) {
                                Image(
                                    bitmap = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (app.packageName in
                                    tools.appIconChoices
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string
                                                .custom_icons_exception_badge
                                        ),
                                        style = MaterialTheme.typography
                                            .labelSmall,
                                        color = MaterialTheme.colorScheme
                                            .primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tools_close))
            }
        }
    )
    editing?.let { app ->
        IconChoiceDialog(
            title = app.label,
            currentEncoded = tools.appIconChoices[app.packageName],
            packPackage = tools.customIconPackPackage,
            onChoice = { encoded ->
                onChoice(app.packageName, encoded)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

@Composable
private fun PerActionIconDialog(
    tools: ToolsSettings,
    onChoice: (GestureAction, String?) -> Unit,
    onDismiss: () -> Unit
) {
    var editing by remember { mutableStateOf<GestureAction?>(null) }
    val actions = remember {
        ActionCatalog.entries.mapNotNull { it.gestureAction }
            .filter { it != GestureAction.NONE && it.supported }
            .distinct()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.custom_icons_per_action))
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
                items(actions, key = { it.name }) { action ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                            .clickable { editing = action }
                            .padding(vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = gestureActionLabel(action))
                            if (action.name in tools.actionIconChoices ||
                                (action == GestureAction.APP_DRAWER_PANEL &&
                                    GestureAction.RECENTS_PANEL.name in
                                    tools.actionIconChoices)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.custom_icons_exception_badge
                                    ),
                                    style = MaterialTheme.typography
                                        .labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tools_close))
            }
        }
    )
    editing?.let { action ->
        IconChoiceDialog(
            title = gestureActionLabel(action),
            currentEncoded = tools.actionIconChoices[action.name]
                ?: if (action == GestureAction.APP_DRAWER_PANEL) {
                    tools.actionIconChoices[GestureAction.RECENTS_PANEL.name]
                } else {
                    null
                },
            packPackage = tools.customIconPackPackage,
            onChoice = { encoded ->
                onChoice(action, encoded)
                editing = null
            },
            onDismiss = { editing = null }
        )
    }
}

/**
 * Choix d'icône pour une application ou une action : suit le
 * global (null), icône d'origine, vectorielle intégrée ou icône
 * précise du pack global.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IconChoiceDialog(
    title: String,
    currentEncoded: String?,
    packPackage: String,
    onChoice: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var showPackPicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = currentEncoded == null,
                        onClick = { onChoice(null) },
                        label = {
                            Text(
                                stringResource(
                                    R.string.custom_icons_follow_global
                                )
                            )
                        }
                    )
                    FilterChip(
                        selected = currentEncoded ==
                            CustomIconChoice.Default.encode(),
                        onClick = {
                            onChoice(CustomIconChoice.Default.encode())
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.custom_icons_original
                                )
                            )
                        }
                    )
                }
                SettingsGroupTitle(
                    stringResource(R.string.custom_icons_builtin_title)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BuiltInIcon.entries.forEach { icon ->
                        val encoded =
                            CustomIconChoice.builtIn(icon).encode()
                        FilterChip(
                            selected = currentEncoded == encoded,
                            onClick = { onChoice(encoded) },
                            label = {
                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    horizontalArrangement =
                                        Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(
                                            IconPacks.builtInDrawableRes(icon)
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(builtInIconLabel(icon))
                                }
                            }
                        )
                    }
                }
                if (packPackage.isNotBlank()) {
                    OutlinedButton(
                        onClick = { showPackPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(R.string.custom_icons_from_pack)
                        )
                    }
                } else {
                    SettingsDescription(
                        stringResource(
                            R.string.custom_icons_from_pack_hint
                        )
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tools_close))
            }
        }
    )
    if (showPackPicker) {
        PackDrawablePickerDialog(
            packPackage = packPackage,
            onPick = { drawableName ->
                showPackPicker = false
                CustomIconChoice.pack(packPackage, drawableName)
                    ?.let { onChoice(it.encode()) }
            },
            onDismiss = { showPackPicker = false }
        )
    }
}

/**
 * Sélecteur d'icône précise dans un pack : noms lus dans
 * l'appfilter, recherche, affichage borné. Réutilisé par les
 * éléments flottants.
 */
@Composable
internal fun PackDrawablePickerDialog(
    packPackage: String,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var names by remember(packPackage) {
        mutableStateOf<List<String>?>(null)
    }
    var query by remember { mutableStateOf("") }
    LaunchedEffect(packPackage) {
        names = withContext(Dispatchers.IO) {
            IconPacks.drawableNames(context, packPackage)
        }
    }
    val all = names
    val filtered = remember(all, query) {
        val needle = query.trim().lowercase().replace(' ', '_')
        (all ?: emptyList()).filter {
            needle.isBlank() || it.contains(needle)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.custom_icons_from_pack))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = {
                        Text(
                            stringResource(
                                R.string.custom_icons_search_icon
                            )
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when {
                    all == null -> SettingsDescription(
                        stringResource(
                            R.string.custom_icons_icons_loading
                        )
                    )
                    filtered.isEmpty() -> SettingsDescription(
                        stringResource(R.string.custom_icons_icons_empty)
                    )
                    else -> {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 420.dp)
                        ) {
                            items(
                                filtered.take(40),
                                key = { it }
                            ) { drawableName ->
                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically,
                                    horizontalArrangement =
                                        Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                        .clickable {
                                            onPick(drawableName)
                                        }
                                        .padding(vertical = 6.dp)
                                ) {
                                    val bitmap = remember(
                                        packPackage, drawableName
                                    ) {
                                        IconPacks.packDrawable(
                                            context, packPackage,
                                            drawableName
                                        )?.let { drawable ->
                                            runCatching {
                                                drawable.toBitmap(
                                                    width = 72, height = 72
                                                ).asImageBitmap()
                                            }.getOrNull()
                                        }
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap,
                                            contentDescription = null,
                                            modifier = Modifier.size(36.dp)
                                        )
                                    }
                                    Text(
                                        text = drawableName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (filtered.size > 40) {
                            SettingsDescription(
                                stringResource(
                                    R.string.custom_icons_icons_more
                                )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.tools_close))
            }
        }
    )
}
