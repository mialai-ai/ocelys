/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * DEMANDE-022 (aperçu et exploration des gestes) : contenu et dessin
 * de la bulle d'aperçu affichée pendant un geste de bord. La bulle
 * est dessinée dans la fenêtre de suivi existante
 * (GestureFollowFeedback, plein écran NON tactile) : aucune fenêtre
 * nouvelle, aucun risque tactile. Icône et nom sont résolus une fois
 * par changement d'action affichée, jamais à chaque déplacement.
 * Libellés et icônes viennent du catalogue partagé (ActionPicker),
 * icônes personnalisées et icône d'application respectées quand le
 * chemin existe déjà.
 */

package com.agupta07505.smartisland.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathFillType
import androidx.compose.ui.graphics.vector.PathSegment
import androidx.compose.ui.graphics.vector.PathSegmentType
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.core.graphics.drawable.toBitmap
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.model.GestureAction
import com.agupta07505.smartisland.model.GestureActionChoice
import com.agupta07505.smartisland.model.GestureEdge
import com.agupta07505.smartisland.model.GesturePreviewDisplay
import com.agupta07505.smartisland.model.GestureTrigger
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.ui.actions.gestureActionIcon
import com.agupta07505.smartisland.ui.actions.gestureActionLabelRes
import com.agupta07505.smartisland.util.IconPacks
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Contenu résolu de la bulle pour une action affichée. [armed] et
 * [progress] changent pendant le geste sans re-résoudre icône ni
 * nom : la vue copie la bulle avec le nouvel état.
 */
internal data class GesturePreviewBubble(
    val display: GesturePreviewDisplay,
    val title: String,
    val subtitle: String?,
    val iconApproach: Bitmap?,
    val iconArmed: Bitmap?,
    val none: Boolean,
    val armed: Boolean = false,
    val progress: Float? = null,
    val widthPx: Float,
    val heightPx: Float,
    val titleTextPx: Float,
    val subtitleTextPx: Float
)

internal object GesturePreviewResolver {

    private const val ICON_BITMAP_PX = 112

    // Cache borné des icônes d'application/personnalisées résolues :
    // explorer en basculant entre deux actions ne relit pas le
    // PackageManager à chaque bascule. La clé inclut les réglages
    // d'icônes personnalisées, un changement de pack ou de choix
    // invalide donc naturellement.
    private val drawableBitmapCache = LinkedHashMap<String, Bitmap>()

    private fun cachedDrawableBitmap(
        key: String,
        load: () -> android.graphics.drawable.Drawable?
    ): Bitmap? {
        synchronized(drawableBitmapCache) {
            drawableBitmapCache[key]?.let { return it }
        }
        val bitmap = load()?.let { drawable ->
            runCatching { drawable.toBitmap(ICON_BITMAP_PX, ICON_BITMAP_PX) }
                .getOrNull()
        } ?: return null
        synchronized(drawableBitmapCache) {
            drawableBitmapCache[key] = bitmap
            while (drawableBitmapCache.size > 32) {
                drawableBitmapCache.remove(drawableBitmapCache.keys.first())
            }
        }
        return bitmap
    }

