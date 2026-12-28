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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.agupta07505.smartisland.model.GestureMemoSearch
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
    var query by remember { mutableStateOf("") }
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
            SettingsDescription(
                stringResource(R.string.gesture_memo_panel_home_note)
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it.take(80) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(stringResource(R.string.gesture_memo_search_hint))
                },
                trailingIcon = if (query.isEmpty()) {
                    null
                } else {
                    {
                        TextButton(onClick = { query = "" }) {
                            Text(
                                stringResource(
                                    R.string.gesture_memo_search_clear
                                )
                            )
                        }
                    }
                }
            )
            if (memo.entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.gesture_memo_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            var shown = 0
            for (section in GestureMemoSection.entries) {
                val sectionLabel = GestureMemoLabels.section(context, section)
                val entries = memo.entriesOf(section).filter { entry ->
                    GestureMemoSearch.matches(
                        query,
                        sectionLabel,
                        GestureMemoLabels.source(context, entry, elements),
                        GestureMemoLabels.gesture(context, entry),
                        GestureMemoLabels.action(context, entry.choice),
                        if (entry.active) "" else context.getString(
                            R.string.gesture_memo_inactive
                        )
                    )
                }
                if (entries.isEmpty()) continue
                shown += entries.size
                Text(
                    text = sectionLabel,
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
                    GestureMemoVisualRow(
                        section = section,
                        source = source,
                        gesture = gesture,
                        action = action,
                        active = entry.active,
                        inactive = inactive
                    )
                }
            }
            if (memo.entries.isNotEmpty() && shown == 0) {
                Text(
                    text = stringResource(
                        R.string.gesture_memo_search_empty,
                        query.trim()
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (memo.truncated) {
                SettingsDescription(
                    stringResource(R.string.gesture_memo_truncated)
                )
            }
        }
    }
}

@Composable
private fun GestureMemoVisualRow(
    section: GestureMemoSection,
    source: String,
    gesture: String,
    action: String,
    active: Boolean,
    inactive: String
) {
    val (glyph, tint) = when (section) {
        GestureMemoSection.EdgeZones -> "▥" to Color(0xFF67E8F9)
        GestureMemoSection.Elements -> "◉" to Color(0xFFC4B5FD)
        GestureMemoSection.TwoFinger -> "✌" to Color(0xFF86EFAC)
        GestureMemoSection.Compound -> "⛓" to Color(0xFFFDE0AB)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (active) 1f else 0.48f)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = glyph, color = tint, style = MaterialTheme.typography.titleMedium)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = source,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$gesture  →  $action$inactive",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
