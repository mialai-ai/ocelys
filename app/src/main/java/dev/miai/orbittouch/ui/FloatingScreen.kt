// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.icons.floatingIconName
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.ArcDockSettings
import dev.miai.orbittouch.model.FloatingIcon
import dev.miai.orbittouch.model.FloatingItemType
import dev.miai.orbittouch.model.FloatingItem
import dev.miai.orbittouch.model.FloatingSettings
import dev.miai.orbittouch.model.FloatingShape
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.MenuLayout
import dev.miai.orbittouch.model.MenuTrigger
import dev.miai.orbittouch.model.Trigger
import dev.miai.orbittouch.service.OrbitAccessibilityService

private enum class ActionTarget(val trigger: Trigger?) {
    TAP(Trigger.TAP),
    LONG_PRESS(Trigger.LONG_PRESS),
    SWIPE_LONG(Trigger.SWIPE_LONG),
    SWIPE_HOLD(Trigger.SWIPE_HOLD),
    SWIPE_LEFT(Trigger.SWIPE_LEFT),
    SWIPE_RIGHT(Trigger.SWIPE_RIGHT),
    SWIPE_UP(Trigger.SWIPE_UP),
    SWIPE_DOWN(Trigger.SWIPE_DOWN),
    MENU(null),
    SUBMENU(null),
}

