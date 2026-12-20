/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Accueil en grandes sections : Île, Gestes, Éléments (boutons/barres,
 * arc, dock, réintégrés en 1.0.0-refonte.9), Actions, Apparence,
 * Autorisations, Sauvegarde et À propos au même niveau.
 * BUG-045 (1.4.2) : tuiles de même hauteur par rangée, titre et
 * description tronqués proprement (ellipsis) plutôt que hauteurs inégales.
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.ui.components.TonalIconBadge

private data class HomeSection(
    val section: FeatureDetailSection,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector
)

private val HOME_SECTIONS = listOf(
    HomeSection(
        FeatureDetailSection.Island,
        R.string.home_island_title, R.string.home_island_desc, Icons.Rounded.FlashOn
    ),
    HomeSection(
        FeatureDetailSection.EdgeGestures,
        R.string.home_gestures_title, R.string.home_gestures_desc, Icons.Rounded.Gesture
    ),
    HomeSection(
        FeatureDetailSection.Elements,
        R.string.home_elements_title, R.string.home_elements_desc, Icons.Rounded.Layers
    ),
    // Idée 57 : section bêta séparée, à côté des sections actuelles
    // sans les remplacer ; le choix se fera après essai.
    HomeSection(
        FeatureDetailSection.VisualEditorBeta,
        R.string.home_visual_editor_title, R.string.home_visual_editor_desc,
        Icons.Rounded.OpenInFull
    ),
    HomeSection(
        FeatureDetailSection.Tools,
        R.string.home_tools_title, R.string.home_tools_desc, Icons.Rounded.PlaylistPlay
    ),
    HomeSection(
        FeatureDetailSection.VisualAutomation,
        R.string.home_visual_title, R.string.home_visual_desc, Icons.Rounded.Visibility
    ),
    HomeSection(
        FeatureDetailSection.AppProfiles,
        R.string.home_app_profiles_title, R.string.home_app_profiles_desc, Icons.Rounded.Apps
    ),
    HomeSection(
        FeatureDetailSection.Pins,
        R.string.home_pins_title, R.string.home_pins_desc, Icons.Rounded.PushPin
    ),
    HomeSection(
        FeatureDetailSection.Gravity,
        R.string.home_gravity_title, R.string.home_gravity_desc, Icons.Rounded.AutoAwesome
    ),
    HomeSection(
        FeatureDetailSection.Appearance,
        R.string.home_appearance_title, R.string.home_appearance_desc, Icons.Rounded.Palette
    ),
    HomeSection(
        FeatureDetailSection.PermissionsCenter,
        R.string.home_permissions_title, R.string.home_permissions_desc, Icons.Rounded.Shield
    ),
    HomeSection(
        FeatureDetailSection.BackupRestore,
        R.string.home_backup_title, R.string.home_backup_desc,
        Icons.Rounded.SettingsBackupRestore
    ),
    HomeSection(
        FeatureDetailSection.Demos,
        R.string.home_demos_title, R.string.home_demos_desc, Icons.Rounded.Science
    ),
    HomeSection(
        FeatureDetailSection.About,
        R.string.home_about_title, R.string.home_about_desc, Icons.Rounded.Info
    )
)

@Composable
internal fun HomeSectionsGrid(onNavigateTo: (FeatureDetailSection) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsGroupTitle(stringResource(R.string.home_sections_title))
        HOME_SECTIONS.chunked(2).forEach { rowSections ->
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowSections.forEach { homeSection ->
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        HomeSectionCard(
                            homeSection,
                            modifier = Modifier.fillMaxHeight()
                        ) { onNavigateTo(homeSection.section) }
                    }
                }
                if (rowSections.size == 1) Box(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun HomeSectionCard(
    section: HomeSection,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SettingsCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .heightIn(min = 118.dp)
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TonalIconBadge(
                icon = section.icon,
                tint = MaterialTheme.colorScheme.primary,
                size = 40.dp,
                iconSize = 21.dp
            )
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(section.descRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
