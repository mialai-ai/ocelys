/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.ui

import android.os.Trace
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Island shape: all four corners `radiusPx`, or square on top when [squareTop]. */
internal fun islandShellShape(radiusPx: Float, squareTop: Boolean): RoundedCornerShape =
    islandShellShape(radiusPx, if (squareTop) 0f else 1f)

internal fun islandShellShape(radiusPx: Float, topRoundness: Float): RoundedCornerShape {
    val r = CornerSize(radiusPx.coerceAtLeast(0f))
    val top = radiusPx.coerceAtLeast(0f) * topRoundness.coerceIn(0f, 1f)
    return if (top <= 0f) {
        RoundedCornerShape(topStart = ZeroCornerSize, topEnd = ZeroCornerSize, bottomEnd = r, bottomStart = r)
    } else {
        val t = CornerSize(top)
        RoundedCornerShape(topStart = t, topEnd = t, bottomEnd = r, bottomStart = r)
    }
}

internal fun Modifier.islandTopInset(topPx: Density.() -> Int): Modifier = layout { measurable, constraints ->
    val top = topPx(this).coerceAtLeast(0)
    val minH = (constraints.minHeight - top).coerceAtLeast(0)
    val maxH = if (constraints.maxHeight == Constraints.Infinity) constraints.maxHeight
    else (constraints.maxHeight - top).coerceAtLeast(0)
    val placeable = measurable.measure(constraints.copy(minHeight = minH, maxHeight = maxH))
    val width = placeable.width.coerceIn(constraints.minWidth, constraints.maxWidth)
    val height = (placeable.height + top).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, height) { placeable.place(0, top) }
}

/** Like `width(w).height(h)`, but both are read while measuring. */
internal fun Modifier.islandAnimatedSize(
    width: () -> Dp, height: () -> Dp,
    // BUG-020 (1.11.52) : entrée diagnostic propre à l'appelant,
    // sinon la dernière valeur partagée alterne entre coque et
    // bulle et fabrique 120 changements/s fictifs.
    widthInput: com.agupta07505.smartisland.util.LayerInput =
        com.agupta07505.smartisland.util.LayerInput.ShellLayoutWidthPx,
    heightInput: com.agupta07505.smartisland.util.LayerInput =
        com.agupta07505.smartisland.util.LayerInput.ShellLayoutHeightPx,
    layer: com.agupta07505.smartisland.util.IslandLayer =
        com.agupta07505.smartisland.util.IslandLayer.ShellAnimatedSize
): Modifier = layout { measurable, constraints ->
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(layer)
    val w = width().roundToPx().coerceIn(constraints.minWidth, constraints.maxWidth)
    val h = height().roundToPx().coerceIn(constraints.minHeight, constraints.maxHeight)
    if (com.agupta07505.smartisland.util.BatteryDiagnostics.enabled) {
        com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(widthInput, w.toFloat())
        com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(heightInput, h.toFloat())
    }
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

internal class ShellSide(val onLeft: Boolean, val flat: () -> Float)

internal fun islandShellSideShape(radiusPx: Float, onLeft: Boolean, flat: Float): AbsoluteRoundedCornerShape {
    val round = CornerSize(radiusPx.coerceAtLeast(0f))
    val camera = CornerSize(radiusPx.coerceAtLeast(0f) * (1f - flat.coerceIn(0f, 1f)))
    return if (onLeft) {
        AbsoluteRoundedCornerShape(topLeft = camera, topRight = round, bottomRight = round, bottomLeft = camera)
    } else {
        AbsoluteRoundedCornerShape(topLeft = round, topRight = camera, bottomRight = camera, bottomLeft = round)
    }
}

/**
 * 1 corner radius (px, in the scaled shell's own screen space) capped by the SHORTER screen side, like the ghost
 * shell's `min(w, h) / 2`. Capping each axis alone would turn a short pill's corners into ellipses
 */
internal fun squeezedCorner(v: Float, size: Size, sx: Float, sy: Float): CornerRadius {
    val cap = minOf(size.width * sx, size.height * sy) / 2f
    val c = v.coerceAtMost(cap).coerceAtLeast(0f)
    return CornerRadius(c / sx, c / sy)
}

internal val NoSqueeze: () -> Offset = { Offset(1f, 1f) }

/**
 * Shell's own (x, y) scale during a tap swap. The shell is scaled as 1 layer so its corners would scale along: each
 * corner is drawn as an ellipse of radius / scale, which scales back to a true circle on screen
 */
private class SqueezedShellShape(val radiusPx: Float, val topRoundness: Float, val squeeze: Offset) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = radiusPx.coerceAtLeast(0f)
        val top = r * topRoundness.coerceIn(0f, 1f)
        val sx = squeeze.x.coerceAtLeast(0.001f)
        val sy = squeeze.y.coerceAtLeast(0.001f)
        fun corner(v: Float) = squeezedCorner(v, size, sx, sy)
        return Outline.Rounded(
            RoundRect(
                rect = Rect(Offset.Zero, size),
                topLeft = corner(top), topRight = corner(top),
                bottomRight = corner(r), bottomLeft = corner(r)
            )
        )
    }
}

