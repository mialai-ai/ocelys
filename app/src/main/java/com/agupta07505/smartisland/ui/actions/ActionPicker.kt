/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Sélecteur d'actions mutualisé (1.0.0-refonte.6) : le même sélecteur
 * partout (gestes de bord, balayages de l'île, bibliothèque Actions,
 * futurs éléments) avec recherche, catégories, favoris et récents.
 */

package com.agupta07505.smartisland.ui.actions

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ActionCatalogStore
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.ActionCatalogEntry
import com.agupta07505.smartisland.model.ActionCategory
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.ui.components.AppSearchField
import com.agupta07505.smartisland.ui.search.SettingsSearch
import com.agupta07505.smartisland.ui.sections.getSwipeActionIcon
import com.agupta07505.smartisland.ui.sections.swipeActionDescriptionRes
import com.agupta07505.smartisland.ui.sections.swipeActionTitleRes

/** Une action affichable dans le sélecteur partagé. */
internal data class ActionPickerItem(
    val entry: ActionCatalogEntry,
    val label: String,
    val description: String,
    val icon: ImageVector
) {
    val id: String get() = entry.id
    val category: ActionCategory get() = entry.category
}

@Composable
internal fun actionCategoryLabel(category: ActionCategory): String = stringResource(
    when (category) {
        ActionCategory.Navigation -> R.string.actions_category_navigation
        ActionCategory.System -> R.string.actions_category_system
        ActionCategory.Media -> R.string.actions_category_media
        ActionCategory.Open -> R.string.actions_category_open
        ActionCategory.Tools -> R.string.actions_category_tools
        ActionCategory.Island -> R.string.actions_category_island
    }
)

