/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Maj île (1.0.0-refonte.14) : réglages des compléments Aura (8 à 10)
 * et 14 à 28. Tout optionnel, désactivé par défaut.
 */
package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.SmartIslandSettingsRepository
import com.agupta07505.smartisland.model.ContextHideContext
import com.agupta07505.smartisland.model.ContextHideSurface
import com.agupta07505.smartisland.model.IslandDndMode
import com.agupta07505.smartisland.model.IslandMode
import com.agupta07505.smartisland.model.OcelysIslandExtras
import com.agupta07505.smartisland.model.OcelysIslandRules
import com.agupta07505.smartisland.model.SplitOrder
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ACCENT_PALETTE = listOf(
    0xFF4A8CFFL, 0xFF22C55EL, 0xFFF59E0BL, 0xFFEF4444L,
    0xFF8B5CF6L, 0xFF06B6D4L, 0xFFFF6B9AL, 0xFFFFFFFFL
)

private val PRIORITY_MODES = listOf(
    IslandMode.Navigation, IslandMode.Music, IslandMode.Timer,
    IslandMode.DownloadUpload, IslandMode.LiveActivity,
    IslandMode.Notification, IslandMode.Battery, IslandMode.Bluetooth
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IslandExtrasSection(
    settings: SmartIslandSettings,
    repository: SmartIslandSettingsRepository
) {
    val scope = rememberCoroutineScope()
    val extras = remember(settings.ocelysIslandExtrasJson) { settings.ocelysExtras() }
    fun update(next: OcelysIslandExtras) {
        scope.launch { repository.setOcelysIslandExtrasJson(next.toJson()) }
    }
    var pickingFor by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.extras_desc))

        // ---- Idée 8 : Aura ----
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.extras_aura_title))
                SettingsDescription(stringResource(R.string.extras_split_desc))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        SplitOrder.Priority to R.string.extras_split_priority,
                        SplitOrder.MediaFirst to R.string.extras_split_media,
                        SplitOrder.TimerFirst to R.string.extras_split_timer
                    ).forEach { (order, labelRes) ->
                        FilterChip(
                            selected = extras.splitOrder == order,
                            onClick = { update(extras.copy(splitOrder = order)) },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_games_title),
                    subtitle = stringResource(R.string.extras_games_desc),
                    checked = extras.hideInGamesEnabled,
                    onCheckedChange = { update(extras.copy(hideInGamesEnabled = it)) }
                )
                if (extras.hideInGamesEnabled) {
                    PackageList(
                        packages = extras.gamePackages,
                        onRemove = {
                            update(extras.copy(gamePackages = extras.gamePackages - it))
                        },
                        onAdd = { pickingFor = "games" }
                    )
                }
                SettingsGroupTitle(stringResource(R.string.extras_dnd_title))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        IslandDndMode.Off to R.string.extras_dnd_off,
                        IslandDndMode.NoBanners to R.string.extras_dnd_no_banners,
                        IslandDndMode.Dim to R.string.extras_dnd_dim
                    ).forEach { (mode, labelRes) ->
                        FilterChip(
                            selected = extras.dndMode == mode,
                            onClick = { update(extras.copy(dndMode = mode)) },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_accent_title),
                    subtitle = stringResource(R.string.extras_accent_desc),
                    checked = extras.accentByAppEnabled,
                    onCheckedChange = { update(extras.copy(accentByAppEnabled = it)) }
                )
                if (extras.accentByAppEnabled) {
                    extras.accentByApp.entries.sortedBy { it.key }.forEach { (pkg, color) ->
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    pkg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    update(
                                        extras.copy(
                                            accentByApp = extras.accentByApp - pkg
                                        )
                                    )
                                }) { Text(stringResource(R.string.extras_remove)) }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ACCENT_PALETTE.forEach { paletteColor ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(paletteColor))
                                            .border(
                                                width = if (color == paletteColor) 3.dp else 1.dp,
                                                color = if (color == paletteColor) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.outlineVariant
                                                },
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                update(
                                                    extras.copy(
                                                        accentByApp = extras.accentByApp +
                                                            (pkg to paletteColor)
                                                    )
                                                )
                                            }
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { pickingFor = "accent" },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(stringResource(R.string.extras_add_app)) }
                }
            }
        }


        // ---- Idée 58 : masquage intelligent par contexte ----
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.context_hide_title),
                    subtitle = stringResource(R.string.context_hide_desc),
                    checked = extras.contextHideEnabled,
                    onCheckedChange = { update(extras.copy(contextHideEnabled = it)) }
                )
                if (extras.contextHideEnabled) {
                    SettingsGroupTitle(stringResource(R.string.context_hide_contexts))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ContextHideContext.Fullscreen to R.string.context_hide_fullscreen,
                            ContextHideContext.Keyboard to R.string.context_hide_keyboard,
                            ContextHideContext.Landscape to R.string.context_hide_landscape,
                            ContextHideContext.Locked to R.string.context_hide_locked,
                            ContextHideContext.ChosenApps to R.string.context_hide_chosen,
                            ContextHideContext.Game to R.string.context_hide_game,
                            ContextHideContext.Video to R.string.context_hide_video
                        ).forEach { (context, labelRes) ->
                            FilterChip(
                                selected = context in extras.contextHideContexts,
                                onClick = {
                                    update(
                                        extras.copy(
                                            contextHideContexts =
                                                if (context in extras.contextHideContexts) {
                                                    extras.contextHideContexts - context
                                                } else {
                                                    extras.contextHideContexts + context
                                                }
                                        )
                                    )
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    if (ContextHideContext.ChosenApps in extras.contextHideContexts) {
                        PackageList(
                            packages = extras.contextHidePackages,
                            onRemove = {
                                update(
                                    extras.copy(
                                        contextHidePackages = extras.contextHidePackages - it
                                    )
                                )
                            },
                            onAdd = { pickingFor = "contextHide" }
                        )
                    }
                    SettingsGroupTitle(stringResource(R.string.context_hide_surfaces))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ContextHideSurface.Island to R.string.context_hide_island,
                            ContextHideSurface.Gestures to R.string.context_hide_gestures,
                            ContextHideSurface.Elements to R.string.context_hide_elements,
                            ContextHideSurface.Panels to R.string.context_hide_panels,
                            ContextHideSurface.StatsStrip to R.string.context_hide_stats
                        ).forEach { (surface, labelRes) ->
                            FilterChip(
                                selected = surface in extras.contextHideSurfaces,
                                onClick = {
                                    update(
                                        extras.copy(
                                            contextHideSurfaces =
                                                if (surface in extras.contextHideSurfaces) {
                                                    extras.contextHideSurfaces - surface
                                                } else {
                                                    extras.contextHideSurfaces + surface
                                                }
                                        )
                                    )
                                },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    SettingsGroupTitle(stringResource(R.string.context_hide_exempt_title))
                    PackageList(
                        packages = extras.contextHideExemptPackages,
                        onRemove = {
                            update(
                                extras.copy(
                                    contextHideExemptPackages =
                                        extras.contextHideExemptPackages - it
                                )
                            )
                        },
                        onAdd = { pickingFor = "contextHideExempt" }
                    )
                }
            }
        }

        // ---- Idées 9 et 10 ----
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.extras_charge_title))
                SettingsDescription(stringResource(R.string.extras_audio_desc))
                AppSwitchRow(
                    title = stringResource(R.string.extras_ring_title),
                    subtitle = stringResource(R.string.extras_ring_desc),
                    checked = extras.chargeRingEnabled,
                    onCheckedChange = { update(extras.copy(chargeRingEnabled = it)) }
                )
                if (extras.chargeRingEnabled) {
                    SliderSettingItem(
                        label = stringResource(R.string.extras_ring_fade),
                        value = extras.chargeRingFadePercent.toFloat(),
                        range = 10f..100f, suffix = " %",
                        onValueChange = {
                            update(extras.copy(chargeRingFadePercent = it.toInt()))
                        }
                    )
                    SliderSettingItem(
                        label = stringResource(R.string.extras_ring_thickness),
                        value = extras.chargeRingThicknessDp,
                        range = 1f..6f, step = 0.5f,
                        onValueChange = {
                            update(extras.copy(chargeRingThicknessDp = it))
                        }
                    )
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_burnin_title),
                    subtitle = stringResource(R.string.extras_burnin_desc),
                    checked = extras.burnInEnabled,
                    onCheckedChange = { update(extras.copy(burnInEnabled = it)) }
                )
                if (extras.burnInEnabled) {
                    SliderSettingItem(
                        label = stringResource(R.string.extras_burnin_amplitude),
                        value = extras.burnInAmplitudeDp,
                        range = 0.5f..4f, step = 0.5f,
                        onValueChange = { update(extras.copy(burnInAmplitudeDp = it)) }
                    )
                    SliderSettingItem(
                        label = stringResource(R.string.extras_burnin_interval),
                        value = extras.burnInIntervalMinutes.toFloat(),
                        range = 1f..60f, suffix = " min",
                        onValueChange = {
                            update(extras.copy(burnInIntervalMinutes = it.toInt()))
                        }
                    )
                    AppSwitchRow(
                        title = stringResource(R.string.extras_burnin_opacity),
                        checked = extras.burnInOpacityVariation,
                        onCheckedChange = {
                            update(extras.copy(burnInOpacityVariation = it))
                        }
                    )
                    // Issue #27 : exceptions par surface, le global
                    // ci-dessus reste maître (valeur effective =
                    // global ET surface).
                    AppSwitchRow(
                        title = stringResource(
                            R.string.extras_burnin_elements
                        ),
                        subtitle = stringResource(
                            R.string.extras_burnin_elements_desc
                        ),
                        checked = extras.burnInElements,
                        onCheckedChange = {
                            update(extras.copy(burnInElements = it))
                        }
                    )
                    AppSwitchRow(
                        title = stringResource(
                            R.string.extras_burnin_stats
                        ),
                        subtitle = stringResource(
                            R.string.extras_burnin_stats_desc
                        ),
                        checked = extras.burnInStatsStrip,
                        onCheckedChange = {
                            update(extras.copy(burnInStatsStrip = it))
                        }
                    )
                }
            }
        }

        // ---- Idées 15, 16, 24 : cartes locales ----
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.extras_cards_title))
                AppSwitchRow(
                    title = stringResource(R.string.extras_pinned_title),
                    subtitle = stringResource(R.string.extras_pinned_desc),
                    checked = extras.pinnedNoteEnabled,
                    onCheckedChange = { update(extras.copy(pinnedNoteEnabled = it)) }
                )
                if (extras.pinnedNoteEnabled) {
                    OutlinedTextField(
                        value = extras.pinnedNoteText,
                        onValueChange = {
                            update(extras.copy(pinnedNoteText = it.take(140)))
                        },
                        label = { Text(stringResource(R.string.extras_pinned_text)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_sun_title),
                    subtitle = stringResource(R.string.extras_sun_desc),
                    checked = extras.sunTimesEnabled,
                    onCheckedChange = { update(extras.copy(sunTimesEnabled = it)) }
                )
                if (extras.sunTimesEnabled) {
                    var latText by remember(extras.sunLatitude) {
                        mutableStateOf(extras.sunLatitude.toString())
                    }
                    var lonText by remember(extras.sunLongitude) {
                        mutableStateOf(extras.sunLongitude.toString())
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { value ->
                                latText = value
                                value.replace(',', '.').toFloatOrNull()?.let {
                                    update(extras.copy(sunLatitude = it.coerceIn(-89f, 89f)))
                                }
                            },
                            label = { Text(stringResource(R.string.extras_sun_lat)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lonText,
                            onValueChange = { value ->
                                lonText = value
                                value.replace(',', '.').toFloatOrNull()?.let {
                                    update(
                                        extras.copy(
                                            sunLongitude = it.coerceIn(-180f, 180f)
                                        )
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.extras_sun_lon)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    val sun = remember(extras.sunLatitude, extras.sunLongitude) {
                        OcelysIslandRules.sunTimesToday(extras)
                    }
                    SettingsDescription(
                        stringResource(
                            R.string.extras_sun_today,
                            OcelysIslandRules.formatMinutes(sun.sunriseMinutes),
                            OcelysIslandRules.formatMinutes(sun.sunsetMinutes)
                        )
                    )
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_custom_title),
                    subtitle = stringResource(R.string.extras_custom_desc),
                    checked = extras.customActivityEnabled,
                    onCheckedChange = {
                        update(extras.copy(customActivityEnabled = it))
                    }
                )
                if (extras.customActivityEnabled) {
                    OutlinedTextField(
                        value = extras.customActivityTitle,
                        onValueChange = {
                            update(extras.copy(customActivityTitle = it.take(80)))
                        },
                        label = { Text(stringResource(R.string.extras_custom_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val targetLabel = if (extras.customActivityTargetMs > 0L) {
                        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRENCH)
                            .format(Date(extras.customActivityTargetMs)) +
                            " · " + OcelysIslandRules.countdownText(
                            extras.customActivityTargetMs,
                            System.currentTimeMillis()
                        )
                    } else {
                        stringResource(R.string.extras_custom_no_target)
                    }
                    SettingsDescription(targetLabel)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 7, 30).forEach { days ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    update(
                                        extras.copy(
                                            customActivityTargetMs =
                                                System.currentTimeMillis() +
                                                    days * 24L * 60L * 60L * 1000L
                                        )
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.extras_custom_in_days, days
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // ---- Idées 17, 19, 20, 27, 28 ----
        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.extras_more_title))
                SliderSettingItem(
                    label = stringResource(R.string.extras_low_battery),
                    value = extras.lowBatteryAlertPercent.toFloat(),
                    range = 0f..50f, suffix = " %",
                    infoDescription = stringResource(R.string.extras_low_battery_desc),
                    onValueChange = {
                        update(extras.copy(lowBatteryAlertPercent = it.toInt()))
                    }
                )
                AppSwitchRow(
                    title = stringResource(R.string.extras_battery_temp_big),
                    subtitle = stringResource(
                        R.string.extras_battery_temp_big_desc
                    ),
                    checked = extras.batteryTempBig,
                    onCheckedChange = {
                        update(extras.copy(batteryTempBig = it))
                    }
                )
                AppSwitchRow(
                    title = stringResource(R.string.extras_battery_hot),
                    subtitle = stringResource(R.string.extras_battery_hot_desc),
                    checked = extras.batteryHotAlertEnabled,
                    onCheckedChange = {
                        update(extras.copy(batteryHotAlertEnabled = it))
                    }
                )
                if (extras.batteryHotAlertEnabled) {
                    SliderSettingItem(
                        label = stringResource(R.string.extras_battery_hot_threshold),
                        value = extras.batteryHotAlertCelsius.toFloat(),
                        range = 30f..60f, suffix = " °C",
                        infoDescription = stringResource(
                            R.string.extras_battery_hot_threshold_desc
                        ),
                        onValueChange = {
                            update(extras.copy(batteryHotAlertCelsius = it.toInt()))
                        }
                    )
                }
                SliderSettingItem(
                    label = stringResource(R.string.extras_charge_alert),
                    value = extras.chargeAlertPercent.toFloat(),
                    range = 0f..100f, suffix = " %",
                    infoDescription = stringResource(R.string.extras_charge_alert_desc),
                    onValueChange = {
                        update(extras.copy(chargeAlertPercent = it.toInt()))
                    }
                )
                AppSwitchRow(
                    title = stringResource(R.string.extras_media_speed_title),
                    subtitle = stringResource(R.string.extras_media_speed_desc),
                    checked = extras.mediaSpeedEnabled,
                    onCheckedChange = { update(extras.copy(mediaSpeedEnabled = it)) }
                )
                AppSwitchRow(
                    title = stringResource(R.string.extras_snooze_title),
                    subtitle = stringResource(R.string.extras_snooze_desc),
                    checked = extras.notifSnoozeEnabled,
                    onCheckedChange = { update(extras.copy(notifSnoozeEnabled = it)) }
                )
                if (extras.notifSnoozeEnabled) {
                    SliderSettingItem(
                        label = stringResource(R.string.extras_snooze_minutes),
                        value = extras.notifSnoozeMinutes.toFloat(),
                        range = 5f..120f, suffix = " min",
                        onValueChange = {
                            update(extras.copy(notifSnoozeMinutes = it.toInt()))
                        }
                    )
                }
                AppSwitchRow(
                    title = stringResource(R.string.extras_discreet_title),
                    subtitle = stringResource(R.string.extras_discreet_desc),
                    checked = extras.discreetEnabled,
                    onCheckedChange = { update(extras.copy(discreetEnabled = it)) }
                )
                if (extras.discreetEnabled) {
                    AppSwitchRow(
                        title = stringResource(R.string.extras_discreet_lock),
                        checked = extras.discreetOnLock,
                        onCheckedChange = { update(extras.copy(discreetOnLock = it)) }
                    )
                    PackageList(
                        packages = extras.discreetPackages,
                        onRemove = {
                            update(
                                extras.copy(discreetPackages = extras.discreetPackages - it)
                            )
                        },
                        onAdd = { pickingFor = "discreet" }
                    )
                }
                SettingsGroupTitle(stringResource(R.string.extras_integrations_title))
                SettingsDescription(stringResource(R.string.extras_integrations_desc))
                AppSwitchRow(
                    title = stringResource(R.string.extras_breezy_card),
                    subtitle = stringResource(R.string.extras_breezy_card_desc),
                    checked = extras.breezyCardEnabled,
                    onCheckedChange = { update(extras.copy(breezyCardEnabled = it)) },
                    searchKey = "extras.breezy"
                )
                AppSwitchRow(
                    title = stringResource(R.string.extras_tasksorg_card),
                    subtitle = stringResource(R.string.extras_tasksorg_card_desc),
                    checked = extras.tasksOrgCardEnabled,
                    onCheckedChange = { update(extras.copy(tasksOrgCardEnabled = it)) },
                    searchKey = "extras.tasksorg"
                )
                SettingsGroupTitle(stringResource(R.string.extras_priority_title))
                SettingsDescription(stringResource(R.string.extras_priority_desc))
                val orderedModes = extras.priorityOrder.mapNotNull { name ->
                    PRIORITY_MODES.firstOrNull { it.name == name }
                } + PRIORITY_MODES.filter { it.name !in extras.priorityOrder }
                orderedModes.forEachIndexed { index, mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            modeLabel(mode),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (mode.name in extras.priorityOrder) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (index > 0) {
                                    val names = orderedModes.map { it.name }.toMutableList()
                                    val moved = names.removeAt(index)
                                    names.add(index - 1, moved)
                                    update(extras.copy(priorityOrder = names))
                                }
                            },
                            enabled = index > 0
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = stringResource(R.string.extras_move_up)
                            )
                        }
                        IconButton(
                            onClick = {
                                if (index < orderedModes.lastIndex) {
                                    val names = orderedModes.map { it.name }.toMutableList()
                                    val moved = names.removeAt(index)
                                    names.add(index + 1, moved)
                                    update(extras.copy(priorityOrder = names))
                                }
                            },
                            enabled = index < orderedModes.lastIndex
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = stringResource(R.string.extras_move_down)
                            )
                        }
                    }
                }
                if (extras.priorityOrder.isNotEmpty()) {
                    TextButton(onClick = { update(extras.copy(priorityOrder = emptyList())) }) {
                        Text(stringResource(R.string.extras_priority_reset))
                    }
                }
            }
        }
    }

    when (pickingFor) {
        "games" -> AppPickerDialog(
            onDismiss = { pickingFor = null },
            onSelect = { app ->
                update(extras.copy(gamePackages = extras.gamePackages + app.packageName))
                pickingFor = null
            }
        )
        "accent" -> AppPickerDialog(
            onDismiss = { pickingFor = null },
            onSelect = { app ->
                if (app.packageName !in extras.accentByApp) {
                    update(
                        extras.copy(
                            accentByApp = extras.accentByApp +
                                (app.packageName to ACCENT_PALETTE.first())
                        )
                    )
                }
                pickingFor = null
            }
        )
        "contextHide" -> AppPickerDialog(
            onDismiss = { pickingFor = null },
            onSelect = { app ->
                update(
                    extras.copy(
                        contextHidePackages = extras.contextHidePackages + app.packageName
                    )
                )
                pickingFor = null
            }
        )
        "contextHideExempt" -> AppPickerDialog(
            onDismiss = { pickingFor = null },
            onSelect = { app ->
                update(
                    extras.copy(
                        contextHideExemptPackages =
                            extras.contextHideExemptPackages + app.packageName
                    )
                )
                pickingFor = null
            }
        )
        "discreet" -> AppPickerDialog(
            onDismiss = { pickingFor = null },
            onSelect = { app ->
                update(
                    extras.copy(
                        discreetPackages = extras.discreetPackages + app.packageName
                    )
                )
                pickingFor = null
            }
        )
    }
}

@Composable
private fun PackageList(
    packages: Set<String>,
    onRemove: (String) -> Unit,
    onAdd: () -> Unit
) {
    packages.sorted().forEach { pkg ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                pkg,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onRemove(pkg) }) {
                Text(stringResource(R.string.extras_remove))
            }
        }
    }
    OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.extras_add_app))
    }
}

@Composable
private fun modeLabel(mode: IslandMode): String = stringResource(
    when (mode) {
        IslandMode.Navigation -> R.string.extras_mode_navigation
        IslandMode.Music -> R.string.extras_mode_music
        IslandMode.Timer -> R.string.extras_mode_timer
        IslandMode.DownloadUpload -> R.string.extras_mode_download
        IslandMode.LiveActivity -> R.string.extras_mode_live
        IslandMode.Notification -> R.string.extras_mode_notification
        IslandMode.Battery -> R.string.extras_mode_battery
        IslandMode.Bluetooth -> R.string.extras_mode_bluetooth
        else -> R.string.extras_mode_live
    }
)
