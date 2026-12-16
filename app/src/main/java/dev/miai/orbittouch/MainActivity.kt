// Attention : Code généré par IA
package dev.miai.orbittouch

import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.data.SettingsBackup
import dev.miai.orbittouch.data.SettingsBackupData
import dev.miai.orbittouch.data.SettingsImportResult
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.ui.ColorChoiceRow
import dev.miai.orbittouch.ui.FloatingScreen
import dev.miai.orbittouch.ui.SwitchRow
import dev.miai.orbittouch.ui.IslandScreen
import dev.miai.orbittouch.ui.GesturesScreen
import dev.miai.orbittouch.ui.ArcDockScreen
import dev.miai.orbittouch.ui.Phase6Screen
import dev.miai.orbittouch.ui.PermissionsScreen

private data class Feature(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
)

private val features = listOf(
    Feature(R.drawable.ic_gestures, R.string.feature_gestures, R.string.feature_gestures_sub),
    Feature(R.drawable.ic_island, R.string.feature_island, R.string.feature_island_sub),
    Feature(R.drawable.ic_floating, R.string.feature_floating, R.string.feature_floating_sub),
    Feature(R.drawable.ic_widgets, R.string.feature_phase6, R.string.feature_phase6_sub),
    Feature(R.drawable.ic_arc_dock, R.string.feature_arc_dock, R.string.feature_arc_dock_sub),
)

private val defaultAccent = Color(0xFF6750A4)

class MainActivity : ComponentActivity() {
    private var resumeTick = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OrbitTouchApp(resumeTick = resumeTick.intValue)
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
    }
}