internal fun gestureActionLabelRes(action: GestureAction): Int = when (action) {
    GestureAction.NONE -> R.string.gesture_action_none
    GestureAction.BACK -> R.string.gesture_action_back
    GestureAction.HOME -> R.string.gesture_action_home
    GestureAction.RECENTS -> R.string.gesture_action_recents
    GestureAction.NOTIFICATIONS -> R.string.gesture_action_notifications
    GestureAction.QUICK_SETTINGS -> R.string.gesture_action_quick_settings
    GestureAction.SPLIT_SCREEN -> R.string.gesture_action_split_screen
    GestureAction.SCREENSHOT -> R.string.gesture_action_screenshot
    GestureAction.LOCK_SCREEN -> R.string.gesture_action_lock_screen
    GestureAction.POWER_MENU -> R.string.gesture_action_power_menu
    GestureAction.FLASHLIGHT -> R.string.gesture_action_flashlight
    GestureAction.VOLUME_UP -> R.string.gesture_action_volume_up
    GestureAction.VOLUME_DOWN -> R.string.gesture_action_volume_down
    GestureAction.MEDIA_PLAY_PAUSE -> R.string.gesture_action_media_play_pause
    GestureAction.MEDIA_NEXT -> R.string.gesture_action_media_next
    GestureAction.MEDIA_PREVIOUS -> R.string.gesture_action_media_previous
    GestureAction.OPEN_APP -> R.string.gesture_action_open_app
    GestureAction.PREVIOUS_APP -> R.string.gesture_action_previous_app
    GestureAction.OPEN_FILE -> R.string.gesture_action_open_file
    GestureAction.OPEN_FOLDER -> R.string.gesture_action_open_folder
    GestureAction.ROTATION_AUTO -> R.string.gesture_action_rotation_auto
    GestureAction.DO_NOT_DISTURB -> R.string.gesture_action_do_not_disturb
    GestureAction.OPEN_SETTING -> R.string.gesture_action_open_setting
    GestureAction.INPUT_METHOD -> R.string.gesture_action_input_method
    GestureAction.RUN_MACRO -> R.string.gesture_action_run_macro
    GestureAction.STOP_MACRO -> R.string.gesture_action_stop_macro
    GestureAction.CLIPBOARD_PANEL -> R.string.gesture_action_clipboard_panel
    GestureAction.PASTE_TEXT -> R.string.gesture_action_paste_text
    GestureAction.TASKS_PANEL -> R.string.gesture_action_tasks_panel
    GestureAction.NOTES_PANEL -> R.string.gesture_action_notes_panel
    GestureAction.VOLUME_PANEL -> R.string.gesture_action_volume_panel
    GestureAction.BRIGHTNESS_PANEL -> R.string.gesture_action_brightness_panel
    GestureAction.AGENDA_PANEL -> R.string.gesture_action_agenda_panel
    GestureAction.RECENTS_PANEL -> R.string.gesture_action_recents_panel
    GestureAction.BREEZY_PANEL -> R.string.gesture_action_breezy_panel
    GestureAction.OPEN_APP_FLOATING -> R.string.gesture_action_open_app_floating
    GestureAction.OPEN_SPLIT_PAIR -> R.string.gesture_action_open_split_pair
    GestureAction.SWITCH_PROFILE -> R.string.gesture_action_switch_profile
    GestureAction.CAFFEINE -> R.string.gesture_action_caffeine
    GestureAction.PINS_PANEL -> R.string.gesture_action_pins_panel
    GestureAction.PIN_SCREEN_TEXT -> R.string.gesture_action_pin_screen_text
    GestureAction.COPY_SCREEN_TEXT -> R.string.gesture_action_copy_screen_text
    GestureAction.REMINDER_PANEL -> R.string.gesture_action_reminder_panel
    GestureAction.HISTORY_PANEL -> R.string.gesture_action_history_panel
    GestureAction.ISLAND_CONTROL_PANEL -> R.string.gesture_action_island_control_panel
    GestureAction.APP_DRAWER_PANEL -> R.string.gesture_action_app_drawer_panel
    GestureAction.RECORD_SEQUENCE -> R.string.gesture_action_record_sequence
    GestureAction.RUN_SEQUENCE -> R.string.gesture_action_run_sequence
    GestureAction.ONE_HAND_TOGGLE -> R.string.gesture_action_one_hand
    GestureAction.GRAVITY_TRIGGER -> R.string.gesture_action_gravity
    GestureAction.INTERNAL_SHORTCUTS_PANEL -> R.string.gesture_action_internal_shortcuts
    GestureAction.UTILITY_TOOLS_PANEL -> R.string.gesture_action_utility_tools
    GestureAction.OCR_SCREEN -> R.string.gesture_action_ocr_screen
    GestureAction.SCROLL_PANEL -> R.string.gesture_action_scroll_panel
    GestureAction.PAUSE_GESTURES_10S -> R.string.gesture_action_pause_gestures_10s
    GestureAction.OPEN_WEBSITE -> R.string.gesture_action_open_website
    GestureAction.GESTURE_MEMO_PANEL -> R.string.gesture_action_gesture_memo_panel
    GestureAction.SCREEN_FILTER_TOGGLE -> R.string.gesture_action_screen_filter
    GestureAction.SCREEN_RECORD_SYSTEM -> R.string.gesture_action_screen_record_system
    GestureAction.STEP_COUNTER_PANEL -> R.string.gesture_action_step_counter_panel
    else -> R.string.gesture_action_unavailable
}

