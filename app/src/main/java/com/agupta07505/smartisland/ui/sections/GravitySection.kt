/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Gravité et animations (1.3.0) : éléments flottants et épingles
 * tombent, rebondissent, puis reviennent se ranger. Désactivé par
 * défaut ; la détection de secousse est un opt-in séparé (capteur
 * seulement si elle est active). Style global + exceptions par
 * famille, badges « Suit le global » / « Exception » (BUG-011).
 * Animations réduites du système respectées.
 */

package com.agupta07505.smartisland.ui.sections

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import com.agupta07505.smartisland.data.GravityStore
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GravitySettings
import com.agupta07505.smartisland.model.GravityStyle
import com.agupta07505.smartisland.service.sendDemoAction
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.SegmentedOptionBar
import com.agupta07505.smartisland.util.isOverlayAccessibilityServiceEnabled
import kotlin.math.roundToInt

@Composable
private fun gravityStyleLabel(style: GravityStyle): String = stringResource(
    when (style) {
        GravityStyle.Gentle -> R.string.gravity_style_gentle
        GravityStyle.Bounce -> R.string.gravity_style_bounce
        GravityStyle.Playful -> R.string.gravity_style_playful
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GravitySection() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GravityStore.load(context) }
    val gravity by GravityStore.settings.collectAsStateWithLifecycle()

    fun save(next: GravitySettings) = GravityStore.save(context, next)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.gravity_desc))

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.gravity_master),
                    subtitle = stringResource(R.string.gravity_master_desc),
                    checked = gravity.enabled,
                    onCheckedChange = { save(gravity.copy(enabled = it)) },
                    icon = Icons.Rounded.AutoAwesome
                )
                AppSwitchRow(
                    title = stringResource(R.string.gravity_shake),
                    subtitle = stringResource(R.string.gravity_shake_desc),
                    checked = gravity.shakeEnabled,
                    onCheckedChange = { save(gravity.copy(shakeEnabled = it)) },
                    icon = Icons.Rounded.Vibration,
                    enabled = gravity.enabled
                )
                Text(
                    text = stringResource(R.string.gravity_reduced_motion_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        if (!context.isOverlayAccessibilityServiceEnabled()) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.demos_execute_needs_service),
                                Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }
                        // Démo sans secouer : active l'interrupteur si
                        // besoin, puis déclenche réellement l'effet.
                        if (!gravity.enabled) {
                            save(gravity.copy(enabled = true))
                        }
                        sendDemoAction(
                            context,
                            GestureActionChoice(GestureAction.GRAVITY_TRIGGER)
                        )
                        Toast.makeText(
                            context,
                            context.getString(R.string.gravity_demo_sent),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.gravity_demo_action))
                }
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gravity_global_title))
                Text(
                    text = stringResource(R.string.gravity_global_badge),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                SegmentedOptionBar(
                    options = GravityStyle.entries.map { it to gravityStyleLabel(it) },
                    selected = gravity.style,
                    onSelect = { save(gravity.copy(style = it)) },
                    enabled = gravity.enabled
                )
                Text(
                    text = stringResource(
                        R.string.gravity_intensity,
                        gravity.intensityPercent.roundToInt()
                    ),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = gravity.intensityPercent,
                    onValueChange = { save(gravity.copy(intensityPercent = it)) },
                    valueRange = 40f..180f,
                    steps = 27,
                    enabled = gravity.enabled
                )
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.gravity_families_title))
                AppSwitchRow(
                    title = stringResource(R.string.gravity_apply_elements),
                    subtitle = stringResource(
                        if (gravity.elementsStyleOverride == null) {
                            R.string.gravity_follows_global
                        } else {
                            R.string.gravity_exception_badge
                        }
                    ),
                    checked = gravity.applyToElements,
                    onCheckedChange = { save(gravity.copy(applyToElements = it)) },
                    icon = Icons.Rounded.Layers,
                    enabled = gravity.enabled
                )
                GravityExceptionRow(
                    override = gravity.elementsStyleOverride,
                    effective = gravity.elementsStyle,
                    enabled = gravity.enabled && gravity.applyToElements,
                    onSelect = { save(gravity.copy(elementsStyleOverride = it)) }
                )
                AppSwitchRow(
                    title = stringResource(R.string.gravity_apply_pins),
                    subtitle = stringResource(
                        if (gravity.pinsStyleOverride == null) {
                            R.string.gravity_follows_global
                        } else {
                            R.string.gravity_exception_badge
                        }
                    ),
                    checked = gravity.applyToPins,
                    onCheckedChange = { save(gravity.copy(applyToPins = it)) },
                    icon = Icons.Rounded.PushPin,
                    enabled = gravity.enabled
                )
                GravityExceptionRow(
                    override = gravity.pinsStyleOverride,
                    effective = gravity.pinsStyle,
                    enabled = gravity.enabled && gravity.applyToPins,
                    onSelect = { save(gravity.copy(pinsStyleOverride = it)) }
                )
                Text(
                    text = stringResource(R.string.gravity_panels_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GravityExceptionRow(
    override: GravityStyle?,
    effective: GravityStyle,
    enabled: Boolean,
    onSelect: (GravityStyle?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(
                    if (override == null) R.string.gravity_follows_global
                    else R.string.gravity_exception_badge
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(
                    R.string.gravity_effective_style,
                    gravityStyleLabel(effective)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = override == null,
                onClick = { onSelect(null) },
                enabled = enabled,
                label = { Text(stringResource(R.string.gravity_like_global)) }
            )
            GravityStyle.entries.forEach { style ->
                FilterChip(
                    selected = override == style,
                    onClick = { onSelect(style) },
                    enabled = enabled,
                    label = { Text(gravityStyleLabel(style)) }
                )
            }
        }
    }
}
