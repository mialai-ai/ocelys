/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Menu Vibrations unique (retour Miai 2026-12-27 : réglages à
 * plusieurs endroits). Force, Ne pas déranger/silencieux, motifs
 * et exceptions gestes de bord/éléments vivent ici seulement ;
 * les anciens écrans ne montrent qu'un lien vers ce menu.
 * Aucun stockage nouveau : mêmes réglages, migration sans perte.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.AppSwitchRow

@Composable
internal fun VibrationsSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ElementsStore.load(context)
        ToolsStore.load(context)
    }
    val edge by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.vibrations_menu_desc))
        SettingsCard {
            HapticStrengthRow(settings = settings, repository = repository)
        }
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(R.string.vibrations_families_title)
                )
                AppSwitchRow(
                    title = stringResource(R.string.gestures_vibration),
                    subtitle = stringResource(R.string.gestures_vibration_desc),
                    checked = edge.vibration,
                    onCheckedChange = {
                        EdgeGestureStore.save(context, edge.copy(vibration = it))
                    },
                    searchKey = "vibrations.edge"
                )
                AppSwitchRow(
                    title = stringResource(R.string.elements_vibration),
                    checked = elements.vibration,
                    onCheckedChange = {
                        ElementsStore.save(
                            context, elements.copy(vibration = it)
                        )
                    },
                    searchKey = "vibrations.elements"
                )
            }
        }
        HapticPatternsCard(tools) { ToolsStore.save(context, it) }
    }
}