internal fun gestureActionIcon(action: GestureAction): ImageVector = when (action) {
    GestureAction.NONE -> Icons.Rounded.Block
    GestureAction.BACK -> Icons.AutoMirrored.Rounded.ArrowBack
    GestureAction.HOME -> Icons.Rounded.Home
    GestureAction.RECENTS -> Icons.Rounded.Apps
    GestureAction.NOTIFICATIONS -> Icons.Rounded.Notifications
    GestureAction.QUICK_SETTINGS -> Icons.Rounded.Tune
    GestureAction.SPLIT_SCREEN -> Icons.Rounded.Splitscreen
    GestureAction.SCREENSHOT -> Icons.Rounded.CameraAlt
    GestureAction.LOCK_SCREEN -> Icons.Rounded.Lock
    GestureAction.POWER_MENU -> Icons.Rounded.PowerSettingsNew
    GestureAction.FLASHLIGHT -> Icons.Rounded.FlashlightOn
    GestureAction.VOLUME_UP -> Icons.Rounded.VolumeUp
    GestureAction.VOLUME_DOWN -> Icons.Rounded.VolumeDown
    GestureAction.MEDIA_PLAY_PAUSE -> Icons.Rounded.PlayCircle
    GestureAction.MEDIA_NEXT -> Icons.Rounded.SkipNext
    GestureAction.MEDIA_PREVIOUS -> Icons.Rounded.SkipPrevious
    GestureAction.OPEN_APP -> Icons.AutoMirrored.Rounded.OpenInNew
    GestureAction.PREVIOUS_APP -> Icons.Rounded.SwapHoriz
    GestureAction.OPEN_FILE -> Icons.Rounded.FolderOpen
    GestureAction.OPEN_FOLDER -> Icons.Rounded.Folder
    GestureAction.ROTATION_AUTO -> Icons.Rounded.ScreenRotation
    GestureAction.DO_NOT_DISTURB -> Icons.Rounded.DoNotDisturb
    GestureAction.OPEN_SETTING -> Icons.Rounded.Settings
    GestureAction.INPUT_METHOD -> Icons.Rounded.Keyboard
    GestureAction.RUN_MACRO -> Icons.Rounded.PlayArrow
    GestureAction.STOP_MACRO -> Icons.Rounded.Stop
    GestureAction.CLIPBOARD_PANEL -> Icons.Rounded.ContentPaste
    GestureAction.PASTE_TEXT -> Icons.Rounded.ContentPaste
    GestureAction.TASKS_PANEL -> Icons.Rounded.CheckCircle
    GestureAction.NOTES_PANEL -> Icons.Rounded.NoteAlt
    GestureAction.VOLUME_PANEL -> Icons.Rounded.VolumeUp
    GestureAction.BRIGHTNESS_PANEL -> Icons.Rounded.Brightness6
    GestureAction.AGENDA_PANEL -> Icons.Rounded.CalendarMonth
    GestureAction.RECENTS_PANEL -> Icons.Rounded.Apps
    GestureAction.BREEZY_PANEL -> Icons.Rounded.Cloud
    GestureAction.OPEN_APP_FLOATING -> Icons.Rounded.PictureInPictureAlt
    GestureAction.OPEN_SPLIT_PAIR -> Icons.Rounded.Splitscreen
    GestureAction.SWITCH_PROFILE -> Icons.Rounded.Person
    GestureAction.CAFFEINE -> Icons.Rounded.Coffee
    GestureAction.PINS_PANEL -> Icons.Rounded.PushPin
    GestureAction.PIN_SCREEN_TEXT -> Icons.Rounded.Screenshot
    GestureAction.COPY_SCREEN_TEXT -> Icons.Rounded.ContentCopy
    GestureAction.REMINDER_PANEL -> Icons.Rounded.PushPin
    GestureAction.HISTORY_PANEL -> Icons.Rounded.History
    GestureAction.ISLAND_CONTROL_PANEL -> Icons.Rounded.Notifications
    GestureAction.APP_DRAWER_PANEL -> Icons.Rounded.Apps
    GestureAction.RECORD_SEQUENCE -> Icons.Rounded.PlayCircle
    GestureAction.RUN_SEQUENCE -> Icons.Rounded.PlayArrow
    GestureAction.ONE_HAND_TOGGLE -> Icons.Rounded.TouchApp
    GestureAction.GRAVITY_TRIGGER -> Icons.Rounded.AutoAwesome
    GestureAction.INTERNAL_SHORTCUTS_PANEL -> Icons.Rounded.Apps
    GestureAction.UTILITY_TOOLS_PANEL -> Icons.Rounded.Explore
    GestureAction.OCR_SCREEN -> Icons.Rounded.TextFields
    GestureAction.SCROLL_PANEL -> Icons.Rounded.SwapVert
    GestureAction.PAUSE_GESTURES_10S -> Icons.Rounded.Timer
    GestureAction.OPEN_WEBSITE -> Icons.Rounded.Language
    GestureAction.GESTURE_MEMO_PANEL -> Icons.Rounded.MenuBook
    GestureAction.SCREEN_FILTER_TOGGLE -> Icons.Rounded.BrightnessLow
    GestureAction.SCREEN_RECORD_SYSTEM -> Icons.Rounded.Videocam
    GestureAction.STEP_COUNTER_PANEL -> Icons.Rounded.DirectionsWalk
    else -> Icons.Rounded.Block
}

