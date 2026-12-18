/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * BUG-026 : l'accueil n'avait que le gros interrupteur de l'île.
 * Les autres familles (gestes de bord, éléments flottants,
 * épingles, gravité) ont maintenant leur interrupteur au même
 * endroit, branché sur exactement les mêmes réglages que leurs
 * écrans dédiés — aucun second état, aucune divergence possible.
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PushPin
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
import com.agupta07505.smartisland.data.GravityStore
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.ui.components.AppSwitchRow

@Composable
internal fun HomeFamilySwitches() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ElementsStore.load(context)
        PinsStore.load(context)
        GravityStore.load(context)
    }
    val gestures by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    val pins by PinsStore.settings.collectAsStateWithLifecycle()
    val gravity by GravityStore.settings.collectAsStateWithLifecycle()

    SettingsCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsGroupTitle(stringResource(R.string.home_families_title))
            AppSwitchRow(
                title = stringResource(R.string.home_gestures_title),
                subtitle = stringResource(R.string.home_gestures_switch_desc),
                checked = gestures.enabled,
                onCheckedChange = {
                    EdgeGestureStore.save(context, gestures.copy(enabled = it))
                },
                icon = Icons.Rounded.Gesture
            )
            AppSwitchRow(
                title = stringResource(R.string.home_elements_title),
                subtitle = stringResource(R.string.home_elements_switch_desc),
                checked = elements.enabled,
                onCheckedChange = {
                    ElementsStore.save(context, elements.copy(enabled = it))
                },
                icon = Icons.Rounded.Layers
            )
            AppSwitchRow(
                title = stringResource(R.string.home_pins_title),
                subtitle = stringResource(R.string.home_pins_switch_desc),
                checked = pins.enabled,
                onCheckedChange = {
                    PinsStore.save(context, pins.copy(enabled = it))
                },
                icon = Icons.Rounded.PushPin
            )
            AppSwitchRow(
                title = stringResource(R.string.home_gravity_title),
                subtitle = stringResource(R.string.home_gravity_switch_desc),
                checked = gravity.enabled,
                onCheckedChange = {
                    GravityStore.save(context, gravity.copy(enabled = it))
                },
                icon = Icons.Rounded.AutoAwesome
            )
        }
    }
}
