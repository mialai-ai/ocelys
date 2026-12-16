// Attention : Code généré par IA
package dev.miai.orbittouch.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.miai.orbittouch.icons.drawOrbitIcon

/** Icône vectorielle Orbit Touch (remplace emojis/glyphes, 0.8.0). */
@Composable
fun OrbitIcon(
    name: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        drawOrbitIcon(
            drawContext.canvas.nativeCanvas, name,
            this.size.width / 2f, this.size.height / 2f,
            this.size.minDimension, color.toArgb(),
        )
    }
}
