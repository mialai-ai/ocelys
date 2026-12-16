// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.miai.orbittouch.island.IslandRuntime
import dev.miai.orbittouch.model.IslandBackgroundStyle
import dev.miai.orbittouch.model.IslandBubbleSide
import dev.miai.orbittouch.model.IslandDndMode
import dev.miai.orbittouch.model.IslandSplitOrder
import dev.miai.orbittouch.model.IslandLockPreset
import dev.miai.orbittouch.model.IslandSwipeAction
import dev.miai.orbittouch.model.IslandIdleWidget
import dev.miai.orbittouch.model.IslandLongPressAction
import dev.miai.orbittouch.model.IslandPreset
import dev.miai.orbittouch.model.IslandSettings
import dev.miai.orbittouch.service.OrbitAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.max

@Composable
fun IslandScreen(
    settings: IslandSettings,
    onSettingsChange: (IslandSettings) -> Unit,
    cornerRadius: Float,
    resumeTick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var showAppFilter by remember { mutableStateOf(false) }
    var showGameFilter by remember { mutableStateOf(false) }
    var showAccentAppPicker by remember { mutableStateOf(false) }
    var accentPickColor by remember { mutableStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.timerRunning, settings.timerEndEpochMs) {
        while (settings.timerRunning) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = System.currentTimeMillis()
    }
    val notificationAccess = remember(resumeTick) {
        isNotificationAccessGranted(context)
    }
    val serviceRunning = remember(resumeTick) { OrbitAccessibilityService.isRunning }
    val remaining = settings.timerRemainingNow(nowMs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TextButton(onClick = onBack) { Text("‹ Retour") }
        Text(
            text = "Smart Island",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Clone Smart Island intégré à Orbit Touch : pilule " +
                "autour du poinçon, bannière et carte déployée, bulle " +
                "secondaire, regroupement des notifications, widgets de " +
                "repos en rotation, gestes remappables et lanceur rapide. " +
                "Crédits Smart Island (Animesh Gupta, GPL-3.0) dans À propos.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!serviceRunning) {
            SettingsCard(cornerRadius) {
                Text(
                    text = "Service d'accessibilité requis",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "La Smart Island est affichée par le service " +
                        "d'accessibilité d'Orbit Touch (le même que les gestes, " +
                        "sans lecture du contenu de l'écran). Activez-le pour " +
                        "voir la pilule.",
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
                title = "Activer la Smart Island",
                subtitle = "Pilule affichée en haut de l'écran",
                checked = settings.enabled,
                onCheckedChange = { onSettingsChange(settings.copy(enabled = it)) },
            )
            SwitchRow(
                title = "Activer aussi dans Orbit Touch",
                subtitle = "Pour tester et positionner sans sortir de l'app",
                checked = settings.activeInApp,
                onCheckedChange = { onSettingsChange(settings.copy(activeInApp = it)) },
            )
            SwitchRow(
                title = "Aligner sur le poinçon caméra",
                subtitle = "Centre la pilule sur la caméra frontale si elle est détectée",
                checked = settings.alignCamera,
                onCheckedChange = { onSettingsChange(settings.copy(alignCamera = it)) },
            )
            SliderRow(
                title = "Position horizontale",
                valueText = "${settings.positionXPercent.toInt()} %",
                value = settings.positionXPercent,
                range = 0f..100f,
                onValueChange = {
                    onSettingsChange(settings.copy(positionXPercent = it))
                },
            )
            SliderRow(
                title = "Décalage vertical",
                valueText = "${settings.offsetYDp.toInt()} dp",
                value = settings.offsetYDp,
                range = 0f..80f,
                onValueChange = { onSettingsChange(settings.copy(offsetYDp = it)) },
            )
            SliderRow(
                title = "Taille de la pilule",
                valueText = "${settings.sizePercent.toInt()} %",
                value = settings.sizePercent,
                range = 70f..140f,
                onValueChange = { onSettingsChange(settings.copy(sizePercent = it)) },
            )
            SliderRow(
                title = "Opacité",
                valueText = "${settings.opacityPercent.toInt()} %",
                value = settings.opacityPercent,
                range = 30f..100f,
                onValueChange = { onSettingsChange(settings.copy(opacityPercent = it)) },
            )
            Text(
                text = "Service : " + if (serviceRunning) {
                    if (OrbitAccessibilityService.activeIslandCount > 0) {
                        "pilule affichée"
                    } else {
                        "actif, pilule masquée (désactivée ou dans l'app)"
                    }
                } else {
                    "non démarré"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IslandDemoCard(settings = settings, cornerRadius = cornerRadius)

        SettingsCard(cornerRadius) {
            Text(
                text = "Forme et couleurs",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Préréglage",
                style = MaterialTheme.typography.labelLarge,
            )
            IslandPreset.entries.chunked(2).forEach { rowPresets ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPresets.forEach { preset ->
                        ChoiceChip(
                            preset.label,
                            settings.preset == preset,
                            Modifier.weight(1f),
                        ) {
                            onSettingsChange(
                                when (preset) {
                                    IslandPreset.CAMERA -> settings.copy(
                                        preset = preset, alignCamera = true,
                                        positionXPercent = 50f, sizePercent = 100f,
                                    )
                                    IslandPreset.CORNER -> settings.copy(
                                        preset = preset, alignCamera = false,
                                        positionXPercent = 96f, sizePercent = 92f,
                                    )
                                    IslandPreset.COMPACT -> settings.copy(
                                        preset = preset, sizePercent = 88f,
                                    )
                                    IslandPreset.WIDE -> settings.copy(
                                        preset = preset, sizePercent = 112f,
                                    )
                                    IslandPreset.CUSTOM -> settings.copy(preset = preset)
                                },
                            )
                        }
                    }
                    if (rowPresets.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
            Text(
                text = "Style de fond",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandBackgroundStyle.entries.forEach { style ->
                    ChoiceChip(
                        style.label,
                        settings.backgroundStyle == style,
                        Modifier.weight(1f),
                    ) {
                        onSettingsChange(settings.copy(backgroundStyle = style))
                    }
                }
            }
            Text(
                text = "« Noir OLED uni » : noir complet sans dégradé, " +
                    "l'île se fond dans le poinçon caméra.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                title = "Halo autour de l'île",
                subtitle = "Bordure lumineuse discrète (désactivée en rendu OLED sobre)",
                checked = settings.glowEnabled,
                onCheckedChange = { onSettingsChange(settings.copy(glowEnabled = it)) },
            )
            Text(
                text = "Widget au repos",
                style = MaterialTheme.typography.labelLarge,
            )
            IslandIdleWidget.entries.chunked(3).forEach { rowWidgets ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowWidgets.forEach { widget ->
                        ChoiceChip(
                            widget.label,
                            settings.idleWidget == widget,
                            Modifier.weight(1f),
                        ) {
                            onSettingsChange(settings.copy(idleWidget = widget))
                        }
                    }
                    repeat(3 - rowWidgets.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
            SwitchRow(
                title = "Heure au repos / compact",
                subtitle = "Désactivez pour ne pas dupliquer la barre de statut",
                checked = settings.idleShowClock,
                onCheckedChange = {
                    onSettingsChange(settings.copy(idleShowClock = it))
                },
            )
            SwitchRow(
                title = "Batterie au repos / compact",
                subtitle = "Désactivez pour ne pas dupliquer la barre de statut",
                checked = settings.idleShowBattery,
                onCheckedChange = {
                    onSettingsChange(settings.copy(idleShowBattery = it))
                },
            )
            Text(
                text = "Au repos, « Discret » ne duplique ni l'heure ni la " +
                    "batterie de la barre de statut. « Rotation » alterne " +
                    "horloge, batterie et date (selon les interrupteurs ci-dessus).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                title = "Material You",
                subtitle = "Accent et halo suivent la couleur du fond d'écran (Android 12+)",
                checked = settings.useMaterialYou,
                onCheckedChange = {
                    onSettingsChange(settings.copy(useMaterialYou = it))
                },
            )
            ColorChoiceRow(
                title = "Fond de l'île",
                selectedArgb = settings.backgroundArgb,
                defaultLabel = "Noir OLED",
                onSelect = { onSettingsChange(settings.copy(backgroundArgb = it)) },
            )
            ColorChoiceRow(
                title = "Texte",
                selectedArgb = settings.textArgb,
                defaultLabel = "Blanc",
                onSelect = { onSettingsChange(settings.copy(textArgb = it)) },
            )
            ColorChoiceRow(
                title = "Accent",
                selectedArgb = settings.accentArgb,
                defaultLabel = "App",
                onSelect = { onSettingsChange(settings.copy(accentArgb = it)) },
            )
            ColorChoiceRow(
                title = "Halo",
                selectedArgb = settings.glowArgb,
                defaultLabel = "Accent",
                onSelect = { onSettingsChange(settings.copy(glowArgb = it)) },
            )
            SliderRow(
                title = "Vitesse des animations",
                valueText = "${settings.animationSpeedPercent.toInt()} %",
                value = settings.animationSpeedPercent,
                range = 50f..200f,
                onValueChange = {
                    onSettingsChange(settings.copy(animationSpeedPercent = it))
                },
            )
            Text(
                text = "Appui long sur l'île",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandLongPressAction.entries.forEach { action ->
                    ChoiceChip(
                        action.label,
                        settings.longPressAction == action,
                        Modifier.weight(1f),
                    ) {
                        onSettingsChange(settings.copy(longPressAction = action))
                    }
                }
            }
            SwitchRow(
                title = "Réglages distincts en paysage",
                subtitle = "Position et taille propres au mode paysage",
                checked = settings.separateLandscape,
                onCheckedChange = {
                    onSettingsChange(settings.copy(separateLandscape = it))
                },
            )
            if (settings.separateLandscape) {
                SliderRow(
                    title = "Position horizontale (paysage)",
                    valueText = "${settings.landscapePositionXPercent.toInt()} %",
                    value = settings.landscapePositionXPercent,
                    range = 0f..100f,
                    onValueChange = {
                        onSettingsChange(
                            settings.copy(landscapePositionXPercent = it),
                        )
                    },
                )
                SliderRow(
                    title = "Décalage vertical (paysage)",
                    valueText = "${settings.landscapeOffsetYDp.toInt()} dp",
                    value = settings.landscapeOffsetYDp,
                    range = 0f..80f,
                    onValueChange = {
                        onSettingsChange(settings.copy(landscapeOffsetYDp = it))
                    },
                )
                SliderRow(
                    title = "Taille (paysage)",
                    valueText = "${settings.landscapeSizePercent.toInt()} %",
                    value = settings.landscapeSizePercent,
                    range = 60f..140f,
                    onValueChange = {
                        onSettingsChange(settings.copy(landscapeSizePercent = it))
                    },
                )
            }
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Modules",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SwitchRow(
                title = "Batterie et charge",
                subtitle = "Niveau au repos, état de charge en priorité",
                checked = settings.batteryModule,
                onCheckedChange = { onSettingsChange(settings.copy(batteryModule = it)) },
            )
            SwitchRow(
                title = "Lampe torche",
                subtitle = "État affiché, bascule depuis l'île déployée",
                checked = settings.torchModule,
                onCheckedChange = { onSettingsChange(settings.copy(torchModule = it)) },
            )
            SwitchRow(
                title = "Minuteur",
                subtitle = "Compte à rebours dans la pilule",
                checked = settings.timerModule,
                onCheckedChange = { onSettingsChange(settings.copy(timerModule = it)) },
            )
            SwitchRow(
                title = "Média",
                subtitle = "Titre en cours et contrôles (accès aux notifications requis)",
                checked = settings.mediaModule,
                onCheckedChange = { onSettingsChange(settings.copy(mediaModule = it)) },
            )
            SwitchRow(
                title = "Vitesse réseau",
                subtitle = "Débit descendant/montant calculé localement " +
                    "(TrafficStats, toutes les 2 s), aucune permission réseau",
                checked = settings.networkSpeedModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(networkSpeedModule = it))
                },
            )
            SwitchRow(
                title = "Événements système",
                subtitle = "Casque, silencieux/vibreur, Wi-Fi, Bluetooth, " +
                    "batterie faible, affichés quelques secondes",
                checked = settings.systemEventsModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(systemEventsModule = it))
                },
            )
            if (settings.systemEventsModule) {
                SwitchRow(
                    title = "Événement : mode avion", subtitle = null,
                    checked = settings.systemEventAirplane,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventAirplane = it))
                    },
                )
                SwitchRow(
                    title = "Événement : Wi-Fi", subtitle = null,
                    checked = settings.systemEventWifi,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventWifi = it))
                    },
                )
                SwitchRow(
                    title = "Événement : données mobiles", subtitle = null,
                    checked = settings.systemEventMobileData,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventMobileData = it))
                    },
                )
                SwitchRow(
                    title = "Événement : Bluetooth et casque", subtitle = null,
                    checked = settings.systemEventBluetooth,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventBluetooth = it))
                    },
                )
                SwitchRow(
                    title = "Événement : silencieux / ne pas déranger",
                    subtitle = null,
                    checked = settings.systemEventAudio,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventAudio = it))
                    },
                )
                SwitchRow(
                    title = "Événement : batterie et charge", subtitle = null,
                    checked = settings.systemEventBattery,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventBattery = it))
                    },
                )
                SwitchRow(
                    title = "Événement : rotation verrouillée", subtitle = null,
                    checked = settings.systemEventRotation,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventRotation = it))
                    },
                )
                SwitchRow(
                    title = "Événement : VPN", subtitle = null,
                    checked = settings.systemEventVpn,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventVpn = it))
                    },
                )
                SwitchRow(
                    title = "Événement : USB", subtitle = null,
                    checked = settings.systemEventUsb,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventUsb = it))
                    },
                )
                SwitchRow(
                    title = "Événement : point d'accès", subtitle = null,
                    checked = settings.systemEventHotspot,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventHotspot = it))
                    },
                )
                SwitchRow(
                    title = "Événement : économiseur de batterie", subtitle = null,
                    checked = settings.systemEventBatterySaver,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(systemEventBatterySaver = it))
                    },
                )
            }
            SwitchRow(
                title = "Notifications",
                subtitle = "Uniquement les applications choisies ci-dessous",
                checked = settings.notificationsModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(notificationsModule = it))
                },
            )
        }


        SettingsCard(cornerRadius) {
            ResetSectionButton("Réinitialiser disposition et gestes de l'île") {
                val d = IslandSettings()
                onSettingsChange(
                    settings.copy(
                        cornerRadiusDp = d.cornerRadiusDp,
                        bubbleSide = d.bubbleSide,
                        notchDocked = d.notchDocked,
                        gestureSensitivityDp = d.gestureSensitivityDp,
                        hapticStrength = d.hapticStrength,
                        swipeLeftAction = d.swipeLeftAction,
                        swipeRightAction = d.swipeRightAction,
                        swipeUpAction = d.swipeUpAction,
                        swipeDownAction = d.swipeDownAction,
                        idleRotateSeconds = d.idleRotateSeconds,
                        networkThresholdKbps = d.networkThresholdKbps,
                        notificationCooldownSeconds = d.notificationCooldownSeconds,
                    ),
                )
            }
            Text(
                text = "Clone Smart Island : disposition et gestes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SliderRow(
                title = "Arrondi de l'île",
                valueText = if (settings.cornerRadiusDp >= 999f) {
                    "Pilule"
                } else {
                    "${settings.cornerRadiusDp.toInt()} dp"
                },
                value = settings.cornerRadiusDp.coerceAtMost(60f),
                range = 8f..60f,
                onValueChange = {
                    onSettingsChange(
                        settings.copy(
                            cornerRadiusDp = if (it >= 59f) 999f else it,
                        ),
                    )
                },
            )
            Text(text = "Bulle secondaire", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandBubbleSide.entries.forEach { side ->
                    ChoiceChip(side.label, settings.bubbleSide == side, Modifier.weight(1f)) {
                        onSettingsChange(settings.copy(bubbleSide = side))
                    }
                }
            }
            SwitchRow(
                title = "Mode encoche collée en haut",
                subtitle = "Pilule plaquée contre le bord supérieur",
                checked = settings.notchDocked,
                onCheckedChange = { onSettingsChange(settings.copy(notchDocked = it)) },
            )
            SliderRow(
                title = "Sensibilité des gestes",
                valueText = "${settings.gestureSensitivityDp.toInt()} dp",
                value = settings.gestureSensitivityDp,
                range = 12f..80f,
                onValueChange = {
                    onSettingsChange(settings.copy(gestureSensitivityDp = it))
                },
            )
            SliderRow(
                title = "Force du retour haptique",
                valueText = "${settings.hapticStrength.toInt()} %",
                value = settings.hapticStrength,
                range = 0f..100f,
                onValueChange = {
                    onSettingsChange(settings.copy(hapticStrength = it))
                },
            )
            Text(text = "Glisser à gauche", style = MaterialTheme.typography.labelLarge)
            IslandSwipeAction.entries.chunked(3).forEach { rowActions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowActions.forEach { action ->
                        ChoiceChip(
                            action.label, settings.swipeLeftAction == action,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(swipeLeftAction = action)) }
                    }
                }
            }
            Text(text = "Glisser à droite", style = MaterialTheme.typography.labelLarge)
            IslandSwipeAction.entries.chunked(3).forEach { rowActions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowActions.forEach { action ->
                        ChoiceChip(
                            action.label, settings.swipeRightAction == action,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(swipeRightAction = action)) }
                    }
                }
            }
            Text(text = "Glisser vers le haut", style = MaterialTheme.typography.labelLarge)
            IslandSwipeAction.entries.chunked(3).forEach { rowActions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowActions.forEach { action ->
                        ChoiceChip(
                            action.label, settings.swipeUpAction == action,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(swipeUpAction = action)) }
                    }
                }
            }
            Text(text = "Glisser vers le bas", style = MaterialTheme.typography.labelLarge)
            IslandSwipeAction.entries.chunked(3).forEach { rowActions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowActions.forEach { action ->
                        ChoiceChip(
                            action.label, settings.swipeDownAction == action,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(swipeDownAction = action)) }
                    }
                }
            }
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Clone Smart Island : repos et notifications",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SliderRow(
                title = "Rotation des widgets de repos",
                valueText = "${settings.idleRotateSeconds.toInt()} s",
                value = settings.idleRotateSeconds,
                range = 3f..120f,
                onValueChange = {
                    onSettingsChange(settings.copy(idleRotateSeconds = it))
                },
            )
            Text(
                text = "Widget épinglé en premier",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip("Aucun", settings.idlePinnedWidget == null, Modifier.weight(1f)) {
                    onSettingsChange(settings.copy(idlePinnedWidget = null))
                }
                ChoiceChip(
                    "Horloge", settings.idlePinnedWidget == IslandIdleWidget.CLOCK,
                    Modifier.weight(1f),
                ) {
                    onSettingsChange(
                        settings.copy(idlePinnedWidget = IslandIdleWidget.CLOCK),
                    )
                }
                ChoiceChip(
                    "Batterie", settings.idlePinnedWidget == IslandIdleWidget.BATTERY,
                    Modifier.weight(1f),
                ) {
                    onSettingsChange(
                        settings.copy(idlePinnedWidget = IslandIdleWidget.BATTERY),
                    )
                }
            }
            SliderRow(
                title = "Seuil vitesse réseau",
                valueText = "${settings.networkThresholdKbps.toInt()} Ko/s",
                value = settings.networkThresholdKbps,
                range = 0f..2000f,
                onValueChange = {
                    onSettingsChange(settings.copy(networkThresholdKbps = it))
                },
            )
            SwitchRow(
                title = "Regrouper les notifications par application",
                subtitle = "Compteur de groupe, bulle pour basculer",
                checked = settings.groupNotifications,
                onCheckedChange = {
                    onSettingsChange(settings.copy(groupNotifications = it))
                },
            )
            SliderRow(
                title = "Cooldown anti-rafale par application",
                valueText = "${settings.notificationCooldownSeconds.toInt()} s",
                value = settings.notificationCooldownSeconds,
                range = 0f..300f,
                onValueChange = {
                    onSettingsChange(
                        settings.copy(notificationCooldownSeconds = it),
                    )
                },
            )
            Text(
                text = "Écran verrouillé",
                style = MaterialTheme.typography.labelLarge,
            )
            IslandLockPreset.entries.chunked(2).forEach { rowPresets ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPresets.forEach { preset ->
                        ChoiceChip(
                            preset.label, settings.lockPreset == preset,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(lockPreset = preset)) }
                    }
                }
            }
            SwitchRow(
                title = "Points de confidentialité caméra/micro",
                subtitle = "Point vert caméra, point orange micro en usage",
                checked = settings.privacyDots,
                onCheckedChange = { onSettingsChange(settings.copy(privacyDots = it)) },
            )
            SwitchRow(
                title = "Historique des notifications (mémoire seulement)",
                subtitle = "Opt-in, jamais persisté, effacé avec le processus",
                checked = settings.historyEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(historyEnabled = it))
                    if (!it) IslandRuntime.clearHistory()
                },
            )
            if (settings.historyEnabled) {
                Text(
                    text = "Historique en mémoire : " +
                        "${IslandRuntime.history.size} notification(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = { IslandRuntime.clearHistory() }) {
                    Text("Effacer l'historique")
                }
            }
        }

        if (settings.timerModule) {
            SettingsCard(cornerRadius) {
                Text(
                    text = "Minuteur",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                SliderRow(
                    title = "Durée",
                    valueText = "${settings.timerDurationMinutes.toInt()} min",
                    value = settings.timerDurationMinutes,
                    range = 1f..120f,
                    onValueChange = {
                        onSettingsChange(settings.copy(timerDurationMinutes = it))
                    },
                )
                Text(
                    text = when {
                        remaining == null -> "Aucun minuteur engagé"
                        remaining <= 0L -> "Minuteur terminé"
                        settings.timerRunning ->
                            "En cours : ${formatTimer(remaining)} restantes"
                        else -> "En pause : ${formatTimer(remaining)} restantes"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        onSettingsChange(
                            settings.copy(
                                timerRunning = true,
                                timerEndEpochMs = now +
                                    (settings.timerDurationMinutes * 60_000f).toLong(),
                                timerRemainingMs = 0L,
                            ),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text("Démarrer", maxLines = 1, softWrap = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val now = System.currentTimeMillis()
                            onSettingsChange(
                                if (settings.timerRunning) {
                                    settings.copy(
                                        timerRunning = false,
                                        timerRemainingMs = max(
                                            0L, settings.timerEndEpochMs - now,
                                        ),
                                        timerEndEpochMs = 0L,
                                    )
                                } else {
                                    settings.copy(
                                        timerRunning = true,
                                        timerEndEpochMs = now + settings.timerRemainingMs,
                                        timerRemainingMs = 0L,
                                    )
                                },
                            )
                        },
                        enabled = remaining != null && remaining > 0L,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text(
                            if (settings.timerRunning) "Pause" else "Reprendre",
                            maxLines = 1, softWrap = false,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onSettingsChange(
                                settings.copy(
                                    timerRunning = false,
                                    timerEndEpochMs = 0L,
                                    timerRemainingMs = 0L,
                                ),
                            )
                        },
                        enabled = remaining != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("Réinitialiser", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        if (settings.mediaModule || settings.notificationsModule) {
            SettingsCard(cornerRadius) {
                Text(
                    text = "Accès aux notifications",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Requis uniquement pour les modules média et " +
                        "notifications. Le contenu reste en mémoire, n'est " +
                        "jamais stocké ni journalisé, et seules les " +
                        "applications choisies peuvent apparaître.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (notificationAccess) {
                        "Accès accordé" +
                            if (IslandRuntime.listenerConnected) {
                                " · écoute active"
                            } else {
                                " · en attente de connexion du service"
                            }
                    } else {
                        "Accès non accordé : ces modules resteront inactifs"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!notificationAccess) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                                    ),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Ouvrir les réglages d'accès aux notifications") }
                }
                OutlinedButton(
                    onClick = { showAppFilter = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Applications autorisées : " +
                            if (settings.notificationPackages.isEmpty()) {
                                "aucune"
                            } else {
                                "${settings.notificationPackages.size} choisie(s)"
                            },
                    )
                }
                Text(
                    text = "Sans application choisie, aucune notification " +
                        "n'apparaît. Le média suit ce filtre seulement si " +
                        "la liste n'est pas vide.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Aura Island : pilule divisée et contexte",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Idées adaptées d'Aura Island (pixelpulsegb, MIT), " +
                    "toutes optionnelles et désactivées par défaut.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SwitchRow(
                title = "Pilule divisée",
                subtitle = "Deux activités côte à côte (ex. média + minuteur)",
                checked = settings.splitPill,
                onCheckedChange = { onSettingsChange(settings.copy(splitPill = it)) },
            )
            if (settings.splitPill) {
                SwitchRow(
                    title = "Balayage horizontal",
                    subtitle = "Faire défiler les activités empilées au doigt",
                    checked = settings.splitSwipe,
                    onCheckedChange = {
                        onSettingsChange(settings.copy(splitSwipe = it))
                    },
                )
                Text(
                    text = "Ordre des deux activités",
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IslandSplitOrder.entries.forEach { order ->
                        ChoiceChip(
                            order.label, settings.splitOrder == order,
                            Modifier.weight(1f),
                        ) { onSettingsChange(settings.copy(splitOrder = order)) }
                    }
                }
            }
            SwitchRow(
                title = "Masquer en plein écran",
                subtitle = "Quand la barre de statut est masquée (vidéo, jeu immersif)",
                checked = settings.hideFullscreen,
                onCheckedChange = {
                    onSettingsChange(settings.copy(hideFullscreen = it))
                },
            )
            SwitchRow(
                title = "Masquer en paysage",
                subtitle = "Pilule masquée dès que l'écran pivote",
                checked = settings.hideLandscape,
                onCheckedChange = {
                    onSettingsChange(settings.copy(hideLandscape = it))
                },
            )
            SwitchRow(
                title = "Masquer écran verrouillé",
                subtitle = "Aucune pilule sur l'écran de verrouillage",
                checked = settings.hideLocked,
                onCheckedChange = { onSettingsChange(settings.copy(hideLocked = it)) },
            )
            SwitchRow(
                title = "Masquer dans les jeux choisis",
                subtitle = "Liste d'applications fiable, en plus du plein écran",
                checked = settings.hideInGames,
                onCheckedChange = {
                    onSettingsChange(settings.copy(hideInGames = it))
                },
            )
            if (settings.hideInGames) {
                OutlinedButton(
                    onClick = { showGameFilter = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Jeux choisis : " +
                            if (settings.gamePackages.isEmpty()) {
                                "aucun"
                            } else {
                                "${settings.gamePackages.size} choisi(s)"
                            },
                    )
                }
            }
            Text(
                text = "Pendant Ne pas déranger",
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IslandDndMode.entries.forEach { mode ->
                    ChoiceChip(
                        mode.label, settings.dndMode == mode, Modifier.weight(1f),
                    ) { onSettingsChange(settings.copy(dndMode = mode)) }
                }
            }
            SwitchRow(
                title = "Couleur d'accent par application",
                subtitle = "Accent de l'île selon l'app au premier plan ou émettrice",
                checked = settings.accentByAppEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(accentByAppEnabled = it))
                },
            )
            if (settings.accentByAppEnabled) {
                ColorChoiceRow(
                    title = "Couleur à associer",
                    selectedArgb = accentPickColor,
                    defaultLabel = "Choisir",
                    onSelect = { accentPickColor = it },
                )
                OutlinedButton(
                    onClick = { showAccentAppPicker = true },
                    enabled = accentPickColor != 0L,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Associer cette couleur à une application") }
                settings.accentByApp.entries.sortedBy { it.key }.forEach { (pkg, color) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(color)),
                        )
                        Text(
                            text = pkg,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        TextButton(onClick = {
                            onSettingsChange(
                                settings.copy(
                                    accentByApp = settings.accentByApp - pkg,
                                ),
                            )
                        }) { Text("Retirer") }
                    }
                }
            }
        }

        SettingsCard(cornerRadius) {
            Text(
                text = "Aura Island : audio, torche, charge, écran",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SwitchRow(
                title = "Batterie des écouteurs Bluetooth",
                subtitle = "Niveau affiché si l'appareil l'expose à Android",
                checked = settings.bluetoothBatteryModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(bluetoothBatteryModule = it))
                },
            )
            SwitchRow(
                title = "Sélecteur de sortie audio",
                subtitle = "Bouton dans la carte média et le lanceur rapide",
                checked = settings.audioOutputModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(audioOutputModule = it))
                },
            )
            SwitchRow(
                title = "Intensité de la torche réglable",
                subtitle = "Android 13+ si le matériel le permet, repli automatique",
                checked = settings.torchStrengthEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(torchStrengthEnabled = it))
                },
            )
            if (settings.torchStrengthEnabled) {
                SliderRow(
                    title = "Intensité par défaut",
                    valueText = "${settings.torchStrengthPercent.toInt()} %",
                    value = settings.torchStrengthPercent,
                    range = 1f..100f,
                    onValueChange = {
                        onSettingsChange(settings.copy(torchStrengthPercent = it))
                    },
                )
                Text(
                    text = "Ajustable aussi par pas de 10 % dans la carte " +
                        "torche déployée.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SwitchRow(
                title = "Anneau périmétrique de charge",
                subtitle = "Contour de la pilule qui suit la charge",
                checked = settings.chargeRingEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(chargeRingEnabled = it))
                },
            )
            if (settings.chargeRingEnabled) {
                SliderRow(
                    title = "S'estompe à partir de",
                    valueText = "${settings.chargeRingFadePercent.toInt()} %",
                    value = settings.chargeRingFadePercent,
                    range = 10f..100f,
                    onValueChange = {
                        onSettingsChange(settings.copy(chargeRingFadePercent = it))
                    },
                )
                SliderRow(
                    title = "Épaisseur de l'anneau",
                    valueText = String.format(
                        Locale.FRANCE, "%.1f dp", settings.chargeRingThicknessDp,
                    ),
                    value = settings.chargeRingThicknessDp,
                    range = 1f..6f,
                    onValueChange = {
                        onSettingsChange(settings.copy(chargeRingThicknessDp = it))
                    },
                )
                ColorChoiceRow(
                    title = "Couleur de l'anneau",
                    selectedArgb = settings.chargeRingColorArgb,
                    defaultLabel = "Accent",
                    onSelect = {
                        onSettingsChange(settings.copy(chargeRingColorArgb = it))
                    },
                )
            }
            SwitchRow(
                title = "Protection anti-marquage (burn-in)",
                subtitle = "Micro-déplacements discrets de la pilule",
                checked = settings.burnInEnabled,
                onCheckedChange = {
                    onSettingsChange(settings.copy(burnInEnabled = it))
                },
            )
            if (settings.burnInEnabled) {
                SliderRow(
                    title = "Amplitude du déplacement",
                    valueText = String.format(
                        Locale.FRANCE, "%.0f dp", settings.burnInAmplitudeDp,
                    ),
                    value = settings.burnInAmplitudeDp,
                    range = 0f..6f,
                    onValueChange = {
                        onSettingsChange(settings.copy(burnInAmplitudeDp = it))
                    },
                )
                SliderRow(
                    title = "Intervalle",
                    valueText = "${settings.burnInIntervalMinutes.toInt()} min",
                    value = settings.burnInIntervalMinutes,
                    range = 1f..60f,
                    onValueChange = {
                        onSettingsChange(settings.copy(burnInIntervalMinutes = it))
                    },
                )
                SwitchRow(
                    title = "Variation d'opacité",
                    subtitle = "Légère alternance en plus du déplacement",
                    checked = settings.burnInOpacityVariation,
                    onCheckedChange = {
                        onSettingsChange(
                            settings.copy(burnInOpacityVariation = it),
                        )
                    },
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showGameFilter) {
        NotificationAppFilterDialog(
            selected = settings.gamePackages,
            onDismiss = { showGameFilter = false },
            onToggle = { packageName, checked ->
                val updated = if (checked) {
                    settings.gamePackages + packageName
                } else {
                    settings.gamePackages - packageName
                }
                onSettingsChange(settings.copy(gamePackages = updated))
            },
            onSetAll = { packages ->
                onSettingsChange(settings.copy(gamePackages = packages))
            },
        )
    }

    if (showAccentAppPicker) {
        NotificationAppFilterDialog(
            selected = settings.accentByApp.keys,
            onDismiss = { showAccentAppPicker = false },
            onToggle = { packageName, checked ->
                if (checked && accentPickColor != 0L) {
                    onSettingsChange(
                        settings.copy(
                            accentByApp = settings.accentByApp +
                                (packageName to accentPickColor),
                        ),
                    )
                } else if (!checked) {
                    onSettingsChange(
                        settings.copy(
                            accentByApp = settings.accentByApp - packageName,
                        ),
                    )
                }
            },
            onSetAll = { },
        )
    }

    if (showAppFilter) {
        NotificationAppFilterDialog(
            selected = settings.notificationPackages,
            onDismiss = { showAppFilter = false },
            onToggle = { packageName, checked ->
                val updated = if (checked) {
                    settings.notificationPackages + packageName
                } else {
                    settings.notificationPackages - packageName
                }
                onSettingsChange(settings.copy(notificationPackages = updated))
            },
            onSetAll = { packages ->
                onSettingsChange(settings.copy(notificationPackages = packages))
            },
        )
    }
}