private fun shellShape(radiusPx: Float, topRoundness: Float, side: ShellSide?,
        squeeze: Offset = Offset(1f, 1f)): Shape = when {
    side != null -> islandShellSideShape(radiusPx, side.onLeft, side.flat())
    squeeze.x != 1f || squeeze.y != 1f -> SqueezedShellShape(radiusPx, topRoundness, squeeze)
    else -> islandShellShape(radiusPx, topRoundness)
}

/**
 * BUG-020 (consommation batterie élevée), coupure 14 : une forme
 * neuve à chaque exécution du bloc de couche réassigne le contour
 * de l'ombre/du clip et réinvalide le dessin, même à géométrie
 * identique. Ce cache rend la même instance tant que rayon,
 * rondeur du haut, côté et squeeze quantifiés ne changent pas.
 */
internal class ShellShapeCache {
    private var key: List<Float>? = null
    private var shape: Shape? = null

    fun shape(radiusPx: Float, topRoundness: Float, side: ShellSide?, squeeze: Offset): Shape {
        val k = listOf(
            com.agupta07505.smartisland.model.ShellLayerQuantize.dp(radiusPx),
            com.agupta07505.smartisland.model.ShellLayerQuantize.fraction(topRoundness),
            if (side == null) -1f else if (side.onLeft) 0f else 1f,
            if (side == null) 0f else com.agupta07505.smartisland.model.ShellLayerQuantize.fraction(side.flat()),
            com.agupta07505.smartisland.model.ShellLayerQuantize.scale(squeeze.x),
            com.agupta07505.smartisland.model.ShellLayerQuantize.scale(squeeze.y)
        )
        val cached = shape
        if (cached != null && key == k) return cached
        val created = shellShape(k[0], k[1], side, Offset(k[4], k[5]))
        key = k
        shape = created
        return created
    }
}

/** Like `clip(shape)`, shape instance stable at rest (see [ShellShapeCache]). */
internal fun Modifier.islandShellClip(
    radius: () -> Dp, topRoundness: () -> Float, side: ShellSide? = null, squeeze: () -> Offset = NoSqueeze,
    cache: ShellShapeCache = ShellShapeCache()
): Modifier = graphicsLayer {
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.ShellClip)
    shape = cache.shape(radius().toPx(), topRoundness(), side, squeeze())
    clip = true
}

