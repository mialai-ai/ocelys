/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.ui.components.InfoDescriptionButton
import kotlin.math.roundToInt

/**
 * A labelled slider paired with − / + step buttons so coarse drags and single-unit tweaks
 * stay next to each other cleanly.
 */
@Composable
fun SliderSettingItem(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    suffix: String = "dp",
    step: Float = 1f,
    valueText: ((Float) -> String)? = null,
    infoDescription: String? = null,
    enabled: Boolean = true,
    buttonSize: Dp = 28.dp
) {
    // Annulation d'un changement de curseur (retour de la fonction
    // Orbit 0.8.0, refonte.9) : la valeur au début de l'interaction est
    // capturée, un bandeau « Annuler » temporaire la restaure exactement.
    // Distinct du reset vers la valeur par défaut.
    var interactionStart by remember { mutableStateOf<Float?>(null) }
    var undoValue by remember { mutableStateOf<Float?>(null) }
    var undoToken by remember { mutableIntStateOf(0) }
    var applyingUndo by remember { mutableStateOf(false) }

    fun beginInteraction() {
        if (interactionStart == null && !applyingUndo) {
            interactionStart = value
        }
    }

    fun finishInteraction() {
        val start = interactionStart
        interactionStart = null
        if (start != null && start != value && !applyingUndo) {
            undoValue = start
            undoToken++
        }
        onValueChangeFinished?.invoke()
    }

    LaunchedEffect(undoToken) {
        if (undoToken > 0) {
            delay(6_000L)
            undoValue = null
        }
    }

    val displayText = valueText?.invoke(value) ?: buildString {
        append(value.roundToInt())
        if (suffix.isNotEmpty()) {
            if (!suffix.startsWith(" ") && !suffix.startsWith("%")) append(" ")
            append(suffix.trimStart())
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (!infoDescription.isNullOrBlank()) {
                InfoDescriptionButton(title = label, description = infoDescription)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StepPillButton(
                icon = Icons.Rounded.Remove,
                contentDescription = stringResource(R.string.cd_decrease_value, label),
                enabled = enabled && value > range.start,
                size = buttonSize,
                onClick = {
                    beginInteraction()
                    val stepped = (value - step).coerceIn(range.start, range.endInclusive)
                    onValueChange(stepped)
                    // La valeur affichée n'est pas encore recomposée ici :
                    // l'annulation vise la valeur d'avant le pas.
                    val start = interactionStart
                    interactionStart = null
                    if (start != null && start != stepped) {
                        undoValue = start
                        undoToken++
                    }
                    onValueChangeFinished?.invoke()
                }
            )
            Slider(
                value = value.coerceIn(range.start, range.endInclusive),
                onValueChange = { newValue ->
                    beginInteraction()
                    onValueChange(newValue)
                },
                onValueChangeFinished = { finishInteraction() },
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )
            StepPillButton(
                icon = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.cd_increase_value, label),
                enabled = enabled && value < range.endInclusive,
                size = buttonSize,
                onClick = {
                    beginInteraction()
                    val stepped = (value + step).coerceIn(range.start, range.endInclusive)
                    onValueChange(stepped)
                    val start = interactionStart
                    interactionStart = null
                    if (start != null && start != stepped) {
                        undoValue = start
                        undoToken++
                    }
                    onValueChangeFinished?.invoke()
                }
            )
        }

        val undo = undoValue
        if (undo != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.slider_changed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        applyingUndo = true
                        undoValue = null
                        interactionStart = null
                        onValueChange(undo)
                        onValueChangeFinished?.invoke()
                        applyingUndo = false
                    }
                ) {
                    Text(stringResource(R.string.slider_undo))
                }
            }
        }
    }
}

@Composable
private fun StepPillButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    size: Dp,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size((size * 0.6f).coerceAtLeast(14.dp))
            )
        }
    }
}