@Composable
internal fun gestureActionLabel(action: GestureAction): String =
    stringResource(gestureActionLabelRes(action))

/** Construit les items affichables pour des entrées du catalogue. */
internal fun actionCategoryLabelRes(category: ActionCategory): Int = when (category) {
    ActionCategory.Navigation -> R.string.actions_category_navigation
    ActionCategory.System -> R.string.actions_category_system
    ActionCategory.Media -> R.string.actions_category_media
    ActionCategory.Open -> R.string.actions_category_open
    ActionCategory.Tools -> R.string.actions_category_tools
    ActionCategory.Island -> R.string.actions_category_island
}

/**
 * Construit les items affichables pour des entrées du catalogue.
 * Mémoïsé (refonte.7) : avant, la liste était reconstruite à chaque
 * recomposition, libellés compris.
 */
@Composable
internal fun rememberCatalogItems(
    entries: List<ActionCatalogEntry> = ActionCatalog.entries
): List<ActionPickerItem> {
    val context = LocalContext.current
    return remember(entries, context) {
        entries.map { entry ->
            val gesture = entry.gestureAction
            val swipe = entry.swipeAction
            when {
                gesture != null -> ActionPickerItem(
                    entry = entry,
                    label = context.getString(gestureActionLabelRes(gesture)),
                    description = context.getString(actionCategoryLabelRes(entry.category)),
                    icon = gestureActionIcon(gesture)
                )
                swipe != null -> ActionPickerItem(
                    entry = entry,
                    label = context.getString(swipeActionTitleRes(swipe)),
                    description = context.getString(swipeActionDescriptionRes(swipe)),
                    icon = getSwipeActionIcon(swipe)
                )
                else -> ActionPickerItem(entry, entry.id, "", Icons.Rounded.Block)
            }
        }
    }
}

private enum class PickerFilter { All, Favorites, Category }