    /**
     * Résout titre, sous-titre (type de geste quand il apporte une
     * information) et icônes. [compoundOnly] : déclencheur qui n'est
     * qu'une étape d'un geste composé, sans action directe — aperçu
     * générique honnête plutôt que « Aucune », qui mentirait.
     */
    fun resolve(
        context: Context,
        tools: ToolsSettings,
        choice: GestureActionChoice?,
        trigger: GestureTrigger?,
        compoundOnly: Boolean,
        display: GesturePreviewDisplay,
        accentColor: Int
    ): GesturePreviewBubble {
        val density = context.resources.displayMetrics.density
        val scaledDensity = context.resources.displayMetrics.scaledDensity
        val none = choice == null && !compoundOnly
        val title = when {
            compoundOnly ->
                context.getString(R.string.gesture_preview_compound_step)
            choice == null -> context.getString(R.string.gesture_action_none)
            choice.label.isNotBlank() -> choice.label
            else -> context.getString(gestureActionLabelRes(choice.action))
        }
        val subtitle = trigger?.let { triggerLabel(context, it) }
        val (iconApproach, iconArmed) = resolveIcons(
            context, tools, choice, compoundOnly, none, accentColor
        )
        val titleTextPx = 15f * scaledDensity
        val subtitleTextPx = 11.5f * scaledDensity
        val heightPx = (if (subtitle != null) 56f else 50f) * density
        val widthPx = when (display) {
            GesturePreviewDisplay.ICON -> heightPx
            GesturePreviewDisplay.ICON_TEXT, GesturePreviewDisplay.TEXT -> {
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = titleTextPx
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = subtitleTextPx
                }
                val maxTextPx = 190f * density
                val textWidth = min(
                    maxTextPx,
                    max(
                        titlePaint.measureText(title),
                        subtitle?.let { subtitlePaint.measureText(it) } ?: 0f
                    )
                )
                val iconWidth = if (display == GesturePreviewDisplay.ICON_TEXT) {
                    28f * density + 10f * density
                } else {
                    0f
                }
                iconWidth + textWidth + 28f * density
            }
        }
        return GesturePreviewBubble(
            display = display,
            title = ellipsize(title, titleTextPx, bold = true, maxPx = 190f * density),
            subtitle = subtitle?.let {
                ellipsize(it, subtitleTextPx, bold = false, maxPx = 190f * density)
            },
            iconApproach = iconApproach,
            iconArmed = iconArmed,
            none = none,
            widthPx = widthPx,
            heightPx = heightPx,
            titleTextPx = titleTextPx,
            subtitleTextPx = subtitleTextPx
        )
    }

    private fun triggerLabel(context: Context, trigger: GestureTrigger): String? =
        when (trigger) {
            // Le glisser simple n'a pas besoin d'étiquette.
            GestureTrigger.SWIPE -> null
            GestureTrigger.SWIPE_LONG ->
                context.getString(R.string.gesture_trigger_swipe_long)
            GestureTrigger.SWIPE_HOLD ->
                context.getString(R.string.gesture_trigger_swipe_hold)
            GestureTrigger.SWIPE_HOLD_LEFT ->
                context.getString(R.string.gesture_trigger_swipe_hold_left)
            GestureTrigger.SWIPE_HOLD_RIGHT ->
                context.getString(R.string.gesture_trigger_swipe_hold_right)
            GestureTrigger.SWIPE_HOLD_UP ->
                context.getString(R.string.gesture_trigger_swipe_hold_up)
            GestureTrigger.SWIPE_HOLD_DOWN ->
                context.getString(R.string.gesture_trigger_swipe_hold_down)
            GestureTrigger.SWIPE_LEFT ->
                context.getString(R.string.gesture_preview_dir_left)
            GestureTrigger.SWIPE_RIGHT ->
                context.getString(R.string.gesture_preview_dir_right)
            GestureTrigger.SWIPE_UP ->
                context.getString(R.string.gesture_preview_dir_up)
            GestureTrigger.SWIPE_DOWN ->
                context.getString(R.string.gesture_preview_dir_down)
            GestureTrigger.LONG_PRESS ->
                context.getString(R.string.gesture_trigger_long_press)
            GestureTrigger.TAP, GestureTrigger.DOUBLE_TAP -> null
        }

    private fun resolveIcons(
        context: Context,
        tools: ToolsSettings,
        choice: GestureActionChoice?,
        compoundOnly: Boolean,
        none: Boolean,
        accentColor: Int
    ): Pair<Bitmap?, Bitmap?> {
        if (compoundOnly) {
            return VectorIconRenderer.render(
                Icons.Rounded.Gesture, accentColor, ICON_BITMAP_PX
            ) to VectorIconRenderer.render(
                Icons.Rounded.Gesture, Color.WHITE, ICON_BITMAP_PX
            )
        }
        if (none || choice == null) {
            val grey = Color.rgb(0x9E, 0x9E, 0x9E)
            val bitmap = VectorIconRenderer.render(
                Icons.Rounded.Block, grey, ICON_BITMAP_PX
            )
            return bitmap to bitmap
        }
        // Icône personnalisée de l'action (idée 45), si elle existe.
        cachedDrawableBitmap(
            "action|${choice.action.name}|${tools.customIconsEnabled}|" +
                tools.actionIconChoices[choice.action.name].orEmpty()
        ) {
            IconPacks.actionIcon(context, tools, choice.action.name)
        }?.let { return it to it }
        // Ouvrir une application : son icône (personnalisée si un
        // pack/choix s'applique, sinon celle du système).
        val appPackage = when (choice.action) {
            GestureAction.OPEN_APP, GestureAction.OPEN_APP_FLOATING ->
                choice.target
            GestureAction.OPEN_SPLIT_PAIR ->
                choice.target.substringBefore('|')
            else -> ""
        }
        if (appPackage.isNotBlank()) {
            cachedDrawableBitmap(
                "app|$appPackage|${tools.customIconsEnabled}|" +
                    "${tools.customIconPackPackage}|" +
                    tools.appIconChoices[appPackage].orEmpty()
            ) {
                IconPacks.appIcon(context, tools, appPackage)
                    ?: runCatching {
                        context.packageManager.getApplicationIcon(appPackage)
                    }.getOrNull()
            }?.let { return it to it }
        }
        val vector = gestureActionIcon(choice.action)
        return VectorIconRenderer.render(vector, accentColor, ICON_BITMAP_PX) to
            VectorIconRenderer.render(vector, Color.WHITE, ICON_BITMAP_PX)
    }

    private fun ellipsize(
        text: String,
        textSizePx: Float,
        bold: Boolean,
        maxPx: Float
    ): String {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = textSizePx
            if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        if (paint.measureText(text) <= maxPx) return text
        val count = paint.breakText(text, true, maxPx, null)
        return text.take(max(1, count - 1)).trimEnd() + "…"
    }
}

