// Attention : Code généré par IA
package dev.miai.orbittouch

import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import dev.miai.orbittouch.data.SettingsStore
import dev.miai.orbittouch.ui.FloatingScreen
import dev.miai.orbittouch.ui.GesturesScreen

private data class Feature(
    @DrawableRes val icon: Int,
    @StringRes val title: Int,
    @StringRes val subtitle: Int,
)

private val features = listOf(
    Feature(R.drawable.ic_gestures, R.string.feature_gestures, R.string.feature_gestures_sub),
    Feature(R.drawable.ic_island, R.string.feature_island, R.string.feature_island_sub),
    Feature(R.drawable.ic_floating, R.string.feature_floating, R.string.feature_floating_sub),
)

private val accentColors = listOf(
    Color(0xFF6750A4),
    Color(0xFF0E7C86),
    Color(0xFFC2185B),
    Color(0xFFE65100),
    Color(0xFF1565C0),
)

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
        mutableStateOf(Color(store.loadAccentColor(accentColors.first().toArgb().toLong()).toInt()))
    }
    var cornerRadius by remember { mutableFloatStateOf(store.loadCornerRadius(28f)) }
    var gestureSettings by remember { mutableStateOf(store.loadGestures()) }
    var floatingSettings by remember { mutableStateOf(store.loadFloating()) }
    var showGestures by remember { mutableStateOf(false) }
    var showFloating by remember { mutableStateOf(false) }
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
        }
    }
    DisposableEffect(store) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key.startsWith("floating")) {
                val loaded = store.loadFloating()
                if (loaded != floatingSettings) floatingSettings = loaded
            }
        }
        store.addListener(listener)
        onDispose { store.removeListener(listener) }
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(primary = accent, primaryContainer = accent.copy(alpha = 0.35f))
    } else {
        lightColorScheme(primary = accent, primaryContainer = accent.copy(alpha = 0.15f))
    }

    MaterialTheme(colorScheme = colorScheme) {
        Surface(modifier = Modifier.fillMaxSize()) {
            if (showGestures) {
                BackHandler { showGestures = false }
                GesturesScreen(
                    settings = gestureSettings,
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
                        2 -> floatingSettings.enabled
                        else -> false
                    }
                    FeatureCard(
                        feature = feature,
                        checked = checked,
                        cornerRadius = cornerRadius,
                        onClick = when (index) {
                            0 -> ({ showGestures = true })
                            2 -> ({ showFloating = true })
                            else -> null
                        },
                        onCheckedChange = { value ->
                            when (index) {
                                0 -> {
                                    gestureSettings = gestureSettings.copy(enabled = value)
                                    store.saveGestures(gestureSettings)
                                }
                                2 -> {
                                    floatingSettings = floatingSettings.copy(enabled = value)
                                    store.saveFloating(floatingSettings)
                                }
                                else -> Unit // Smart Island : phase suivante
                            }
                        },
                    )
                }

                AppearanceCard(
                    accent = accent,
                    onAccentChange = {
                        accent = it
                        store.saveAccentColor(it.toArgb().toLong())
                    },
                    cornerRadius = cornerRadius,
                    onCornerRadiusChange = {
                        cornerRadius = it
                        store.saveCornerRadius(it)
                    },
                )

                Text(
                    text = stringResource(R.string.phase_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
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
                        "Bientôt disponible (phase suivante)"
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
private fun AppearanceCard(
    accent: Color,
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

            Text(
                text = stringResource(R.string.accent_color),
                style = MaterialTheme.typography.labelLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                accentColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = 3.dp,
                                color = if (color == accent) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    Color.Transparent
                                },
                                shape = CircleShape,
                            )
                            .clickable { onAccentChange(color) },
                    )
                }
            }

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
