/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Mémo « Mes gestes » (#20) dans les réglages : la même liste que le
 * panneau borné, construite depuis les réglages réels (zones,
 * éléments, deux doigts, composés). Carte repliée par défaut, rien
 * n'est imposé ; l'interrupteur du panneau est ici aussi, désactivé
 * par défaut, la liste reste lisible sans lui.
 */

package com.agupta07505.smartisland.ui.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.EdgeGestureStore
import com.agupta07505.smartisland.data.ElementsStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.GestureMemoBuilder
import com.agupta07505.smartisland.model.GestureMemoSection
import com.agupta07505.smartisland.service.GestureMemoLabels
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.components.AppSwitchRow
import com.agupta07505.smartisland.ui.components.CollapsibleCard

@Composable
internal fun GestureMemoCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        EdgeGestureStore.load(context)
        ElementsStore.load(context)
        ToolsStore.load(context)
    }
    val edge by EdgeGestureStore.settings.collectAsStateWithLifecycle()
    val elements by ElementsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    val memo = remember(edge, elements, tools) {
        GestureMemoBuilder.build(edge, elements, tools)
    }
    CollapsibleCard(
        title = stringResource(R.string.gesture_memo_title),
        stateKey = "edge.gestureMemo",
        searchKeyPrefix = "edge.gestureMemo",
        initiallyExpanded = false
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsDescription(
                stringResource(R.string.gesture_memo_desc)
            )
            AppSwitchRow(
                title = stringResource(R.string.gesture_memo_enable),
                subtitle = stringResource(
                    R.string.gesture_memo_enable_desc
                ),
                checked = tools.gestureMemoPanelEnabled,
                onCheckedChange = {
                    ToolsStore.save(
                        context,
                        tools.copy(gestureMemoPanelEnabled = it)
                    )
                },
                searchKey = "edge.gestureMemo"
            )
            if (memo.entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.gesture_memo_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            for (section in GestureMemoSection.entries) {
                val entries = memo.entriesOf(section)
                if (entries.isEmpty()) continue
                Text(
                    text = GestureMemoLabels.section(context, section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                for (entry in entries) {
                    val source = GestureMemoLabels.source(
                        context, entry, elements
                    )
                    val gesture = GestureMemoLabels.gesture(context, entry)
                    val action = GestureMemoLabels.action(
                        context, entry.choice
                    )
                    val inactive = if (entry.active) {
                        ""
                    } else {
                        " (" + stringResource(
                            R.string.gesture_memo_inactive
                        ) + ")"
                    }
                    Text(
                        text = "$source · $gesture → $action$inactive",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (entry.active) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
            if (memo.truncated) {
                SettingsDescription(
                    stringResource(R.string.gesture_memo_truncated)
                )
            }
        }
    }
}
