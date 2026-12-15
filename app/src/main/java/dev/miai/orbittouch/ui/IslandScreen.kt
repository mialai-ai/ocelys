// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import dev.miai.orbittouch.island.IslandRuntime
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
            text = "Une île dynamique en haut de l'écran : elle se transforme " +
                "selon l'activité, se déploie au toucher, glisse vers le haut " +
                "pour masquer et latéralement pour changer d'activité. " +
                "Priorité : minuteur, notification, média, charge, lampe, " +
                "puis horloge et batterie.",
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
                defaultLabel = "Noir",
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
                title = "Notifications",
                subtitle = "Uniquement les applications choisies ci-dessous",
                checked = settings.notificationsModule,
                onCheckedChange = {
                    onSettingsChange(settings.copy(notificationsModule = it))
                },
            )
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        modifier = Modifier.weight(1f),
                    ) { Text("Démarrer") }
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
                    ) { Text(if (settings.timerRunning) "Pause" else "Reprendre") }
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
                    ) { Text("Réinitialiser") }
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
        Spacer(modifier = Modifier.height(8.dp))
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Applications autorisées") },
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${selected.size} sélectionnée(s)",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            onSetAll((apps ?: emptyList()).map { it.packageName }.toSet())
                        },
                        enabled = apps != null,
                    ) { Text("Tout sélectionner") }
                    TextButton(
                        onClick = { onSetAll(emptySet()) },
                        enabled = selected.isNotEmpty(),
                    ) { Text("Tout désélectionner") }
                }
                if (apps == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .padding(8.dp),
                    ) {
                        CircularProgressIndicator()
                        Text("Chargement des applications…")
                    }
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Aucune application trouvée") }
                }
                LazyColumn(
                    modifier = Modifier.height(
                        if (apps == null || filtered.isEmpty()) 0.dp else 320.dp,
                    ),
                ) {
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Terminé") }
        },
    )
}


/** Aperçu de démonstration : états de l'île sans événement réel. */
@Composable
private fun IslandDemoCard(settings: IslandSettings, cornerRadius: Float) {
    var demo by remember { mutableStateOf("Média") }
    var expandedDemo by remember { mutableStateOf(false) }
    val demos = listOf("Média", "Notification", "Charge", "Torche", "Minuteur")
    val (glyph, title, subtitle, right) = when (demo) {
        "Notification" -> listOf("✉", "Message reçu", "WhatsApp — À tout de suite", "WhatsApp")
        "Charge" -> listOf("⚡", "Charge 82 %", "Batterie en charge", "82 %")
        "Torche" -> listOf("⚡", "Lampe allumée", "Touchez le bouton pour éteindre", "ON")
        "Minuteur" -> listOf("◷", "04:37", "Minuteur en cours", "04:37")
        else -> listOf("♪", "Titre en cours", "Artiste", "♪")
    }
    val bg = if (settings.backgroundArgb != 0L) {
        Color(settings.backgroundArgb.toInt())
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
                                .size(if (expandedDemo) 44.dp else 30.dp)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = glyph, color = Color.White, fontWeight = FontWeight.Bold)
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
                            listOf("⏮", "⏯", "⏭", "⚙").forEach { control ->
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = control, color = fg)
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
                        Text(text = "⚡", color = accent, fontWeight = FontWeight.Bold)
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
