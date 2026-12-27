/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Réglages de la bande de statistiques (DEMANDE-011) : interrupteur
 * désactivé par défaut, contenu à cocher, position (bord,
 * alignement, écarts), taille du texte, rythme de
 * rafraîchissement et opacité en exception du global des
 * panneaux. La bande, non tactile, sert d'aperçu direct pendant
 * le réglage, y compris dans Ocelys.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.StatsStripAlignment
import com.agupta07505.smartisland.model.StatsStripEdge
import com.agupta07505.smartisland.model.StatsStripItem
import com.agupta07505.smartisland.model.StatsStripOrientation
import com.agupta07505.smartisland.model.StatsStripSettings
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.service.StatsStripMoveBridge
import com.agupta07505.smartisland.util.OcelysMessage
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.components.CollapsibleCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.SliderSettingItem
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StatsStripCard(tools: ToolsSettings, update: (ToolsSettings) -> Unit) {
    val context = LocalContext.current
    var resetCandidate by remember { mutableStateOf<String?>(null) }
    val strip = tools.statsStrip
    val opacityOverride = tools.panelOpacityPercent[ToolsSettings.STATS_STRIP_OPACITY_KEY]

    fun updateStrip(updated: StatsStripSettings) =
        update(tools.copy(statsStrip = updated))

    CollapsibleCard(
        title = stringResource(R.string.stats_strip_title),
        stateKey = "tools.statsStrip",
        searchKeyPrefix = "tools.statsStrip",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppSwitchRow(
                title = stringResource(R.string.stats_strip_enable),
                subtitle = stringResource(R.string.stats_strip_desc),
                checked = strip.enabled,
                onCheckedChange = { updateStrip(strip.copy(enabled = it)) },
                searchKey = "tools.statsStrip"
            )
            SettingsDescription(stringResource(R.string.stats_strip_how))
            SettingsDescription(stringResource(R.string.stats_strip_limits))

            Text(
                text = stringResource(R.string.stats_strip_content),
                style = MaterialTheme.typography.labelLarge
            )
            StatsStripItem.entries.forEach { item ->
                AppSwitchRow(
                    title = stringResource(
                        when (item) {
                            StatsStripItem.BatteryTemperature ->
                                R.string.stats_strip_item_temperature
                            StatsStripItem.BatteryLevel ->
                                R.string.stats_strip_item_battery
                            StatsStripItem.Ram -> R.string.stats_strip_item_ram
                            StatsStripItem.Storage ->
                                R.string.stats_strip_item_storage
                            StatsStripItem.Cpu -> R.string.stats_strip_item_cpu
                        }
                    ),
                    checked = item in strip.effectiveItems,
                    onCheckedChange = { shown ->
                        updateStrip(strip.withItem(item, shown))
                    }
                )
            }
            SettingsDescription(stringResource(R.string.stats_strip_content_hint))

            Text(
                text = stringResource(R.string.stats_strip_orientation),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsStripOrientation.entries.forEach { orientation ->
                    FilterChip(
                        selected = strip.orientation == orientation,
                        onClick = {
                            updateStrip(strip.copy(orientation = orientation))
                        },
                        label = {
                            Text(
                                stringResource(
                                    if (orientation == StatsStripOrientation.Row) {
                                        R.string.stats_strip_orientation_row
                                    } else {
                                        R.string.stats_strip_orientation_column
                                    }
                                )
                            )
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.stats_strip_position),
                style = MaterialTheme.typography.labelLarge
            )
            AppSwitchRow(
                title = stringResource(R.string.stats_strip_double_tap),
                subtitle = stringResource(R.string.stats_strip_double_tap_desc),
                checked = strip.doubleTapMove,
                onCheckedChange = {
                    updateStrip(strip.copy(doubleTapMove = it))
                }
            )
            AppSwitchRow(
                title = stringResource(R.string.stats_strip_per_app),
                subtitle = stringResource(R.string.stats_strip_per_app_desc),
                checked = strip.perAppPosition,
                onCheckedChange = {
                    updateStrip(strip.copy(perAppPosition = it))
                }
            )
            if (strip.appPositions.isNotEmpty()) {
                SettingsDescription(
                    stringResource(
                        R.string.stats_strip_per_app_count,
                        strip.appPositions.size
                    )
                )
                // Réinitialisation d'UNE application (Miai
                // 2026-12-27), avec confirmation ; les autres
                // positions restent intactes.
                strip.appPositions.keys.sorted().forEach { pkg ->
                    val label = remember(pkg) {
                        runCatching {
                            val pm = context.packageManager
                            pm.getApplicationLabel(
                                pm.getApplicationInfo(pkg, 0)
                            ).toString()
                        }.getOrDefault(pkg)
                    }
                    OutlinedButton(
                        onClick = { resetCandidate = pkg },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(
                                R.string.stats_strip_per_app_reset_one,
                                label
                            )
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        updateStrip(strip.copy(appPositions = emptyMap()))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.stats_strip_per_app_clear))
                }
            }
            Button(
                onClick = {
                    val started = strip.enabled &&
                        StatsStripMoveBridge.startMove?.invoke() == true
                    if (!started) {
                        OcelysMessage.show(
                            context,
                            R.string.stats_strip_move_unavailable,
                            long = true
                        )
                    }
                },
                enabled = strip.enabled,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.stats_strip_move_button))
            }
            if (strip.hasFreePosition) {
                SettingsDescription(
                    stringResource(R.string.stats_strip_free_position)
                )
                OutlinedButton(
                    onClick = { updateStrip(strip.withoutFreePosition()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.stats_strip_reset_position))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsStripEdge.entries.forEach { edge ->
                    FilterChip(
                        selected = strip.edge == edge,
                        onClick = {
                                updateStrip(
                                    strip.withoutFreePosition().copy(edge = edge)
                                )
                            },
                        label = {
                            Text(
                                stringResource(
                                    if (edge == StatsStripEdge.Top) {
                                        R.string.stats_strip_edge_top
                                    } else {
                                        R.string.stats_strip_edge_bottom
                                    }
                                )
                            )
                        }
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsStripAlignment.entries.forEach { alignment ->
                    FilterChip(
                        selected = strip.alignment == alignment,
                        onClick = {
                            updateStrip(
                                strip.withoutFreePosition()
                                    .copy(alignment = alignment)
                            )
                        },
                        label = {
                            Text(
                                stringResource(
                                    when (alignment) {
                                        StatsStripAlignment.Start ->
                                            R.string.stats_strip_align_start
                                        StatsStripAlignment.Center ->
                                            R.string.stats_strip_align_center
                                        StatsStripAlignment.End ->
                                            R.string.stats_strip_align_end
                                    }
                                )
                            )
                        }
                    )
                }
            }
            SliderSettingItem(
                label = stringResource(R.string.stats_strip_edge_offset),
                value = strip.edgeOffsetDp,
                range = 0f..240f,
                onValueChange = {
                    updateStrip(
                        strip.withoutFreePosition().copy(edgeOffsetDp = it)
                    )
                },
                suffix = "dp",
                step = 2f
            )
            if (strip.alignment != StatsStripAlignment.Center) {
                SliderSettingItem(
                    label = stringResource(R.string.stats_strip_side_offset),
                    value = strip.sideOffsetDp,
                    range = 0f..120f,
                    onValueChange = {
                        updateStrip(
                            strip.withoutFreePosition().copy(sideOffsetDp = it)
                        )
                    },
                    suffix = "dp",
                    step = 2f
                )
            }
            SliderSettingItem(
                label = stringResource(R.string.stats_strip_text_size),
                value = strip.textSizeSp,
                range = 9f..16f,
                onValueChange = { updateStrip(strip.copy(textSizeSp = it)) },
                suffix = "sp",
                step = 1f
            )

            Text(
                text = stringResource(R.string.stats_strip_refresh),
                style = MaterialTheme.typography.labelLarge
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatsStripSettings.REFRESH_CHOICES.forEach { seconds ->
                    FilterChip(
                        selected = strip.refreshSeconds == seconds,
                        onClick = {
                            updateStrip(strip.copy(refreshSeconds = seconds))
                        },
                        label = {
                            Text(
                                stringResource(
                                    R.string.stats_strip_refresh_seconds,
                                    seconds.roundToInt()
                                )
                            )
                        }
                    )
                }
            }
            SettingsDescription(stringResource(R.string.stats_strip_refresh_hint))

            AppSwitchRow(
                title = stringResource(R.string.stats_strip_title) + " — " +
                    stringResource(R.string.like_global),
                subtitle = if (opacityOverride == null) {
                    stringResource(
                        R.string.tools_panels_opacity_follows,
                        tools.statsStripOpacityPercent().toInt()
                    )
                } else {
                    stringResource(
                        R.string.tools_panels_opacity_exception,
                        opacityOverride.toInt()
                    )
                },
                checked = opacityOverride == null,
                onCheckedChange = { likeGlobal ->
                    update(
                        tools.copy(
                            panelOpacityPercent = if (likeGlobal) {
                                tools.panelOpacityPercent -
                                    ToolsSettings.STATS_STRIP_OPACITY_KEY
                            } else {
                                tools.panelOpacityPercent +
                                    (ToolsSettings.STATS_STRIP_OPACITY_KEY to
                                        tools.statsStripOpacityPercent())
                            }
                        )
                    )
                }
            )
            if (opacityOverride != null) {
                ScopeBadge(
                    isException = true,
                    effectiveValue = "${opacityOverride.toInt()} %"
                )
                SliderSettingItem(
                    label = stringResource(R.string.stats_strip_title) + " — " +
                        stringResource(R.string.scope_exception_badge),
                    value = opacityOverride,
                    range = 40f..100f,
                    onValueChange = { value ->
                        update(
                            tools.copy(
                                panelOpacityPercent = tools.panelOpacityPercent +
                                    (ToolsSettings.STATS_STRIP_OPACITY_KEY to value)
                            )
                        )
                    },
                    suffix = "%",
                    step = 1f
                )
            }
        }
    resetCandidate?.let { pkg ->
        val label = remember(pkg) {
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))
                    .toString()
            }.getOrDefault(pkg)
        }
        AlertDialog(
            onDismissRequest = { resetCandidate = null },
            title = {
                Text(stringResource(R.string.stats_strip_per_app_reset_title))
            },
            text = {
                Text(
                    stringResource(
                        R.string.stats_strip_per_app_reset_body, label
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    updateStrip(strip.withoutAppPosition(pkg))
                    resetCandidate = null
                }) {
                    Text(
                        stringResource(
                            R.string.stats_strip_per_app_reset_confirm
                        )
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { resetCandidate = null }) {
                    Text(
                        stringResource(
                            R.string.stats_strip_per_app_reset_cancel
                        )
                    )
                }
            }
        )
    }

    }
}