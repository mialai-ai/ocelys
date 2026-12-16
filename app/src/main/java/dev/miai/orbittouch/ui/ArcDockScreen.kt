// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.content.Intent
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.model.ActionChoice
import dev.miai.orbittouch.model.ArcDockSettings
import dev.miai.orbittouch.model.ArcMenuSettings
import dev.miai.orbittouch.model.DockSettings
import dev.miai.orbittouch.model.EdgeSide
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.Phase6Settings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Réglages du menu en arc et du dock escamotable (0.7.0).
 * Deux interrupteurs séparés, désactivés par défaut : rien n'est imposé.
 */
@Composable
fun ArcDockScreen(
    settings: ArcDockSettings,
    phase6: Phase6Settings,
    onSettingsChange: (ArcDockSettings) -> Unit,
    cornerRadius: Float,
    onBack: () -> Unit,
    embedded: Boolean = false,
    showArc: Boolean = true,
    showDock: Boolean = true,
) {
    val context = LocalContext.current
    // Cible du sélecteur d'action : ("arc"|"dock", index ou -1 = ajout).
    var pickerTarget by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var pendingAction by remember { mutableStateOf<GestureAction?>(null) }

    fun applyChoice(choice: ActionChoice) {
        val (kind, index) = pickerTarget ?: return
        if (kind == "arc") {
            val actions = settings.arc.actions.toMutableList()
            if (index in actions.indices) actions[index] = choice else actions.add(choice)
            onSettingsChange(
                settings.copy(
                    arc = settings.arc.copy(
                        actions = actions.take(ArcMenuSettings.MAX_ACTIONS),
                    ),
                ),
            )
        } else {
            val actions = settings.dock.actions.toMutableList()
            if (index in actions.indices) actions[index] = choice else actions.add(choice)
            onSettingsChange(
                settings.copy(
                    dock = settings.dock.copy(
                        actions = actions.take(DockSettings.MAX_ACTIONS),
                    ),
                ),
            )
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            applyChoice(
                ActionChoice(
                    GestureAction.OPEN_FILE, uri.toString(),
                    documentDisplayName(context, uri),
                ),
            )
        }
        pickerTarget = null
    }

    Column(
        modifier = if (embedded) {
            Modifier.fillMaxWidth()
        } else {
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!embedded) Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Menu en arc et dock",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Deux raccourcis au bord de l'écran, optionnels et " +
                        "indépendants, inspirés de Side Dock / Arc",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onBack) { Text("Retour") }
        }

        if (!embedded) ArcDockPreview(settings)

        // --- Menu en arc -------------------------------------------------
        if (showArc) SettingsCard(cornerRadius) {
            Text("Menu en arc", style = MaterialTheme.typography.titleLarge)
            Text(
                "Glissez depuis la poignée vers l'intérieur, visez une " +
                    "action sur l'arc et relâchez pour la déclencher. " +
                    "Relâcher au centre ou hors de l'arc annule.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                "Activer le menu en arc", null, settings.arc.enabled,
            ) { onSettingsChange(settings.copy(arc = settings.arc.copy(enabled = it))) }
            SwitchRow(
                "Activer aussi dans Orbit Touch",
                "Pour tester et régler sans sortir de l'app",
                settings.arc.activeInApp,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(activeInApp = it)))
            }
            SideRow(settings.arc.side) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(side = it)))
            }
            SliderRow(
                "Position verticale", "${settings.arc.positionYPercent.toInt()} %",
                settings.arc.positionYPercent, 5f..95f,
            ) {
                onSettingsChange(
                    settings.copy(arc = settings.arc.copy(positionYPercent = it)),
                )
            }
            SliderRow(
                "Longueur de la poignée", "${settings.arc.handleLengthDp.toInt()} dp",
                settings.arc.handleLengthDp, 48f..260f,
            ) {
                onSettingsChange(
                    settings.copy(arc = settings.arc.copy(handleLengthDp = it)),
                )
            }
            SliderRow(
                "Épaisseur de la poignée", "${settings.arc.handleThicknessDp.toInt()} dp",
                settings.arc.handleThicknessDp, 8f..44f,
            ) {
                onSettingsChange(
                    settings.copy(arc = settings.arc.copy(handleThicknessDp = it)),
                )
            }
            SliderRow(
                "Opacité de la poignée", "${settings.arc.opacityPercent.toInt()} %",
                settings.arc.opacityPercent, 10f..100f,
            ) {
                onSettingsChange(
                    settings.copy(arc = settings.arc.copy(opacityPercent = it)),
                )
            }
            ColorChoiceRow("Couleur", settings.arc.colorArgb, "Accent") {
                onSettingsChange(settings.copy(arc = settings.arc.copy(colorArgb = it)))
            }
            SliderRow(
                "Rayon de l'arc", "${settings.arc.radiusDp.toInt()} dp",
                settings.arc.radiusDp, 72f..220f,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(radiusDp = it)))
            }
            SliderRow(
                "Taille des icônes", "${settings.arc.iconSizeDp.toInt()} dp",
                settings.arc.iconSizeDp, 36f..80f,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(iconSizeDp = it)))
            }
            SliderRow(
                "Angle d'ouverture", "${settings.arc.openingAngleDeg.toInt()}°",
                settings.arc.openingAngleDeg, 60f..180f,
            ) {
                onSettingsChange(
                    settings.copy(arc = settings.arc.copy(openingAngleDeg = it)),
                )
            }
            SliderRow(
                "Animation d'apparition", "${settings.arc.animationMs.toInt()} ms",
                settings.arc.animationMs, 0f..600f,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(animationMs = it)))
            }
            SwitchRow(
                "Vibration à la sélection", null, settings.arc.vibration,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(vibration = it)))
            }
            SwitchRow(
                "Afficher les noms des actions", null, settings.arc.showLabels,
            ) {
                onSettingsChange(settings.copy(arc = settings.arc.copy(showLabels = it)))
            }
            Text(
                "Actions de l'arc (${settings.arc.actions.size}/${ArcMenuSettings.MAX_ACTIONS})",
                style = MaterialTheme.typography.titleMedium,
            )
            EntryList(
                actions = settings.arc.actions,
                maxActions = ArcMenuSettings.MAX_ACTIONS,
                onPick = { index -> pickerTarget = "arc" to index },
                onRemove = { index ->
                    onSettingsChange(
                        settings.copy(
                            arc = settings.arc.copy(
                                actions = settings.arc.actions
                                    .filterIndexed { i, _ -> i != index },
                            ),
                        ),
                    )
                },
                onMove = { index, delta ->
                    onSettingsChange(
                        settings.copy(
                            arc = settings.arc.copy(
                                actions = settings.arc.actions.moved(index, delta),
                            ),
                        ),
                    )
                },
                onAdd = { pickerTarget = "arc" to -1 },
            )
        }

        // --- Dock ---------------------------------------------------------
        if (showDock) SettingsCard(cornerRadius) {
            Text("Dock latéral escamotable", style = MaterialTheme.typography.titleLarge)
            Text(
                "Une languette discrète au bord : touchez-la ou glissez-la " +
                    "vers l'intérieur pour ouvrir le panneau d'apps et " +
                    "d'outils. Il se referme tout seul selon vos réglages.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                "Activer le dock", null, settings.dock.enabled,
            ) { onSettingsChange(settings.copy(dock = settings.dock.copy(enabled = it))) }
            SwitchRow(
                "Activer aussi dans Orbit Touch",
                "Pour tester et régler sans sortir de l'app",
                settings.dock.activeInApp,
            ) {
                onSettingsChange(settings.copy(dock = settings.dock.copy(activeInApp = it)))
            }
            SideRow(settings.dock.side) {
                onSettingsChange(settings.copy(dock = settings.dock.copy(side = it)))
            }
            SliderRow(
                "Position verticale", "${settings.dock.positionYPercent.toInt()} %",
                settings.dock.positionYPercent, 5f..95f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(positionYPercent = it)),
                )
            }
            SliderRow(
                "Longueur de la languette", "${settings.dock.tabLengthDp.toInt()} dp",
                settings.dock.tabLengthDp, 40f..200f,
            ) {
                onSettingsChange(settings.copy(dock = settings.dock.copy(tabLengthDp = it)))
            }
            SliderRow(
                "Épaisseur de la languette", "${settings.dock.tabThicknessDp.toInt()} dp",
                settings.dock.tabThicknessDp, 8f..44f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(tabThicknessDp = it)),
                )
            }
            SliderRow(
                "Opacité de la languette", "${settings.dock.opacityPercent.toInt()} %",
                settings.dock.opacityPercent, 10f..100f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(opacityPercent = it)),
                )
            }
            ColorChoiceRow("Couleur de la languette", settings.dock.colorArgb, "Accent") {
                onSettingsChange(settings.copy(dock = settings.dock.copy(colorArgb = it)))
            }
            SliderRow(
                "Largeur du panneau", "${settings.dock.panelWidthDp.toInt()} dp",
                settings.dock.panelWidthDp, 160f..340f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(panelWidthDp = it)),
                )
            }
            SliderRow(
                "Taille des icônes", "${settings.dock.iconSizeDp.toInt()} dp",
                settings.dock.iconSizeDp, 36f..76f,
            ) {
                onSettingsChange(settings.copy(dock = settings.dock.copy(iconSizeDp = it)))
            }
            SliderRow(
                "Colonnes", "${settings.dock.columns.toInt()}",
                settings.dock.columns, 2f..4f,
            ) {
                onSettingsChange(
                    settings.copy(
                        dock = settings.dock.copy(columns = it.toInt().toFloat()),
                    ),
                )
            }
            SliderRow(
                "Arrondi du panneau", "${settings.dock.cornerRadiusDp.toInt()} dp",
                settings.dock.cornerRadiusDp, 0f..48f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(cornerRadiusDp = it)),
                )
            }
            ColorChoiceRow(
                "Couleur du panneau", settings.dock.panelColorArgb, "Sombre",
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(panelColorArgb = it)),
                )
            }
            SliderRow(
                "Opacité du panneau", "${settings.dock.panelOpacityPercent.toInt()} %",
                settings.dock.panelOpacityPercent, 40f..100f,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(panelOpacityPercent = it)),
                )
            }
            SliderRow(
                "Masquage automatique",
                if (settings.dock.autoHideSec <= 0f) {
                    "Jamais"
                } else {
                    "${settings.dock.autoHideSec.toInt()} s"
                },
                settings.dock.autoHideSec, 0f..60f,
            ) {
                onSettingsChange(settings.copy(dock = settings.dock.copy(autoHideSec = it)))
            }
            SwitchRow(
                "Fermer au toucher à l'extérieur", null,
                settings.dock.closeOnOutsideTap,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(closeOnOutsideTap = it)),
                )
            }
            SwitchRow(
                "Fermer après un choix", null, settings.dock.closeAfterChoice,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(closeAfterChoice = it)),
                )
            }
            SwitchRow(
                "Curseur de volume intégré", null, settings.dock.volumeSlider,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(volumeSlider = it)),
                )
            }
            SwitchRow(
                "Curseur de luminosité intégré",
                "Demande l'accès spécial « modifier les réglages système » " +
                    "au premier usage, accordé par vous uniquement",
                settings.dock.brightnessSlider,
            ) {
                onSettingsChange(
                    settings.copy(dock = settings.dock.copy(brightnessSlider = it)),
                )
            }
            Text(
                "Entrées du dock (${settings.dock.actions.size}/${DockSettings.MAX_ACTIONS})",
                style = MaterialTheme.typography.titleMedium,
            )
            EntryList(
                actions = settings.dock.actions,
                maxActions = DockSettings.MAX_ACTIONS,
                onPick = { index -> pickerTarget = "dock" to index },
                onRemove = { index ->
                    onSettingsChange(
                        settings.copy(
                            dock = settings.dock.copy(
                                actions = settings.dock.actions
                                    .filterIndexed { i, _ -> i != index },
                            ),
                        ),
                    )
                },
                onMove = { index, delta ->
                    onSettingsChange(
                        settings.copy(
                            dock = settings.dock.copy(
                                actions = settings.dock.actions.moved(index, delta),
                            ),
                        ),
                    )
                },
                onAdd = { pickerTarget = "dock" to -1 },
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    val target = pickerTarget
    if (target != null && pendingAction == null) {
        val current = if (target.first == "arc") {
            settings.arc.actions.getOrNull(target.second)?.action
        } else {
            settings.dock.actions.getOrNull(target.second)?.action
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

private fun List<ActionChoice>.moved(index: Int, delta: Int): List<ActionChoice> {
    val target = index + delta
    if (index !in indices || target !in indices) return this
    val copy = toMutableList()
    val item = copy.removeAt(index)
    copy.add(target, item)
    return copy
}

@Composable
private fun SideRow(selected: EdgeSide, onSelect: (EdgeSide) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Côté", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EdgeSide.entries.forEach { side ->
                ChoiceChip(side.label, selected == side, Modifier.weight(1f)) {
                    onSelect(side)
                }
            }
        }
    }
}

