/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Épingles capture d'écran (1.3.0) : capturer l'écran au premier
 * plan, choisir une zone, miniature flottante déplaçable.
 * Consentement explicite avant la première activation, explication
 * honnête de la capacité canTakeScreenshot déclarée pour le service
 * entier mais dormante sans consentement ni déclenchement manuel.
 * Désactivé par défaut, image locale, aucun réseau, fenêtres
 * sécurisées refusées/noires, réactivation du service parfois
 * nécessaire après mise à jour (Android/MIUI).
 */

package com.agupta07505.smartisland.ui.sections

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.PinImages
import com.agupta07505.smartisland.data.PinsStore
import com.agupta07505.smartisland.model.PinItem
import com.agupta07505.smartisland.model.PinsSettings
import com.agupta07505.smartisland.ui.SettingsCard
import com.agupta07505.smartisland.ui.SettingsDescription
import com.agupta07505.smartisland.ui.SettingsGroupTitle
import com.agupta07505.smartisland.ui.components.AppSwitchRow

@Composable
fun PinsSection() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { PinsStore.load(context) }
    val pins by PinsStore.settings.collectAsStateWithLifecycle()
    var showConsent by remember { mutableStateOf(false) }

    fun save(next: PinsSettings) = PinsStore.save(context, next)

    if (showConsent) {
        AlertDialog(
            onDismissRequest = { showConsent = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Screenshot,
                    contentDescription = null
                )
            },
            title = { Text(stringResource(R.string.pins_consent_title)) },
            text = { Text(stringResource(R.string.pins_consent_body)) },
            confirmButton = {
                Button(onClick = {
                    save(
                        PinsStore.load(context)
                            .copy(enabled = true, consentGiven = true)
                    )
                    showConsent = false
                }) {
                    Text(stringResource(R.string.pins_consent_accept))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConsent = false }) {
                    Text(stringResource(R.string.pins_consent_refuse))
                }
            }
        )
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
                    onCheckedChange = { wanted ->
                        if (wanted && !pins.consentGiven) {
                            // Consentement clair avant activation,
                            // jamais d'activation en silence.
                            showConsent = true
                        } else {
                            save(pins.copy(enabled = wanted))
                        }
                    },
                    icon = Icons.Rounded.PushPin
                )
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
                if (pins.consentGiven) {
                    OutlinedButton(
                        onClick = {
                            save(
                                pins.copy(enabled = false, consentGiven = false)
                            )
                            Toast.makeText(
                                context,
                                context.getString(R.string.pins_consent_revoked),
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.pins_consent_revoke))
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
                        onDelete = {
                            save(PinsStore.load(context).without(pin.id))
                        }
                    )
                }
                if (pins.pins.isNotEmpty()) {
                    OutlinedButton(
                        onClick = {
                            save(PinsStore.load(context).copy(pins = emptyList()))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.pins_delete_all))
                    }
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
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val bitmap = remember(pin.imageFile) {
        PinImages.decodeSampled(context, pin.imageFile, 224)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = pin.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pin.title.ifBlank {
                    stringResource(R.string.pins_title)
                },
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(R.string.pins_source_screenshot),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (pin.sourcePackage.isNotBlank()) {
                Text(
                    text = pin.sourcePackage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.tools_delete)
            )
        }
    }
}