internal fun Modifier.islandShellShadow(
    radius: () -> Dp,
    topRoundness: () -> Float,
    elevation: Dp,
    /** 0..1, read where it is drawn */
    strength: () -> Float = { 1f },
    side: ShellSide? = null,
    squeeze: () -> Offset = NoSqueeze,
    cache: ShellShapeCache = ShellShapeCache()
): Modifier = graphicsLayer {
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.ShellShadow)
    shadowElevation = elevation.toPx() * strength().coerceIn(0f, 1f)
    shape = cache.shape(radius().toPx(), topRoundness(), side, squeeze())
    clip = false
    ambientShadowColor = Color.Black
    spotShadowColor = Color.Black
}

/** Like `background(brush or colour, shape, alpha)` */
internal fun Modifier.islandShellSurface(
    radius: () -> Dp,
    topRoundness: () -> Float,
    brush: Brush?,
    color: Color,
    alpha: () -> Float,
    /** Light look: the colour the island has when fully open. */
    expandedColor: Color? = null,
    expandedFraction: () -> Float = { 1f },
    side: ShellSide? = null,
    squeeze: () -> Offset = NoSqueeze,
    /** BUG-020 (1.11.64) : sondes E/F/H/I, branche gelée seule. */
    frozenProbe: Boolean = false
): Modifier = drawBehind {
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.ShellSurface)
    val a = alpha()
    val radiusDp = radius()
    val topRoundnessValue = topRoundness()
    val sideFlat = side?.flat()
    if (frozenProbe) {
        // Valeurs déjà calculées ci-dessus, aucune lecture
        // d'état ajoutée (flat déjà lu pour la forme de côté).
        com.agupta07505.smartisland.util.BatteryDiagnostics
            .onFrozenSurfaceDraw(
                radiusDp.value, topRoundnessValue, a, sideFlat
            )
    }
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(com.agupta07505.smartisland.util.LayerInput.SingleSurfaceAlpha, a)
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ShellRadius, radiusDp.value)
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(com.agupta07505.smartisland.util.LayerInput.ExpandProgress, expandedFraction())
    val r = radiusDp.toPx().coerceAtLeast(0f)
    val sq = squeeze()
    val squeezedR = squeezedCorner(r, size, sq.x.coerceAtLeast(0.001f), sq.y.coerceAtLeast(0.001f))
    val rx = squeezedR.x
    val ry = squeezedR.y
    val topR = r * topRoundnessValue.coerceIn(0f, 1f)
    val roundTop = topR >= r
    val fraction = if (expandedColor != null) expandedFraction().coerceIn(0f, 1f) else 1f
    val base = if (expandedColor != null) lerp(color, expandedColor, fraction) else color
    val brushAlpha = if (expandedColor != null) a * fraction else a
    val sidePath = if (side != null) {
        val path = squareTopPath.getOrSet { Path() }
        path.rewind()
        when (val o = islandShellSideShape(r, side.onLeft, sideFlat ?: 0f).createOutline(size, layoutDirection, this)) {
            is Outline.Rectangle -> path.addRect(o.rect)
            is Outline.Rounded -> path.addRoundRect(o.roundRect)
            is Outline.Generic -> path.addPath(o.path)
        }
        path
    } else null
    fun paint(fill: Color, shellBrush: Brush?, shellBrushAlpha: Float) {
        when {
            sidePath != null ->
                if (shellBrush != null) drawPath(sidePath, shellBrush, alpha = shellBrushAlpha) else drawPath(sidePath,
                    fill)
            roundTop -> {
                val corner = CornerRadius(rx, ry)
                if (shellBrush != null) drawRoundRect(shellBrush, size = size, cornerRadius = corner,
                    alpha = shellBrushAlpha)
                else drawRoundRect(fill, size = size, cornerRadius = corner)
            }
            else -> drawEasedTopShell(topR, r, sq, fill, shellBrush, shellBrushAlpha)
        }
    }
    // BUG-020 (1.11.64, phase 2) : section atrace préparée
    // pour une capture Perfetto courte locale si D reste seule
    // active ; diagnostic activé et branche gelée seulement,
    // aucun réseau, aucune permission. L'app ne peut pas
    // démarrer Perfetto seule (shell/Studio requis).
    val traceSection = frozenProbe &&
        com.agupta07505.smartisland.util.BatteryDiagnostics.enabled
    if (traceSection) Trace.beginSection("Ocelys surface coque gelée")
    try {
        if (brush != null && expandedColor != null) paint(base.copy(alpha = a), null, a)
        paint(base.copy(alpha = a), brush, brushAlpha)
    } finally {
        if (traceSection) Trace.endSection()
    }
}

