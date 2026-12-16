// Attention : Code généré par IA
package dev.miai.orbittouch.icons

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.miai.orbittouch.model.FloatingIcon
import dev.miai.orbittouch.model.GestureAction
import dev.miai.orbittouch.model.WidgetKind
import kotlin.math.cos
import kotlin.math.sin

/**
 * Icônes vectorielles dessinées en Canvas, style Material (trait arrondi,
 * grille 24). Remplacent tous les emojis/glyphes texte (0.8.0, demande
 * de Miai). Aucune police d'icônes, aucune dépendance.
 */
fun actionIconName(action: GestureAction): String = when (action) {
    GestureAction.NONE -> "none"
    GestureAction.BACK -> "back"
    GestureAction.HOME -> "home"
    GestureAction.RECENTS -> "grid"
    GestureAction.NOTIFICATIONS -> "bell"
    GestureAction.QUICK_SETTINGS -> "settings"
    GestureAction.SPLIT_SCREEN -> "split"
    GestureAction.SCREENSHOT -> "screenshot"
    GestureAction.LOCK_SCREEN -> "lock"
    GestureAction.POWER_MENU -> "power"
    GestureAction.FLASHLIGHT -> "flash"
    GestureAction.VOLUME_UP -> "volume"
    GestureAction.VOLUME_DOWN -> "volume"
    GestureAction.MEDIA_PLAY_PAUSE -> "play"
    GestureAction.MEDIA_NEXT -> "next"
    GestureAction.MEDIA_PREVIOUS -> "previous"
    GestureAction.OPEN_APP -> "grid"
    GestureAction.PREVIOUS_APP -> "swap"
    GestureAction.OPEN_FILE -> "file"
    GestureAction.TOGGLE_WIDGET -> "widget"
    GestureAction.VOLUME_PANEL -> "volume"
    GestureAction.BRIGHTNESS_PANEL -> "brightness"
    GestureAction.RUN_MACRO -> "macro"
    GestureAction.PASTE_TEXT -> "clipboard"
    GestureAction.CLIPBOARD_PANEL -> "clipboard"
    GestureAction.ROTATION_AUTO -> "rotation"
    GestureAction.DO_NOT_DISTURB -> "dnd"
    GestureAction.TIMER_EXPRESS -> "timer"
    GestureAction.OPEN_SETTING -> "settings"
    GestureAction.SWITCH_PROFILE -> "orbit"
    GestureAction.SUBMENU -> "submenu"
    GestureAction.INPUT_METHOD -> "keyboard"
}

fun floatingIconName(icon: FloatingIcon): String = when (icon) {
    FloatingIcon.ORBIT -> "orbit"
    FloatingIcon.HOME -> "home"
    FloatingIcon.BACK -> "back"
    FloatingIcon.GRID -> "grid"
    FloatingIcon.BELL -> "bell"
    FloatingIcon.FLASHLIGHT -> "flash"
    FloatingIcon.PLAY -> "play"
    FloatingIcon.PLUS -> "plus"
    FloatingIcon.STAR -> "star"
    FloatingIcon.LOCK -> "lock"
}

fun widgetIconName(kind: WidgetKind): String = when (kind) {
    WidgetKind.AGENDA -> "calendar"
    WidgetKind.TASKS -> "check"
    WidgetKind.NOTES -> "note"
    WidgetKind.LAUNCHER -> "grid"
    WidgetKind.MEDIA -> "music"
    WidgetKind.BATTERY -> "battery"
    WidgetKind.CONTROLS -> "controls"
    WidgetKind.CLIPBOARD -> "clipboard"
}

