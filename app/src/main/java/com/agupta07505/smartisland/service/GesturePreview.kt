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
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import kotlin.math.max
import kotlin.math.min

/**
 * Contenu résolu de la bulle pour une action affichée. [armed] et
 * [progress] changent pendant le geste sans re-résoudre icône ni
 * nom : la vue copie la bulle avec le nouvel état.
 */
internal sealed interface GesturePreviewIcon {
    data class Vector(val imageVector: ImageVector) : GesturePreviewIcon
    data class Raster(val bitmap: Bitmap) : GesturePreviewIcon
}

internal data class GesturePreviewBubble(
    val display: GesturePreviewDisplay,
    val title: String,
    val subtitle: String?,
    val icon: GesturePreviewIcon,
    val none: Boolean,
    val armed: Boolean = false,
    val progress: Float? = null,
    /** Issue #41 : bulle discrète (petite, transparente). */
    val discreet: Boolean = false,
    /**
     * Issue #41 : candidat = glisser de base non directionnel.
     * La bulle montre alors un chevron animé vers l'intérieur,
     * pour le distinguer des glissés directionnels étiquetés.
     */
    val baseSwipe: Boolean = false,
    /** Bord du geste, pour orienter le chevron du glisser de base. */
    val edge: GestureEdge = GestureEdge.LEFT,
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
        discreet: Boolean = false,
        // #19 : sous-titre libre (geste deux doigts, élément) et
        // titre libre (ouverture de menu) ; null = comportement
        // historique des gestes de bord, inchangé.
        subtitleOverride: String? = null,
        titleOverride: String? = null
    ): GesturePreviewBubble {
        val density = context.resources.displayMetrics.density
        val scaledDensity = context.resources.displayMetrics.scaledDensity
        val none = choice == null && !compoundOnly && titleOverride == null
        val title = when {
            titleOverride != null -> titleOverride
            compoundOnly ->
                context.getString(R.string.gesture_preview_compound_step)
            choice == null -> context.getString(R.string.gesture_action_none)
            choice.label.isNotBlank() -> choice.label
            else -> context.getString(gestureActionLabelRes(choice.action))
        }
        val subtitle = subtitleOverride
            ?: trigger?.let { triggerLabel(context, it) }
        val icon = resolveIcon(context, tools, choice, compoundOnly, none)
        val titleTextPx = (if (discreet) 13f else 15f) * scaledDensity
        val subtitleTextPx = (if (discreet) 10.5f else 11.5f) * scaledDensity
        val heightPx = (when {
            discreet && subtitle != null -> 46f
            discreet -> 40f
            subtitle != null -> 56f
            else -> 50f
        }) * density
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
                val maxTextPx = (if (discreet) 150f else 190f) * density
                val textWidth = min(
                    maxTextPx,
                    max(
                        titlePaint.measureText(title),
                        subtitle?.let { subtitlePaint.measureText(it) } ?: 0f
                    )
                )
                val iconWidth = if (display == GesturePreviewDisplay.ICON_TEXT) {
                    (if (discreet) 22f else 28f) * density +
                        (if (discreet) 8f else 10f) * density
                } else {
                    0f
                }
                // Chevron du glisser de base (issue #41).
                val chevronWidth = if (trigger == GestureTrigger.SWIPE) {
                    26f * density
                } else {
                    0f
                }
                iconWidth + textWidth + chevronWidth +
                    (if (discreet) 20f else 28f) * density
            }
        }
        return GesturePreviewBubble(
            display = display,
            title = ellipsize(
                title, titleTextPx, bold = true,
                maxPx = (if (discreet) 150f else 190f) * density
            ),
            subtitle = subtitle?.let {
                ellipsize(
                    it, subtitleTextPx, bold = false,
                    maxPx = (if (discreet) 150f else 190f) * density
                )
            },
            icon = icon,
            none = none,
            discreet = discreet,
            baseSwipe = trigger == GestureTrigger.SWIPE,
            widthPx = widthPx,
            heightPx = heightPx,
            titleTextPx = titleTextPx,
            subtitleTextPx = subtitleTextPx
        )
    }

    private fun triggerLabel(context: Context, trigger: GestureTrigger): String? =
        when (trigger) {
            // Issue #41 : le glisser de base non directionnel est
            // étiqueté comme les autres, avec son chevron animé.
            GestureTrigger.SWIPE ->
                context.getString(R.string.gesture_preview_swipe_base)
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

    private fun resolveIcon(
        context: Context,
        tools: ToolsSettings,
        choice: GestureActionChoice?,
        compoundOnly: Boolean,
        none: Boolean
    ): GesturePreviewIcon {
        if (compoundOnly) {
            return GesturePreviewIcon.Vector(Icons.Rounded.Gesture)
        }
        if (none || choice == null) {
            return GesturePreviewIcon.Vector(Icons.Rounded.Block)
        }
        // Icône personnalisée de l'action (idée 45), si elle existe.
        cachedDrawableBitmap(
            "action|${choice.action.name}|${tools.customIconsEnabled}|" +
                tools.actionIconChoices[choice.action.name].orEmpty()
        ) {
            IconPacks.actionIcon(context, tools, choice.action.name)
        }?.let { return GesturePreviewIcon.Raster(it) }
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
            }?.let { return GesturePreviewIcon.Raster(it) }
        }
        return GesturePreviewIcon.Vector(gestureActionIcon(choice.action))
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
        val gap = (if (bubble.discreet) 24f else 36f) * density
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

}