@Composable
private fun NotificationAppFilterDialog(
    selected: Set<String>,
    onDismiss: () -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onSetAll: (Set<String>) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<LaunchableApp>?>(null) }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { loadLaunchableApps(context) }
    }
    val filtered = (apps ?: emptyList()).filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true)
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Applications autorisées",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Rechercher") },
                    singleLine = true,
                    enabled = apps != null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "${selected.size} sélectionnée(s)" +
                        if (apps != null) " sur ${apps!!.size}" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSetAll((apps ?: emptyList()).map { it.packageName }.toSet())
                        },
                        enabled = apps != null,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("Tout sélectionner", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { onSetAll(emptySet()) },
                        enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    ) {
                        Text("Tout désélectionner", maxLines = 1, softWrap = false)
                    }
                }
                when {
                    apps == null -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(8.dp),
                    ) {
                        CircularProgressIndicator()
                        Text("Chargement des applications…")
                    }
                    filtered.isEmpty() -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center,
                    ) { Text("Aucune application trouvée") }
                    else -> LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filtered) { app ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onToggle(app.packageName, app.packageName !in selected)
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                            ) {
                                Checkbox(
                                    checked = app.packageName in selected,
                                    onCheckedChange = { onToggle(app.packageName, it) },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("Terminé") }
                }
            }
        }
    }
}

