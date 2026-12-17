/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Épingles (1.2.0, phase 2) : épingler du contenu réel sans aucune
 * autorisation en plus. La limite est dite franchement ici comme dans
 * le panneau : pas de capture d'image d'une zone d'écran, car elle
 * exigerait un consentement système nouveau ou une capacité sensible
 * nouvelle du service d'accessibilité. À la place : texte visible ou
 * sélectionné (nœuds d'accessibilité déjà accordés, via l'action
 * « Épingler le texte de l'écran »), presse-papiers, note libre, lien,
 * notes et tâches Ocelys. Tout optionnel, désactivé par défaut.
 */

package com.agupta07505.smartisland.ui.sections

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.PinItem
import com.agupta07505.smartisland.model.PinSource
import com.agupta07505.smartisland.model.PinsSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.AppSwitchRow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PinsSection() {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        PinsStore.load(context)
        ToolsStore.load(context)
    }
    val pins by PinsStore.settings.collectAsStateWithLifecycle()
    val tools by ToolsStore.settings.collectAsStateWithLifecycle()
    var manualText by rememberSaveable { mutableStateOf("") }

    fun save(next: PinsSettings) = PinsStore.save(context, next)

    fun addPin(text: String, source: PinSource) {
        val clean = text.trim().take(PinItem.MAX_TEXT)
        if (clean.isBlank()) {
            Toast.makeText(
                context, context.getString(R.string.pins_empty_text), Toast.LENGTH_SHORT
            ).show()
            return
        }
        val current = PinsStore.load(context)
        val slot = current.pins.count { it.floating } % PinsSettings.MAX_FLOATING
        val pin = PinItem(
            title = PinItem.titleFrom(clean),
            text = clean,
            source = source,
            xPercent = 72f,
            yPercent = (26f + slot * 11f).coerceAtMost(78f)
        )
        // Créer une épingle active l'interrupteur, sinon elle resterait
        // invisible sans que ce soit évident (même règle que la phase 1).
        save(current.copy(enabled = true).withPin(pin))
        Toast.makeText(
            context, context.getString(R.string.pins_added), Toast.LENGTH_SHORT
        ).show()
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SettingsDescription(stringResource(R.string.pins_desc))

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppSwitchRow(
                    title = stringResource(R.string.pins_master),
                    subtitle = stringResource(R.string.pins_master_desc),
                    checked = pins.enabled,
                    onCheckedChange = { save(pins.copy(enabled = it)) },
                    icon = Icons.Rounded.PushPin
                )
                // Limite capture, franche et dans l'app.
                Text(
                    text = stringResource(R.string.pins_capture_limit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.pins_howto),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.pins_create_title))
                OutlinedTextField(
                    value = manualText,
                    onValueChange = { manualText = it.take(PinItem.MAX_TEXT) },
                    label = { Text(stringResource(R.string.pins_manual_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 5
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = {
                        val isLink = PinItem(text = manualText.trim()).isLink
                        addPin(
                            manualText,
                            if (isLink) PinSource.Link else PinSource.Manual
                        )
                        manualText = ""
                    }) {
                        Text(stringResource(R.string.pins_pin_action))
                    }
                    OutlinedButton(onClick = {
                        val manager = context.getSystemService(
                            Context.CLIPBOARD_SERVICE
                        ) as? ClipboardManager
                        val text = manager?.primaryClip
                            ?.takeIf { it.itemCount > 0 }
                            ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (text.isBlank()) {
                            Toast.makeText(
                                context,
                                context.getString(R.string.tools_capture_empty),
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            val isLink = PinItem(text = text.trim()).isLink
                            addPin(
                                text,
                                if (isLink) PinSource.Link else PinSource.Clipboard
                            )
                        }
                    }) {
                        Text(stringResource(R.string.pins_from_clipboard))
                    }
                }
                if (tools.notes.isNotEmpty() || tools.tasks.any { !it.done }) {
                    Text(
                        text = stringResource(R.string.pins_from_tools_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        tools.notes.take(8).forEach { note ->
                            OutlinedButton(onClick = {
                                addPin(
                                    listOf(note.title, note.body)
                                        .filter { it.isNotBlank() }
                                        .joinToString("\n"),
                                    PinSource.Note
                                )
                            }) {
                                Text(
                                    note.title.ifBlank { note.body }.take(40),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        tools.tasks.filterNot { it.done }.take(8).forEach { task ->
                            OutlinedButton(onClick = {
                                addPin(task.title, PinSource.Task)
                            }) {
                                Text(
                                    task.title.take(40),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        SettingsCard {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SettingsGroupTitle(stringResource(R.string.pins_list_title))
                if (pins.pins.isEmpty()) {
                    Text(
                        text = stringResource(R.string.pins_list_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                pins.pins.forEach { pin ->
                    PinRow(
                        pin = pin,
                        onToggleFloating = {
                            val current = PinsStore.load(context)
                            if (!pin.floating &&
                                current.pins.count { it.floating } >=
                                PinsSettings.MAX_FLOATING
                            ) {
                                Toast.makeText(
                                    context,
                                    context.getString(
                                        R.string.pins_floating_cap,
                                        PinsSettings.MAX_FLOATING
                                    ),
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                save(
                                    current.copy(enabled = true)
                                        .withUpdated(pin.copy(floating = !pin.floating))
                                )
                            }
                        },
                        onCopy = {
                            val manager = context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                            ) as? ClipboardManager
                            manager?.setPrimaryClip(
                                ClipData.newPlainText("Ocelys", pin.text)
                            )
                            Toast.makeText(
                                context,
                                context.getString(R.string.tools_copied),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onDelete = { save(PinsStore.load(context).without(pin.id)) }
                    )
                }
                Text(
                    text = stringResource(
                        R.string.pins_floating_cap, PinsSettings.MAX_FLOATING
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.pins_backup_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PinRow(
    pin: PinItem,
    onToggleFloating: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.PushPin,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pin.title.ifBlank { PinItem.titleFrom(pin.text) },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pin.text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    when (pin.source) {
                        PinSource.ScreenText -> R.string.pins_source_screen
                        PinSource.Selection -> R.string.pins_source_selection
                        PinSource.Clipboard -> R.string.pins_source_clipboard
                        PinSource.Note -> R.string.pins_source_note
                        PinSource.Task -> R.string.pins_source_task
                        PinSource.Manual -> R.string.pins_source_manual
                        PinSource.Link -> R.string.pins_source_link
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onToggleFloating) {
            Icon(
                imageVector = if (pin.floating) {
                    Icons.Rounded.Visibility
                } else {
                    Icons.Rounded.VisibilityOff
                },
                contentDescription = stringResource(
                    if (pin.floating) R.string.pins_hide else R.string.pins_show
                )
            )
        }
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.tools_copy)
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.tools_delete)
            )
        }
    }
}
