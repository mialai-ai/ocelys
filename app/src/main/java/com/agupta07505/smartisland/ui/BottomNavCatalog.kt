/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Issue #52 : catalogue des menus pouvant figurer sur la barre de
 * navigation du bas — les onglets racine et tous les écrans de
 * détail de l'application. L'ordre de cette liste est l'ordre
 * d'affichage sur la barre et dans le menu de personnalisation ;
 * aucun réordonnancement à entretenir. Libellés et icônes sont
 * ceux déjà utilisés par chaque menu, rien de nouveau à traduire
 * hors le menu de personnalisation lui-même.
 */

package com.agupta07505.smartisland.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SettingsBackupRestore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.vector.ImageVector
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.model.BottomNav

/** Un menu plaçable sur la barre du bas : onglet racine ou détail. */
internal data class BottomNavEntry(
    val id: String,
    val labelRes: Int,
    val icon: ImageVector,
    val tab: StudioTab? = null,
    val section: FeatureDetailSection? = null
)

internal val BOTTOM_NAV_CATALOG: List<BottomNavEntry> = listOf(
    // Menus principaux (onglets racine).
    BottomNavEntry(
        BottomNav.TAB_STUDIO, R.string.tab_studio,
        Icons.Rounded.FlashOn, tab = StudioTab.Studio
    ),
    BottomNavEntry(
        BottomNav.TAB_POSITION, R.string.tab_position,
        Icons.Rounded.Tune, tab = StudioTab.Position
    ),
    BottomNavEntry(
        BottomNav.TAB_DEMO, R.string.tab_demo,
        Icons.Rounded.Science, tab = StudioTab.Demo
    ),
    BottomNavEntry(
        BottomNav.TAB_SETTINGS, R.string.tab_settings,
        Icons.Rounded.Settings, tab = StudioTab.Settings
    ),
    // Tous les autres menus (écrans de détail), dans l'ordre des
    // grandes sections de l'accueil puis des réglages.
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Island.name),
        R.string.detail_title_island, Icons.Rounded.FlashOn,
        section = FeatureDetailSection.Island
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.EdgeGestures.name),
        R.string.detail_title_edge_gestures, Icons.Rounded.Gesture,
        section = FeatureDetailSection.EdgeGestures
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Vibrations.name),
        R.string.vibrations_menu_title,
        Icons.Rounded.Vibration,
        section = FeatureDetailSection.Vibrations
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Elements.name),
        R.string.detail_title_elements, Icons.Rounded.Layers,
        section = FeatureDetailSection.Elements
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Tools.name),
        R.string.detail_title_tools, Icons.Rounded.PlaylistPlay,
        section = FeatureDetailSection.Tools
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.VisualAutomation.name),
        R.string.visual_title, Icons.Rounded.Visibility,
        section = FeatureDetailSection.VisualAutomation
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Apps.name),
        R.string.detail_title_apps, Icons.Rounded.Apps,
        section = FeatureDetailSection.Apps
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Pins.name),
        R.string.pins_title, Icons.Rounded.PushPin,
        section = FeatureDetailSection.Pins
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Gravity.name),
        R.string.gravity_title, Icons.Rounded.AutoAwesome,
        section = FeatureDetailSection.Gravity
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Appearance.name),
        R.string.detail_title_appearance, Icons.Rounded.Palette,
        section = FeatureDetailSection.Appearance
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.BottomNav.name),
        R.string.bottom_nav_title, Icons.Rounded.Tune,
        section = FeatureDetailSection.BottomNav
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.NotificationRules.name),
        R.string.detail_title_notifications_privacy,
        Icons.Rounded.Notifications,
        section = FeatureDetailSection.NotificationRules
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.AppShortcuts.name),
        R.string.detail_title_app_shortcuts, Icons.Rounded.Tune,
        section = FeatureDetailSection.AppShortcuts
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.NotificationHistory.name),
        R.string.detail_title_notification_history,
        Icons.Rounded.History,
        section = FeatureDetailSection.NotificationHistory
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.ColorStudio.name),
        R.string.detail_title_color_studio, Icons.Rounded.Palette,
        section = FeatureDetailSection.ColorStudio
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.GesturesGuide.name),
        R.string.detail_title_gestures_guide, Icons.Rounded.Gesture,
        section = FeatureDetailSection.GesturesGuide
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.PermissionsCenter.name),
        R.string.detail_title_permissions_center,
        Icons.Rounded.Shield,
        section = FeatureDetailSection.PermissionsCenter
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.IdleWidgets.name),
        R.string.idle_widgets_title, Icons.Rounded.Widgets,
        section = FeatureDetailSection.IdleWidgets
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.IslandExtras.name),
        R.string.extras_title, Icons.Rounded.AutoAwesome,
        section = FeatureDetailSection.IslandExtras
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Timing.name),
        R.string.detail_title_timing, Icons.Rounded.Timer,
        section = FeatureDetailSection.Timing
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.WeatherSettings.name),
        R.string.weather_cfg_title, Icons.Rounded.WbSunny,
        section = FeatureDetailSection.WeatherSettings
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.NetSpeedSettings.name),
        R.string.net_cfg_title, Icons.Rounded.Speed,
        section = FeatureDetailSection.NetSpeedSettings
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.CalendarSettings.name),
        R.string.cal_cfg_title, Icons.Rounded.CalendarMonth,
        section = FeatureDetailSection.CalendarSettings
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.StatusBarHide.name),
        R.string.detail_title_status_bar, Icons.Rounded.VisibilityOff,
        section = FeatureDetailSection.StatusBarHide
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.FaceIdSettings.name),
        R.string.detail_title_face_id, Icons.Rounded.Face,
        section = FeatureDetailSection.FaceIdSettings
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.BackupRestore.name),
        R.string.detail_title_backup_restore,
        Icons.Rounded.SettingsBackupRestore,
        section = FeatureDetailSection.BackupRestore
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Demos.name),
        R.string.detail_title_demos, Icons.Rounded.Science,
        section = FeatureDetailSection.Demos
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.UpdatesAndDownloads.name),
        R.string.detail_title_updates_downloads,
        Icons.Rounded.Download,
        section = FeatureDetailSection.UpdatesAndDownloads
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.SupportCommunity.name),
        R.string.detail_title_support_community, Icons.Rounded.People,
        section = FeatureDetailSection.SupportCommunity
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.Diagnostics.name),
        R.string.detail_title_diagnostics, Icons.Rounded.BugReport,
        section = FeatureDetailSection.Diagnostics
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.DeveloperOptions.name),
        R.string.detail_title_developer_options, Icons.Rounded.Code,
        section = FeatureDetailSection.DeveloperOptions
    ),
    BottomNavEntry(
        BottomNav.detailId(FeatureDetailSection.About.name),
        R.string.detail_title_about, Icons.Rounded.Info,
        section = FeatureDetailSection.About
    )
)