private fun DrawScope.drawEasedTopShell(topR: Float, r: Float, sq: Offset, fill: Color, brush: Brush?,
        brushAlpha: Float) {
    val sx = sq.x.coerceAtLeast(0.001f)
    val sy = sq.y.coerceAtLeast(0.001f)
    fun c(v: Float) = squeezedCorner(v, size, sx, sy)
    val path = squareTopPath.getOrSet { Path() }
    path.rewind()
    path.addRoundRect(
        RoundRect(
            rect = Rect(Offset.Zero, size),
            topLeft = c(topR), topRight = c(topR),
            bottomRight = c(r), bottomLeft = c(r)
        )
    )
    if (brush != null) drawPath(path, brush, alpha = brushAlpha) else drawPath(path, fill)
}

private val squareTopPath = ThreadLocal<Path>()

private inline fun <T : Any> ThreadLocal<T>.getOrSet(create: () -> T): T = get() ?: create().also { set(it) }

/** A glow along the shell's boundary, drawn inside the clip as a few soft strokes that fade inward. */
internal fun Modifier.holdGlowOutline(shape: Density.() -> Shape, glow: () -> Float,
        color: Color = Color.White): Modifier = drawWithContent {
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.HoldGlow)
    drawContent()
    val g = glow()
    if (com.agupta07505.smartisland.util.BatteryDiagnostics.enabled) com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(com.agupta07505.smartisland.util.LayerInput.HoldGlowInput, g)
    if (g > 0.01f) {
        val outline = shape().createOutline(size, layoutDirection, this)
        val path = Path()
        when (outline) {
            is Outline.Rectangle -> path.addRect(outline.rect)
            is Outline.Rounded -> path.addRoundRect(outline.roundRect)
            is Outline.Generic -> path.addPath(outline.path)
        }
        val widthPx = HOLD_GLOW_WIDTH_DP.dp.toPx()
        // The clip keeps the inner half of each stroke: wide and faint first, thin and brighter last
        for (i in 3 downTo 1) {
            drawPath(
                path = path,
                color = color.copy(alpha = HOLD_GLOW_ALPHA * g / i),
                style = Stroke(width = widthPx * i / 3f * 2f)
            )
        }
    }
}

internal fun Modifier.lockCueOutline(shape: Density.() -> Shape, cue: () -> Float,
        color: Color = Color.White): Modifier = drawWithContent {
    com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerFrame(com.agupta07505.smartisland.util.IslandLayer.LockCue)
    drawContent()
    val c = cue()
    if (com.agupta07505.smartisland.util.BatteryDiagnostics.enabled) com.agupta07505.smartisland.util.BatteryDiagnostics.onLayerInput(com.agupta07505.smartisland.util.LayerInput.LockCueInput, c)
    if (c > 0.01f) {
        val cueOutline = shape().createOutline(size, layoutDirection, this)
        val cuePath = Path()
        when (cueOutline) {
            is Outline.Rectangle -> cuePath.addRect(cueOutline.rect)
            is Outline.Rounded -> cuePath.addRoundRect(cueOutline.roundRect)
            is Outline.Generic -> cuePath.addPath(cueOutline.path)
        }
        drawPath(
            path = cuePath,
            color = color.copy(alpha = LOCK_CUE_OUTLINE_ALPHA * c),
            style = Stroke(width = LOCK_CUE_OUTLINE_DP.dp.toPx() * 2f)
        )
    }
}
