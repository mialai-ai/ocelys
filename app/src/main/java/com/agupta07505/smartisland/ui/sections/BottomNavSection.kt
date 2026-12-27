/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Issue #52 : menu de personnalisation de la barre du bas.
 * Simplement choisir quels onglets y figurent, parmi tous les
 * menus de l'application ; l'ordre est celui du catalogue.
 * Garde-fous : deux à cinq onglets, Accueil ou Paramètres
 * toujours présent, refus expliqué sur place plutôt qu'un
 * interrupteur mort. Rien de coché par défaut au-delà de la
 * barre historique, et retour à cette barre en un appui.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.BottomNav
import com.agupta07505.smartisland.ui.BOTTOM_NAV_CATALOG
import com.agupta07505.smartisland.ui.BOTTOM_NAV_CATALOG_IDS
import com.agupta07505.smartisland.ui.BottomNavEntry
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.effectiveBottomNavEntries
import kotlinx.coroutines.launch

@Composable
internal fun BottomNavSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val scope = rememberCoroutineScope()
    // Valeur effective affichée : choix nettoyé, ou barre
    // historique tant que rien n'a été personnalisé.
    val selectedIds = effectiveBottomNavEntries(settings).map { it.id }
    val customized = BottomNav.isCustomized(settings.bottomNavItems)
    var refusalRes by remember { mutableStateOf<Int?>(null) }

    fun toggle(entry: BottomNavEntry) {
        val next = BottomNav.toggle(
            selectedIds, entry.id, BOTTOM_NAV_CATALOG_IDS
        )
        if (next == null) {
            refusalRes = when (
                BottomNav.refusalFor(
                    selectedIds, entry.id, BOTTOM_NAV_CATALOG_IDS
                )
            ) {
                BottomNav.Refusal.TooMany -> R.string.bottom_nav_too_many
                BottomNav.Refusal.TooFew -> R.string.bottom_nav_too_few
                BottomNav.Refusal.LastAnchor ->
                    R.string.bottom_nav_last_anchor
                BottomNav.Refusal.Unknown, null -> null
            }
            return
        }
        refusalRes = null
        scope.launch {
            repository.setBottomNavItems(BottomNav.encode(next))
            // L'option Démo existante reste maîtresse de son
            // onglet : cocher ou décocher ici la suit, pour que
            // la barre par défaut garde le même choix.
            if (entry.id == BottomNav.TAB_DEMO) {
                repository.setShowDemoSection(
                    BottomNav.TAB_DEMO in next
                )
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.bottom_nav_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.bottom_nav_count,
                        selectedIds.size,
                        BottomNav.MAX_ITEMS
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(
                        if (customized) {
                            R.string.bottom_nav_custom_note
                        } else {
                            R.string.bottom_nav_default_note
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                refusalRes?.let { res ->
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (customized) {
                    TextButton(
                        onClick = {
                            refusalRes = null
                            scope.launch {
                                repository.setBottomNavItems("")
                            }
                        }
                    ) {
                        Text(stringResource(R.string.bottom_nav_reset))
                    }
                }
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(R.string.bottom_nav_group_tabs)
                )
                BOTTOM_NAV_CATALOG.filter { it.tab != null }
                    .forEach { entry ->
                        AppSwitchRow(
                            title = stringResource(entry.labelRes),
                            icon = entry.icon,
                            checked = entry.id in selectedIds,
                            onCheckedChange = { toggle(entry) }
                        )
                    }
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SettingsGroupTitle(
                    stringResource(R.string.bottom_nav_group_sections)
                )
                BOTTOM_NAV_CATALOG.filter { it.section != null }
                    .forEach { entry ->
                        AppSwitchRow(
                            title = stringResource(entry.labelRes),
                            icon = entry.icon,
                            checked = entry.id in selectedIds,
                            onCheckedChange = { toggle(entry) }
                        )
                    }
            }
        }
    }
}
