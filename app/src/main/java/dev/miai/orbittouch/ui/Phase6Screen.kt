// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.FreeZone
import dev.miai.orbittouch.model.FreeZoneShape
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.Macro
import dev.miai.orbittouch.model.MacroStep
import dev.miai.orbittouch.model.OrbitProfile
import dev.miai.orbittouch.model.Phase6Settings
import dev.miai.orbittouch.model.ProfileCondition
import dev.miai.orbittouch.model.Trigger
import dev.miai.orbittouch.model.WidgetKind
import dev.miai.orbittouch.model.WidgetSize
import dev.miai.orbittouch.service.OrbitAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

private val freeZoneTriggers = listOf(
    Trigger.TAP, Trigger.DOUBLE_TAP, Trigger.LONG_PRESS, Trigger.SWIPE,
    Trigger.SWIPE_LONG, Trigger.SWIPE_LONG_TIME, Trigger.SWIPE_UP,
    Trigger.SWIPE_DOWN, Trigger.SWIPE_LEFT, Trigger.SWIPE_RIGHT,
)

@Composable
fun Phase6Screen(
    settings: Phase6Settings,
    onSettingsChange: (Phase6Settings) -> Unit,
    cornerRadius: Float,
    resumeTick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var selectedZoneId by remember {
        mutableStateOf(settings.freeZones.firstOrNull()?.id)
    }
    var selectedTrigger by remember { mutableStateOf(Trigger.TAP) }
    var showActionPicker by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }
    var showExcludedApps by remember { mutableStateOf(false) }
    var showPinnedApps by remember { mutableStateOf(false) }
    var newTask by remember { mutableStateOf("") }
    var newText by remember { mutableStateOf("") }
    var selectedMacroId by remember { mutableStateOf(settings.macros.firstOrNull()?.id) }
    var showMacroActionPicker by remember { mutableStateOf(false) }
    var pendingMacroAction by remember { mutableStateOf<GestureAction?>(null) }
    var selectedProfileId by remember {
        mutableStateOf(settings.profiles.firstOrNull()?.id)
    }
    var showProfileAppPicker by remember { mutableStateOf(false) }
    var calendarGranted by remember(resumeTick) {
        mutableStateOf(
            context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> calendarGranted = granted }
    val zone = settings.freeZones.firstOrNull { it.id == selectedZoneId }
        ?: settings.freeZones.firstOrNull()
    val macro = settings.macros.firstOrNull { it.id == selectedMacroId }
        ?: settings.macros.firstOrNull()
    val profile = settings.profiles.firstOrNull { it.id == selectedProfileId }
        ?: settings.profiles.firstOrNull()

    fun updateZone(updated: FreeZone) {
        onSettingsChange(settings.copy(
            freeZones = settings.freeZones.map {
                if (it.id == updated.id) updated else it
            },
        ))
    }

    var fileForMacro by remember { mutableStateOf(false) }
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val choice = ActionChoice(
                GestureAction.OPEN_FILE, uri.toString(),
                documentDisplayName(context, uri),
            )
            if (fileForMacro) {
                macro?.let { current ->
                    onSettingsChange(settings.copy(
                        macros = settings.macros.map {
                            if (it.id == current.id) {
                                it.copy(steps = it.steps + MacroStep(choice))
                            } else {
                                it
                            }
                        },
                    ))
                }
            } else {
                zone?.let { updateZone(it.withChoice(selectedTrigger, choice)) }
            }
        }
    }


    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Zones libres et widgets",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Gestes hors bords, panneaux flottants, macros et profils",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onBack) { Text("Retour") }
        }

        SettingsCard(cornerRadius) {
            Text("Zones libres", style = MaterialTheme.typography.titleLarge)
            Text(
                "Zones de gestes dans l'écran : coins intérieurs, bandes ou " +
                    "formes simples. Android capte les touches qui commencent " +
                    "dans la zone : gardez-la petite ou peu opaque, et excluez " +
                    "les applications où elle gênerait.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                "Activer les zones libres", null, settings.freeZonesEnabled,
            ) { onSettingsChange(settings.copy(freeZonesEnabled = it)) }
            SwitchRow(
                "Afficher les zones", "Aperçu translucide sur l'écran",
                settings.freeZonesShow,
            ) { onSettingsChange(settings.copy(freeZonesShow = it)) }
            SwitchRow(
                "Activer aussi dans Orbit Touch", null,
                settings.freeZonesActiveInApp,
            ) { onSettingsChange(settings.copy(freeZonesActiveInApp = it)) }
            SliderRow(
                "Sensibilité du glisser", "${settings.freeZoneThresholdDp.toInt()} dp",
                settings.freeZoneThresholdDp, 24f..96f,
            ) { onSettingsChange(settings.copy(freeZoneThresholdDp = it)) }
            SliderRow(
                "Durée d'appui long", "${settings.freeZoneLongPressMs.toInt()} ms",
                settings.freeZoneLongPressMs, 250f..900f,
            ) { onSettingsChange(settings.copy(freeZoneLongPressMs = it)) }
            SliderRow(
                "Glissé long en temps", "${settings.freeZoneSwipeHoldMs.toInt()} ms",
                settings.freeZoneSwipeHoldMs, 350f..1500f,
            ) { onSettingsChange(settings.copy(freeZoneSwipeHoldMs = it)) }
            OutlinedButton(
                onClick = { showExcludedApps = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Applications exclues (${settings.excludedPackages.size})",
                    maxLines = 1, softWrap = false,
                )
            }
            // Aperçu visuel : miniature de l'écran avec les zones.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.55f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .border(
                        1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        RoundedCornerShape(24.dp),
                    ),
            ) {
                settings.freeZones.forEach { item ->
                    val selected = item.id == zone?.id
                    Box(
                        modifier = Modifier
                            .offset(
                                x = maxWidth * (item.xPercent / 100f),
                                y = maxHeight * (item.yPercent / 100f),
                            )
                            .size(
                                width = maxWidth * (item.widthPercent / 100f),
                                height = maxHeight * (item.heightPercent / 100f),
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = if (selected) 0.55f else 0.28f,
                                ),
                            )
                            .border(
                                if (selected) 2.dp else 1.dp,
                                MaterialTheme.colorScheme.primary,
                                RoundedCornerShape(14.dp),
                            )
                            .clickable { selectedZoneId = item.id },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "◎", color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            settings.freeZones.chunked(2).forEach { rowZones ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowZones.forEach { item ->
                        ChoiceChip(
                            item.name, item.id == zone?.id, Modifier.weight(1f),
                            configured = item.enabled,
                        ) { selectedZoneId = item.id }
                    }
                    if (rowZones.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val created = FreeZone(
                            id = UUID.randomUUID().toString(),
                            name = "Zone ${settings.freeZones.size + 1}",
                        )
                        selectedZoneId = created.id
                        onSettingsChange(
                            settings.copy(freeZones = settings.freeZones + created),
                        )
                    },
                    enabled = settings.freeZones.size < 24,
                    modifier = Modifier.weight(1f),
                ) { Text("Ajouter", maxLines = 1, softWrap = false) }
                OutlinedButton(
                    onClick = {
                        zone?.let { current ->
                            val remaining = settings.freeZones.filter {
                                it.id != current.id
                            }
                            selectedZoneId = remaining.firstOrNull()?.id
                            onSettingsChange(settings.copy(freeZones = remaining))
                        }
                    },
                    enabled = zone != null,
                    modifier = Modifier.weight(1f),
                ) { Text("Supprimer", maxLines = 1, softWrap = false) }
            }
            if (zone != null) {
                OutlinedTextField(
                    value = zone.name,
                    onValueChange = { updateZone(zone.copy(name = it.take(40))) },
                    label = { Text("Nom de la zone") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                SwitchRow("Zone activée", null, zone.enabled) {
                    updateZone(zone.copy(enabled = it))
                }
                FreeZoneShape.entries.chunked(2).forEach { rowShapes ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowShapes.forEach { shape ->
                            ChoiceChip(
                                shape.label, zone.shape == shape,
                                Modifier.weight(1f),
                            ) { updateZone(zone.copy(shape = shape)) }
                        }
                    }
                }
                SliderRow(
                    "Position horizontale", "${zone.xPercent.toInt()} %",
                    zone.xPercent, 0f..92f,
                ) { updateZone(zone.copy(xPercent = it)) }
                SliderRow(
                    "Position verticale", "${zone.yPercent.toInt()} %",
                    zone.yPercent, 0f..92f,
                ) { updateZone(zone.copy(yPercent = it)) }
                SliderRow(
                    "Largeur", "${zone.widthPercent.toInt()} %",
                    zone.widthPercent, 6f..60f,
                ) { updateZone(zone.copy(widthPercent = it)) }
                SliderRow(
                    "Hauteur", "${zone.heightPercent.toInt()} %",
                    zone.heightPercent, 4f..60f,
                ) { updateZone(zone.copy(heightPercent = it)) }
                SliderRow(
                    "Opacité de l'aperçu", "${zone.opacityPercent.toInt()} %",
                    zone.opacityPercent, 0f..80f,
                ) { updateZone(zone.copy(opacityPercent = it)) }
                Text("Déclencheurs", style = MaterialTheme.typography.titleMedium)
                freeZoneTriggers.chunked(2).forEach { rowTriggers ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowTriggers.forEach { trigger ->
                            val choice = zone.choiceFor(trigger)
                            ChoiceChip(
                                trigger.label, selectedTrigger == trigger,
                                Modifier.weight(1f),
                                configured = choice.action != GestureAction.NONE,
                                configuredLabel = if (
                                    choice.action != GestureAction.NONE
                                ) {
                                    choiceLabel(context, choice)
                                } else {
                                    null
                                },
                            ) { selectedTrigger = trigger }
                        }
                    }
                }
                Button(
                    onClick = { showActionPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Action : ${choiceLabel(context, zone.choiceFor(selectedTrigger))}",
                        maxLines = 1, softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        SettingsCard(cornerRadius) {
            Text("Widgets en superposition", style = MaterialTheme.typography.titleLarge)
            Text(
                "Panneaux flottants déplaçables par leur en-tête. " +
                    "Assignables comme action aux gestes, boutons, zones et île. " +
                    "Données locales uniquement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow("Activer les widgets", null, settings.widgetsEnabled) {
                onSettingsChange(settings.copy(widgetsEnabled = it))
            }
            SliderRow(
                "Masquage automatique",
                if (settings.widgetAutoHideSec <= 0f) {
                    "Jamais"
                } else {
                    "${settings.widgetAutoHideSec.toInt()} s"
                },
                settings.widgetAutoHideSec, 0f..60f,
            ) { onSettingsChange(settings.copy(widgetAutoHideSec = it)) }
            SwitchRow(
                "Masquer au changement d'application", null,
                settings.widgetHideOnAppChange,
            ) { onSettingsChange(settings.copy(widgetHideOnAppChange = it)) }
            WidgetKind.entries.forEach { kind ->
                val panel = settings.widget(kind)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwitchRow(
                        "${kind.glyph}  ${kind.label}", null, panel.enabled,
                    ) {
                        onSettingsChange(
                            settings.withWidget(panel.copy(enabled = it)),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WidgetSize.entries.forEach { size ->
                            ChoiceChip(
                                size.label, panel.size == size,
                                Modifier.weight(1f),
                            ) {
                                onSettingsChange(
                                    settings.withWidget(panel.copy(size = size)),
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                OrbitAccessibilityService.showWidget(kind)
                            },
                            enabled = settings.widgetsEnabled && panel.enabled &&
                                OrbitAccessibilityService.isRunning,
                            modifier = Modifier.weight(1.2f),
                        ) { Text("Afficher", maxLines = 1, softWrap = false) }
                    }
                }
            }
            if (!OrbitAccessibilityService.isRunning) {
                Text(
                    "Le service d'accessibilité doit être actif pour afficher " +
                        "les widgets.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            OutlinedButton(
                onClick = {
                    if (!calendarGranted) {
                        calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                    }
                },
                enabled = !calendarGranted,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (calendarGranted) {
                        "Agenda : permission accordée"
                    } else {
                        "Agenda : autoriser la lecture du calendrier (opt-in)"
                    },
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "L'agenda n'est lu qu'à l'ouverture du panneau, jamais stocké " +
                    "ni envoyé.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = { showPinnedApps = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Applications épinglées du lanceur (${settings.pinnedPackages.size})",
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                )
            }
        }

        SettingsCard(cornerRadius) {
            Text("Tâches et notes", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newTask,
                    onValueChange = { newTask = it.take(120) },
                    label = { Text("Nouvelle tâche") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (newTask.isNotBlank()) {
                            onSettingsChange(settings.copy(
                                tasks = (settings.tasks + newTask.trim()).take(60),
                            ))
                            newTask = ""
                        }
                    },
                ) { Text("Ajouter", maxLines = 1, softWrap = false) }
            }
            settings.tasks.forEach { task ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = task in settings.doneTasks,
                        onCheckedChange = { checked ->
                            onSettingsChange(settings.copy(
                                doneTasks = if (checked) {
                                    settings.doneTasks + task
                                } else {
                                    settings.doneTasks - task
                                },
                            ))
                        },
                    )
                    Text(
                        task, modifier = Modifier.weight(1f),
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = {
                        onSettingsChange(settings.copy(
                            tasks = settings.tasks - task,
                            doneTasks = settings.doneTasks - task,
                        ))
                    }) { Text("Retirer") }
                }
            }
            OutlinedTextField(
                value = settings.notes,
                onValueChange = {
                    onSettingsChange(settings.copy(notes = it.take(4000)))
                },
                label = { Text("Notes rapides") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SettingsCard(cornerRadius) {
            Text("Macros", style = MaterialTheme.typography.titleLarge)
            Text(
                "Séquence d'actions avec délais, assignable comme action.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            settings.macros.chunked(2).forEach { rowMacros ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowMacros.forEach { item ->
                        ChoiceChip(
                            item.name, item.id == macro?.id, Modifier.weight(1f),
                            configured = item.steps.isNotEmpty(),
                            configuredLabel = "${item.steps.size} étape(s)",
                        ) { selectedMacroId = item.id }
                    }
                    if (rowMacros.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val created = Macro(
                            id = UUID.randomUUID().toString(),
                            name = "Macro ${settings.macros.size + 1}",
                        )
                        selectedMacroId = created.id
                        onSettingsChange(
                            settings.copy(macros = settings.macros + created),
                        )
                    },
                    enabled = settings.macros.size < 30,
                    modifier = Modifier.weight(1f),
                ) { Text("Nouvelle", maxLines = 1, softWrap = false) }
                OutlinedButton(
                    onClick = {
                        macro?.let { current ->
                            val remaining = settings.macros.filter {
                                it.id != current.id
                            }
                            selectedMacroId = remaining.firstOrNull()?.id
                            onSettingsChange(settings.copy(macros = remaining))
                        }
                    },
                    enabled = macro != null,
                    modifier = Modifier.weight(1f),
                ) { Text("Supprimer", maxLines = 1, softWrap = false) }
            }
            if (macro != null) {
                fun updateMacro(updated: Macro) {
                    onSettingsChange(settings.copy(
                        macros = settings.macros.map {
                            if (it.id == updated.id) updated else it
                        },
                    ))
                }
                OutlinedTextField(
                    value = macro.name,
                    onValueChange = { updateMacro(macro.copy(name = it.take(40))) },
                    label = { Text("Nom de la macro") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                macro.steps.forEachIndexed { index, step ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${index + 1}. ${choiceLabel(context, step.choice)}",
                                modifier = Modifier.weight(1f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(
                                onClick = {
                                    if (index > 0) {
                                        val steps = macro.steps.toMutableList()
                                        val moved = steps.removeAt(index)
                                        steps.add(index - 1, moved)
                                        updateMacro(macro.copy(steps = steps))
                                    }
                                },
                                enabled = index > 0,
                            ) { Text("↑") }
                            TextButton(
                                onClick = {
                                    if (index < macro.steps.lastIndex) {
                                        val steps = macro.steps.toMutableList()
                                        val moved = steps.removeAt(index)
                                        steps.add(index + 1, moved)
                                        updateMacro(macro.copy(steps = steps))
                                    }
                                },
                                enabled = index < macro.steps.lastIndex,
                            ) { Text("↓") }
                            TextButton(onClick = {
                                updateMacro(macro.copy(
                                    steps = macro.steps.filterIndexed { i, _ ->
                                        i != index
                                    },
                                ))
                            }) { Text("Retirer") }
                        }
                        SliderRow(
                            "Délai avant l'étape suivante",
                            "${step.delayMs} ms",
                            step.delayMs.toFloat(), 0f..5000f,
                        ) { delay ->
                            updateMacro(macro.copy(
                                steps = macro.steps.mapIndexed { i, current ->
                                    if (i == index) {
                                        current.copy(delayMs = delay.toLong())
                                    } else {
                                        current
                                    }
                                },
                            ))
                        }
                    }
                }
                Button(
                    onClick = { showMacroActionPicker = true },
                    enabled = macro.steps.size < 20,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Ajouter une étape", maxLines = 1, softWrap = false) }
            }
        }

        SettingsCard(cornerRadius) {
            Text("Presse-papiers", style = MaterialTheme.typography.titleLarge)
            Text(
                "Textes enregistrés collables par action. L'historique est " +
                    "opt-in, local et effaçable ; Android limite la lecture " +
                    "du presse-papiers en arrière-plan, elle se fait donc à " +
                    "l'ouverture du panneau.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newText,
                    onValueChange = { newText = it.take(2000) },
                    label = { Text("Texte à enregistrer") },
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (newText.isNotBlank()) {
                            onSettingsChange(settings.copy(
                                savedTexts = (settings.savedTexts + newText.trim())
                                    .distinct().take(40),
                            ))
                            newText = ""
                        }
                    },
                ) { Text("Ajouter", maxLines = 1, softWrap = false) }
            }
            settings.savedTexts.forEach { text ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text.replace('\n', ' '), modifier = Modifier.weight(1f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    TextButton(onClick = {
                        onSettingsChange(settings.copy(
                            savedTexts = settings.savedTexts - text,
                        ))
                    }) { Text("Retirer") }
                }
            }
            SwitchRow(
                "Historique local du presse-papiers",
                "Opt-in, 30 textes maximum, jamais envoyé",
                settings.clipboardHistoryEnabled,
            ) { onSettingsChange(settings.copy(clipboardHistoryEnabled = it)) }
            OutlinedButton(
                onClick = {
                    onSettingsChange(settings.copy(clipboardHistory = emptyList()))
                },
                enabled = settings.clipboardHistory.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Effacer l'historique (${settings.clipboardHistory.size})",
                    maxLines = 1, softWrap = false,
                )
            }
        }

        SettingsCard(cornerRadius) {
            Text("Profils", style = MaterialTheme.typography.titleLarge)
            Text(
                "Activez ou coupez gestes, boutons, zones, île et widgets " +
                    "selon l'application, l'orientation, l'horaire ou manuellement.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            settings.profiles.chunked(2).forEach { rowProfiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowProfiles.forEach { item ->
                        ChoiceChip(
                            item.name, item.id == profile?.id, Modifier.weight(1f),
                            configured = item.id == settings.activeProfileId,
                            configuredLabel = if (
                                item.id == settings.activeProfileId
                            ) {
                                "Actif manuellement"
                            } else {
                                null
                            },
                        ) { selectedProfileId = item.id }
                    }
                    if (rowProfiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val created = OrbitProfile(
                            id = UUID.randomUUID().toString(),
                            name = "Profil ${settings.profiles.size + 1}",
                        )
                        selectedProfileId = created.id
                        onSettingsChange(
                            settings.copy(profiles = settings.profiles + created),
                        )
                    },
                    enabled = settings.profiles.size < 20,
                    modifier = Modifier.weight(1f),
                ) { Text("Nouveau", maxLines = 1, softWrap = false) }
                OutlinedButton(
                    onClick = {
                        profile?.let { current ->
                            val remaining = settings.profiles.filter {
                                it.id != current.id
                            }
                            selectedProfileId = remaining.firstOrNull()?.id
                            onSettingsChange(settings.copy(
                                profiles = remaining,
                                activeProfileId = if (
                                    settings.activeProfileId == current.id
                                ) {
                                    ""
                                } else {
                                    settings.activeProfileId
                                },
                            ))
                        }
                    },
                    enabled = profile != null,
                    modifier = Modifier.weight(1f),
                ) { Text("Supprimer", maxLines = 1, softWrap = false) }
            }
            if (profile != null) {
                fun updateProfile(updated: OrbitProfile) {
                    onSettingsChange(settings.copy(
                        profiles = settings.profiles.map {
                            if (it.id == updated.id) updated else it
                        },
                    ))
                }
                OutlinedTextField(
                    value = profile.name,
                    onValueChange = {
                        updateProfile(profile.copy(name = it.take(40)))
                    },
                    label = { Text("Nom du profil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ProfileCondition.entries.chunked(2).forEach { rowConditions ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowConditions.forEach { condition ->
                            ChoiceChip(
                                condition.label, profile.condition == condition,
                                Modifier.weight(1f),
                            ) { updateProfile(profile.copy(condition = condition)) }
                        }
                    }
                }
                when (profile.condition) {
                    ProfileCondition.MANUAL -> {
                        Button(
                            onClick = {
                                onSettingsChange(settings.copy(
                                    activeProfileId = if (
                                        settings.activeProfileId == profile.id
                                    ) {
                                        ""
                                    } else {
                                        profile.id
                                    },
                                ))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (settings.activeProfileId == profile.id) {
                                    "Désactiver ce profil"
                                } else {
                                    "Activer ce profil"
                                },
                                maxLines = 1, softWrap = false,
                            )
                        }
                    }
                    ProfileCondition.APP -> {
                        OutlinedButton(
                            onClick = { showProfileAppPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                if (profile.packageName.isBlank()) {
                                    "Choisir l'application"
                                } else {
                                    "Application : ${profile.packageName}"
                                },
                                maxLines = 1, softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    ProfileCondition.ORIENTATION -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChoiceChip(
                                "Portrait", !profile.landscape,
                                Modifier.weight(1f),
                            ) { updateProfile(profile.copy(landscape = false)) }
                            ChoiceChip(
                                "Paysage", profile.landscape,
                                Modifier.weight(1f),
                            ) { updateProfile(profile.copy(landscape = true)) }
                        }
                    }
                    ProfileCondition.TIME -> {
                        SliderRow(
                            "Heure de début", "${profile.startHour} h",
                            profile.startHour.toFloat(), 0f..23f,
                        ) { updateProfile(profile.copy(startHour = it.toInt())) }
                        SliderRow(
                            "Heure de fin", "${profile.endHour} h",
                            profile.endHour.toFloat(), 0f..23f,
                        ) { updateProfile(profile.copy(endHour = it.toInt())) }
                    }
                }
                SwitchRow("Gestes de bord", null, profile.gesturesEnabled) {
                    updateProfile(profile.copy(gesturesEnabled = it))
                }
                SwitchRow("Boutons flottants", null, profile.floatingEnabled) {
                    updateProfile(profile.copy(floatingEnabled = it))
                }
                SwitchRow("Zones libres", null, profile.freeZonesEnabled) {
                    updateProfile(profile.copy(freeZonesEnabled = it))
                }
                SwitchRow("Smart Island", null, profile.islandEnabled) {
                    updateProfile(profile.copy(islandEnabled = it))
                }
                SwitchRow("Widgets", null, profile.widgetsEnabled) {
                    updateProfile(profile.copy(widgetsEnabled = it))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showActionPicker && zone != null) {
        ActionPickerDialog(
            current = zone.choiceFor(selectedTrigger).action,
            onDismiss = { showActionPicker = false },
            onSelect = { action ->
                showActionPicker = false
                if (action == GestureAction.OPEN_FILE) {
                    fileForMacro = false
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
            phase6 = settings,
            onDismiss = { pendingAction = null },
            onSelect = { choice ->
                pendingAction = null
                zone?.let { updateZone(it.withChoice(selectedTrigger, choice)) }
            },
        )
    }
    if (showMacroActionPicker && macro != null) {
        ActionPickerDialog(
            current = GestureAction.NONE,
            onDismiss = { showMacroActionPicker = false },
            onSelect = { action ->
                showMacroActionPicker = false
                if (action == GestureAction.OPEN_FILE) {
                    fileForMacro = true
                    filePicker.launch(arrayOf("*/*"))
                } else {
                    pendingMacroAction = action
                }
            },
        )
    }
    pendingMacroAction?.let { action ->
        ActionTargetDialog(
            action = action,
            phase6 = settings,
            onDismiss = { pendingMacroAction = null },
            onSelect = { choice ->
                pendingMacroAction = null
                macro?.let { current ->
                    onSettingsChange(settings.copy(
                        macros = settings.macros.map {
                            if (it.id == current.id) {
                                it.copy(steps = it.steps + MacroStep(choice))
                            } else {
                                it
                            }
                        },
                    ))
                }
            },
        )
    }
    if (showExcludedApps) {
        MultiAppPickerDialog(
            title = "Applications exclues",
            selected = settings.excludedPackages.toSet(),
            onDismiss = { showExcludedApps = false },
            onConfirm = { packages ->
                showExcludedApps = false
                onSettingsChange(
                    settings.copy(excludedPackages = packages),
                )
            },
        )
    }
    if (showPinnedApps) {
        MultiAppPickerDialog(
            title = "Applications épinglées",
            selected = settings.pinnedPackages.toSet(),
            onDismiss = { showPinnedApps = false },
            onConfirm = { packages ->
                showPinnedApps = false
                onSettingsChange(
                    settings.copy(pinnedPackages = packages.toList().take(24)),
                )
            },
        )
    }
    if (showProfileAppPicker && profile != null) {
        AppPickerDialog(
            onDismiss = { showProfileAppPicker = false },
            onSelect = { app ->
                showProfileAppPicker = false
                onSettingsChange(settings.copy(
                    profiles = settings.profiles.map {
                        if (it.id == profile.id) {
                            it.copy(packageName = app.packageName)
                        } else {
                            it
                        }
                    },
                ))
            },
        )
    }
}

/**
 * Choix de la cible d'une action : application, widget, macro, profil,
 * texte, durée ou réglage. Les actions sans cible sont confirmées
 * immédiatement par l'appelant via [onSelect].
 */
@Composable
internal fun ActionTargetDialog(
    action: GestureAction,
    phase6: Phase6Settings,
    onDismiss: () -> Unit,
    onSelect: (ActionChoice) -> Unit,
) {
    when (action) {
        GestureAction.OPEN_APP -> {
            AppPickerDialog(
                onDismiss = onDismiss,
                onSelect = { app ->
                    onSelect(ActionChoice(action, app.packageName, app.label))
                },
            )
            return
        }
        GestureAction.TOGGLE_WIDGET -> {
            SimpleChoiceDialog(
                title = "Afficher / masquer quel widget ?",
                options = WidgetKind.entries.map {
                    "${it.glyph}  ${it.label}" to ActionChoice(
                        action, it.name, it.label,
                    )
                },
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        GestureAction.RUN_MACRO -> {
            SimpleChoiceDialog(
                title = "Quelle macro ?",
                options = phase6.macros.map {
                    it.name to ActionChoice(action, it.id, it.name)
                },
                emptyText = "Créez d'abord une macro dans Zones et widgets.",
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        GestureAction.SWITCH_PROFILE -> {
            SimpleChoiceDialog(
                title = "Quel profil ?",
                options = phase6.profiles.map {
                    it.name to ActionChoice(action, it.id, it.name)
                },
                emptyText = "Créez d'abord un profil dans Zones et widgets.",
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        GestureAction.PASTE_TEXT -> {
            SimpleChoiceDialog(
                title = "Quel texte coller ?",
                options = phase6.savedTexts.map {
                    it.replace('\n', ' ').take(60) to ActionChoice(
                        action, it, it.replace('\n', ' ').take(40),
                    )
                },
                emptyText = "Enregistrez d'abord un texte dans Zones et widgets.",
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        GestureAction.TIMER_EXPRESS -> {
            SimpleChoiceDialog(
                title = "Minuteur express",
                options = listOf(1, 3, 5, 10, 15, 30, 60).map { minutes ->
                    "$minutes min" to ActionChoice(
                        action, minutes.toString(), "$minutes min",
                    )
                },
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        GestureAction.OPEN_SETTING -> {
            SimpleChoiceDialog(
                title = "Quel réglage ouvrir ?",
                options = listOf(
                    "Wi-Fi" to "wifi",
                    "Bluetooth" to "bluetooth",
                    "Affichage" to "display",
                    "Son" to "sound",
                    "Batterie" to "battery",
                    "Applications" to "apps",
                    "Accessibilité" to "accessibility",
                    "Date et heure" to "date",
                    "Langue et saisie" to "input",
                    "Sécurité" to "security",
                ).map { (label, key) ->
                    label to ActionChoice(action, key, label)
                },
                onDismiss = onDismiss, onSelect = onSelect,
            )
            return
        }
        else -> {
            LaunchedEffect(action) { onSelect(ActionChoice(action)) }
        }
    }
}

@Composable
private fun SimpleChoiceDialog(
    title: String,
    options: List<Pair<String, ActionChoice>>,
    emptyText: String = "",
    onDismiss: () -> Unit,
    onSelect: (ActionChoice) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            if (options.isEmpty()) {
                Text(emptyText.ifBlank { "Aucun choix disponible." })
            } else {
                LazyColumn(modifier = Modifier.height(360.dp)) {
                    items(options) { (label, choice) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(choice) }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                label, maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        },
    )
}

@Composable
private fun MultiAppPickerDialog(
    title: String,
    selected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    var selection by remember(selected) { mutableStateOf(selected) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    val filtered = (apps ?: emptyList()).filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Rechercher") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${selection.size} sélectionnée(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            selection = selection + filtered.map { it.packageName }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Tout sélectionner", maxLines = 1, softWrap = false) }
                    OutlinedButton(
                        onClick = { selection = emptySet() },
                        modifier = Modifier.weight(1f),
                    ) { Text("Tout désélectionner", maxLines = 1, softWrap = false) }
                }
                if (apps == null) {
                    Text("Chargement des applications…")
                } else {
                    LazyColumn(modifier = Modifier.height(340.dp)) {
                        items(filtered) { app ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selection = if (
                                            app.packageName in selection
                                        ) {
                                            selection - app.packageName
                                        } else {
                                            selection + app.packageName
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                            ) {
                                Checkbox(
                                    checked = app.packageName in selection,
                                    onCheckedChange = { checked ->
                                        selection = if (checked) {
                                            selection + app.packageName
                                        } else {
                                            selection - app.packageName
                                        }
                                    },
                                )
                                Text(
                                    app.label, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selection) }) { Text("Valider") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
