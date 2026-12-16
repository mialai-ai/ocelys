// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.service.OrbitAccessibilityService

/**
 * Menu de configuration des autorisations.
 *
 * Chaque autorisation réellement utilisée par l'application est listée
 * avec son état lu en direct (à l'ouverture, au retour dans l'app via
 * [resumeTick], ou via le bouton Actualiser), une explication courte et
 * un bouton qui ouvre le bon écran système. Aucune demande n'est lancée
 * automatiquement : tout part d'un appui explicite.
 *
 * Deux états ne sont pas lisibles par Android et sont affichés comme
 * « À vérifier », jamais comme accordés : la relance automatique des
 * constructeurs (MIUI…) et les paramètres restreints.
 */
private enum class PermissionState { GRANTED, MISSING, UNKNOWN, AUTOMATIC }

@Composable
fun PermissionsScreen(
    cornerRadius: Float,
    resumeTick: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    val tick = resumeTick * 1000 + localTick

    val overlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val accessibilityGranted = remember(tick) { isAccessibilityEnabled(context) }
    val notificationsGranted = remember(tick) { isNotificationAccessGranted(context) }
    val calendarGranted = remember(tick) {
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
            PackageManager.PERMISSION_GRANTED
    }
    val writeSettingsGranted = remember(tick) { Settings.System.canWrite(context) }
    val dndGranted = remember(tick) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager?.isNotificationPolicyAccessGranted == true
    }
    val batteryGranted = remember(tick) {
        val power = context.getSystemService(PowerManager::class.java)
        power?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { localTick++ }

    val checkable = listOf(
        overlayGranted, accessibilityGranted, notificationsGranted,
        calendarGranted, writeSettingsGranted, dndGranted, batteryGranted,
    )
    val grantedCount = checkable.count { it }

    fun open(intent: Intent, fallback: Intent? = null, failureMessage: String? = null) {
        val opened = runCatching { context.startActivity(intent) }.isSuccess
        if (!opened) {
            val fallbackOpened = fallback != null &&
                runCatching { context.startActivity(fallback) }.isSuccess
            if (!fallbackOpened && failureMessage != null) {
                Toast.makeText(context, failureMessage, Toast.LENGTH_LONG).show()
            }
        }
    }

    fun appDetailsIntent() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Autorisations",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$grantedCount sur ${checkable.size} autorisations " +
                        "vérifiables accordées. Rien n'est demandé sans " +
                        "votre appui, et chaque autorisation ne sert qu'à " +
                        "la fonction indiquée.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onBack) { Text("Retour") }
        }
        OutlinedButton(
            onClick = { localTick++ },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Actualiser les états") }

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Affichage par-dessus les applications",
            state = stateOf(overlayGranted),
            why = "Indispensable pour les zones de gestes, boutons " +
                "flottants, zones libres, widgets, arc, dock et la " +
                "Smart Island.",
            buttonText = if (overlayGranted) "Gérer" else "Autoriser",
            onClick = {
                open(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    fallback = appDetailsIntent(),
                    failureMessage = "Écran introuvable : ouvrez les infos " +
                        "de l'application, puis « Afficher par-dessus ».",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Service d'accessibilité Orbit Touch",
            state = stateOf(accessibilityGranted),
            why = "Exécute les actions des gestes (retour, accueil…) et " +
                "détecte l'application au premier plan. Le contenu de " +
                "l'écran n'est jamais lu.",
            buttonText = if (accessibilityGranted) "Gérer" else "Activer",
            onClick = {
                open(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                    fallback = appDetailsIntent(),
                    failureMessage = "Écran d'accessibilité introuvable " +
                        "sur cet appareil.",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Accès aux notifications (Smart Island)",
            state = stateOf(notificationsGranted),
            why = "Uniquement pour les modules média et notifications " +
                "de l'île, filtrés par les applications que vous " +
                "choisissez. Contenu en mémoire seulement.",
            buttonText = if (notificationsGranted) "Gérer" else "Autoriser",
            onClick = {
                open(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
                    fallback = appDetailsIntent(),
                    failureMessage = "Écran d'accès aux notifications " +
                        "introuvable sur cet appareil.",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Calendrier (widget agenda)",
            state = stateOf(calendarGranted),
            why = "Opt-in : lecture locale des événements du jour pour " +
                "le widget agenda, seulement si vous l'utilisez.",
            buttonText = if (calendarGranted) "Gérer" else "Demander",
            onClick = {
                if (calendarGranted) {
                    open(appDetailsIntent())
                } else {
                    calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                }
            },
            secondaryButtonText = if (calendarGranted) {
                null
            } else {
                "Infos de l'application"
            },
            onSecondaryClick = { open(appDetailsIntent()) },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Modifier les réglages système",
            state = stateOf(writeSettingsGranted),
            why = "Pour les curseurs de luminosité et l'action rotation " +
                "automatique. Sans elle, ces actions ouvrent cet écran.",
            buttonText = if (writeSettingsGranted) "Gérer" else "Autoriser",
            onClick = {
                open(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    fallback = appDetailsIntent(),
                    failureMessage = "Écran introuvable : cherchez " +
                        "« Modifier les paramètres système » dans les " +
                        "réglages spéciaux.",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Ne pas déranger",
            state = stateOf(dndGranted),
            why = "Pour l'action « ne pas déranger » assignable aux " +
                "gestes, boutons et menus.",
            buttonText = if (dndGranted) "Gérer" else "Autoriser",
            onClick = {
                open(
                    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                    fallback = appDetailsIntent(),
                    failureMessage = "Écran introuvable : cherchez " +
                        "« Accès Ne pas déranger » dans les réglages " +
                        "spéciaux.",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Batterie : sans restriction",
            state = stateOf(batteryGranted),
            why = "Évite qu'Android ou MIUI arrête le service en " +
                "arrière-plan, ce qui couperait gestes, boutons et île.",
            buttonText = if (batteryGranted) "Gérer" else "Autoriser",
            onClick = {
                open(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${context.packageName}"),
                    ),
                    fallback = Intent(
                        Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                    ),
                    failureMessage = "Écran introuvable : cherchez " +
                        "« Optimisation de la batterie » dans les réglages.",
                )
            },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Relance automatique (démarrage)",
            state = PermissionState.UNKNOWN,
            why = "Sur MIUI et d'autres surcouches, autorise Orbit Touch " +
                "à redémarrer tout seul après un redémarrage du " +
                "téléphone. Android ne permet pas de lire cet état : " +
                "vérifiez-le dans l'écran qui s'ouvre.",
            buttonText = "Ouvrir la relance automatique",
            onClick = {
                if (!openAutostartSettings(context)) {
                    open(
                        appDetailsIntent(),
                        failureMessage = "Écran de relance automatique " +
                            "introuvable : cherchez « Démarrage " +
                            "automatique » dans les réglages de sécurité.",
                    )
                    Toast.makeText(
                        context,
                        "Cherchez « Démarrage automatique » pour " +
                            "Orbit Touch.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        )

        RestrictedSettingsEntry(
            cornerRadius = cornerRadius,
            onOpenAppInfo = { open(appDetailsIntent()) },
        )

        PermissionEntry(
            cornerRadius = cornerRadius,
            title = "Autorisations automatiques",
            state = PermissionState.AUTOMATIC,
            why = "Vibration (retours tactiles) et état Wi-Fi / " +
                "connexion (animations d'événements de l'île) sont des " +
                "permissions normales, accordées à l'installation. " +
                "Aucune permission Internet n'est déclarée. Les " +
                "raccourcis vers un fichier n'accèdent qu'au fichier " +
                "que vous choisissez dans le sélecteur du système.",
            buttonText = null,
            onClick = {},
        )
    }
}

private fun stateOf(granted: Boolean) =
    if (granted) PermissionState.GRANTED else PermissionState.MISSING

@Composable
private fun PermissionEntry(
    cornerRadius: Float,
    title: String,
    state: PermissionState,
    why: String,
    buttonText: String?,
    onClick: () -> Unit,
    secondaryButtonText: String? = null,
    onSecondaryClick: () -> Unit = {},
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatePill(state)
            }
            Text(
                text = why,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (buttonText != null) {
                if (secondaryButtonText != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onClick, modifier = Modifier.weight(1f)) {
                            Text(buttonText, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                secondaryButtonText,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                } else if (state == PermissionState.GRANTED) {
                    OutlinedButton(
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(buttonText, maxLines = 1, softWrap = false) }
                } else {
                    Button(
                        onClick = onClick,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(buttonText, maxLines = 1, softWrap = false) }
                }
            }
        }
    }
}

@Composable
private fun RestrictedSettingsEntry(
    cornerRadius: Float,
    onOpenAppInfo: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Paramètres restreints",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                StatePill(PermissionState.UNKNOWN)
            }
            Text(
                text = "Sur Android 13, les applications installées hors " +
                    "Play Store voient l'accessibilité et l'accès aux " +
                    "notifications bloqués tant que les paramètres " +
                    "restreints ne sont pas autorisés. Android ne " +
                    "permet ni de lire cet état ni d'ouvrir directement " +
                    "l'option : suivez ces étapes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            listOf(
                "1. Touchez le bouton ci-dessous : la fiche " +
                    "« Infos sur l'application » d'Orbit Touch s'ouvre.",
                "2. Touchez le menu ⋮ en haut à droite.",
                "3. Choisissez « Autoriser les paramètres " +
                    "restreints » et confirmez (code ou empreinte " +
                    "demandés).",
                "4. Revenez ici, puis activez l'accessibilité et " +
                    "l'accès aux notifications ci-dessus.",
            ).forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onOpenAppInfo,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "Ouvrir les infos d'Orbit Touch",
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun StatePill(state: PermissionState) {
    val (label, container, content) = when (state) {
        PermissionState.GRANTED -> Triple(
            "✓ Accordée",
            Color(0xFF1B5E20).copy(alpha = 0.85f),
            Color.White,
        )
        PermissionState.MISSING -> Triple(
            "! À accorder",
            MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onError,
        )
        PermissionState.UNKNOWN -> Triple(
            "? À vérifier",
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PermissionState.AUTOMATIC -> Triple(
            "✓ Automatique",
            Color(0xFF1B5E20).copy(alpha = 0.85f),
            Color.White,
        )
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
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

private fun isNotificationAccessGranted(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    ) ?: return false
    return enabled.split(':').any { entry ->
        entry.startsWith("${context.packageName}/")
    }
}

/**
 * Écrans de relance automatique des principaux constructeurs, MIUI en
 * premier (Redmi de test). Aucun n'est garanti : on essaie dans l'ordre
 * et l'appelant retombe sur les infos de l'application si tout échoue.
 */
private fun openAutostartSettings(context: Context): Boolean {
    val candidates = listOf(
        // Xiaomi / MIUI
        "com.miui.securitycenter" to
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.miui.securitycenter" to
            "com.miui.permcenter.permissions.PermissionsEditorActivity",
        // Oppo / ColorOS
        "com.coloros.safecenter" to
            "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oppo.safe" to
            "com.oppo.safe.permission.startup.StartupAppListActivity",
        // Vivo / iQOO
        "com.vivo.permissionmanager" to
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to
            "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        // Huawei / Honor
        "com.huawei.systemmanager" to
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.huawei.systemmanager" to
            "com.huawei.systemmanager.optimize.process.ProtectActivity",
        // Samsung
        "com.samsung.android.lool" to
            "com.samsung.android.sm.ui.battery.BatteryActivity",
        // Asus
        "com.asus.mobilemanager" to
            "com.asus.mobilemanager.autostart.AutoStartActivity",
        // Letv
        "com.letv.android.letvsafe" to
            "com.letv.android.letvsafe.AutobootManageActivity",
    )
    for ((pkg, activity) in candidates) {
        val intent = Intent().setComponent(ComponentName(pkg, activity))
        if (pkg == "com.miui.securitycenter" &&
            activity.endsWith("PermissionsEditorActivity")
        ) {
            intent.putExtra("extra_pkgname", context.packageName)
        }
        if (runCatching { context.startActivity(intent) }.isSuccess) {
            return true
        }
    }
    return false
}