@Composable
private fun OrbitTouchApp(resumeTick: Int) {
    val context = LocalContext.current
    val store = remember { SettingsStore(context) }
    var accent by remember {
        mutableStateOf(Color(store.loadAccentColor(defaultAccent.toArgb().toLong()).toInt()))
    }
    var cornerRadius by remember { mutableFloatStateOf(store.loadCornerRadius(28f)) }
    var useMaterialYou by remember { mutableStateOf(store.loadUseMaterialYou()) }
    var gestureSettings by remember { mutableStateOf(store.loadGestures()) }
    var floatingSettings by remember { mutableStateOf(store.loadFloating()) }
    var islandSettings by remember { mutableStateOf(store.loadIsland()) }
    var phase6Settings by remember { mutableStateOf(store.loadPhase6()) }
    var arcDockSettings by remember { mutableStateOf(store.loadArcDock()) }
    var showGestures by remember { mutableStateOf(false) }
    var showFloating by remember { mutableStateOf(false) }
    var showIsland by remember { mutableStateOf(false) }
    var showPhase6 by remember { mutableStateOf(false) }
    var showArcDock by remember { mutableStateOf(false) }
    var showPermissions by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<SettingsImportResult?>(null) }
    var backupError by remember { mutableStateOf<String?>(null) }
    val darkTheme = isSystemInDarkTheme()

    // Resynchronisation : un bouton déplacé au doigt sur l'overlay écrit
    // sa position dans les préférences depuis le service. Sans relecture,
    // l'écran gardait l'ancienne position et la réécrasait à la première
    // modification. On relit donc à chaque retour dans l'app et à chaque
    // changement externe des préférences.
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0) {
            gestureSettings = store.loadGestures()
            floatingSettings = store.loadFloating()
            islandSettings = store.loadIsland()
            phase6Settings = store.loadPhase6()
            arcDockSettings = store.loadArcDock()
        }
    }
    DisposableEffect(store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key.startsWith("floating")) {
                val loaded = store.loadFloating()
                if (loaded != floatingSettings) floatingSettings = loaded
            }
            if (key != null && key.startsWith("island")) {
                val loaded = store.loadIsland()
                if (loaded != islandSettings) islandSettings = loaded
            }
            if (key == "arc_dock_settings_json") {
                val loaded = store.loadArcDock()
                if (loaded != arcDockSettings) arcDockSettings = loaded
            }
            if (key == "phase6_settings_json") {
                val loaded = store.loadPhase6()
                if (loaded != phase6Settings) phase6Settings = loaded
            }
        }
        store.addListener(listener)
        onDispose { store.removeListener(listener) }
    }

    // Sauvegarde manuelle uniquement, à la demande : aucun export
    // automatique en arrière-plan. Sélecteur de fichiers du système,
    // donc aucune permission de stockage large.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            val appVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName
            }.getOrNull() ?: "0.7.1"
            val json = SettingsBackup.export(
                SettingsBackupData(
                    gestures = gestureSettings,
                    floating = floatingSettings,
                    island = islandSettings,
                    phase6 = phase6Settings,
                    arcDock = arcDockSettings,
                    accentArgb = accent.toArgb().toLong(),
                    cornerRadius = cornerRadius,
                    useMaterialYou = useMaterialYou,
                ),
                appVersion,
            )
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Flux de sortie indisponible")
            }.isSuccess
            Toast.makeText(
                context,
                if (ok) {
                    "Paramètres exportés"
                } else {
                    "Export impossible : fichier non écrivable"
                },
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    require(bytes.size <= 2_000_000) {
                        "Fichier trop volumineux pour une sauvegarde de paramètres."
                    }
                    bytes.toString(Charsets.UTF_8)
                } ?: error("Fichier illisible")
                SettingsBackup.parse(raw)
            }.onSuccess { result ->
                pendingImport = result
            }.onFailure { error ->
                backupError = error.message
                    ?: "Import impossible : fichier invalide."
            }
        }
    }

    val colorScheme = if (useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (darkTheme) {
        darkColorScheme(
            primary = accent,
            primaryContainer = accent.copy(alpha = 0.35f),
            background = Color.Black,
            surface = Color(0xFF0B0B0D),
            surfaceVariant = Color(0xFF1D1D20),
        )
    } else {
        lightColorScheme(primary = accent, primaryContainer = accent.copy(alpha = 0.15f))
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            if (showGestures) {
                BackHandler { showGestures = false }
                GesturesScreen(
                    settings = gestureSettings,
                    phase6 = phase6Settings,
                    onSettingsChange = { updated ->
                        gestureSettings = updated
                        store.saveGestures(updated)
                    },
                    cornerRadius = cornerRadius,
                    resumeTick = resumeTick,
                    onBack = { showGestures = false },
                )
                return@Surface
            }
            if (showFloating) {
                BackHandler { showFloating = false }
                FloatingScreen(
                    settings = floatingSettings,
                    phase6 = phase6Settings,
                    onSettingsChange = { updated ->
                        floatingSettings = updated
                        store.saveFloating(updated)
                    },
                    cornerRadius = cornerRadius,
                    resumeTick = resumeTick,
                    onBack = { showFloating = false },
                )
                return@Surface
            }
            if (showIsland) {
                BackHandler { showIsland = false }
                IslandScreen(
                    settings = islandSettings,
                    onSettingsChange = { updated ->
                        islandSettings = updated
                        store.saveIsland(updated)
                    },
                    cornerRadius = cornerRadius,
                    resumeTick = resumeTick,
                    onBack = { showIsland = false },
                )
                return@Surface
            }
            if (showArcDock) {
                BackHandler { showArcDock = false }
                ArcDockScreen(
                    settings = arcDockSettings,
                    phase6 = phase6Settings,
                    onSettingsChange = { updated ->
                        arcDockSettings = updated
                        store.saveArcDock(updated)
                    },
                    cornerRadius = cornerRadius,
                    onBack = { showArcDock = false },
                )
                return@Surface
            }
            if (showPhase6) {
                BackHandler { showPhase6 = false }
                Phase6Screen(
                    settings = phase6Settings,
                    onSettingsChange = { updated ->
                        phase6Settings = updated
                        store.savePhase6(updated)
                    },
                    cornerRadius = cornerRadius,
                    resumeTick = resumeTick,
                    onBack = { showPhase6 = false },
                )
                return@Surface
            }
            if (showPermissions) {
                BackHandler { showPermissions = false }
                PermissionsScreen(
                    cornerRadius = cornerRadius,
                    resumeTick = resumeTick,
                    onBack = { showPermissions = false },
                )
                return@Surface
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.home_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))

                features.forEachIndexed { index, feature ->
                    val checked = when (index) {
                        0 -> gestureSettings.enabled
                        1 -> islandSettings.enabled
                        2 -> floatingSettings.enabled
                        3 -> phase6Settings.freeZonesEnabled ||
                            phase6Settings.widgetsEnabled
                        4 -> arcDockSettings.arc.enabled ||
                            arcDockSettings.dock.enabled
                        else -> false
                    }
                    FeatureCard(
                        feature = feature,
                        checked = checked,
                        cornerRadius = cornerRadius,
                        onClick = when (index) {
                            0 -> ({ showGestures = true })
                            1 -> ({ showIsland = true })
                            2 -> ({ showFloating = true })
                            3 -> ({ showPhase6 = true })
                            4 -> ({ showArcDock = true })
                            else -> null
                        },
                        onCheckedChange = { value ->
                            when (index) {
                                0 -> {
                                    gestureSettings = gestureSettings.copy(enabled = value)
                                    store.saveGestures(gestureSettings)
                                }
                                1 -> {
                                    islandSettings = islandSettings.copy(enabled = value)
                                    store.saveIsland(islandSettings)
                                }
                                2 -> {
                                    floatingSettings = floatingSettings.copy(enabled = value)
                                    store.saveFloating(floatingSettings)
                                }
                                3 -> {
                                    phase6Settings = phase6Settings.copy(
                                        freeZonesEnabled = value,
                                        widgetsEnabled = value,
                                    )
                                    store.savePhase6(phase6Settings)
                                }
                                4 -> {
                                    arcDockSettings = arcDockSettings.copy(
                                        arc = arcDockSettings.arc.copy(enabled = value),
                                        dock = arcDockSettings.dock.copy(enabled = value),
                                    )
                                    store.saveArcDock(arcDockSettings)
                                }
                                else -> Unit
                            }
                        },
                    )
                }

                PermissionsCard(
                    cornerRadius = cornerRadius,
                    onClick = { showPermissions = true },
                )

                AppearanceCard(
                    accent = accent,
                    useMaterialYou = useMaterialYou,
                    onMaterialYouChange = {
                        useMaterialYou = it
                        store.saveUseMaterialYou(it)
                    },
                    onAccentChange = {
                        accent = it
                        useMaterialYou = false
                        store.saveUseMaterialYou(false)
                        store.saveAccentColor(it.toArgb().toLong())
                    },
                    cornerRadius = cornerRadius,
                    onCornerRadiusChange = {
                        cornerRadius = it
                        store.saveCornerRadius(it)
                    },
                )

                BackupCard(
                    cornerRadius = cornerRadius,
                    onExport = {
                        exportLauncher.launch("orbit-touch-parametres.json")
                    },
                    onImport = {
                        importLauncher.launch(
                            arrayOf("application/json", "text/plain", "*/*"),
                        )
                    },
                )

                AboutCard(cornerRadius = cornerRadius)

                Text(
                    text = stringResource(R.string.phase_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            pendingImport?.let { result ->
                AlertDialog(
                    onDismissRequest = { pendingImport = null },
                    title = { Text("Importer cette sauvegarde ?") },
                    text = {
                        Text(
                            buildString {
                                append("Les réglages actuels (gestes, boutons, zones, widgets, arc, dock, ")
                                append("Smart Island, animations, apparence) seront ")
                                append("remplacés par ceux du fichier.")
                                result.appVersion?.let {
                                    append("\n\nVersion d'origine : $it")
                                }
                                result.exportedAt?.let {
                                    append("\nExportée le : $it")
                                }
                                if (result.fileShortcutCount > 0) {
                                    append(
                                        "\n\nAttention : ${result.fileShortcutCount} " +
                                            "raccourci(s) vers un fichier : après " +
                                            "restauration, il peut falloir " +
                                            "rechoisir le fichier, car la " +
                                            "permission d'accès n'est pas " +
                                            "transférable.",
                                    )
                                }
                            },
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                val data = result.data
                                gestureSettings = data.gestures
                                floatingSettings = data.floating
                                islandSettings = data.island
                                phase6Settings = data.phase6
                                arcDockSettings = data.arcDock
                                accent = Color(data.accentArgb.toInt())
                                cornerRadius = data.cornerRadius
                                useMaterialYou = data.useMaterialYou
                                store.saveGestures(data.gestures)
                                store.saveFloating(data.floating)
                                store.saveIsland(data.island)
                                store.savePhase6(data.phase6)
                                store.saveArcDock(data.arcDock)
                                store.saveAccentColor(data.accentArgb)
                                store.saveCornerRadius(data.cornerRadius)
                                store.saveUseMaterialYou(data.useMaterialYou)
                                pendingImport = null
                                Toast.makeText(
                                    context,
                                    "Paramètres importés",
                                    Toast.LENGTH_LONG,
                                ).show()
                            },
                        ) { Text("Importer et remplacer") }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { pendingImport = null }) {
                            Text("Annuler")
                        }
                    },
                )
            }
            backupError?.let { message ->
                AlertDialog(
                    onDismissRequest = { backupError = null },
                    title = { Text("Import impossible") },
                    text = { Text(message) },
                    confirmButton = {
                        Button(onClick = { backupError = null }) { Text("Compris") }
                    },
                )
            }
        }
    }
}

