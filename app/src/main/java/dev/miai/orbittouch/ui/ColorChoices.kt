// Attention : Code généré par IA
package dev.miai.orbittouch.ui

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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Palette élargie 0.5.0, partagée par l'app, les boutons et l'île. */
val orbitPalette: List<Long> = listOf(
    0xFF6750A4L, 0xFF7C4DFFL, 0xFF536DFEL, 0xFF1565C0L,
    0xFF0288D1L, 0xFF0E7C86L, 0xFF00897BL, 0xFF2E7D32L,
    0xFF7CB342L, 0xFFC0CA33L, 0xFFF9A825L, 0xFFFF8F00L,
    0xFFE65100L, 0xFFD84315L, 0xFFC2185BL, 0xFFAD1457L,
    0xFF8E24AAL, 0xFF5E35B1L, 0xFF3949ABL, 0xFF00838FL,
    0xFF00695CL, 0xFF558B2FL, 0xFF6D4C41L, 0xFF37474FL,
    0xFF212121L, 0xFFFAFAFAL,
)

/**
 * Rangée de choix de couleur : valeur par défaut optionnelle (0),
 * palette élargie et sélecteur personnalisé HSV + hexadécimal.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoiceRow(
    title: String,
    selectedArgb: Long,
    defaultLabel: String?,
    onSelect: (Long) -> Unit,
) {
    var showCustom by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { showCustom = true }) { Text("Personnalisée") }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (defaultLabel != null) {
                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (selectedArgb == 0L) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                        )
                        .clickable { onSelect(0L) }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = defaultLabel,
                        color = if (selectedArgb == 0L) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            orbitPalette.forEach { argb ->
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(argb.toInt()))
                        .border(
                            width = 3.dp,
                            color = if (selectedArgb == argb) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                Color.Transparent
                            },
                            shape = CircleShape,
                        )
                        .clickable { onSelect(argb) },
                )
            }
            if (selectedArgb != 0L && selectedArgb !in orbitPalette) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(selectedArgb.toInt()))
                        .border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape),
                )
            }
        }
    }
    if (showCustom) {
        CustomColorDialog(
            initialArgb = if (selectedArgb == 0L) 0xFF6750A4L else selectedArgb,
            onDismiss = { showCustom = false },
            onConfirm = { argb ->
                onSelect(argb)
                showCustom = false
            },
        )
    }
}

@Composable
private fun CustomColorDialog(
    initialArgb: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val initial = Color(initialArgb.toInt())
    val hsv = remember {
        val values = FloatArray(3)
        android.graphics.Color.colorToHSV(initial.toArgb(), values)
        values
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1]) }
    var value by remember { mutableFloatStateOf(hsv[2]) }
    var hex by remember {
        mutableStateOf(String.format("%06X", initialArgb and 0xFFFFFFL))
    }
    val color = Color.hsv(hue, saturation, value)
    fun syncHex() {
        hex = String.format("%06X", color.toArgb() and 0xFFFFFF)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Couleur personnalisée") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(color),
                )
                Text("Teinte", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = hue,
                    onValueChange = { hue = it; syncHex() },
                    valueRange = 0f..360f,
                )
                Text("Saturation", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = saturation,
                    onValueChange = { saturation = it; syncHex() },
                    valueRange = 0f..1f,
                )
                Text("Luminosité", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = value,
                    onValueChange = { value = it; syncHex() },
                    valueRange = 0f..1f,
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { raw ->
                        hex = raw.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
                            .take(6)
                        if (hex.length == 6) {
                            val parsed = hex.toLongOrNull(16)
                            if (parsed != null) {
                                val values = FloatArray(3)
                                android.graphics.Color.colorToHSV(
                                    (0xFF000000L or parsed).toInt(), values,
                                )
                                hue = values[0]
                                saturation = values[1]
                                value = values[2]
                            }
                        }
                    },
                    label = { Text("Hexadécimal (RRVVBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Aperçu en haut, validation par « Choisir ».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Normal,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(color.toArgb().toLong() and 0xFFFFFFFFL) },
            ) { Text("Choisir") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