/**
 * Dessin de la bulle : décalée en diagonale vers l'intérieur de
 * l'écran par rapport au doigt (jamais cachée dessous, même quand le
 * doigt avance loin), bornée à l'écran, très arrondie. État armé =
 * fond plein couleur d'accent ; en approche = fond sombre bordé
 * d'accent ; « Aucune » = grisé.
 */
internal object GesturePreviewBubbleDrawer {

    fun bounds(
        bubble: GesturePreviewBubble,
        edge: GestureEdge,
        fingerX: Float,
        fingerY: Float,
        screenWidth: Int,
        screenHeight: Int,
        density: Float
    ): RectF {
        val gap = 36f * density
        val margin = 8f * density
        var left: Float
        var top: Float
        when (edge) {
            GestureEdge.LEFT, GestureEdge.RIGHT -> {
                left = if (edge == GestureEdge.LEFT) {
                    fingerX + gap
                } else {
                    fingerX - gap - bubble.widthPx
                }
                // Au-dessus du doigt, en dessous si ça ne tient pas.
                top = fingerY - gap - bubble.heightPx
                if (top < margin) top = fingerY + gap
            }
            GestureEdge.TOP, GestureEdge.BOTTOM -> {
                top = if (edge == GestureEdge.TOP) {
                    fingerY + gap
                } else {
                    fingerY - gap - bubble.heightPx
                }
                left = fingerX + gap
                if (left + bubble.widthPx > screenWidth - margin) {
                    left = fingerX - gap - bubble.widthPx
                }
            }
        }
        left = left.coerceIn(
            margin, max(margin, screenWidth - margin - bubble.widthPx)
        )
        top = top.coerceIn(
            margin, max(margin, screenHeight - margin - bubble.heightPx)
        )
        return RectF(left, top, left + bubble.widthPx, top + bubble.heightPx)
    }

