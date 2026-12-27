/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.ui.glass.LocalLiquidGlass

/**
 * Barre du bas : onglets effectifs du catalogue (issue #52),
 * barre historique tant que rien n'a été personnalisé. Un onglet
 * peut ouvrir un onglet racine ou directement un écran de détail.
 */
@Composable
internal fun StudioBottomNavigationBar(
    entries: List<BottomNavEntry>,
    selectedEntryId: String?,
    onEntrySelected: (BottomNavEntry) -> Unit
) {
    val isGlass = LocalLiquidGlass.current

    Column {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        )
        NavigationBar(
            containerColor = if (isGlass) MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
            else MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp
        ) {
            val itemColors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            )

            entries.forEach { entry ->
                val selected = entry.id == selectedEntryId
                val label = stringResource(entry.labelRes)
                NavigationBarItem(
                    selected = selected,
                    onClick = { onEntrySelected(entry) },
                    icon = { Icon(entry.icon, contentDescription = label) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    alwaysShowLabel = true,
                    colors = itemColors
                )
            }
        }
    }
}
