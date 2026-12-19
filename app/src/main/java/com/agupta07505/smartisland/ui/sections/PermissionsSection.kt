/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Ocelys refonte (1.0.0-refonte.3) : menu Autorisations fusionné —
 * l'écran Autorisations d'Orbit Touch 0.9.0 (états en direct revérifiés à
 * la reprise, relance automatique MIUI, paramètres restreints Android 13,
 * explication de chaque autorisation) fusionné avec les cartes du clone,
 * adapté aux permissions réelles du manifeste. Projet indépendant.
 * Attention : Code généré par IA
 */

package com.agupta07505.smartisland.ui.sections

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.ui.PermissionCard
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.StatusBadgePill
import com.agupta07505.smartisland.ui.components.TonalIconBadge
import com.agupta07505.smartisland.ui.isBatteryOptimizationIgnored
import com.agupta07505.smartisland.ui.isBluetoothConnectPermissionGranted
import com.agupta07505.smartisland.ui.isNotificationListenerEnabled
import com.agupta07505.smartisland.ui.semanticColors
import com.agupta07505.smartisland.util.CalendarReader
import com.agupta07505.smartisland.util.DndModeReader
import com.agupta07505.smartisland.util.OemAutostartUtil
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import com.agupta07505.smartisland.util.safeStartActivity

/**
 * Menu Autorisations unique de la refonte.
 *
 * Chaque autorisation réellement déclarée au manifeste et utilisée est
 * listée avec son état lu en direct (à l'ouverture, au retour dans l'app
 * via ON_RESUME, ou via le bouton Actualiser), une explication de son
 * usage et un bouton qui ouvre le bon écran système. Aucune demande
 * n'est lancée automatiquement.
 *
 * Deux états ne sont pas lisibles par Android et sont affichés « À
 * vérifier », jamais comme accordés : la relance automatique des
 * constructeurs (MIUI…) et les paramètres restreints.
 *
 * [overlayGranted] est l'état du service d'accessibilité tenu par
 * l'écran d'accueil (nom historique du clone) ; l'état est relu ici en
 * direct à chaque reprise.
 */