    fun draw(
        canvas: Canvas,
        bubble: GesturePreviewBubble,
        edge: GestureEdge,
        fingerX: Float,
        fingerY: Float,
        accentColor: Int,
        density: Float
    ) {
        val rect = bounds(
            bubble, edge, fingerX, fingerY, canvas.width, canvas.height, density
        )
        val radius = min(rect.height() / 2f, 22f * density)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Fond
        paint.style = Paint.Style.FILL
        paint.color = when {
            bubble.none -> Color.argb(230, 0x2A, 0x2A, 0x2A)
            bubble.armed -> accentColor
            else -> Color.argb(230, 0x20, 0x20, 0x26)
        }
        canvas.drawRoundRect(rect, radius, radius, paint)
        // Bordure
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f * density
        paint.color = when {
            bubble.none -> Color.argb(160, 0x9E, 0x9E, 0x9E)
            bubble.armed -> accentColor
            else -> accentColor
        }
        canvas.drawRoundRect(rect, radius, radius, paint)
        paint.style = Paint.Style.FILL

        val contentColor = when {
            bubble.none -> Color.rgb(0xB0, 0xB0, 0xB0)
            else -> Color.WHITE
        }
        var textLeft = rect.left + 14f * density
        if (bubble.display != GesturePreviewDisplay.TEXT) {
            val icon = if (bubble.armed) bubble.iconArmed else bubble.iconApproach
            val iconSide = if (bubble.display == GesturePreviewDisplay.ICON) {
                30f * density
            } else {
                28f * density
            }
            val iconLeft = if (bubble.display == GesturePreviewDisplay.ICON) {
                rect.centerX() - iconSide / 2f
            } else {
                rect.left + 14f * density
            }
            if (icon != null) {
                canvas.drawBitmap(
                    icon, null,
                    RectF(
                        iconLeft, rect.centerY() - iconSide / 2f,
                        iconLeft + iconSide, rect.centerY() + iconSide / 2f
                    ),
                    paint
                )
            }
            textLeft = iconLeft + iconSide + 10f * density
            // Progression du maintien/appui long, mode icône seule :
            // anneau autour de l'icône.
            val progress = bubble.progress
            if (bubble.display == GesturePreviewDisplay.ICON && progress != null) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f * density
                paint.strokeCap = Paint.Cap.ROUND
                paint.color = if (bubble.armed) Color.WHITE else accentColor
                val ring = iconSide / 2f + 6f * density
                canvas.drawArc(
                    RectF(
                        rect.centerX() - ring, rect.centerY() - ring,
                        rect.centerX() + ring, rect.centerY() + ring
                    ),
                    -90f, 360f * progress.coerceIn(0f, 1f), false, paint
                )
                paint.style = Paint.Style.FILL
            }
        }
        if (bubble.display != GesturePreviewDisplay.ICON) {
            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = bubble.titleTextPx
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                color = contentColor
            }
            val subtitle = bubble.subtitle
            if (subtitle == null) {
                val baseline = rect.centerY() -
                    (titlePaint.descent() + titlePaint.ascent()) / 2f
                canvas.drawText(bubble.title, textLeft, baseline, titlePaint)
            } else {
                val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = bubble.subtitleTextPx
                    color = if (bubble.none) {
                        contentColor
                    } else {
                        Color.argb(200, 0xFF, 0xFF, 0xFF)
                    }
                }
                val titleBaseline = rect.centerY() - 2f * density -
                    titlePaint.descent()
                canvas.drawText(bubble.title, textLeft, titleBaseline, titlePaint)
                val subtitleBaseline = rect.centerY() + 3f * density -
                    subtitlePaint.ascent()
                canvas.drawText(subtitle, textLeft, subtitleBaseline, subtitlePaint)
            }
            // Progression du maintien/appui long : barre en bas de la
            // bulle, lisible aussi en texte seul.
            val progress = bubble.progress
            if (progress != null) {
                val barLeft = rect.left + 14f * density
                val barRight = rect.right - 14f * density
                val barTop = rect.bottom - 7f * density
                val barHeight = 3.5f * density
                paint.color = Color.argb(70, 0xFF, 0xFF, 0xFF)
                canvas.drawRoundRect(
                    RectF(barLeft, barTop, barRight, barTop + barHeight),
                    barHeight / 2f, barHeight / 2f, paint
                )
                paint.color = if (bubble.armed) Color.WHITE else accentColor
                canvas.drawRoundRect(
                    RectF(
                        barLeft, barTop,
                        barLeft + (barRight - barLeft) *
                            progress.coerceIn(0f, 1f),
                        barTop + barHeight
                    ),
                    barHeight / 2f, barHeight / 2f, paint
                )
            }
        }
    }
}

/**
 * Rendu des icônes vectorielles du catalogue (ImageVector Material)
 * en Bitmap teinté, hors composition : la fenêtre de suivi dessine
 * au Canvas. Cache borné par icône + teinte ; une icône déjà rendue
 * ne coûte rien aux gestes suivants.
 */
internal object VectorIconRenderer {

    private const val MAX_CACHED = 64
    private val cache = LinkedHashMap<String, Bitmap>()

