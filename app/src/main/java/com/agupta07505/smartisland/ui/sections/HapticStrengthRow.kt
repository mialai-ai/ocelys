/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.SegmentedOptionBar
import com.agupta07505.smartisland.ui.search.searchAnchor
import com.agupta07505.smartisland.util.HapticKind
import com.agupta07505.smartisland.util.HapticStrength
import com.agupta07505.smartisland.util.IslandHaptics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun HapticStrengthRow(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(Unit) { ToolsStore.load(context) }
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    val selected = HapticStrength.fromId(settings.hapticStrength).id
    val options = listOf(
        HapticStrength.ID_OFF to stringResource(R.string.haptics_off),
        HapticStrength.ID_LIGHT to stringResource(R.string.haptics_light),
        HapticStrength.ID_NORMAL to stringResource(R.string.haptics_normal),
        HapticStrength.ID_STRONG to stringResource(R.string.haptics_strong)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .searchAnchor("gestures.haptics")
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.haptics_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.haptics_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // DEMANDE-008 : deux coches distinctes et combinables,
        // dans l'ordre demandé par Miai. Chacune s'enregistre
        // sans toucher à l'autre.
        AppSwitchRow(
            title = stringResource(R.string.haptics_dnd_title),
            subtitle = stringResource(R.string.haptics_dnd_desc),
            checked = tools.noVibrationInDndMode,
            onCheckedChange = { enabled ->
                ToolsStore.save(
                    context,
                    ToolsStore.load(context)
                        .copy(noVibrationInDndMode = enabled)
                )
            },
            searchKey = "gestures.haptics.dnd"
        )
        AppSwitchRow(
            title = stringResource(R.string.haptics_silent_title),
            subtitle = stringResource(R.string.haptics_silent_desc),
            checked = tools.noVibrationInSilentMode,
            onCheckedChange = { enabled ->
                ToolsStore.save(
                    context,
                    ToolsStore.load(context)
                        .copy(noVibrationInSilentMode = enabled)
                )
            },
            searchKey = "gestures.haptics.silent"
        )
        SegmentedOptionBar(
            options = options,
            selected = selected,
            onSelect = { id ->
                scope.launch { repository.setHapticStrength(id) }
                IslandHaptics.play(context, HapticStrength.fromId(id), HapticKind.Expand)
            }
        )
    }
}