internal val BOTTOM_NAV_CATALOG_IDS: List<String> =
    BOTTOM_NAV_CATALOG.map { it.id }

/**
 * Onglets effectifs de la barre : choix personnalisé nettoyé, ou
 * barre historique si jamais personnalisé. L'option Démo existante
 * reste maîtresse de l'onglet Démo : coupée, l'onglet disparaît
 * même s'il est coché ici (le menu de personnalisation recoche
 * l'option en même temps que l'onglet). Si ce retrait laissait
 * moins de deux onglets, repli sur la barre historique plutôt
 * qu'une barre inutilisable.
 */
internal fun effectiveBottomNavEntries(
    settings: SmartIslandSettings
): List<BottomNavEntry> {
    val ids = BottomNav.sanitize(
        settings.bottomNavItems,
        BOTTOM_NAV_CATALOG_IDS,
        settings.showDemoSection
    ).filter { settings.showDemoSection || it != BottomNav.TAB_DEMO }
    val effectiveIds = if (ids.size < BottomNav.MIN_ITEMS ||
        ids.none { it in BottomNav.ANCHORS }
    ) {
        BottomNav.legacyItems(settings.showDemoSection)
    } else {
        ids
    }
    val byId = BOTTOM_NAV_CATALOG.associateBy { it.id }
    return effectiveIds.mapNotNull { byId[it] }
}