    fun render(vector: ImageVector, tint: Int, sizePx: Int): Bitmap? {
        val key = "${vector.name}|$tint|$sizePx"
        synchronized(cache) { cache[key]?.let { return it } }
        val bitmap = runCatching { renderUncached(vector, tint, sizePx) }
            .getOrNull() ?: return null
        synchronized(cache) {
            cache[key] = bitmap
            while (cache.size > MAX_CACHED) {
                cache.remove(cache.keys.first())
            }
        }
        return bitmap
    }

    private fun renderUncached(
        vector: ImageVector,
        tint: Int,
        sizePx: Int
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val scaleX = sizePx / vector.viewportWidth
        val scaleY = sizePx / vector.viewportHeight
        canvas.scale(scaleX, scaleY)
        drawGroup(canvas, vector.root, tint)
        return bitmap
    }

    private fun drawGroup(canvas: Canvas, group: VectorGroup, tint: Int) {
        canvas.save()
        canvas.translate(group.translationX, group.translationY)
        canvas.rotate(group.rotation, group.pivotX, group.pivotY)
        canvas.scale(group.scaleX, group.scaleY, group.pivotX, group.pivotY)
        group.children.forEach { node: VectorNode ->
            when (node) {
                is VectorGroup -> drawGroup(canvas, node, tint)
                is VectorPath -> drawPath(canvas, node, tint)
            }
        }
        canvas.restore()
    }

