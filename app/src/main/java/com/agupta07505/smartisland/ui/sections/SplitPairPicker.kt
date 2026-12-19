/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.LaunchableApp
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.SplitPairTarget

/**
 * BUG-030 : choix en deux étapes de l'action « écran partagé : une
 * ou deux applications ». D'abord l'application du haut, puis celle
 * du bas — ou « une seule », auquel cas l'application ouverte au
 * moment du geste prend la moitié du bas. Le libellé enregistré
 * dit les deux moitiés en clair.
 */
@Composable
internal fun SplitPairPickerDialog(
    onDismiss: () -> Unit,
    onSelect: (GestureActionChoice) -> Unit
) {
    var first by remember { mutableStateOf<LaunchableApp?>(null) }
    val chosenFirst = first
    if (chosenFirst == null) {
        AppPickerDialog(
            onDismiss = onDismiss,
            onSelect = { first = it },
            title = stringResource(R.string.split_pair_pick_first)
        )
    } else {
        AppPickerDialog(
            onDismiss = onDismiss,
            onSelect = { second ->
                onSelect(
                    GestureActionChoice(
                        GestureAction.OPEN_SPLIT_PAIR,
                        SplitPairTarget(
                            chosenFirst.packageName, second.packageName
                        ).encode(),
                        "${chosenFirst.label} + ${second.label}"
                    )
                )
            },
            title = stringResource(R.string.split_pair_pick_second),
            header = {
                OutlinedButton(
                    onClick = {
                        onSelect(
                            GestureActionChoice(
                                GestureAction.OPEN_SPLIT_PAIR,
                                SplitPairTarget(
                                    chosenFirst.packageName, null
                                ).encode(),
                                chosenFirst.label
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stringResource(R.string.split_pair_with_current))
                }
            }
        )
    }
}