@Composable
private fun EntryList(
    actions: List<ActionChoice>,
    maxActions: Int,
    onPick: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onAdd: () -> Unit,
) {
    actions.forEachIndexed { index, choice ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    .clickable { onPick(index) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "${index + 1}. " +
                        choice.label.ifBlank { choice.action.label },
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SmallButton("up", index > 0) { onMove(index, -1) }
            SmallButton("down", index < actions.lastIndex) { onMove(index, 1) }
            SmallButton("close", true) { onRemove(index) }
        }
    }
    if (actions.size < maxActions) {
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Text("Ajouter une entrée")
        }
    }
}

@Composable
private fun SmallButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(
                MaterialTheme.colorScheme.primary.copy(
                    alpha = if (enabled) 0.16f else 0.05f,
                ),
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        OrbitIcon(
            label,
            MaterialTheme.colorScheme.primary.copy(
                alpha = if (enabled) 1f else 0.35f,
            ),
            size = 18.dp,
        )
    }
}

/** Aperçu miniature : poignées, arc et panneau selon les réglages. */
@Composable
private fun ArcDockPreview(settings: ArcDockSettings) {
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(200.dp)
                .height(330.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    2.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    RoundedCornerShape(34.dp),
                ),
        ) {
            val arc = settings.arc
            val arcCenterY = 330f * arc.positionYPercent / 100f
            val arcRadius = arc.radiusDp * 0.62f
            if (arc.enabled) {
                // Poignée
                Box(
                    modifier = Modifier
                        .offset(
                            x = if (arc.side == EdgeSide.LEFT) 0.dp else 190.dp,
                            y = (arcCenterY - arc.handleLengthDp * 0.31f).dp,
                        )
                        .width(10.dp)
                        .height((arc.handleLengthDp * 0.62f).dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (arc.colorArgb != 0L) Color(arc.colorArgb.toInt())
                            else accent,
                        ),
                )
                // Entrées sur l'arc
                val count = arc.actions.size.coerceAtLeast(1)
                val inward = if (arc.side == EdgeSide.LEFT) 0.0 else PI
                val spread = Math.toRadians(arc.openingAngleDeg.toDouble())
                arc.actions.forEachIndexed { index, _ ->
                    val angle = if (count <= 1) inward else {
                        inward - spread / 2 + spread * index / (count - 1)
                    }
                    val centerX = if (arc.side == EdgeSide.LEFT) 0f else 200f
                    val x = centerX + arcRadius * cos(angle).toFloat()
                    val y = arcCenterY + arcRadius * sin(angle).toFloat()
                    Box(
                        modifier = Modifier
                            .offset(x = (x - 13f).dp, y = (y - 13f).dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.85f))
                            .border(1.5.dp, accent, CircleShape),
                    )
                }
            }
            val dock = settings.dock
            if (dock.enabled) {
                val dockCenterY = 330f * dock.positionYPercent / 100f
                val panelWidth = dock.panelWidthDp * 0.42f
                val rows = (dock.actions.size + dock.columns.toInt() - 1) /
                    dock.columns.toInt().coerceAtLeast(1)
                val panelHeight = (rows * (dock.iconSizeDp + 26f) + 60f) * 0.42f
                Box(
                    modifier = Modifier
                        .offset(
                            x = if (dock.side == EdgeSide.LEFT) {
                                4.dp
                            } else {
                                (200f - panelWidth - 4f).dp
                            },
                            y = (dockCenterY - panelHeight / 2f).dp,
                        )
                        .width(panelWidth.dp)
                        .height(panelHeight.dp)
                        .clip(RoundedCornerShape((dock.cornerRadiusDp * 0.5f).dp))
                        .background(Color(0xFF101014).copy(alpha = 0.92f))
                        .border(
                            1.5.dp, accent.copy(alpha = 0.6f),
                            RoundedCornerShape((dock.cornerRadiusDp * 0.5f).dp),
                        ),
                )
                Box(
                    modifier = Modifier
                        .offset(
                            x = if (dock.side == EdgeSide.LEFT) 0.dp else 192.dp,
                            y = (dockCenterY - dock.tabLengthDp * 0.31f).dp,
                        )
                        .width(8.dp)
                        .height((dock.tabLengthDp * 0.62f).dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(
                            if (dock.colorArgb != 0L) Color(dock.colorArgb.toInt())
                            else accent,
                        ),
                )
            }
            if (!arc.enabled && !dock.enabled) {
                Text(
                    text = "Arc et dock désactivés",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }
    }
}