    private fun drawPath(canvas: Canvas, vectorPath: VectorPath, tint: Int) {
        val path = pathFromSegments(vectorPath.pathData)
        path.fillType = if (vectorPath.pathFillType == PathFillType.EvenOdd) {
            Path.FillType.EVEN_ODD
        } else {
            Path.FillType.WINDING
        }
        if (vectorPath.fill != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = tint
                alpha = (vectorPath.fillAlpha * 255f).toInt().coerceIn(0, 255)
            }
            canvas.drawPath(path, paint)
        }
        if (vectorPath.stroke != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = tint
                alpha = (vectorPath.strokeAlpha * 255f).toInt().coerceIn(0, 255)
                strokeWidth = vectorPath.strokeLineWidth
                strokeCap = when (vectorPath.strokeLineCap) {
                    androidx.compose.ui.graphics.StrokeCap.Round -> Paint.Cap.ROUND
                    androidx.compose.ui.graphics.StrokeCap.Square -> Paint.Cap.SQUARE
                    else -> Paint.Cap.BUTT
                }
                strokeJoin = when (vectorPath.strokeLineJoin) {
                    androidx.compose.ui.graphics.StrokeJoin.Round -> Paint.Join.ROUND
                    androidx.compose.ui.graphics.StrokeJoin.Bevel -> Paint.Join.BEVEL
                    else -> Paint.Join.MITER
                }
                strokeMiter = vectorPath.strokeLineMiter
            }
            canvas.drawPath(path, paint)
        }
    }

    /** Conversion des segments SVG/Compose en android.graphics.Path. */
    private fun pathFromSegments(segments: List<PathSegment>): Path {
        val path = Path()
        var currentX = 0f
        var currentY = 0f
        var startX = 0f
        var startY = 0f
        var lastCurveControlX: Float? = null
        var lastCurveControlY: Float? = null
        var lastQuadControlX: Float? = null
        var lastQuadControlY: Float? = null
        segments.forEach { segment ->
            val p = segment.points
            when (segment.type) {
                PathSegmentType.MoveTo -> {
                    currentX = p[0]; currentY = p[1]
                    startX = currentX; startY = currentY
                    path.moveTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.RelativeMoveTo -> {
                    currentX += p[0]; currentY += p[1]
                    startX = currentX; startY = currentY
                    path.moveTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.LineTo -> {
                    currentX = p[0]; currentY = p[1]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.RelativeLineTo -> {
                    currentX += p[0]; currentY += p[1]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.HorizontalTo -> {
                    currentX = p[0]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.RelativeHorizontalTo -> {
                    currentX += p[0]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.VerticalTo -> {
                    currentY = p[0]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.RelativeVerticalTo -> {
                    currentY += p[0]
                    path.lineTo(currentX, currentY)
                    lastCurveControlX = null; lastQuadControlX = null
                }
                PathSegmentType.CurveTo -> {
                    path.cubicTo(p[0], p[1], p[2], p[3], p[4], p[5])
                    lastCurveControlX = p[2]; lastCurveControlY = p[3]
                    lastQuadControlX = null
                    currentX = p[4]; currentY = p[5]
                }
                PathSegmentType.RelativeCurveTo -> {
                    path.cubicTo(
                        currentX + p[0], currentY + p[1],
                        currentX + p[2], currentY + p[3],
                        currentX + p[4], currentY + p[5]
                    )
                    lastCurveControlX = currentX + p[2]
                    lastCurveControlY = currentY + p[3]
                    lastQuadControlX = null
                    currentX += p[4]; currentY += p[5]
                }
                PathSegmentType.ReflectiveCurveTo -> {
                    val reflectedX = if (lastCurveControlX != null) {
                        2f * currentX - lastCurveControlX!!
                    } else {
                        currentX
                    }
                    val reflectedY = if (lastCurveControlY != null) {
                        2f * currentY - lastCurveControlY!!
                    } else {
                        currentY
                    }
                    path.cubicTo(reflectedX, reflectedY, p[0], p[1], p[2], p[3])
                    lastCurveControlX = p[0]; lastCurveControlY = p[1]
                    lastQuadControlX = null
                    currentX = p[2]; currentY = p[3]
                }
                PathSegmentType.RelativeReflectiveCurveTo -> {
                    val reflectedX = if (lastCurveControlX != null) {
                        2f * currentX - lastCurveControlX!!
                    } else {
                        currentX
                    }
                    val reflectedY = if (lastCurveControlY != null) {
                        2f * currentY - lastCurveControlY!!
                    } else {
                        currentY
                    }
                    path.cubicTo(
                        reflectedX, reflectedY,
                        currentX + p[0], currentY + p[1],
                        currentX + p[2], currentY + p[3]
                    )
                    lastCurveControlX = currentX + p[0]
                    lastCurveControlY = currentY + p[1]
                    lastQuadControlX = null
                    currentX += p[2]; currentY += p[3]
                }
                PathSegmentType.QuadTo -> {
                    path.quadTo(p[0], p[1], p[2], p[3])
                    lastQuadControlX = p[0]; lastQuadControlY = p[1]
                    lastCurveControlX = null
                    currentX = p[2]; currentY = p[3]
                }
                PathSegmentType.RelativeQuadTo -> {
                    path.quadTo(
                        currentX + p[0], currentY + p[1],
                        currentX + p[2], currentY + p[3]
                    )
                    lastQuadControlX = currentX + p[0]
                    lastQuadControlY = currentY + p[1]
                    lastCurveControlX = null
                    currentX += p[2]; currentY += p[3]
                }
                PathSegmentType.ReflectiveQuadTo -> {
                    val reflectedX = if (lastQuadControlX != null) {
                        2f * currentX - lastQuadControlX!!
                    } else {
                        currentX
                    }
                    val reflectedY = if (lastQuadControlY != null) {
                        2f * currentY - lastQuadControlY!!
                    } else {
                        currentY
                    }
                    path.quadTo(reflectedX, reflectedY, p[0], p[1])
                    lastQuadControlX = reflectedX; lastQuadControlY = reflectedY
                    lastCurveControlX = null
                    currentX = p[0]; currentY = p[1]
                }
                PathSegmentType.RelativeReflectiveQuadTo -> {
                    val reflectedX = if (lastQuadControlX != null) {
                        2f * currentX - lastQuadControlX!!
                    } else {
                        currentX
                    }
                    val reflectedY = if (lastQuadControlY != null) {
                        2f * currentY - lastQuadControlY!!
                    } else {
                        currentY
                    }
                    path.quadTo(
                        reflectedX, reflectedY,
                        currentX + p[0], currentY + p[1]
                    )
                    lastQuadControlX = reflectedX; lastQuadControlY = reflectedY
                    lastCurveControlX = null
                    currentX += p[0]; currentY += p[1]
                }
                PathSegmentType.ArcTo -> {
                    arcTo(
                        path, currentX, currentY,
                        p[0], p[1], p[2], p[3] != 0f, p[4] != 0f, p[5], p[6]
                    )
                    lastCurveControlX = null; lastQuadControlX = null
                    currentX = p[5]; currentY = p[6]
                }
                PathSegmentType.RelativeArcTo -> {
                    arcTo(
                        path, currentX, currentY,
                        p[0], p[1], p[2], p[3] != 0f, p[4] != 0f,
                        currentX + p[5], currentY + p[6]
                    )
                    lastCurveControlX = null; lastQuadControlX = null
                    currentX += p[5]; currentY += p[6]
                }
                PathSegmentType.Close -> {
                    path.close()
                    currentX = startX; currentY = startY
                    lastCurveControlX = null; lastQuadControlX = null
                }
            }
        }
        return path
    }

    /** Arc elliptique SVG (conversion extrémités vers centre, F.6.5),
     *  échantillonné en segments : suffisant à taille d'icône. */
    private fun arcTo(
        path: Path,
        x1: Float, y1: Float,
        radiusXIn: Float, radiusYIn: Float,
        rotationDegrees: Float,
        largeArc: Boolean, sweep: Boolean,
        x2: Float, y2: Float
    ) {
        var radiusX = abs(radiusXIn)
        var radiusY = abs(radiusYIn)
        if (radiusX == 0f || radiusY == 0f || (x1 == x2 && y1 == y2)) {
            path.lineTo(x2, y2)
            return
        }
        val phi = Math.toRadians(rotationDegrees.toDouble())
        val cosPhi = cos(phi)
        val sinPhi = sin(phi)
        val dx = (x1 - x2) / 2.0
        val dy = (y1 - y2) / 2.0
        val x1Prime = cosPhi * dx + sinPhi * dy
        val y1Prime = -sinPhi * dx + cosPhi * dy
        val lambda = x1Prime * x1Prime / (radiusX * radiusX) +
            y1Prime * y1Prime / (radiusY * radiusY)
        if (lambda > 1.0) {
            val factor = sqrt(lambda)
            radiusX = (radiusX * factor).toFloat()
            radiusY = (radiusY * factor).toFloat()
        }
        val numerator = radiusX.toDouble() * radiusX * radiusY * radiusY -
            radiusX.toDouble() * radiusX * y1Prime * y1Prime -
            radiusY.toDouble() * radiusY * x1Prime * x1Prime
        val denominator = radiusX.toDouble() * radiusX * y1Prime * y1Prime +
            radiusY.toDouble() * radiusY * x1Prime * x1Prime
        var coefficient = if (denominator == 0.0) {
            0.0
        } else {
            sqrt(max(0.0, numerator / denominator))
        }
        if (largeArc == sweep) coefficient = -coefficient
        val cxPrime = coefficient * radiusX * y1Prime / radiusY
        val cyPrime = -coefficient * radiusY * x1Prime / radiusX
        val centerX = cosPhi * cxPrime - sinPhi * cyPrime + (x1 + x2) / 2.0
        val centerY = sinPhi * cxPrime + cosPhi * cyPrime + (y1 + y2) / 2.0
        fun angle(ux: Double, uy: Double, vx: Double, vy: Double): Double {
            val dot = ux * vx + uy * vy
            val length = sqrt((ux * ux + uy * uy) * (vx * vx + vy * vy))
            var result = Math.acos((dot / length).coerceIn(-1.0, 1.0))
            if (ux * vy - uy * vx < 0) result = -result
            return result
        }
        val startAngle = angle(
            1.0, 0.0,
            (x1Prime - cxPrime) / radiusX, (y1Prime - cyPrime) / radiusY
        )
        var sweepAngle = angle(
            (x1Prime - cxPrime) / radiusX, (y1Prime - cyPrime) / radiusY,
            (-x1Prime - cxPrime) / radiusX, (-y1Prime - cyPrime) / radiusY
        )
        if (!sweep && sweepAngle > 0) sweepAngle -= 2.0 * Math.PI
        if (sweep && sweepAngle < 0) sweepAngle += 2.0 * Math.PI
        val steps = max(4, ceil(abs(sweepAngle) / (Math.PI / 16.0)).toInt())
        for (step in 1..steps) {
            val theta = startAngle + sweepAngle * step / steps
            val ellipseX = radiusX * cos(theta)
            val ellipseY = radiusY * sin(theta)
            val x = centerX + cosPhi * ellipseX - sinPhi * ellipseY
            val y = centerY + sinPhi * ellipseX + cosPhi * ellipseY
            path.lineTo(x.toFloat(), y.toFloat())
        }
    }
}