/** Dessine l'icône [name] centrée en (cx, cy), taille [size] px, couleur [color]. */
fun drawOrbitIcon(
    canvas: Canvas,
    name: String,
    cx: Float,
    cy: Float,
    size: Float,
    color: Int,
    alpha: Int = 255,
) {
    val u = size / 24f
    fun x(v: Float) = cx + (v - 12f) * u
    fun y(v: Float) = cy + (v - 12f) * u
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * u
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
        this.alpha = alpha
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        this.color = color
        this.alpha = alpha
    }
    fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
        canvas.drawLine(x(x1), y(y1), x(x2), y(y2), stroke)
    fun circle(cxv: Float, cyv: Float, r: Float, filled: Boolean = false) =
        canvas.drawCircle(x(cxv), y(cyv), r * u, if (filled) fill else stroke)
    fun rect(l: Float, t: Float, r: Float, b: Float, rad: Float = 2f, filled: Boolean = false) =
        canvas.drawRoundRect(
            RectF(x(l), y(t), x(r), y(b)), rad * u, rad * u,
            if (filled) fill else stroke,
        )
    fun poly(points: List<Pair<Float, Float>>, filled: Boolean = true, close: Boolean = true) {
        val path = Path()
        points.forEachIndexed { i, (px, py) ->
            if (i == 0) path.moveTo(x(px), y(py)) else path.lineTo(x(px), y(py))
        }
        if (close) path.close()
        canvas.drawPath(path, if (filled) fill else stroke)
    }
    fun arc(l: Float, t: Float, r: Float, b: Float, start: Float, sweep: Float) =
        canvas.drawArc(RectF(x(l), y(t), x(r), y(b)), start, sweep, false, stroke)

    when (name) {
        "back" -> { line(20f, 12f, 5f, 12f); poly(listOf(11f to 5f, 4f to 12f, 11f to 19f), filled = false, close = false) }
        "forward", "open" -> { line(4f, 12f, 19f, 12f); poly(listOf(13f to 5f, 20f to 12f, 13f to 19f), filled = false, close = false) }
        "home" -> { poly(listOf(4f to 11f, 12f to 4f, 20f to 11f), filled = false, close = false); poly(listOf(6f to 9.5f, 6f to 20f, 18f to 20f, 18f to 9.5f), filled = false, close = false) }
        "grid", "launcher" -> { rect(4f, 4f, 10.5f, 10.5f); rect(13.5f, 4f, 20f, 10.5f); rect(4f, 13.5f, 10.5f, 20f); rect(13.5f, 13.5f, 20f, 20f) }
        "bell" -> { arc(6f, 5f, 18f, 19f, 180f, 180f); line(6f, 12f, 6f, 17f); line(18f, 12f, 18f, 17f); line(4f, 17f, 20f, 17f); circle(12f, 20f, 1.6f, filled = true) }
        "flash" -> poly(listOf(13f to 2f, 5f to 13f, 11f to 13f, 9f to 22f, 19f to 10f, 13f to 10f))
        "play" -> poly(listOf(7f to 4f, 20f to 12f, 7f to 20f))
        "pause" -> { rect(6f, 4f, 10f, 20f, 1f, filled = true); rect(14f, 4f, 18f, 20f, 1f, filled = true) }
        "next" -> { poly(listOf(5f to 5f, 15f to 12f, 5f to 19f)); rect(16.5f, 5f, 19.5f, 19f, 1f, filled = true) }
        "previous" -> { poly(listOf(19f to 5f, 9f to 12f, 19f to 19f)); rect(4.5f, 5f, 7.5f, 19f, 1f, filled = true) }
        "plus" -> { line(12f, 4f, 12f, 20f); line(4f, 12f, 20f, 12f) }
        "star" -> {
            val pts = (0 until 10).map { i ->
                val r = if (i % 2 == 0) 9f else 3.8f
                val a = -Math.PI / 2 + i * Math.PI / 5
                (12f + r * cos(a).toFloat()) to (12f + r * sin(a).toFloat())
            }
            poly(pts)
        }
        "lock" -> { rect(5f, 11f, 19f, 21f, 2f); arc(8f, 4f, 16f, 14f, 180f, 180f); circle(12f, 16f, 1.8f, filled = true) }
        "settings" -> {
            circle(12f, 12f, 3.2f)
            for (i in 0 until 8) {
                val a = i * Math.PI / 4
                line(
                    12f + 6.2f * cos(a).toFloat(), 12f + 6.2f * sin(a).toFloat(),
                    12f + 9f * cos(a).toFloat(), 12f + 9f * sin(a).toFloat(),
                )
            }
        }
        "screenshot" -> { rect(4f, 4f, 20f, 20f, 3f); circle(12f, 12f, 3.5f) }
        "split" -> { rect(4f, 4f, 20f, 20f, 3f); line(12f, 4f, 12f, 20f) }
        "power" -> { arc(6f, 6f, 18f, 20f, -60f, 300f); line(12f, 3f, 12f, 11f) }
        "volume" -> { poly(listOf(4f to 9f, 8f to 9f, 14f to 4f, 14f to 20f, 8f to 15f, 4f to 15f)); arc(15f, 8f, 21f, 16f, -55f, 110f) }
        "brightness" -> {
            circle(12f, 12f, 4f)
            for (i in 0 until 8) {
                val a = i * Math.PI / 4
                line(
                    12f + 6.5f * cos(a).toFloat(), 12f + 6.5f * sin(a).toFloat(),
                    12f + 9.5f * cos(a).toFloat(), 12f + 9.5f * sin(a).toFloat(),
                )
            }
        }
        "music" -> { line(9f, 18f, 9f, 5f); line(9f, 5f, 19f, 3f); line(19f, 3f, 19f, 16f); circle(6.5f, 18f, 2.8f, filled = true); circle(16.5f, 16f, 2.8f, filled = true) }
        "calendar", "date" -> { rect(4f, 5f, 20f, 20f, 2f); line(4f, 10f, 20f, 10f); line(8f, 3f, 8f, 7f); line(16f, 3f, 16f, 7f) }
        "check" -> poly(listOf(4f to 12.5f, 9.5f to 18f, 20f to 6f), filled = false, close = false)
        "note" -> { rect(5f, 3f, 19f, 21f, 2f); line(8.5f, 8f, 15.5f, 8f); line(8.5f, 12f, 15.5f, 12f); line(8.5f, 16f, 13f, 16f) }
        "battery" -> { rect(3f, 8f, 18f, 16f, 2f); line(21f, 11f, 21f, 13f); rect(5f, 10f, 13f, 14f, 1f, filled = true) }
        "controls" -> { line(4f, 7f, 20f, 7f); circle(15f, 7f, 2.4f, filled = true); line(4f, 12f, 20f, 12f); circle(8f, 12f, 2.4f, filled = true); line(4f, 17f, 20f, 17f); circle(16f, 17f, 2.4f, filled = true) }
        "clipboard" -> { rect(6f, 5f, 18f, 21f, 2f); rect(9f, 3f, 15f, 7f, 1.5f); line(9.5f, 12f, 14.5f, 12f); line(9.5f, 16f, 14.5f, 16f) }
        "close" -> { line(6f, 6f, 18f, 18f); line(18f, 6f, 6f, 18f) }
        "up" -> poly(listOf(5f to 15f, 12f to 8f, 19f to 15f), filled = false, close = false)
        "down" -> poly(listOf(5f to 9f, 12f to 16f, 19f to 9f), filled = false, close = false)
        "left" -> poly(listOf(15f to 5f, 8f to 12f, 15f to 19f), filled = false, close = false)
        "right", "submenu" -> poly(listOf(9f to 5f, 16f to 12f, 9f to 19f), filled = false, close = false)
        "timer", "clock" -> { circle(12f, 13f, 8f); line(12f, 9f, 12f, 13f); line(12f, 13f, 15.5f, 15f); line(9f, 3f, 15f, 3f) }
        "alarm" -> { circle(12f, 13f, 7.5f); line(12f, 9.5f, 12f, 13f); line(12f, 13f, 15f, 14.5f); line(5f, 4f, 3f, 7f); line(19f, 4f, 21f, 7f) }
        "keyboard" -> { rect(3f, 6f, 21f, 18f, 2f); listOf(7f, 12f, 17f).forEach { circle(it, 10f, 0.9f, filled = true) }; line(7f, 15f, 17f, 15f) }
        "file" -> { poly(listOf(6f to 3f, 15f to 3f, 19f to 7f, 19f to 21f, 6f to 21f), filled = false); poly(listOf(15f to 3f, 15f to 7f, 19f to 7f), filled = false, close = false) }
        "widget" -> { rect(4f, 4f, 20f, 20f, 4f); line(4f, 12f, 20f, 12f); line(12f, 12f, 12f, 20f) }
        "macro" -> { poly(listOf(4f to 5f, 11f to 12f, 4f to 19f)); poly(listOf(12f to 5f, 19f to 12f, 12f to 19f)) }
        "rotation" -> { arc(5f, 5f, 19f, 19f, -30f, 280f); poly(listOf(19f to 3f, 19.5f to 8f, 15f to 6.5f)) }
        "reset" -> { arc(5f, 5f, 19f, 19f, 120f, 280f); poly(listOf(5f to 3f, 4.5f to 8f, 9f to 6.5f)) }
        "swap" -> { line(4f, 8f, 17f, 8f); poly(listOf(14f to 4.5f, 18f to 8f, 14f to 11.5f), filled = false, close = false); line(20f, 16f, 7f, 16f); poly(listOf(10f to 12.5f, 6f to 16f, 10f to 19.5f), filled = false, close = false) }
        "dnd" -> { circle(12f, 12f, 8.5f); line(6f, 6f, 18f, 18f) }
        "call" -> poly(
            listOf(6f to 3f, 10f to 3f, 12f to 8f, 9.5f to 10.5f, 13.5f to 14.5f, 16f to 12f, 21f to 14f, 21f to 18f, 18f to 21f, 10f to 18f, 6f to 10f, 3f to 6f),
            filled = false,
        )
        "navigation" -> poly(listOf(4f to 20f, 20f to 4f, 13f to 20f, 10.5f to 13.5f))
        "download" -> { line(12f, 3f, 12f, 15f); poly(listOf(6f to 10f, 12f to 16f, 18f to 10f), filled = false, close = false); line(4f, 20f, 20f, 20f) }
        "mail" -> { rect(3f, 6f, 21f, 18f, 2f); poly(listOf(4f to 7f, 12f to 13f, 20f to 7f), filled = false, close = false) }
        "network" -> { line(8f, 4f, 8f, 16f); poly(listOf(4.5f to 12.5f, 8f to 17f, 11.5f to 12.5f), filled = false, close = false); line(16f, 20f, 16f, 8f); poly(listOf(12.5f to 11.5f, 16f to 7f, 19.5f to 11.5f), filled = false, close = false) }
        "shield" -> poly(listOf(12f to 3f, 19f to 5.5f, 19f to 12f, 12f to 21f, 5f to 12f, 5f to 5.5f), filled = false)
        "wifi", "hotspot" -> { arc(4f, 6f, 20f, 18f, 215f, 110f); arc(7f, 9f, 17f, 17f, 215f, 110f); circle(12f, 17.5f, 1.7f, filled = true) }
        "cellular" -> { listOf(5f to 14f, 9.5f to 11f, 14f to 8f, 18.5f to 5f).forEach { (bx, top) -> rect(bx, top, bx + 2.6f, 20f, 0.8f, filled = true) } }
        "bluetooth" -> poly(listOf(7f to 8f, 17f to 16f, 12f to 21f, 12f to 3f, 17f to 8f, 7f to 16f), filled = false, close = false)
        "headphones" -> { arc(4f, 6f, 20f, 20f, 180f, 180f); rect(3.5f, 13f, 7.5f, 19f, 2f, filled = true); rect(16.5f, 13f, 20.5f, 19f, 2f, filled = true) }
        "usb" -> { rect(9f, 3f, 15f, 9f, 1f); line(12f, 9f, 12f, 21f); circle(12f, 14f, 1.6f, filled = true) }
        "airplane" -> poly(listOf(21f to 12f, 10f to 10f, 4f to 4f, 6f to 12f, 4f to 20f, 10f to 14f), filled = false)
        "menu" -> { line(4f, 7f, 20f, 7f); line(4f, 12f, 20f, 12f); line(4f, 17f, 20f, 17f) }
        "arc" -> { arc(4f, 4f, 20f, 20f, 90f, 180f); circle(12f, 12f, 2f, filled = true) }
        "reply" -> { poly(listOf(9f to 6f, 4f to 11f, 9f to 16f), filled = false, close = false); arc(4f, 8f, 20f, 22f, 180f, 120f) }
        "none" -> { circle(12f, 12f, 8f); line(6f, 18f, 18f, 6f) }
        else -> { circle(12f, 12f, 7f); circle(12f, 12f, 2.2f, filled = true) } // orbit
    }
}