/**
 * Navigateur du catalogue : recherche, pastilles de catégories, favoris et
 * récents. Utilisé tel quel dans le dialogue de choix et dans l'écran
 * Actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionCatalogBrowser(
    items: List<ActionPickerItem>,
    currentId: String?,
    onPick: (ActionPickerItem) -> Unit,
    modifier: Modifier = Modifier,
    listHeightDp: Int = 400
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { ActionCatalogStore.load(context) }
    val catalog by ActionCatalogStore.catalogState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PickerFilter.All) }
    var category by remember { mutableStateOf<ActionCategory?>(null) }

    val categories = remember(items) { items.map { it.category }.distinct() }
    val categoryLabels = categories.associateWith { actionCategoryLabel(it) }
    val filtered = remember(items, query, filter, category, catalog.favorites, categoryLabels) {
        // BUG-032 : recherche insensible aux accents et à la casse,
        // même normalisation que la recherche des réglages
        // (« evenement » trouve « Événement suivant »).
        val needle = SettingsSearch.normalize(query)
        items.filter { item ->
            val matchesQuery = needle.isBlank() ||
                SettingsSearch.normalize(item.label).contains(needle) ||
                SettingsSearch.normalize(item.description).contains(needle) ||
                (categoryLabels[item.category]?.let {
                    SettingsSearch.normalize(it).contains(needle)
                } == true)
            val matchesFilter = when (filter) {
                PickerFilter.All -> true
                PickerFilter.Favorites -> item.id in catalog.favorites
                PickerFilter.Category -> item.category == category
            }
            matchesQuery && matchesFilter
        }
    }
    val byId = remember(items) { items.associateBy { it.id } }
    val recentItems = remember(catalog.recents, byId, filtered) {
        val filteredIds = filtered.mapTo(HashSet()) { it.id }
        catalog.recents.mapNotNull { byId[it] }.filter { it.id in filteredIds }
    }
    val favoriteItems = remember(filtered, catalog.favorites) {
        filtered.filter { it.id in catalog.favorites }
    }
    val groupedItems = remember(filtered, categories) {
        categories.mapNotNull { cat ->
            filtered.filter { it.category == cat }.takeIf { it.isNotEmpty() }?.let { cat to it }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AppSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = stringResource(R.string.actions_search_hint),
            clearContentDescription = stringResource(R.string.cd_search_clear)
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filter == PickerFilter.All,
                onClick = { filter = PickerFilter.All },
                label = { Text(stringResource(R.string.actions_all)) }
            )
            FilterChip(
                selected = filter == PickerFilter.Favorites,
                onClick = { filter = PickerFilter.Favorites },
                label = { Text(stringResource(R.string.actions_favorites)) }
            )
            categories.forEach { cat ->
                FilterChip(
                    selected = filter == PickerFilter.Category && category == cat,
                    onClick = {
                        filter = PickerFilter.Category
                        category = cat
                    },
                    label = { Text(categoryLabels[cat] ?: cat.name) }
                )
            }
        }
        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.actions_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp)
            )
        } else {
            LazyColumn(modifier = Modifier.height(listHeightDp.dp)) {
                if (query.isBlank() && filter == PickerFilter.All && recentItems.isNotEmpty()) {
                    item { BrowserSectionTitle(stringResource(R.string.actions_recents)) }
                    items(recentItems, key = { "recent:${it.id}" }) { item ->
                        ActionRow(item, currentId, catalog.favorites, onPick)
                    }
                }
                if (query.isBlank() && filter == PickerFilter.All && favoriteItems.isNotEmpty()) {
                    item { BrowserSectionTitle(stringResource(R.string.actions_favorites)) }
                    items(favoriteItems, key = { "favorite:${it.id}" }) { item ->
                        ActionRow(item, currentId, catalog.favorites, onPick)
                    }
                }
                groupedItems.forEach { (cat, inCategory) ->
                    item(key = "cat:$cat") {
                        BrowserSectionTitle(categoryLabels[cat] ?: cat.name)
                    }
                    items(inCategory, key = { it.id }) { item ->
                        ActionRow(item, currentId, catalog.favorites, onPick)
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun ActionRow(
    item: ActionPickerItem,
    currentId: String?,
    favorites: Set<String>,
    onPick: (ActionPickerItem) -> Unit
) {
    val context = LocalContext.current
    val isFavorite = item.id in favorites
    // Icônes personnalisées (idée 45) : exception par action du
    // catalogue, sinon icône vectorielle habituelle.
    val tools by com.agupta07505.smartisland.data.ToolsStore.settings
        .collectAsStateWithLifecycle()
    val customActionBitmap = remember(
        item.entry.gestureAction, tools.customIconsEnabled,
        tools.actionIconChoices
    ) {
        val action = item.entry.gestureAction ?: return@remember null
        com.agupta07505.smartisland.util.IconPacks.actionIcon(
            context, tools, action.name
        )?.let { drawable ->
            runCatching {
                drawable.toBitmap(width = 72, height = 72).asImageBitmap()
            }.getOrNull()
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onPick(item) }
            .padding(vertical = 8.dp, horizontal = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            if (customActionBitmap != null) {
                Image(
                    bitmap = customActionBitmap,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.id == currentId) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (item.id == currentId) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.gesture_action_chosen),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        IconButton(onClick = { ActionCatalogStore.toggleFavorite(context, item.id) }) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.actions_favorite_remove
                    else R.string.actions_favorite_add
                ),
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Dialogue de choix d'action, partagé par tous les écrans. */
@Composable
internal fun SharedActionPickerDialog(
    title: String,
    items: List<ActionPickerItem>,
    currentId: String?,
    onDismiss: () -> Unit,
    onSelect: (ActionPickerItem) -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            ActionCatalogBrowser(
                items = items,
                currentId = currentId,
                onPick = { item ->
                    ActionCatalogStore.recordRecent(context, item.id)
                    onSelect(item)
                },
                listHeightDp = 380
            )
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
