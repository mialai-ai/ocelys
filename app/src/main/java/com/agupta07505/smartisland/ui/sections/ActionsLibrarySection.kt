/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Écran Actions (1.0.0-refonte.6) : bibliothèque commune du catalogue
 * d'actions partagé par les gestes de bord, l'île et les futurs
 * éléments. Recherche, catégories, favoris, récents et usage dans les
 * zones de geste. Les macros et le presse-papiers rejoindront ce
 * catalogue quand ils seront réintégrés (emplacement prévu, pas d'UI vide).
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ActionCatalogStore
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.actions.ActionCatalogBrowser
import com.agupta07505.smartisland.ui.actions.ActionPickerItem
import com.agupta07505.smartisland.ui.actions.actionCategoryLabel
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.components.ClickableRowItem

@Composable
fun ActionsLibrarySection(onOpenShortcuts: () -> Unit = {}) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ActionCatalogStore.load(context)
    }
    val gestures by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val catalog by ActionCatalogStore.catalogState.collectAsStateWithLifecycle()
    val items = rememberCatalogItems()
    var selected by remember { mutableStateOf<ActionPickerItem?>(null) }

    fun usageCount(item: ActionPickerItem): Int {
        val action = item.entry.gestureAction ?: return 0
        return gestures.zones.count { zone ->
            GestureTrigger.entries.any { zone.choiceFor(it).action == action }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.actions_library_desc))

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.home_actions_title))
                ActionCatalogBrowser(
                    items = items,
                    currentId = null,
                    onPick = { selected = it },
                    listHeightDp = 520
                )
            }
        }

        SettingsCard {
            ClickableRowItem(
                label = stringResource(R.string.card_app_shortcuts_title),
                infoDescription = stringResource(R.string.actions_shortcuts_desc),
                icon = Icons.Rounded.Apps,
                iconTint = MaterialTheme.colorScheme.primary,
                onClick = onOpenShortcuts
            )
        }
    }

    selected?.let { item ->
        val usage = usageCount(item)
        val isFavorite = item.id in catalog.favorites
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(item.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = actionCategoryLabel(item.category),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        text = if (usage > 0) {
                            stringResource(R.string.actions_used_in_zones, usage)
                        } else {
                            stringResource(R.string.actions_not_used)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    ActionCatalogStore.toggleFavorite(context, item.id)
                }) {
                    Text(
                        stringResource(
                            if (isFavorite) R.string.actions_favorite_remove
                            else R.string.actions_favorite_add
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { selected = null }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}