@Composable
fun PermissionsSection(
    overlayGranted: Boolean,
    notificationGranted: Boolean,
    batteryIgnored: Boolean = false,
    bluetoothGranted: Boolean = false,
    onOverlayClick: () -> Unit,
    onNotificationClick: () -> Unit,
    onBatteryClick: () -> Unit,
    onBluetoothClick: () -> Unit = {},
    onRefreshPermissions: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }

    // Re-check every state when coming back from a system settings screen
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tick++
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accessibilityGranted = remember(tick, overlayGranted) {
        context.isOverlayAccessibilityServiceEnabled()
    }
    val drawOverlayGranted = remember(tick) { Settings.canDrawOverlays(context) }
    val listenerGranted = remember(tick, notificationGranted) {
        isNotificationListenerEnabled(context)
    }
    val postNotificationsGranted = remember(tick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
    }
    val bluetoothConnectGranted = remember(tick, bluetoothGranted) {
        isBluetoothConnectPermissionGranted(context)
    }
    val calendarGranted = remember(tick) { CalendarReader.hasPermission(context) }
    val writeSettingsGranted = remember(tick) { Settings.System.canWrite(context) }
    val dndGranted = remember(tick) { DndModeReader.hasPolicyAccess(context) }
    val batteryGranted = remember(tick, batteryIgnored) {
        isBatteryOptimizationIgnored(context)
    }

    val checkable = listOf(
        accessibilityGranted, drawOverlayGranted, listenerGranted,
        postNotificationsGranted, bluetoothConnectGranted, calendarGranted,
        writeSettingsGranted, dndGranted, batteryGranted
    )

    val postNotificationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }
    val calendarLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { tick++ }

    fun appDetailsIntent() = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}")
    )

    fun open(intent: Intent) {
        val opened = context.safeStartActivity(intent, errorMessage = null) ||
            context.safeStartActivity(appDetailsIntent(), errorMessage = null)
        if (!opened) {
            context.showToast(context.getString(R.string.perm_open_failed), long = true)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(
                        R.string.perm_summary_count,
                        checkable.count { it }, checkable.size
                    )
                )
                SettingsDescription(stringResource(R.string.perm_summary_desc))
                OutlinedButton(
                    onClick = {
                        tick++
                        onRefreshPermissions()
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.perm_refresh),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // BUG-048 : pourquoi il n'y a plus de notification permanente.
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(R.string.perm_no_foreground_title)
                )
                SettingsDescription(
                    stringResource(R.string.perm_no_foreground_desc)
                )
            }
        }

        PermissionCard(
            title = stringResource(R.string.perm_accessibility_title),
            description = stringResource(R.string.perm_accessibility_desc),
            granted = accessibilityGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = onOverlayClick
        )

        PermissionCard(
            title = stringResource(R.string.perm_overlay_title),
            description = stringResource(R.string.perm_overlay_desc),
            granted = drawOverlayGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                open(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_notification_title),
            description = stringResource(R.string.perm_notification_desc),
            granted = listenerGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = onNotificationClick
        )

        PermissionCard(
            title = stringResource(R.string.perm_post_notifications_title),
            description = stringResource(R.string.perm_post_notifications_desc),
            granted = postNotificationsGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                if (postNotificationsGranted ||
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                ) {
                    open(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        }
                    )
                } else {
                    postNotificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_bluetooth_title),
            description = stringResource(R.string.perm_bluetooth_desc),
            granted = bluetoothConnectGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                if (bluetoothConnectGranted) open(appDetailsIntent()) else onBluetoothClick()
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_calendar_title),
            description = stringResource(R.string.perm_calendar_desc),
            granted = calendarGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                if (calendarGranted) {
                    open(appDetailsIntent())
                } else {
                    calendarLauncher.launch(Manifest.permission.READ_CALENDAR)
                }
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_write_settings_title),
            description = stringResource(R.string.perm_write_settings_desc),
            granted = writeSettingsGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                open(
                    Intent(
                        Settings.ACTION_MANAGE_WRITE_SETTINGS,
                        Uri.parse("package:${context.packageName}")
                    )
                )
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_dnd_title),
            description = stringResource(R.string.perm_dnd_desc),
            granted = dndGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = {
                open(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            }
        )

        PermissionCard(
            title = stringResource(R.string.perm_battery_title),
            description = stringResource(R.string.perm_battery_desc),
            granted = batteryGranted,
            buttonText = stringResource(R.string.btn_grant),
            onClick = onBatteryClick
        )

        UnknownStateCard(
            icon = Icons.Rounded.Build,
            title = stringResource(R.string.perm_oem_autostart_title),
            description = stringResource(R.string.perm_autostart_unknown_desc),
            buttonText = stringResource(R.string.perm_btn_fix_kills),
            onClick = {
                if (!OemAutostartUtil.openAutostartSettings(context)) {
                    open(appDetailsIntent())
                }
            }
        )

        UnknownStateCard(
            icon = Icons.Rounded.HelpOutline,
            title = stringResource(R.string.perm_restricted_title),
            description = stringResource(R.string.perm_restricted_desc) + "\n\n" +
                stringResource(R.string.perm_restricted_steps),
            buttonText = stringResource(R.string.perm_restricted_button),
            onClick = { open(appDetailsIntent()) }
        )

        UnknownStateCard(
            icon = Icons.Rounded.VisibilityOff,
            title = stringResource(R.string.perm_overlay_warning_title),
            description = stringResource(R.string.perm_overlay_warning_desc),
            buttonText = stringResource(R.string.perm_btn_hide_alert),
            onClick = {
                open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, "android")
                    }
                )
            }
        )

        UnknownStateCard(
            icon = Icons.Rounded.CheckCircle,
            title = stringResource(R.string.perm_automatic_title),
            description = stringResource(R.string.perm_automatic_desc),
            buttonText = null,
            automatic = true,
            onClick = {}
        )
    }
}

/** Carte dont l'état n'est pas lisible par Android : « À vérifier ». */
@Composable
private fun UnknownStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    buttonText: String?,
    automatic: Boolean = false,
    onClick: () -> Unit
) {
    val semantic = MaterialTheme.semanticColors
    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TonalIconBadge(
                    icon = icon,
                    tint = if (automatic) semantic.success
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = if (automatic) semantic.successContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusBadgePill(
                        text = stringResource(
                            if (automatic) R.string.perm_status_automatic
                            else R.string.perm_status_unknown
                        ),
                        containerColor = if (automatic) semantic.successContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (automatic) semantic.onSuccessContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        dotColor = if (automatic) semantic.success
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (buttonText != null) {
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onClick,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = buttonText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            SettingsDescription(description)
        }
    }
}
