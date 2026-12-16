// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.gestures.ActivationFeedback
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ActivationAnimation
import dev.miai.orbittouch.model.Edge
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.GestureSettings
import dev.miai.orbittouch.model.Trigger
import dev.miai.orbittouch.model.ZoneSettings
import dev.miai.orbittouch.service.OrbitAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class LaunchableApp(val label: String, val packageName: String)

@Composable
fun GesturesScreen(
    settings: GestureSettings,
    phase6: dev.miai.orbittouch.model.Phase6Settings,
    onSettingsChange: (GestureSettings) -> Unit,
    cornerRadius: Float,
    resumeTick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var selectedEdge by remember { mutableStateOf(Edge.LEFT) }
    var selectedSegment by remember { mutableStateOf(1) }
    var selectedTrigger by remember { mutableStateOf(Trigger.SWIPE) }
    var showActionPicker by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }

    // Sélecteur de fichiers système pour l'action « Raccourci vers un
    // fichier » : permission persistante demandée pour rouvrir le fichier
    // plus tard, sans aucun accès large au stockage.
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
            val updated = settings.zone(selectedEdge, selectedSegment).withChoice(
                selectedTrigger,
                ActionChoice(
                    GestureAction.OPEN_FILE,
                    uri.toString(),
                    documentDisplayName(context, uri),
                ),
            )
            onSettingsChange(settings.withZone(updated))
        }
    }

    val overlayGranted = remember(resumeTick) { Settings.canDrawOverlays(context) }
    val accessibilityGranted = remember(resumeTick) { isAccessibilityEnabled(context) }
    val selectedZone = settings.zone(selectedEdge, selectedSegment)
    val selectedChoice = selectedZone.choiceFor(selectedTrigger)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text(
            text = "Gestes",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Glissez depuis un bord (court, long ou dans une direction), " +
                "touchez ou maintenez une zone pour déclencher une action.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        PermissionCard(
            overlayGranted = overlayGranted,
            accessibilityGranted = accessibilityGranted,
            serviceRunning = remember(resumeTick) {
                OrbitAccessibilityService.isRunning
            },
            activeZoneCount = remember(resumeTick) {
                OrbitAccessibilityService.activeZoneCount
            },
            cornerRadius = cornerRadius,
        )

        SettingsCard(cornerRadius) {
            SwitchRow(
                title = "Activer les gestes",
                subtitle = if (overlayGranted && accessibilityGranted) {
                    "Les zones sont actives hors d'Orbit Touch"
                } else {
                    "Autorisations ci-dessus requises"
                },
                checked = settings.enabled,
                onCheckedChange = { onSettingsChange(settings.copy(enabled = it)) },
            )
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Zones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Touchez une zone de l'aperçu pour la régler.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ZonePreview(
                settings = settings,
                selectedEdge = selectedEdge,
                selectedSegment = selectedSegment,
                onSelect = { edge, segment ->
                    selectedEdge = edge
                    selectedSegment = segment
                },
            )
            Text(
                text = zoneTitle(selectedZone),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            SwitchRow(
                title = "Zone activée",
                subtitle = null,
                checked = selectedZone.enabled,
                onCheckedChange = {
                    onSettingsChange(settings.withZone(selectedZone.copy(enabled = it)))
                },
            )
            Text(
                text = "Surbrillance forte : en cours d'édition · teinte et coche : " +
                    "déjà configuré · neutre : aucune action.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(
                Trigger.SWIPE to "Glisser",
                Trigger.SWIPE_LONG to "Glissement long (distance)",
                Trigger.SWIPE_HOLD to "Glissé long (temps)",
                Trigger.TAP to "Tap",
                Trigger.LONG_PRESS to "Appui long",
            ).chunked(2).forEach { rowTriggers ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowTriggers.forEach { (trigger, label) ->
                        val choice = selectedZone.choiceFor(trigger)
                        ChoiceChip(
                            label = label,
                            selected = selectedTrigger == trigger,
                            modifier = Modifier.weight(1f),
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
                    if (rowTriggers.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
            Text(
                text = "Glissement directionnel",
                style = MaterialTheme.typography.labelLarge,
            )
            listOf(
                Trigger.SWIPE_LEFT to "Gauche",
                Trigger.SWIPE_RIGHT to "Droite",
                Trigger.SWIPE_UP to "Haut",
                Trigger.SWIPE_DOWN to "Bas",
            ).chunked(2).forEach { rowTriggers ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowTriggers.forEach { (trigger, label) ->
                        val choice = selectedZone.choiceFor(trigger)
                        ChoiceChip(
                            label = label,
                            selected = selectedTrigger == trigger,
                            modifier = Modifier.weight(1f),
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
            Text(
                text = "Glissement long (distance) = distance longue. Glissé long (temps) = " +
                    "glisser puis maintenir le doigt pendant la durée réglée ; " +
                    "relâcher trop tôt annule et laisse l'action normale. " +
                    "Une direction précise remplace le glisser normal dans " +
                    "cette direction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = { showActionPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Action : ${choiceLabel(context, selectedChoice)}")
            }
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Réglages des zones",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SliderRow(
                title = "Épaisseur des zones",
                valueText = "${settings.thicknessDp.toInt()} dp",
                value = settings.thicknessDp,
                range = 8f..40f,
                onValueChange = { onSettingsChange(settings.copy(thicknessDp = it)) },
            )
            SliderRow(
                title = "Longueur des segments",
                valueText = "${settings.segmentLengthPercent.toInt()} %",
                value = settings.segmentLengthPercent,
                range = 30f..100f,
                onValueChange = {
                    onSettingsChange(settings.copy(segmentLengthPercent = it))
                },
            )
            SliderRow(
                title = "Distance de déclenchement",
                valueText = "${settings.thresholdDp.toInt()} dp",
                value = settings.thresholdDp,
                range = 24f..120f,
                onValueChange = { onSettingsChange(settings.copy(thresholdDp = it)) },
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
                title = "Durée de l'appui long",
                valueText = "${settings.longPressMs.toInt()} ms",
                value = settings.longPressMs,
                range = 250f..900f,
                onValueChange = { onSettingsChange(settings.copy(longPressMs = it)) },
            )
            SliderRow(
                title = "Durée du glissé long (temps)",
                valueText = "${settings.swipeHoldMs.toInt()} ms",
                value = settings.swipeHoldMs,
                range = 300f..2000f,
                onValueChange = { onSettingsChange(settings.copy(swipeHoldMs = it)) },
            )
            SwitchRow(
                title = "Vibration",
                subtitle = "Retour haptique au déclenchement",
                checked = settings.vibration,
                onCheckedChange = { onSettingsChange(settings.copy(vibration = it)) },
            )
            ResetSectionButton("Réinitialiser les curseurs des gestes") {
                val d = GestureSettings()
                onSettingsChange(
                    settings.copy(
                        thicknessDp = d.thicknessDp,
                        segmentLengthPercent = d.segmentLengthPercent,
                        thresholdDp = d.thresholdDp,
                        longSwipeThresholdDp = d.longSwipeThresholdDp,
                        longPressMs = d.longPressMs,
                        swipeHoldMs = d.swipeHoldMs,
                        edgeInsetDp = d.edgeInsetDp,
                        offsetXDp = d.offsetXDp,
                        offsetYDp = d.offsetYDp,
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
            SliderRow(
                title = "Distance au bord",
                valueText = "${settings.edgeInsetDp.toInt()} dp",
                value = settings.edgeInsetDp,
                range = -24f..48f,
                onValueChange = { onSettingsChange(settings.copy(edgeInsetDp = it)) },
            )
            SliderRow(
                title = "Décalage horizontal (X)",
                valueText = "${settings.offsetXDp.toInt()} dp",
                value = settings.offsetXDp,
                range = -60f..60f,
                onValueChange = { onSettingsChange(settings.copy(offsetXDp = it)) },
            )
            SliderRow(
                title = "Décalage vertical (Y)",
                valueText = "${settings.offsetYDp.toInt()} dp",
                value = settings.offsetYDp,
                range = -60f..60f,
                onValueChange = { onSettingsChange(settings.copy(offsetYDp = it)) },
            )
            SwitchRow(
                title = "Afficher les zones",
                subtitle = "Surbrillance pour les positionner",
                checked = settings.showZones,
                onCheckedChange = { onSettingsChange(settings.copy(showZones = it)) },
            )
            SwitchRow(
                title = "Activer aussi dans Orbit Touch",
                subtitle = "Pour tester et régler les zones sans sortir de l'app",
                checked = settings.activeInApp,
                onCheckedChange = { onSettingsChange(settings.copy(activeInApp = it)) },
            )
        }

        Text(
            text = "Sur MIUI (Redmi) : si les gestes s'arrêtent, autorisez aussi le " +
                "démarrage automatique d'Orbit Touch, mettez sa batterie en « Aucune " +
                "restriction » et autorisez les fenêtres contextuelles dans les " +
                "réglages de l'application.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showActionPicker) {
        ActionPickerDialog(
            current = selectedChoice.action,
            onDismiss = { showActionPicker = false },
            onSelect = { action ->
                showActionPicker = false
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
            onDismiss = { pendingAction = null },
            onSelect = { choice ->
                pendingAction = null
                val updated = selectedZone.withChoice(selectedTrigger, choice)
                onSettingsChange(settings.withZone(updated))
            },
        )
    }
}

@Composable
internal fun SettingsCard(cornerRadius: Float, content: @Composable () -> Unit) {
    Card(
        shape = RoundedCornerShape(cornerRadius.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

@Composable
private fun PermissionCard(
    overlayGranted: Boolean,
    accessibilityGranted: Boolean,
    serviceRunning: Boolean,
    activeZoneCount: Int,
    cornerRadius: Float,
) {
    val context = LocalContext.current
    SettingsCard(cornerRadius) {
        Text(
            text = "Autorisations",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Orbit Touch a besoin de deux autorisations : afficher les zones " +
                "par-dessus les applications, et l'accessibilité pour exécuter les " +
                "actions (retour, accueil…). Le service ne lit jamais le contenu " +
                "de l'écran.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PermissionRow(
            title = "Affichage par-dessus les apps",
            granted = overlayGranted,
            buttonText = "Autoriser",
            onClick = {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                )
                runCatching { context.startActivity(intent) }
            },
        )
        PermissionRow(
            title = "Service d'accessibilité Orbit Touch",
            granted = accessibilityGranted,
            buttonText = "Activer",
            onClick = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            },
        )
        Text(
            text = when {
                !accessibilityGranted -> "Service : en attente d'activation"
                serviceRunning ->
                    "Service : actif · $activeZoneCount zone(s) affichée(s) hors de l'app"
                else -> "Service : autorisé mais pas démarré (essayez de le " +
                    "désactiver puis réactiver dans les réglages d'accessibilité)"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!accessibilityGranted) {
            Text(
                text = "Android 13 peut bloquer l'accessibilité des apps installées " +
                    "hors Play Store : dans Infos de l'application, menu ⋮, choisissez " +
                    "« Autoriser les paramètres restreints », puis revenez activer le service.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    buttonText: String,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = if (granted) "OK" else "•",
            color = if (granted) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
        )
        Text(text = title, modifier = Modifier.weight(1f))
        if (!granted) {
            OutlinedButton(onClick = onClick) { Text(buttonText) }
        }
    }
}

@Composable
private fun ZonePreview(
    settings: GestureSettings,
    selectedEdge: Edge,
    selectedSegment: Int,
    onSelect: (Edge, Int) -> Unit,
) {
    val previewThickness = settings.thicknessDp.coerceIn(10f, 28f).dp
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
            settings.zones.forEach { zone ->
                val selected = zone.edge == selectedEdge && zone.segment == selectedSegment
                val color = when {
                    !zone.enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f)
                    selected -> MaterialTheme.colorScheme.primary
                    zone.hasAnyAction() ->
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                }
                val segmentOffset = (zone.segment - 1) * 112
                val modifier = when (zone.edge) {
                    Edge.LEFT -> Modifier
                        .align(Alignment.CenterStart)
                        .offset(y = segmentOffset.dp)
                        .size(width = previewThickness, height = 104.dp)
                    Edge.RIGHT -> Modifier
                        .align(Alignment.CenterEnd)
                        .offset(y = segmentOffset.dp)
                        .size(width = previewThickness, height = 104.dp)
                    Edge.BOTTOM -> Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = ((zone.segment - 1) * 68).dp)
                        .size(width = 62.dp, height = previewThickness)
                    Edge.TOP -> Modifier
                        .align(Alignment.TopCenter)
                        .offset(x = ((zone.segment - 1) * 68).dp)
                        .size(width = 62.dp, height = previewThickness)
                }
                Box(
                    modifier = modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(color)
                        .clickable { onSelect(zone.edge, zone.segment) },
                )
            }
        }
    }
}

/**
 * Pastille de choix. [selected] = en cours de configuration (surbrillance
 * forte) ; [configured] = déjà configuré (teinte d'accent, coche et nom
 * de l'action) ; sinon neutre.
 */
@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    configured: Boolean = false,
    configuredLabel: String? = null,
    onClick: () -> Unit,
) {
    val background = when {
        selected -> MaterialTheme.colorScheme.primary
        configured -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val foreground = when {
        selected -> MaterialTheme.colorScheme.onPrimary
        configured -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .border(
                width = if (selected || configured) 2.dp else 0.dp,
                color = if (selected || configured) {
                    MaterialTheme.colorScheme.primary
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                },
                shape = RoundedCornerShape(24.dp),
            )
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                color = foreground,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || configured) {
                    FontWeight.Bold
                } else {
                    FontWeight.Normal
                },
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (configured && !configuredLabel.isNullOrBlank()) {
                Text(
                    text = configuredLabel,
                    color = foreground.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Choix de l'animation d'activation, avec aperçu immédiat. */
@Composable
internal fun ActivationAnimationRow(
    selected: ActivationAnimation,
    onSelect: (ActivationAnimation) -> Unit,
) {
    val context = LocalContext.current
    val accent = MaterialTheme.colorScheme.primary.toArgb()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Animation d'activation",
            style = MaterialTheme.typography.labelLarge,
        )
        Text(
            text = "Affichée uniquement au moment du déclenchement. " +
                "« Classique » est l'ancienne pilule des glissements.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ActivationAnimation.entries.chunked(2).forEach { rowAnimations ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowAnimations.forEach { animation ->
                    ChoiceChip(
                        animation.label,
                        selected == animation,
                        Modifier.weight(1f),
                    ) {
                        onSelect(animation)
                        ActivationFeedback.showPreview(context, animation, accent)
                    }
                }
            }
        }
        OutlinedButton(
            onClick = { ActivationFeedback.showPreview(context, selected, accent) },
            enabled = selected != ActivationAnimation.NONE,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Aperçu de l'animation") }
    }
}

@Composable
internal fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Curseur avec reset et annulation (0.8.0, demande de Miai) : bouton
 * reset (icône) actif quand la valeur diffère de [defaultValue] — ou,
 * à défaut, de la valeur à l'ouverture de l'écran — et bandeau
 * « Annuler » quelques secondes après un changement, restaurant la
 * valeur précédente.
 */
@Composable
internal fun SliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    defaultValue: Float? = null,
    onValueChange: (Float) -> Unit,
) {
    val entryValue = remember(title) { value }
    val resetTarget = defaultValue ?: entryValue
    var beforeChange by remember(title) { mutableStateOf<Float?>(null) }
    var undoValue by remember(title) { mutableStateOf<Float?>(null) }
    LaunchedEffect(undoValue) {
        if (undoValue != null) {
            delay(6000)
            undoValue = null
        }
    }
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = title, modifier = Modifier.weight(1f))
            Text(
                text = valueText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        MaterialTheme.colorScheme.primary.copy(
                            alpha = if (value != resetTarget) 0.16f else 0.04f,
                        ),
                    )
                    .clickable(enabled = value != resetTarget) {
                        undoValue = value
                        onValueChange(resetTarget)
                    },
                contentAlignment = Alignment.Center,
            ) {
                OrbitIcon(
                    "reset",
                    MaterialTheme.colorScheme.primary.copy(
                        alpha = if (value != resetTarget) 1f else 0.3f,
                    ),
                    size = 18.dp,
                )
            }
        }
        Slider(
            value = value,
            onValueChange = { newValue ->
                if (beforeChange == null) beforeChange = value
                onValueChange(newValue)
            },
            onValueChangeFinished = {
                val previous = beforeChange
                beforeChange = null
                if (previous != null && previous != value) {
                    undoValue = previous
                }
            },
            valueRange = range,
        )
        if (undoValue != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Valeur modifiée",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    undoValue?.let { onValueChange(it) }
                    undoValue = null
                }) { Text("Annuler") }
            }
        }
    }
}