@Composable
fun FloatingScreen(
    settings: FloatingSettings,
    phase6: dev.miai.orbittouch.model.Phase6Settings,
    onSettingsChange: (FloatingSettings) -> Unit,
    cornerRadius: Float,
    resumeTick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var selectedId by remember { mutableStateOf(settings.items.firstOrNull()?.id) }
    var pickerTarget by remember { mutableStateOf<ActionTarget?>(null) }
    var pickerMenuIndex by remember { mutableStateOf(0) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }

    val item = settings.items.firstOrNull { it.id == selectedId }
        ?: settings.items.firstOrNull()

    fun updateItem(updated: FloatingItem) {
        onSettingsChange(settings.withItem(updated))
    }

    fun applyChoice(choice: ActionChoice) {
        val current = item ?: return
        val target = pickerTarget ?: return
        val trigger = target.trigger
        if (trigger != null) {
            updateItem(current.withChoice(trigger, choice))
        } else if (target == ActionTarget.SUBMENU) {
            val actions = current.submenuActions.toMutableList()
            if (pickerMenuIndex in actions.indices) {
                actions[pickerMenuIndex] = choice
            } else if (actions.size < FloatingItem.MAX_MENU_ACTIONS) {
                actions.add(choice)
            }
            updateItem(current.copy(submenuActions = actions))
        } else {
            val actions = current.menuActions.toMutableList()
            if (pickerMenuIndex in actions.indices) {
                actions[pickerMenuIndex] = choice
            } else if (actions.size < FloatingItem.MAX_MENU_ACTIONS) {
                actions.add(choice)
            }
            updateItem(current.copy(menuActions = actions))
        }
    }

    // Sélecteur de fichiers système, comme pour les gestes.
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            applyChoice(
                ActionChoice(
                    GestureAction.OPEN_FILE,
                    uri.toString(),
                    documentDisplayName(context, uri),
                ),
            )
        }
        pickerTarget = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text(
            text = "Boutons, barres, arc et dock",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Boutons, barres, menus en arc et docks escamotables, " +
                "tous comme types d'éléments flottants par-dessus les applications.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!remember(resumeTick) { OrbitAccessibilityService.isRunning }) {
            SettingsCard(cornerRadius) {
                Text(
                    text = "Service d'accessibilité requis",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Les éléments flottants sont affichés par le service " +
                        "d'accessibilité d'Orbit Touch (le même que les gestes, " +
                        "sans lecture du contenu de l'écran). Activez-le pour " +
                        "les voir hors de l'app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                            )
                        }
                    },
                ) { Text("Activer le service") }
            }
        }

        SettingsCard(cornerRadius) {
            SwitchRow(
                title = "Activer les éléments flottants",
                subtitle = "Affichés hors d'Orbit Touch",
                checked = settings.enabled,
                onCheckedChange = { onSettingsChange(settings.copy(enabled = it)) },
            )
            SwitchRow(
                title = "Activer aussi dans Orbit Touch",
                subtitle = "Pour tester et positionner sans sortir de l'app",
                checked = settings.activeInApp,
                onCheckedChange = { onSettingsChange(settings.copy(activeInApp = it)) },
            )
            SliderRow(
                title = "Durée de l'appui long",
                valueText = "${settings.longPressMs.toInt()} ms",
                value = settings.longPressMs,
                range = 250f..900f,
                onValueChange = { onSettingsChange(settings.copy(longPressMs = it)) },
            )
            SliderRow(
                title = "Distance du glissement long (distance)",
                valueText = "${settings.longSwipeThresholdDp.toInt()} dp",
                value = settings.longSwipeThresholdDp,
                range = 80f..260f,
                onValueChange = {
                    onSettingsChange(settings.copy(longSwipeThresholdDp = it))
                },
            )
            SliderRow(
                title = "Durée du glissé long (temps)",
                valueText = "${settings.swipeHoldMs.toInt()} ms",
                value = settings.swipeHoldMs,
                range = 300f..2000f,
                onValueChange = { onSettingsChange(settings.copy(swipeHoldMs = it)) },
            )
            ResetSectionButton("Réinitialiser les curseurs des boutons") {
                onSettingsChange(
                    settings.copy(
                        longPressMs = 450f,
                        longSwipeThresholdDp = 120f,
                        swipeHoldMs = 650f,
                    ),
                )
            }
            ActivationAnimationRow(
                selected = settings.activationAnimation,
                onSelect = { animation ->
                    onSettingsChange(
                        settings.copy(
                            activationAnimation = animation,
                            visualFeedback = animation != ActivationAnimation.NONE,
                        ),
                    )
                },
            )
            Text(
                text = "Service : " +
                    if (remember(resumeTick) { OrbitAccessibilityService.isRunning }) {
                        "${OrbitAccessibilityService.activeFloatingCount} élément(s) affiché(s)"
                    } else {
                        "non démarré"
                    },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Éléments",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            FloatingPreview(
                settings = settings,
                selectedId = item?.id,
                onSelect = { selectedId = it },
            )
            settings.items.forEach { entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (entry.id == item?.id) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .clickable { selectedId = entry.id }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    OrbitIcon(floatingIconName(entry.icon), MaterialTheme.colorScheme.primary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = entry.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = entry.type.label + " · " + entry.shape.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = entry.enabled,
                        onCheckedChange = { updateItem(entry.copy(enabled = it)) },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val newItem = FloatingItem(
                            id = "element_${System.currentTimeMillis()}",
                            name = "Bouton ${settings.items.size + 1}",
                            positionXPercent = 8f,
                            positionYPercent = 40f,
                        )
                        selectedId = newItem.id
                        onSettingsChange(settings.copy(items = settings.items + newItem))
                    },
                    enabled = settings.items.size < 16,
                    modifier = Modifier.weight(1f),
                ) { Text("Ajouter") }
                if (item != null) {
                    OutlinedButton(
                        onClick = {
                            val remaining = settings.items.filter { it.id != item.id }
                            selectedId = remaining.firstOrNull()?.id
                            onSettingsChange(settings.copy(items = remaining))
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Supprimer") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = {
                        val newItem = FloatingItem.arcItem(
                            "arc_${System.currentTimeMillis()}",
                            dev.miai.orbittouch.model.ArcMenuSettings(enabled = true),
                        )
                        selectedId = newItem.id
                        onSettingsChange(
                            settings.copy(enabled = true, items = settings.items + newItem),
                        )
                    },
                    enabled = settings.items.size < 16,
                    modifier = Modifier.weight(1f),
                ) { Text("Ajouter un arc") }
                OutlinedButton(
                    onClick = {
                        val newItem = FloatingItem.dockItem(
                            "dock_${System.currentTimeMillis()}",
                            dev.miai.orbittouch.model.DockSettings(enabled = true),
                        )
                        selectedId = newItem.id
                        onSettingsChange(
                            settings.copy(enabled = true, items = settings.items + newItem),
                        )
                    },
                    enabled = settings.items.size < 16,
                    modifier = Modifier.weight(1f),
                ) { Text("Ajouter un dock") }
            }
        }

        if (item != null) {
            SettingsCard(cornerRadius) {
                Text(
                    text = "Réglages de l'élément",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { updateItem(item.copy(name = it.take(30))) },
                    label = { Text("Nom") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow(
                    title = "Élément activé",
                    subtitle = null,
                    checked = item.enabled,
                    onCheckedChange = { updateItem(item.copy(enabled = it)) },
                )
                Text(text = "Type d'élément", style = MaterialTheme.typography.labelLarge)
                FloatingItemType.entries.chunked(2).forEach { rowTypes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTypes.forEach { type ->
                            ChoiceChip(type.label, item.type == type, Modifier.weight(1f)) {
                                updateItem(
                                    item.copy(
                                        type = type,
                                        shape = when (type) {
                                            FloatingItemType.BAR ->
                                                FloatingShape.BAR_VERTICAL
                                            FloatingItemType.BUTTON ->
                                                FloatingShape.CIRCLE
                                            else -> item.shape
                                        },
                                        arc = item.arc.copy(enabled = item.enabled),
                                        dock = item.dock.copy(enabled = item.enabled),
                                    ),
                                )
                            }
                        }
                    }
                }
                if (item.type == FloatingItemType.ARC ||
                    item.type == FloatingItemType.DOCK
                ) {
                    Text(
                        text = "Réglages propres ci-dessous, dans la carte suivante.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Text(text = "Forme", style = MaterialTheme.typography.labelLarge)
                FloatingShape.entries.chunked(2).forEach { rowShapes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowShapes.forEach { shape ->
                            ChoiceChip(shape.label, item.shape == shape, Modifier.weight(1f)) {
                                updateItem(
                                    item.copy(
                                        shape = shape,
                                        customWidthDp = 0f,
                                        customHeightDp = 0f,
                                    ),
                                )
                            }
                        }
                    }
                }

                Text(text = "Icône", style = MaterialTheme.typography.labelLarge)
                FloatingIcon.entries.chunked(5).forEach { rowIcons ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowIcons.forEach { icon ->
                            ChoiceChip(icon.label, item.icon == icon, Modifier.weight(1f)) {
                                updateItem(item.copy(icon = icon))
                            }
                        }
                    }
                }

                ColorChoiceRow(
                    title = "Couleur",
                    selectedArgb = item.colorArgb,
                    defaultLabel = "Accent",
                    onSelect = { updateItem(item.copy(colorArgb = it)) },
                )

                SliderRow(
                    title = "Taille de base",
                    valueText = "${item.sizeDp.toInt()} dp",
                    value = item.sizeDp,
                    range = 36f..96f,
                    onValueChange = {
                        updateItem(
                            item.copy(sizeDp = it, customWidthDp = 0f, customHeightDp = 0f),
                        )
                    },
                )
                SliderRow(
                    title = "Largeur",
                    valueText = "${item.widthDp.toInt()} dp",
                    value = item.widthDp,
                    range = 28f..220f,
                    onValueChange = { updateItem(item.copy(customWidthDp = it)) },
                )
                SliderRow(
                    title = "Longueur (hauteur)",
                    valueText = "${item.heightDp.toInt()} dp",
                    value = item.heightDp,
                    range = 28f..220f,
                    onValueChange = { updateItem(item.copy(customHeightDp = it)) },
                )
                SliderRow(
                    title = "Opacité",
                    valueText = "${item.opacityPercent.toInt()} %",
                    value = item.opacityPercent,
                    range = 20f..100f,
                    onValueChange = { updateItem(item.copy(opacityPercent = it)) },
                )
                SliderRow(
                    title = "Position horizontale",
                    valueText = "${item.positionXPercent.toInt()} %",
                    value = item.positionXPercent,
                    range = 0f..100f,
                    onValueChange = { updateItem(item.copy(positionXPercent = it)) },
                )
                SliderRow(
                    title = "Position verticale",
                    valueText = "${item.positionYPercent.toInt()} %",
                    value = item.positionYPercent,
                    range = 0f..100f,
                    onValueChange = { updateItem(item.copy(positionYPercent = it)) },
                )
                SwitchRow(
                    title = "Déplaçable au doigt",
                    subtitle = "Glisser déplace, tap sans déplacement déclenche",
                    checked = item.draggable,
                    onCheckedChange = { updateItem(item.copy(draggable = it)) },
                )

                Text(
                    text = "Masquage automatique",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    text = "Les deux effets peuvent être actifs en même temps.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SwitchRow(
                    title = "Rétractable au bord",
                    subtitle = "L'élément se replie à moitié hors de l'écran",
                    checked = item.autoHideEdge,
                    onCheckedChange = { updateItem(item.copy(autoHideEdge = it)) },
                )
                SwitchRow(
                    title = "Semi-transparent",
                    subtitle = "L'élément devient discret après le délai",
                    checked = item.autoHideFade,
                    onCheckedChange = { updateItem(item.copy(autoHideFade = it)) },
                )
                if (item.autoHideEdge || item.autoHideFade) {
                    SliderRow(
                        title = "Délai avant masquage",
                        valueText = "${item.autoHideDelaySec.toInt()} s",
                        value = item.autoHideDelaySec,
                        range = 1f..15f,
                        onValueChange = { updateItem(item.copy(autoHideDelaySec = it)) },
                    )
                }
                if (item.autoHideFade) {
                    SliderRow(
                        title = "Opacité une fois masqué",
                        valueText = "${item.autoHideOpacityPercent.toInt()} %",
                        value = item.autoHideOpacityPercent,
                        range = 5f..80f,
                        onValueChange = {
                            updateItem(item.copy(autoHideOpacityPercent = it))
                        },
                    )
                }
            }

            if (item.type == FloatingItemType.ARC ||
                item.type == FloatingItemType.DOCK
            ) {
                ArcDockScreen(
                    settings = ArcDockSettings(
                        arc = item.arc.copy(enabled = item.enabled),
                        dock = item.dock.copy(enabled = item.enabled),
                    ),
                    phase6 = phase6,
                    onSettingsChange = { updated ->
                        updateItem(
                            item.copy(
                                enabled = if (item.type == FloatingItemType.ARC) {
                                    updated.arc.enabled
                                } else {
                                    updated.dock.enabled
                                },
                                arc = updated.arc,
                                dock = updated.dock,
                            ),
                        )
                    },
                    cornerRadius = cornerRadius,
                    onBack = {},
                    embedded = true,
                    showArc = item.type == FloatingItemType.ARC,
                    showDock = item.type == FloatingItemType.DOCK,
                )
            }

            if (item.type == FloatingItemType.BUTTON ||
                item.type == FloatingItemType.BAR
            ) SettingsCard(cornerRadius) {
                Text(
                    text = "Actions et menu",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Teinte et coche : action déjà configurée · neutre : aucune.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ActionConfigButton(
                    label = "Tap",
                    choice = item.tap,
                    choiceLabel = choiceLabel(context, item.tap),
                ) { pickerTarget = ActionTarget.TAP }
                ActionConfigButton(
                    label = "Appui long",
                    choice = item.longPress,
                    choiceLabel = choiceLabel(context, item.longPress),
                ) { pickerTarget = ActionTarget.LONG_PRESS }
                ActionConfigButton(
                    label = "Glissement long (distance)",
                    choice = item.swipeLong,
                    choiceLabel = choiceLabel(context, item.swipeLong),
                ) { pickerTarget = ActionTarget.SWIPE_LONG }
                ActionConfigButton(
                    label = "Glissé long (temps)",
                    choice = item.swipeHold,
                    choiceLabel = choiceLabel(context, item.swipeHold),
                ) { pickerTarget = ActionTarget.SWIPE_HOLD }
                Text(
                    text = "Glissement rapide directionnel",
                    style = MaterialTheme.typography.labelLarge,
                )
                ActionConfigButton(
                    label = "Vers la gauche",
                    choice = item.swipeLeft,
                    choiceLabel = choiceLabel(context, item.swipeLeft),
                ) { pickerTarget = ActionTarget.SWIPE_LEFT }
                ActionConfigButton(
                    label = "Vers la droite",
                    choice = item.swipeRight,
                    choiceLabel = choiceLabel(context, item.swipeRight),
                ) { pickerTarget = ActionTarget.SWIPE_RIGHT }
                ActionConfigButton(
                    label = "Vers le haut",
                    choice = item.swipeUp,
                    choiceLabel = choiceLabel(context, item.swipeUp),
                ) { pickerTarget = ActionTarget.SWIPE_UP }
                ActionConfigButton(
                    label = "Vers le bas",
                    choice = item.swipeDown,
                    choiceLabel = choiceLabel(context, item.swipeDown),
                ) { pickerTarget = ActionTarget.SWIPE_DOWN }

                Text(text = "Menu", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "Déclencheur qui ouvre le menu :",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MenuTrigger.entries.chunked(2).forEach { rowTriggers ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTriggers.forEach { trigger ->
                            val directChoice = when (trigger) {
                                MenuTrigger.TAP -> item.tap
                                MenuTrigger.LONG_PRESS -> item.longPress
                                MenuTrigger.SWIPE_LONG -> item.swipeLong
                                MenuTrigger.SWIPE_HOLD -> item.swipeHold
                                MenuTrigger.SWIPE_LEFT -> item.swipeLeft
                                MenuTrigger.SWIPE_RIGHT -> item.swipeRight
                                MenuTrigger.SWIPE_UP -> item.swipeUp
                                MenuTrigger.SWIPE_DOWN -> item.swipeDown
                                MenuTrigger.NONE -> ActionChoice()
                            }
                            val menuConfigured = trigger != MenuTrigger.NONE &&
                                item.menuTrigger == trigger &&
                                item.menuActions.isNotEmpty()
                            ChoiceChip(
                                label = menuTriggerShortLabel(trigger),
                                selected = item.menuTrigger == trigger,
                                modifier = Modifier.weight(1f),
                                configured = menuConfigured ||
                                    directChoice.action != GestureAction.NONE,
                                configuredLabel = when {
                                    menuConfigured ->
                                        "Menu · ${item.menuActions.size} action(s)"
                                    directChoice.action != GestureAction.NONE ->
                                        choiceLabel(context, directChoice)
                                    else -> null
                                },
                            ) {
                                updateItem(item.copy(menuTrigger = trigger))
                            }
                        }
                        if (rowTriggers.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (item.menuTrigger != MenuTrigger.NONE) {
                    Text(
                        text = "Le menu remplace l'action directe de ce déclencheur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Disposition du menu :",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MenuLayout.entries.forEach { layout ->
                            ChoiceChip(
                                layout.label, item.menuLayout == layout, Modifier.weight(1f),
                            ) {
                                updateItem(item.copy(menuLayout = layout))
                            }
                        }
                    }
                    item.menuActions.forEachIndexed { index, choice ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (choice.action != GestureAction.NONE) {
                                        MaterialTheme.colorScheme.primary
                                            .copy(alpha = 0.20f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                            .copy(alpha = 0.65f)
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        pickerMenuIndex = index
                                        pickerTarget = ActionTarget.MENU
                                    }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                            ) {
                                Text(
                                    text = if (choice.action != GestureAction.NONE) {
                                        choiceLabel(context, choice)
                                    } else {
                                        choiceLabel(context, choice)
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Toucher pour changer",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MenuRowButton("up", enabled = index > 0) {
                                val actions = item.menuActions.toMutableList()
                                val moved = actions.removeAt(index)
                                actions.add(index - 1, moved)
                                updateItem(item.copy(menuActions = actions))
                            }
                            MenuRowButton(
                                "down",
                                enabled = index < item.menuActions.lastIndex,
                            ) {
                                val actions = item.menuActions.toMutableList()
                                val moved = actions.removeAt(index)
                                actions.add(index + 1, moved)
                                updateItem(item.copy(menuActions = actions))
                            }
                            MenuRowButton("close", enabled = true) {
                                updateItem(
                                    item.copy(
                                        menuActions = item.menuActions
                                            .filterIndexed { i, _ -> i != index },
                                    ),
                                )
                            }
                        }
                    }
                    if (item.menuActions.size > 1) {
                        Text(
                            text = "Utilisez les flèches pour réordonner les entrées du menu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.menuActions.size < FloatingItem.MAX_MENU_ACTIONS) {
                        Button(
                            onClick = {
                                pickerMenuIndex = item.menuActions.size
                                pickerTarget = ActionTarget.MENU
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Ajouter une entrée au menu") }
                    }
                }
                Text(
                    text = "Sous-menu (action « Sous-menu » du menu ou d'un déclencheur)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                item.submenuActions.forEachIndexed { index, choice ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    pickerMenuIndex = index
                                    pickerTarget = ActionTarget.SUBMENU
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = choiceLabel(context, choice),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Toucher pour changer",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        MenuRowButton("up", enabled = index > 0) {
                            val actions = item.submenuActions.toMutableList()
                            val moved = actions.removeAt(index)
                            actions.add(index - 1, moved)
                            updateItem(item.copy(submenuActions = actions))
                        }
                        MenuRowButton(
                            "down",
                            enabled = index < item.submenuActions.lastIndex,
                        ) {
                            val actions = item.submenuActions.toMutableList()
                            val moved = actions.removeAt(index)
                            actions.add(index + 1, moved)
                            updateItem(item.copy(submenuActions = actions))
                        }
                        MenuRowButton("close", enabled = true) {
                            updateItem(
                                item.copy(
                                    submenuActions = item.submenuActions
                                        .filterIndexed { i, _ -> i != index },
                                ),
                            )
                        }
                    }
                }
                if (item.submenuActions.size < FloatingItem.MAX_MENU_ACTIONS) {
                    OutlinedButton(
                        onClick = {
                            pickerMenuIndex = item.submenuActions.size
                            pickerTarget = ActionTarget.SUBMENU
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Ajouter une entrée au sous-menu") }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    val target = pickerTarget
    if (target != null && item != null) {
        val current = target.trigger?.let { item.choiceFor(it).action }
            ?: if (target == ActionTarget.SUBMENU) {
                item.submenuActions.getOrNull(pickerMenuIndex)?.action
            } else {
                item.menuActions.getOrNull(pickerMenuIndex)?.action
            } ?: GestureAction.NONE
        ActionPickerDialog(
            current = current,
            onDismiss = { pickerTarget = null },
            onSelect = { action ->
                if (action == GestureAction.OPEN_FILE) {
                    filePicker.launch(arrayOf("*/*"))
                } else {
                    pendingAction = action
                }
            },
        )
    }

    pendingAction?.let { action ->
        ActionTargetDialog(
            action = action,
            phase6 = phase6,
            onDismiss = {
                pendingAction = null
                pickerTarget = null
            },
            onSelect = { choice ->
                pendingAction = null
                applyChoice(choice)
                pickerTarget = null
            },
        )
    }
}

@Composable
private fun ActionConfigButton(
    label: String,
    choice: ActionChoice,
    choiceLabel: String,
    onClick: () -> Unit,
) {
    val configured = choice.action != GestureAction.NONE
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (configured) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
    ) {
        Text(
            text = if (configured) {
                "$label : $choiceLabel"
            } else {
                "$label : $choiceLabel"
            },
            color = if (configured) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (configured) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun menuTriggerShortLabel(trigger: MenuTrigger): String = when (trigger) {
    MenuTrigger.NONE -> "Aucun menu"
    MenuTrigger.TAP -> "Au tap"
    MenuTrigger.LONG_PRESS -> "Appui long"
    MenuTrigger.SWIPE_LONG -> "Glissement long (distance)"
    MenuTrigger.SWIPE_HOLD -> "Glissé long (temps)"
    MenuTrigger.SWIPE_LEFT -> "Gauche"
    MenuTrigger.SWIPE_RIGHT -> "Droite"
    MenuTrigger.SWIPE_UP -> "Haut"
    MenuTrigger.SWIPE_DOWN -> "Bas"
}

@Composable
private fun MenuRowButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.primary.copy(
                    alpha = if (enabled) 0.16f else 0.05f,
                ),
            )
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        OrbitIcon(
            label,
            MaterialTheme.colorScheme.primary.copy(
                alpha = if (enabled) 1f else 0.35f,
            ),
            size = 20.dp,
        )
    }
}

@Composable
private fun FloatingPreview(
    settings: FloatingSettings,
    selectedId: String?,
    onSelect: (String) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(220.dp)
                .height(360.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    2.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    RoundedCornerShape(36.dp),
                ),
        ) {
            settings.items.forEach { entry ->
                val widthDp = (entry.widthDp * 0.55f).coerceAtLeast(18f)
                val heightDp = (entry.heightDp * 0.55f).coerceAtLeast(18f)
                val color = if (entry.colorArgb != 0L) {
                    Color(entry.colorArgb.toInt())
                } else {
                    MaterialTheme.colorScheme.primary
                }
                val radius = when (entry.shape) {
                    FloatingShape.ROUNDED_SQUARE -> 10.dp
                    else -> 50.dp
                }
                Box(
                    modifier = Modifier
                        .offset(
                            x = ((220f - widthDp) * entry.positionXPercent / 100f).dp,
                            y = ((360f - heightDp) * entry.positionYPercent / 100f).dp,
                        )
                        .size(width = widthDp.dp, height = heightDp.dp)
                        .alpha(if (entry.enabled) entry.opacityPercent / 100f else 0.25f)
                        .clip(RoundedCornerShape(radius))
                        .background(color)
                        .border(
                            width = if (entry.id == selectedId) 3.dp else 0.dp,
                            color = if (entry.id == selectedId) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                Color.Transparent
                            },
                            shape = RoundedCornerShape(radius),
                        )
                        .clickable { onSelect(entry.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    OrbitIcon(
                        when (entry.type) {
                            FloatingItemType.ARC -> "arc"
                            FloatingItemType.DOCK -> "menu"
                            else -> floatingIconName(entry.icon)
                        },
                        Color.White,
                    )
                }
            }
        }
    }
}
