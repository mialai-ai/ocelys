/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-024 : après un arrêt d'urgence, le bouton de réactivation
 * n'existait qu'au fond de Macros et panneaux et dans le diagnostic
 * des démonstrations — pas assez visible. Ce bandeau s'affiche en
 * haut de l'accueil et de chaque écran de réglages tant que les
 * overlays sont coupés, avec un gros bouton qui réactive tout
 * (île, gestes de bord, éléments, épingles).
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled

@Composable
internal fun EmergencyStoppedBanner() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { EmergencyStop.isStopped(context) }
    val stopped by EmergencyStop.stopped.collectAsStateWithLifecycle()
    if (!stopped) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.emergency_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = stringResource(R.string.emergency_banner_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = { EmergencyStop.requestReactivate(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.emergency_reactivate),
                    modifier = Modifier.padding(start = 8.dp),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * BUG-052 : après un crash, l'accueil disait « Actif » alors que
 * le système n'avait pas relié le service : ni île ni gestes.
 * Ce bandeau s'affiche tant que l'accessibilité est activée dans
 * les réglages mais que le service n'est pas réellement relié.
 * Reprise automatique bornée au retour dans l'app, bouton de
 * relance visible, et accès direct aux réglages d'accessibilité
 * si MIUI refuse toujours (désactiver/réactiver y est parfois
 * nécessaire, dit franchement).
 */
@Composable
internal fun ServiceRecoveryBanner() {
    val context = LocalContext.current
    val connected by com.agupta07505.smartisland.service
        .SmartIslandOverlayService.connectedFlow
        .collectAsStateWithLifecycle()
    var enabledInSettings by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(
context.isOverlayAccessibilityServiceEnabled()
        )
    }
    LaunchedEffect(connected) {
        if (!connected) {
enabledInSettings = context.isOverlayAccessibilityServiceEnabled()
            if (enabledInSettings) {
                com.agupta07505.smartisland.service.SystemServiceRecovery
                    .requestRecovery(context)
            }
            // Revérifie l'activation au retour des réglages système,
            // seulement tant que le bandeau peut être visible.
            while (!com.agupta07505.smartisland.service
                    .SmartIslandOverlayService.isSystemConnected
            ) {
                kotlinx.coroutines.delay(2_000L)
enabledInSettings = context.isOverlayAccessibilityServiceEnabled()
            }
        }
    }
    if (connected || !enabledInSettings) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(28.dp)
                )
                Text(
                    text = stringResource(R.string.recovery_banner_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = stringResource(R.string.recovery_banner_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = {
                    com.agupta07505.smartisland.service.SystemServiceRecovery
                        .requestRecovery(context, force = true)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.recovery_relaunch),
                    modifier = Modifier.padding(start = 8.dp),
                    fontWeight = FontWeight.Bold
                )
            }
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings
                                    .ACTION_ACCESSIBILITY_SETTINGS
                            ).addFlags(
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                            )
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.recovery_open_accessibility))
            }
        }
    }
}