/** Réinitialisation d'une section, avec confirmation (0.8.0). */
@Composable
internal fun ResetSectionButton(label: String, onReset: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
        OrbitIcon("reset", MaterialTheme.colorScheme.primary, size = 18.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(label) },
            text = {
                Text(
                    "Les curseurs et options de cette section reviennent " +
                        "aux valeurs par défaut. Vos éléments, actions et " +
                        "applications configurés sont conservés.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    onReset()
                }) { Text("Réinitialiser") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text("Annuler") }
            },
        )
    }
}

@Composable
internal fun ActionPickerDialog(
    current: GestureAction,
    onDismiss: () -> Unit,
    onSelect: (GestureAction) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir une action") },
        text = {
            LazyColumn(modifier = Modifier.height(420.dp)) {
                items(GestureAction.entries) { action ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(action) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            text = if (action == current) "Choisi · " else "",
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(text = action.label)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}

@Composable
internal fun AppPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (LaunchableApp) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    // Chargement hors du fil principal, avec indicateur visible : sur un
    // téléphone chargé, l'énumération des apps peut prendre un moment.
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    val filtered = (apps ?: emptyList()).filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ouvrir quelle application ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Rechercher") },
                    singleLine = true,
                    enabled = apps != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (apps == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                            .padding(8.dp),
                    ) {
                        CircularProgressIndicator()
                        Text("Chargement des applications…")
                    }
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Aucune application trouvée")
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(
                        if (apps == null || filtered.isEmpty()) 0.dp else 360.dp,
                    ),
                ) {
                    items(filtered) { app ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(app) }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Text(text = app.label)
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}

internal fun loadLaunchableApps(context: Context): List<LaunchableApp> {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(intent, 0)
        .map { info ->
            LaunchableApp(
                label = info.loadLabel(context.packageManager).toString(),
                packageName = info.activityInfo.packageName,
            )
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase() }
}

private fun isAccessibilityEnabled(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    val component = ComponentName(context, OrbitAccessibilityService::class.java)
    return enabled.split(':').any { entry ->
        ComponentName.unflattenFromString(entry) == component
    }
}

private fun zoneTitle(zone: ZoneSettings): String {
    val edgeLabel = when (zone.edge) {
        Edge.LEFT -> "Bord gauche"
        Edge.RIGHT -> "Bord droit"
        Edge.BOTTOM -> "Bord bas"
        Edge.TOP -> "Bord haut"
    }
    val segmentLabel = when (zone.edge) {
        Edge.LEFT, Edge.RIGHT -> listOf("haut", "milieu", "bas")[zone.segment]
        Edge.BOTTOM, Edge.TOP -> listOf("gauche", "milieu", "droite")[zone.segment]
    }
    return "$edgeLabel · $segmentLabel"
}

/** Nom affichable d'un document choisi, pour les réglages. */
internal fun documentDisplayName(context: Context, uri: Uri): String {
    val fromProvider = runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    }.getOrNull()
    return fromProvider?.takeIf { it.isNotBlank() }
        ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        ?: "Fichier"
}

internal fun choiceLabel(context: Context, choice: ActionChoice): String {
    if (choice.action == GestureAction.OPEN_FILE) {
        return if (choice.label.isNotBlank()) {
            "Fichier : ${choice.label}"
        } else {
            "Raccourci vers un fichier"
        }
    }
    if (choice.action != GestureAction.OPEN_APP) {
        return if (choice.label.isNotBlank()) {
            "${choice.action.label} : ${choice.label}"
        } else {
            choice.action.label
        }
    }
    val appLabel = runCatching {
        val info = context.packageManager.getApplicationInfo(choice.packageName, 0)
        context.packageManager.getApplicationLabel(info).toString()
    }.getOrNull()
    return if (appLabel != null) "Ouvrir $appLabel" else "Ouvrir une application"
}