/**
 * Contenu Compose de la bulle, hébergé dans la fenêtre de suivi
 * existante (plein écran NON tactile) : les icônes vectorielles du
 * catalogue ne se rendent que par composition dans l'API Compose
 * actuelle. Recomposition seulement quand le candidat,
 * l'armement ou la progression changent ; le déplacement du
 * doigt ne fait que déplacer la vue. Seule animation propre :
 * le chevron du glisser de base (issue #41), un aller simple
 * borné à l'apparition et à l'armement, coupé si les animations
 * système sont désactivées.
 * État armé = fond plein couleur d'accent ; en approche = fond
 * sombre bordé d'accent ; « Aucune » = grisé. En mode discret,
 * fond sombre translucide dans tous les états, armé compris.
 */
@Composable
internal fun GesturePreviewBubbleContent(
    bubble: GesturePreviewBubble,
    accentColor: Int
) {
    val accent = ComposeColor(accentColor)
    val background = when {
        bubble.discreet && bubble.none -> ComposeColor(0xB32A2A2A)
        bubble.discreet && bubble.armed -> ComposeColor(0xCC202026)
        bubble.discreet -> ComposeColor(0xB3202026)
        bubble.none -> ComposeColor(0xE62A2A2A)
        bubble.armed -> accent
        else -> ComposeColor(0xE6202026)
    }
    val borderColor = if (bubble.none) {
        ComposeColor(0xA69E9E9E)
    } else if (bubble.discreet) {
        accent.copy(alpha = 0.8f)
    } else {
        accent
    }
    val contentColor = if (bubble.none) {
        ComposeColor(0xFFB0B0B0)
    } else {
        ComposeColor.White
    }
    val iconTint = when {
        bubble.none -> ComposeColor(0xFF9E9E9E)
        bubble.armed && !bubble.discreet -> ComposeColor.White
        else -> accent
    }
    val shape = RoundedCornerShape(if (bubble.discreet) 18.dp else 22.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clearAndSetSemantics { }
            .clip(shape)
            .background(background)
            .border(if (bubble.discreet) 1.dp else 1.5.dp, borderColor, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (bubble.discreet) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (
                bubble.display == GesturePreviewDisplay.ICON
            ) {
                Arrangement.Center
            } else {
                Arrangement.Start
            }
        ) {
            if (bubble.display != GesturePreviewDisplay.TEXT) {
                Box(contentAlignment = Alignment.Center) {
                    val iconSize = when {
                        bubble.discreet -> 22.dp
                        bubble.display == GesturePreviewDisplay.ICON -> 30.dp
                        else -> 28.dp
                    }
                    when (val icon = bubble.icon) {
                        is GesturePreviewIcon.Vector -> Icon(
                            imageVector = icon.imageVector,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(iconSize)
                        )
                        is GesturePreviewIcon.Raster -> Image(
                            bitmap = icon.bitmap.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(iconSize)
                        )
                    }
                    // Progression maintien/appui long, icône seule :
                    // anneau autour de l'icône.
                    val progress = bubble.progress
                    if (bubble.display == GesturePreviewDisplay.ICON &&
                        progress != null
                    ) {
                        Canvas(modifier = Modifier.size(42.dp)) {
                            val stroke = 3.dp.toPx()
                            drawArc(
                                color = if (bubble.armed && !bubble.discreet) {
                                    ComposeColor.White
                                } else {
                                    accent
                                },
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                                useCenter = false,
                                topLeft = Offset(stroke / 2f, stroke / 2f),
                                size = Size(
                                    size.width - stroke,
                                    size.height - stroke
                                ),
                                style = Stroke(
                                    width = stroke, cap = StrokeCap.Round
                                )
                            )
                        }
                    }
                }
            }
            if (bubble.display != GesturePreviewDisplay.ICON) {
                Column(
                    modifier = Modifier.padding(
                        start = if (
                            bubble.display ==
                            GesturePreviewDisplay.ICON_TEXT
                        ) {
                            10.dp
                        } else {
                            0.dp
                        }
                    )
                ) {
                    Text(
                        text = bubble.title,
                        color = contentColor,
                        fontSize = if (bubble.discreet) 13.sp else 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    bubble.subtitle?.let { subtitle ->
                        Text(
                            text = subtitle,
                            color = if (bubble.none) {
                                contentColor
                            } else {
                                ComposeColor(0xC8FFFFFF)
                            },
                            fontSize = if (bubble.discreet) 10.5.sp else 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Pas de place pour le chevron en icône seule : la
            // marque d'activation le montre quand même au départ.
            if (bubble.baseSwipe &&
                bubble.display != GesturePreviewDisplay.ICON
            ) {
                BaseSwipeChevron(
                    edge = bubble.edge,
                    armed = bubble.armed,
                    color = if (bubble.none) {
                        ComposeColor(0xFF9E9E9E)
                    } else if (bubble.armed && !bubble.discreet) {
                        ComposeColor.White
                    } else {
                        accent
                    },
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        // Progression maintien/appui long : barre en bas de la
        // bulle, lisible aussi en texte seul.
        val progress = bubble.progress
        if (bubble.display != GesturePreviewDisplay.ICON &&
            progress != null
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 5.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ComposeColor(0x46FFFFFF))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (bubble.armed && !bubble.discreet) {
                                ComposeColor.White
                            } else {
                                accent
                            }
                        )
                )
            }
        }
    }
}

/**
 * Issue #41 : chevron du glisser de base non directionnel,
 * pointant vers l'intérieur de l'écran depuis le bord du geste.
 * Un seul aller borné (450 ms) à l'apparition du candidat et à
 * son armement ; animations système coupées = chevron fixe.
 * Aucune boucle : rien ne tourne doigt immobile, et la bulle
 * disparaît avec la fenêtre de suivi (relâchement, écran éteint).
 */
@Composable
private fun BaseSwipeChevron(
    edge: GestureEdge,
    armed: Boolean,
    color: ComposeColor,
    modifier: Modifier = Modifier
) {
    val animationsOff =
        com.agupta07505.smartisland.util.SystemAnimScale.animationsOff()
    val slide = remember { Animatable(if (animationsOff) 1f else 0f) }
    LaunchedEffect(armed, animationsOff) {
        if (animationsOff) {
            slide.snapTo(1f)
        } else {
            slide.snapTo(0f)
            slide.animateTo(1f, tween(durationMillis = 450))
        }
    }
    Canvas(modifier = modifier.size(20.dp)) {
        // Direction vers l'intérieur, en vecteur unitaire.
        val (dirX, dirY) = when (edge) {
            GestureEdge.LEFT -> 1f to 0f
            GestureEdge.RIGHT -> -1f to 0f
            GestureEdge.TOP -> 0f to 1f
            GestureEdge.BOTTOM -> 0f to -1f
        }
        val travel = (slide.value - 0.5f) * 6.dp.toPx()
        val centerX = size.width / 2f + dirX * travel
        val centerY = size.height / 2f + dirY * travel
        val arm = 6.dp.toPx()
        val tipX = centerX + dirX * arm * 0.7f
        val tipY = centerY + dirY * arm * 0.7f
        // Perpendiculaire pour les deux branches du chevron.
        val perpX = -dirY
        val perpY = dirX
        val backX = centerX - dirX * arm * 0.7f
        val backY = centerY - dirY * arm * 0.7f
        val alpha = 0.35f + 0.65f * slide.value
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(backX + perpX * arm, backY + perpY * arm),
            end = Offset(tipX, tipY),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color.copy(alpha = alpha),
            start = Offset(backX - perpX * arm, backY - perpY * arm),
            end = Offset(tipX, tipY),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round
        )
    }
}

/**
 * #19 : affichage de la bulle hors gestes de bord (éléments,
 * deux doigts), dans la même fenêtre plein écran NON tactile que
 * l'aperçu de bord (GestureFollowFeedback) : aucune fenêtre
 * nouvelle, aucun risque tactile, fermeture garantie par le délai
 * maximal de cette fenêtre et par [dismiss] au relâchement, à
 * l'annulation et au détachement de la surface. Le bord passé au
 * placement est le côté de l'écran où se trouve le doigt : la bulle
 * se décale vers l'intérieur, jamais sous le doigt.
 */
internal object GesturePreviewBubbleHost {

    fun show(
        context: Context,
        bubble: GesturePreviewBubble,
        accentColor: Int,
        fingerX: Float,
        fingerY: Float,
        screenWidth: Int
    ) {
        GestureFollowFeedback.show(
            context = context,
            edge = if (fingerX < screenWidth / 2f) {
                GestureEdge.LEFT
            } else {
                GestureEdge.RIGHT
            },
            style = com.agupta07505.smartisland.model
                .GestureAnimation.NONE,
            color = accentColor,
            progress = 0f,
            progressLong = false,
            fingerX = fingerX,
            fingerY = fingerY,
            zoneLeft = fingerX,
            zoneTop = fingerY,
            zoneWidth = 1f,
            zoneHeight = 1f,
            preview = bubble
        )
    }

    fun dismiss(context: Context) {
        if (GestureFollowFeedback.isShowing) {
            GestureFollowFeedback.dismiss(context)
        }
    }
}
