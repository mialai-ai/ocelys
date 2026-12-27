/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-005 (tactile totalement bloqué) : test/diagnostic du raccourci
 * d'urgence dans l'onglet Démonstrations, touches physiques en direct.
 * Séquence choisie par Miai : Volume haut, bas répété trois fois en 15 s maximum,
 * sans rapidité. L'ancien maintien haut+bas ouvrait le menu
 * d'accessibilité du système : abandonné.
 */
package com.agupta07505.smartisland.ui.sections

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EmergencySequence
import com.agupta07505.smartisland.data.EmergencyStop
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencyDiagnosticCard() {
    val context = LocalContext.current
    val stopped by EmergencyStop.stopped.collectAsStateWithLifecycle()
    val diagnostic by EmergencyStop.diagnostic.collectAsStateWithLifecycle()
    val sequence by EmergencyStop.sequence.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { EmergencyStop.isStopped(context) }
    val serviceEnabled = context.isOverlayAccessibilityServiceEnabled()

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.emergency_title))
            SettingsDescription(stringResource(R.string.emergency_desc))
            SettingsDescription(
                stringResource(
                    R.string.emergency_diag_service,
                    if (serviceEnabled) {
                        stringResource(R.string.emergency_diag_on)
                    } else {
                        stringResource(R.string.emergency_diag_off)
                    },
                    if (diagnostic.serviceConnected) {
                        stringResource(R.string.emergency_diag_on)
                    } else {
                        stringResource(R.string.emergency_diag_off)
                    },
                    if (diagnostic.filterKeyEventsActive) {
                        stringResource(R.string.emergency_diag_on)
                    } else {
                        stringResource(R.string.emergency_diag_off)
                    }
                )
            )
            SettingsDescription(
                stringResource(
                    R.string.emergency_diag_keys,
                    if (diagnostic.volumeUpPressed) "●" else "○",
                    if (diagnostic.volumeDownPressed) "●" else "○",
                    diagnostic.sequenceProgress,
                    diagnostic.sequenceTarget
                )
            )
            if (diagnostic.lastKeyAtMs > 0L) {
                SettingsDescription(
                    stringResource(
                        R.string.emergency_diag_last,
                        diagnostic.lastKeyLabel,
                        SimpleDateFormat("HH:mm:ss", Locale.FRENCH)
                            .format(Date(diagnostic.lastKeyAtMs))
                    )
                )
            } else {
                SettingsDescription(stringResource(R.string.emergency_diag_none))
            }
            if (diagnostic.lastTriggerAtMs > 0L) {
                SettingsDescription(
                    stringResource(
                        R.string.emergency_diag_triggered,
                        SimpleDateFormat("HH:mm:ss", Locale.FRENCH)
                            .format(Date(diagnostic.lastTriggerAtMs))
                    )
                )
            }
            SettingsGroupTitle(stringResource(R.string.emergency_sequence_title))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    EmergencySequence.Alternating to R.string.emergency_seq_alternating,
                    EmergencySequence.TripleDown to R.string.emergency_seq_triple,
                    EmergencySequence.HoldDown to R.string.emergency_seq_hold
                ).forEach { (candidate, labelRes) ->
                    FilterChip(
                        selected = sequence == candidate,
                        onClick = { EmergencyStop.setSequence(context, candidate) },
                        label = { Text(stringResource(labelRes)) }
                    )
                }
            }
            if (stopped) {
                SettingsDescription(stringResource(R.string.emergency_stopped))
            }
            Button(
                onClick = { EmergencyStop.requestTestStop(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.emergency_test_stop)) }
            OutlinedButton(
                onClick = { EmergencyStop.requestReactivate(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.emergency_reactivate)) }
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.emergency_open_accessibility)) }
            SettingsDescription(stringResource(R.string.emergency_diag_help))
        }
    }
}
