/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages compteur de pas (#29) : explication avant la demande
 * Android, activation seulement si la permission est accordée,
 * emplacements et coches séparés, objectif réglable. Capteur
 * absent ou permission refusée : message clair, rien d'estimé.
 */

package com.agupta07505.smartisland.ui.sections

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.StepAvailability
import com.agupta07505.smartisland.model.StepContent
import com.agupta07505.smartisland.model.StepCounterSettings
import com.agupta07505.smartisland.model.StepSurface
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.service.StepCounterController
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun StepCounterCard(
    tools: ToolsSettings,
    update: (ToolsSettings) -> Unit
) {
    val context = LocalContext.current
    val settings = tools.stepCounter
    fun updateSteps(updated: StepCounterSettings) =
        update(tools.copy(stepCounter = updated))

    val hasSensor = remember { StepCounterController.hasSensor(context) }
    var permissionGranted by remember {
        mutableStateOf(StepCounterController.hasPermission(context))
    }
    var showExplanation by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val state by StepCounterController.state.collectAsStateWithLifecycle()

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        denied = !granted
        if (granted) {
            updateSteps(settings.copy(enabled = true))
        }
    }

    LaunchedEffect(settings.enabled) {
        permissionGranted = StepCounterController.hasPermission(context)
        StepCounterController.update(context, settings, screenOn = true)
    }

    if (showExplanation) {
        AlertDialog(
            onDismissRequest = { showExplanation = false },
            title = {
                Text(stringResource(R.string.step_counter_permission_title))
            },
            text = {
                Text(stringResource(R.string.step_counter_permission_desc))
            },
            confirmButton = {
                TextButton(onClick = {
                    showExplanation = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        launcher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        permissionGranted = true
                        updateSteps(settings.copy(enabled = true))
                    }
                }) {
                    Text(stringResource(R.string.step_counter_permission_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExplanation = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    CollapsibleCard(
        title = stringResource(R.string.step_counter_title),
        stateKey = "tools.stepCounter",
        searchKeyPrefix = "tools.stepCounter",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.step_counter_enable),
                subtitle = stringResource(R.string.step_counter_desc),
                checked = settings.enabled && permissionGranted && hasSensor,
                onCheckedChange = { wanted ->
                    if (!wanted) {
                        denied = false
                        updateSteps(settings.copy(enabled = false))
                    } else if (!hasSensor) {
                        // Message ci-dessous, aucun interrupteur forcé.
                        denied = false
                    } else if (permissionGranted) {
                        denied = false
                        updateSteps(settings.copy(enabled = true))
                    } else {
                        // Explication d'abord, demande Android ensuite.
                        showExplanation = true
                    }
                },
                searchKey = "tools.stepCounter"
            )
            when {
                !hasSensor -> SettingsDescription(
                    stringResource(R.string.step_counter_no_sensor)
                )
                denied || (settings.enabled && !permissionGranted) ->
                    SettingsDescription(
                        stringResource(R.string.step_counter_permission_denied)
                    )
                settings.enabled && state.availability ==
                    StepAvailability.Waiting -> SettingsDescription(
                    stringResource(R.string.step_counter_waiting)
                )
                settings.enabled && state.ready -> {
                    val fmt = NumberFormat.getIntegerInstance(Locale.FRENCH)
                    SettingsDescription(
                        stringResource(
                            R.string.step_counter_today_value,
                            fmt.format(state.todaySteps)
                        )
                    )
                }
            }
            if (settings.enabled && permissionGranted && hasSensor) {
                val diagnostic = when {
                    state.lastReadingAt <= 0L -> stringResource(
                        R.string.step_counter_diag_waiting
                    )
                    state.todaySteps == 0 -> stringResource(
                        R.string.step_counter_diag_zero,
                        java.text.SimpleDateFormat(
                            "HH:mm", Locale.FRENCH
                        ).format(java.util.Date(state.lastReadingAt))
                    )
                    else -> stringResource(
                        R.string.step_counter_diag_ok,
                        java.text.SimpleDateFormat(
                            "HH:mm:ss", Locale.FRENCH
                        ).format(java.util.Date(state.lastReadingAt))
                    )
                }
                SettingsDescription(diagnostic)
                SliderSettingItem(
                    label = stringResource(R.string.step_counter_goal),
                    value = settings.effectiveGoal.toFloat(),
                    range = StepCounterSettings.MIN_GOAL.toFloat()..
                        StepCounterSettings.MAX_GOAL.toFloat(),
                    onValueChange = {
                        updateSteps(
                            settings.copy(
                                dailyGoal = (it / 500f).toInt() * 500
                            )
                        )
                    },
                    suffix = " pas",
                    step = 500f
                )
                StepSurfaceBlock(
                    title = stringResource(R.string.step_counter_surface_panel),
                    subtitle = null,
                    settings = settings,
                    surface = StepSurface.Panel,
                    updateSteps = ::updateSteps
                )
                StepSurfaceBlock(
                    title = stringResource(R.string.step_counter_surface_stats),
                    subtitle = stringResource(
                        R.string.step_counter_surface_stats_desc
                    ),
                    settings = settings,
                    surface = StepSurface.StatsStrip,
                    updateSteps = ::updateSteps
                )
                StepSurfaceBlock(
                    title = stringResource(R.string.step_counter_surface_island),
                    subtitle = stringResource(
                        R.string.step_counter_surface_island_desc
                    ),
                    settings = settings,
                    surface = StepSurface.Island,
                    updateSteps = ::updateSteps
                )
                SettingsDescription(
                    stringResource(R.string.step_counter_note)
                )
            }
        }
    }
}

@Composable
private fun StepSurfaceBlock(
    title: String,
    subtitle: String?,
    settings: StepCounterSettings,
    surface: StepSurface,
    updateSteps: (StepCounterSettings) -> Unit
) {
    SettingsGroupTitle(title)
    if (subtitle != null) SettingsDescription(subtitle)
    AppSwitchRow(
        title = title,
        checked = settings.surfaceEnabled(surface),
        onCheckedChange = { updateSteps(settings.withSurface(surface, it)) }
    )
    if (settings.surfaceEnabled(surface)) {
        AppSwitchRow(
            title = stringResource(R.string.step_counter_content_today),
            checked = settings.contentEnabled(surface, StepContent.Today),
            onCheckedChange = {
                updateSteps(
                    settings.withContent(surface, StepContent.Today, it)
                )
            }
        )
        AppSwitchRow(
            title = stringResource(R.string.step_counter_content_goal),
            checked = settings.contentEnabled(surface, StepContent.Goal),
            onCheckedChange = {
                updateSteps(
                    settings.withContent(surface, StepContent.Goal, it)
                )
            }
        )
        AppSwitchRow(
            title = stringResource(R.string.step_counter_content_history),
            checked = settings.contentEnabled(surface, StepContent.History),
            onCheckedChange = {
                updateSteps(
                    settings.withContent(surface, StepContent.History, it)
                )
            }
        )
    }
}