/** Aperçu de démonstration : états de l'île sans événement réel. */
@Composable
private fun IslandDemoCard(settings: IslandSettings, cornerRadius: Float) {
    var demo by remember { mutableStateOf("Média") }
    var expandedDemo by remember { mutableStateOf(false) }
    val demos = listOf("Média", "Notification", "Charge", "Torche", "Minuteur")
    val (glyph, title, subtitle, right) = when (demo) {
        "Notification" -> listOf("mail", "Message reçu", "WhatsApp — À tout de suite", "WhatsApp")
        "Charge" -> listOf("flash", "Charge 82 %", "Batterie en charge", "82 %")
        "Torche" -> listOf("flash", "Lampe allumée", "Touchez le bouton pour éteindre", "ON")
        "Minuteur" -> listOf("timer", "04:37", "Minuteur en cours", "04:37")
        else -> listOf("music", "Titre en cours", "Artiste", "")
    }
    val bg = if (settings.backgroundArgb != 0L) {
        Color(settings.backgroundArgb.toInt())
    } else if (settings.backgroundStyle == IslandBackgroundStyle.OLED_BLACK) {
        Color.Black
    } else {
        Color(0xFF09090E)
    }
    val fg = if (settings.textArgb != 0L) {
        Color(settings.textArgb.toInt())
    } else {
        Color.White
    }
    val accent = if (settings.accentArgb != 0L) {
        Color(settings.accentArgb.toInt())
    } else {
        MaterialTheme.colorScheme.primary
    }
    SettingsCard(cornerRadius) {
        Text(
            text = "Aperçu",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Touchez l'île d'aperçu pour la déployer ou la replier.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        demos.chunked(3).forEach { rowDemos ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowDemos.forEach { name ->
                    ChoiceChip(name, demo == name, Modifier.weight(1f)) { demo = name }
                }
                repeat(3 - rowDemos.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(vertical = 18.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier
                        .width(if (expandedDemo) 300.dp else 230.dp)
                        .clip(RoundedCornerShape(if (expandedDemo) 30.dp else 50.dp))
                        .background(bg.copy(alpha = settings.opacityPercent / 100f))
                        .clickable { expandedDemo = !expandedDemo }
                        .padding(horizontal = 14.dp, vertical = if (expandedDemo) 16.dp else 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (expandedDemo) 44.dp else 26.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            OrbitIcon(glyph, accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = fg,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (expandedDemo) {
                                Text(
                                    text = subtitle,
                                    color = fg.copy(alpha = 0.72f),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (!expandedDemo) {
                            Text(
                                text = right,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    if (expandedDemo) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf("previous", "pause", "next", "settings").forEach { control ->
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    OrbitIcon(control, fg, size = 20.dp)
                                }
                            }
                        }
                    }
                }
                if (!expandedDemo) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(bg),
                        contentAlignment = Alignment.Center,
                    ) {
                        OrbitIcon("flash", accent)
                    }
                }
            }
        }
        Text(
            text = "La petite bulle à droite représente une deuxième activité " +
                "en cours (par exemple la charge pendant la musique).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatTimer(ms: Long): String {
    val totalSeconds = max(0L, (ms + 999L) / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.FRANCE, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.FRANCE, "%02d:%02d", minutes, seconds)
    }
}

private fun isNotificationAccessGranted(
    context: android.content.Context,
): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    return enabled.split(':').any { entry ->
        entry.startsWith("${context.packageName}/")
    }
}
