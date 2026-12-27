/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.ActionCatalog
import com.agupta07505.smartisland.model.SwipeAction
import com.agupta07505.smartisland.ui.actions.SharedActionPickerDialog
import com.agupta07505.smartisland.ui.actions.rememberCatalogItems
import com.agupta07505.smartisland.ui.SettingsCard
import kotlinx.coroutines.launch

@Composable
fun GesturesSection(
    settings: SmartIslandSettings = SmartIslandSettings(),
    repository: SmartIslandSettingsRepository? = null,
    onOpenVibrations: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    var showTour by rememberSaveable { mutableStateOf(false) }
    var activeGestureDialog by rememberSaveable { mutableStateOf<ConfigurableGesture?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        NewUserTourCard(onStart = { showTour = true })

        if (repository != null) {
            SettingsCard {
                GestureSensitivityRow(settings = settings, repository = repository)
            }

            SettingsCard {
                com.agupta07505.smartisland.ui.components.ClickableRowItem(
                    label = stringResource(R.string.vibrations_menu_title),
                    subtitle = stringResource(R.string.vibrations_menu_desc),
                    icon = Icons.Rounded.Vibration,
                    onClick = onOpenVibrations
                )
            }

            SettingsCard {
                FloatingWindowRow(settings = settings, repository = repository)
            }
        }

        PillSwipeCard(
            settings = settings,
            onEnabledChange = { isEnabled ->
                coroutineScope.launch {
                    repository?.setEnablePillSwipeActions(isEnabled)
                }
            },
            onGestureClick = { activeGestureDialog = it }
        )

        LongPressCard(
            action = getActionForGesture(ConfigurableGesture.PillLongPress, settings),
            onClick = { activeGestureDialog = ConfigurableGesture.PillLongPress }
        )

        ExpandedSwipeCard(
            settings = settings,
            onEnabledChange = { isEnabled ->
                coroutineScope.launch {
                    repository?.setEnableSwipeActions(isEnabled)
                }
            },
            onGestureClick = { activeGestureDialog = it }
        )

        GestureReferenceCard(settings = settings)
    }

    if (showTour) NewUserTour(settings = settings, onFinish = { showTour = false })

    activeGestureDialog?.let { gesture ->
        GestureActionDialog(
            gesture = gesture,
            currentAction = getActionForGesture(gesture, settings),
            onSelect = { action ->
                saveActionForGesture(gesture, action, repository, coroutineScope)
                activeGestureDialog = null
            },
            onDismiss = { activeGestureDialog = null }
        )
    }
}

@Composable
internal fun SwipeDisabledNotice(text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun GestureActionDialog(
    gesture: ConfigurableGesture,
    currentAction: SwipeAction,
    onSelect: (SwipeAction) -> Unit,
    onDismiss: () -> Unit
) {
    // Sélecteur mutualisé Ocelys : même dialogue que les gestes de bord,
    // filtré sur les actions autorisées pour ce balayage de l'île.
    val entries = gesture.allowedActions.mapNotNull { action ->
        ActionCatalog.byId(ActionCatalog.idOf(action))
    }
    val items = rememberCatalogItems(entries)
    SharedActionPickerDialog(
        title = stringResource(
            R.string.swipe_action_dialog_title,
            stringResource(gesture.titleRes)
        ),
        items = items,
        currentId = ActionCatalog.idOf(currentAction),
        onDismiss = onDismiss,
        onSelect = { item ->
            item.entry.swipeAction?.let(onSelect)
        }
    )
}

@Composable
private fun LongPressCard(
    action: SwipeAction,
    onClick: () -> Unit
) {
    val isOff = action == SwipeAction.None
    SettingsCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.long_press_card_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.long_press_card_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onClick)
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TouchApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.long_press_gesture_title),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = getSwipeActionDescription(action),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = (if (isOff) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        .copy(alpha = 0.12f)
                ) {
                    Text(
                        text = getSwipeActionTitle(action),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isOff) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