@Composable
private fun FeatureCard(
    feature: Feature,
    checked: Boolean,
    cornerRadius: Float,
    onClick: (() -> Unit)?,
    onCheckedChange: (Boolean) -> Unit,
) {
    val title = stringResource(feature.title)
    Card(
        shape = RoundedCornerShape(cornerRadius.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics {
                            role = Role.Button
                            contentDescription = "Ouvrir les réglages : $title"
                        }
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(feature.icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(feature.subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (onClick != null) {
                        "Toucher pour ouvrir les réglages"
                    } else {
                        "Toucher pour ouvrir les réglages"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onClick != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Switch(checked = checked, onCheckedChange = onCheckedChange)
                    Text(
                        text = if (checked) "Activé" else "Désactivé",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "›",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Text(
                    text = "Phase 4",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}


@Composable
private fun PermissionsCard(cornerRadius: Float, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(cornerRadius.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                role = Role.Button
                contentDescription = "Ouvrir le menu des autorisations"
            }
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_permissions),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Autorisations",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Superposition, accessibilité, notifications, " +
                        "relance automatique, paramètres restreints…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Toucher pour ouvrir le menu",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "›",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun BackupCard(
    cornerRadius: Float,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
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
        ) {
            Text(
                text = "Sauvegarde des paramètres",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Export et import manuels, uniquement quand vous le " +
                    "demandez : aucune sauvegarde automatique. Le fichier " +
                    "JSON reste compatible entre versions ; les raccourcis " +
                    "vers un fichier peuvent exiger de rechoisir le fichier " +
                    "après restauration.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onExport, modifier = Modifier.weight(1f)) {
                    Text("Exporter")
                }
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) {
                    Text("Importer")
                }
            }
        }
    }
}

@Composable
private fun AppearanceCard(
    accent: Color,
    useMaterialYou: Boolean,
    onMaterialYouChange: (Boolean) -> Unit,
    onAccentChange: (Color) -> Unit,
    cornerRadius: Float,
    onCornerRadiusChange: (Float) -> Unit,
) {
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
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_palette),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.appearance),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            SwitchRow(
                title = "Material You",
                subtitle = "Couleurs dynamiques du fond d'écran (Android 12+)",
                checked = useMaterialYou,
                onCheckedChange = onMaterialYouChange,
            )
            ColorChoiceRow(
                title = stringResource(R.string.accent_color),
                selectedArgb = accent.toArgb().toLong() and 0xFFFFFFFFL,
                defaultLabel = null,
                onSelect = { onAccentChange(Color(it.toInt())) },
            )

            Text(
                text = stringResource(R.string.corner_radius),
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = cornerRadius,
                onValueChange = onCornerRadiusChange,
                valueRange = 12f..40f,
            )
        }
    }
}


@Composable
private fun AboutCard(cornerRadius: Float) {
    val context = LocalContext.current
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
        ) {
            Text(
                text = "À propos et crédits open source",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Orbit Touch — Attention : Code généré par IA. " +
                    "Licence GPL-3.0.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "La Smart Island d'Orbit Touch est inspirée du design " +
                    "et des interactions de Smart Island, application open " +
                    "source d'Animesh Gupta (agupta07505), sous licence " +
                    "GPL-3.0 : pilule autour du poinçon, bannière et carte " +
                    "déployée, bulle secondaire, widgets de repos, gestes " +
                    "et préréglages. Le code d'Orbit Touch est une " +
                    "réécriture adaptée, sans dépendance à Smart Island.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(
                                    "https://github.com/agupta07505/SmartIsland",
                                ),
                            ),
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Smart Island sur GitHub (GPL-3.0)",
                    maxLines = 1, softWrap = false,
                )
            }
            Text(
                text = "Icônes dérivées de Material Symbols (Apache-2.0). " +
                    "Dépendances open source listées dans le dépôt " +
                    "(docs/DEPENDENCIES.md).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
