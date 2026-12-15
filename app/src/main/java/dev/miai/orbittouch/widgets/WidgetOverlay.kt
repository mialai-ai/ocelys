// Attention : Code généré par IA
package dev.miai.orbittouch.widgets

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import dev.miai.orbittouch.island.IslandRuntime
import dev.miai.orbittouch.model.Phase6Settings
import dev.miai.orbittouch.model.WidgetKind
import dev.miai.orbittouch.model.WidgetPanel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Widgets en superposition (0.6.0) : panneaux flottants agenda, tâches,
 * notes, lanceur, média, batterie, curseurs et presse-papiers.
 *
 * Sources locales uniquement, aucune permission réseau. L'agenda n'est lu
 * que si la permission calendrier a été accordée (opt-in dans les
 * réglages). Le panneau se déplace au doigt par son en-tête, se masque
 * après un délai ou au changement d'application selon les réglages.
 */
class WidgetOverlayController(
    private val context: Context,
    private val onSettingsChanged: (Phase6Settings) -> Unit,
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var view: WidgetView? = null
    private var params: WindowManager.LayoutParams? = null
    private var settings: Phase6Settings = Phase6Settings()
    private var accentColor: Int = Color.DKGRAY
    private var shownKind: WidgetKind? = null
    private val hideRunnable = Runnable { hide() }

    val isShowing: Boolean get() = view != null
    val currentKind: WidgetKind? get() = shownKind

    fun update(newSettings: Phase6Settings, accent: Int) {
        settings = newSettings
        accentColor = accent
        if (!newSettings.widgetsEnabled) hide()
        view?.invalidate()
    }

    fun toggle(kind: WidgetKind) {
        if (shownKind == kind && view != null) hide() else show(kind)
    }

    fun show(kind: WidgetKind) {
        if (!settings.widgetsEnabled) return
        val panel = settings.widget(kind)
        if (!panel.enabled) {
            Toast.makeText(
                context, "Widget ${kind.label} désactivé dans les réglages",
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        captureClipboardHistory()
        hide()
        shownKind = kind
        val density = context.resources.displayMetrics.density
        val (screenWidth, screenHeight) = screenSize()
        val widthPx = (panel.size.widthDp * density).toInt()
            .coerceAtMost(screenWidth - (16f * density).toInt())
        val heightPx = (panelHeightDp(kind) * density).toInt()
            .coerceAtMost(screenHeight - (80f * density).toInt())
        val widgetView = WidgetView(context, kind, panel)
        val layoutParams = WindowManager.LayoutParams(
            widthPx, heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (panel.xPercent / 100f * (screenWidth - widthPx)).toInt()
                .coerceIn(0, (screenWidth - widthPx).coerceAtLeast(0))
            y = (panel.yPercent / 100f * (screenHeight - heightPx)).toInt()
                .coerceIn(0, (screenHeight - heightPx).coerceAtLeast(0))
        }
        view = widgetView
        params = layoutParams
        runCatching { windowManager.addView(widgetView, layoutParams) }
            .onFailure {
                view = null
                params = null
                shownKind = null
            }
        scheduleAutoHide()
    }

    fun hide() {
        handler.removeCallbacks(hideRunnable)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        params = null
        shownKind = null
    }

    fun onForegroundAppChanged() {
        if (settings.widgetHideOnAppChange) hide()
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(hideRunnable)
        val seconds = settings.widgetAutoHideSec
        if (seconds > 0f) {
            handler.postDelayed(hideRunnable, (seconds * 1000f).toLong())
        }
    }

    private fun captureClipboardHistory() {
        if (!settings.clipboardHistoryEnabled) return
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val text = runCatching {
            clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()?.trim().orEmpty()
        if (text.isBlank() || text in settings.clipboardHistory) return
        val updated = settings.copy(
            clipboardHistory = (listOf(text.take(2000)) + settings.clipboardHistory)
                .distinct().take(30),
        )
        settings = updated
        onSettingsChanged(updated)
    }

    private fun panelHeightDp(kind: WidgetKind): Float = when (kind) {
        WidgetKind.AGENDA, WidgetKind.TASKS, WidgetKind.LAUNCHER,
        WidgetKind.CLIPBOARD -> 340f
        WidgetKind.NOTES -> 260f
        WidgetKind.MEDIA -> 240f
        WidgetKind.BATTERY -> 220f
        WidgetKind.CONTROLS -> 230f
    }

    private fun screenSize(): Pair<Int, Int> {
        val metrics = context.resources.displayMetrics
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            null
        }
        return (bounds?.width() ?: metrics.widthPixels) to
            (bounds?.height() ?: metrics.heightPixels)
    }

    private inner class WidgetView(
        context: Context,
        private val kind: WidgetKind,
        private var panel: WidgetPanel,
    ) : View(context) {
        private val density = resources.displayMetrics.density
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }
        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val smallPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var rows: List<Pair<RectF, () -> Unit>> = emptyList()
        private var sliderRects: List<Pair<RectF, Boolean>> = emptyList()
        private var dragging = false
        private var dragStartRawX = 0f
        private var dragStartRawY = 0f
        private var dragStartX = 0
        private var dragStartY = 0

        init {
            contentDescription = "Widget ${kind.label}"
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val rect = RectF(2f * density, 2f * density, width - 2f * density, height - 2f * density)
            val radius = 28f * density
            fillPaint.color = Color.BLACK
            fillPaint.alpha = 70
            canvas.drawRoundRect(
                RectF(rect.left, rect.top + 4f * density, rect.right, rect.bottom + 4f * density),
                radius, radius, fillPaint,
            )
            // Fond noir OLED uni, cohérent avec l'île.
            fillPaint.color = Color.BLACK
            fillPaint.alpha = 242
            canvas.drawRoundRect(rect, radius, radius, fillPaint)
            strokePaint.color = accentColor
            strokePaint.alpha = 70
            strokePaint.strokeWidth = 1.2f * density
            canvas.drawRoundRect(rect, radius, radius, strokePaint)

            val pad = 18f * density
            titlePaint.color = Color.WHITE
            titlePaint.textSize = 18f * density
            titlePaint.isFakeBoldText = true
            canvas.drawText(
                "${kind.glyph}  ${kind.label}", rect.left + pad,
                rect.top + 34f * density, titlePaint,
            )
            // Bouton fermer.
            val closeRect = RectF(
                rect.right - 46f * density, rect.top + 10f * density,
                rect.right - 10f * density, rect.top + 46f * density,
            )
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 28
            canvas.drawCircle(closeRect.centerX(), closeRect.centerY(), 16f * density, fillPaint)
            bodyPaint.color = Color.WHITE
            bodyPaint.alpha = 255
            bodyPaint.textSize = 16f * density
            bodyPaint.textAlign = Paint.Align.CENTER
            canvas.drawText(
                "✕", closeRect.centerX(),
                closeRect.centerY() - (bodyPaint.descent() + bodyPaint.ascent()) / 2f,
                bodyPaint,
            )
            bodyPaint.textAlign = Paint.Align.LEFT

            val contentTop = rect.top + 58f * density
            val contentRect = RectF(rect.left + pad, contentTop, rect.right - pad, rect.bottom - 14f * density)
            rows = listOf(closeRect to { hide() })
            sliderRects = emptyList()
            when (kind) {
                WidgetKind.AGENDA -> drawAgenda(canvas, contentRect)
                WidgetKind.TASKS -> drawTasks(canvas, contentRect)
                WidgetKind.NOTES -> drawNotes(canvas, contentRect)
                WidgetKind.LAUNCHER -> drawLauncher(canvas, contentRect)
                WidgetKind.MEDIA -> drawMedia(canvas, contentRect)
                WidgetKind.BATTERY -> drawBattery(canvas, contentRect)
                WidgetKind.CONTROLS -> drawControls(canvas, contentRect)
                WidgetKind.CLIPBOARD -> drawClipboard(canvas, contentRect)
            }
        }

        private fun line(
            canvas: Canvas,
            text: String,
            rect: RectF,
            y: Float,
            paint: Paint,
        ) {
            val count = paint.breakText(text, true, rect.width(), null)
            val shown = if (count < text.length) {
                text.take((count - 1).coerceAtLeast(0)).trimEnd() + "…"
            } else {
                text
            }
            canvas.drawText(shown, rect.left, y, paint)
        }

        private fun bodyPaintSetup(size: Float = 15f, alpha: Int = 255, bold: Boolean = false) {
            bodyPaint.color = Color.WHITE
            bodyPaint.alpha = alpha
            bodyPaint.textSize = size * density
            bodyPaint.isFakeBoldText = bold
            bodyPaint.textAlign = Paint.Align.LEFT
        }

        private fun drawAgenda(canvas: Canvas, rect: RectF) {
            val granted = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) ==
                PackageManager.PERMISSION_GRANTED
            bodyPaintSetup()
            if (!granted) {
                line(canvas, "Permission calendrier non accordée.", rect, rect.top + 24f * density, bodyPaint)
                bodyPaintSetup(13f, 180)
                line(canvas, "Activez-la dans Zones et widgets (opt-in).", rect, rect.top + 50f * density, bodyPaint)
                line(canvas, "Touchez ici pour ouvrir les réglages de l'app.", rect, rect.top + 76f * density, bodyPaint)
                rows = rows + (rect to {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    hide()
                })
                return
            }
            val events = loadTodayEvents()
            if (events.isEmpty()) {
                line(canvas, "Aucun événement aujourd'hui.", rect, rect.top + 24f * density, bodyPaint)
                return
            }
            var y = rect.top + 22f * density
            events.take(7).forEach { (time, title) ->
                bodyPaintSetup(14f, 255, bold = true)
                line(canvas, time, rect, y, bodyPaint)
                bodyPaintSetup(15f)
                line(canvas, title, RectF(rect.left + 62f * density, rect.top, rect.right, rect.bottom), y, bodyPaint)
                y += 38f * density
            }
        }

        private fun loadTodayEvents(): List<Pair<String, String>> {
            val start = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val end = start + 24L * 60L * 60L * 1000L
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(start.toString()).appendPath(end.toString()).build()
            val projection = arrayOf(
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY,
            )
            val result = mutableListOf<Pair<String, String>>()
            runCatching {
                context.contentResolver.query(
                    uri, projection, null, null,
                    "${CalendarContract.Instances.BEGIN} ASC",
                )?.use { cursor ->
                    val titleIndex = cursor.getColumnIndex(projection[0])
                    val beginIndex = cursor.getColumnIndex(projection[1])
                    val allDayIndex = cursor.getColumnIndex(projection[2])
                    val format = SimpleDateFormat("HH:mm", Locale.FRANCE)
                    while (cursor.moveToNext() && result.size < 12) {
                        val title = cursor.getString(titleIndex).orEmpty()
                            .ifBlank { "Sans titre" }
                        val allDay = cursor.getInt(allDayIndex) != 0
                        val time = if (allDay) {
                            "Journée"
                        } else {
                            format.format(Date(cursor.getLong(beginIndex)))
                        }
                        result.add(time to title)
                    }
                }
            }
            return result
        }

        private fun drawTasks(canvas: Canvas, rect: RectF) {
            if (settings.tasks.isEmpty()) {
                bodyPaintSetup()
                line(canvas, "Aucune tâche. Ajoutez-en dans les réglages.", rect, rect.top + 24f * density, bodyPaint)
                return
            }
            var y = rect.top + 6f * density
            settings.tasks.take(8).forEach { task ->
                val done = task in settings.doneTasks
                val rowRect = RectF(rect.left, y, rect.right, y + 38f * density)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 18
                canvas.drawRoundRect(rowRect, 14f * density, 14f * density, fillPaint)
                bodyPaintSetup(16f, if (done) 140 else 255)
                canvas.drawText(
                    if (done) "☑" else "☐", rect.left + 10f * density,
                    y + 26f * density, bodyPaint,
                )
                bodyPaintSetup(15f, if (done) 140 else 255)
                line(
                    canvas, task,
                    RectF(rect.left + 42f * density, rect.top, rect.right - 8f * density, rect.bottom),
                    y + 26f * density, bodyPaint,
                )
                rows = rows + (rowRect to {
                    val updated = settings.copy(
                        doneTasks = if (done) {
                            settings.doneTasks - task
                        } else {
                            settings.doneTasks + task
                        },
                    )
                    settings = updated
                    onSettingsChanged(updated)
                    scheduleAutoHide()
                    invalidate()
                })
                y += 46f * density
            }
        }

        private fun drawNotes(canvas: Canvas, rect: RectF) {
            bodyPaintSetup(15f)
            val text = settings.notes.ifBlank {
                "Aucune note. Écrivez-la dans Zones et widgets, elle s'affichera ici."
            }
            var remaining = text
            var y = rect.top + 24f * density
            var lines = 0
            while (remaining.isNotEmpty() && lines < 8 && y < rect.bottom) {
                val count = bodyPaint.breakText(remaining, true, rect.width(), null)
                var cut = remaining.lastIndexOf(' ', count)
                if (cut <= 0) cut = count
                canvas.drawText(remaining.take(cut).trimEnd(), rect.left, y, bodyPaint)
                remaining = remaining.drop(cut).trimStart()
                y += 24f * density
                lines++
            }
        }

        private fun drawLauncher(canvas: Canvas, rect: RectF) {
            val packages = settings.pinnedPackages.ifEmpty {
                val intent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                runCatching {
                    context.packageManager.queryIntentActivities(intent, 0)
                        .map { it.activityInfo.packageName }
                        .distinct().take(12)
                }.getOrDefault(emptyList())
            }
            if (packages.isEmpty()) {
                bodyPaintSetup()
                line(canvas, "Aucune application épinglée.", rect, rect.top + 24f * density, bodyPaint)
                return
            }
            val columns = 4
            val cellWidth = rect.width() / columns
            val cellHeight = 74f * density
            packages.take(12).forEachIndexed { index, packageName ->
                val left = rect.left + (index % columns) * cellWidth
                val top = rect.top + (index / columns) * cellHeight
                val cell = RectF(left + 4f * density, top + 4f * density, left + cellWidth - 4f * density, top + cellHeight - 4f * density)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 16
                canvas.drawRoundRect(cell, 18f * density, 18f * density, fillPaint)
                val label = runCatching {
                    val info = context.packageManager.getApplicationInfo(packageName, 0)
                    context.packageManager.getApplicationLabel(info).toString()
                }.getOrDefault(packageName.substringAfterLast('.'))
                bodyPaintSetup(20f)
                bodyPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    label.take(1).uppercase(), cell.centerX(),
                    cell.top + 34f * density, bodyPaint,
                )
                bodyPaintSetup(11f, 210)
                bodyPaint.textAlign = Paint.Align.CENTER
                val count = bodyPaint.breakText(label, true, cell.width() - 8f * density, null)
                canvas.drawText(
                    if (count < label.length) label.take((count - 1).coerceAtLeast(0)) + "…" else label,
                    cell.centerX(), cell.top + 58f * density, bodyPaint,
                )
                bodyPaint.textAlign = Paint.Align.LEFT
                rows = rows + (cell to {
                    val launch = context.packageManager
                        .getLaunchIntentForPackage(packageName)
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(launch) }
                    }
                    hide()
                })
            }
        }

        private fun drawMedia(canvas: Canvas, rect: RectF) {
            val media = IslandRuntime.media
            bodyPaintSetup(17f, 255, bold = true)
            line(canvas, media?.title ?: "Aucune lecture en cours", rect, rect.top + 28f * density, bodyPaint)
            bodyPaintSetup(14f, 190)
            line(
                canvas,
                media?.artist?.ifBlank { "Média" } ?: "Activez le module média de l'île.",
                rect, rect.top + 56f * density, bodyPaint,
            )
            val controls = listOf(
                "⏮" to { IslandRuntime.mediaPrevious() },
                (if (media?.isPlaying == true) "⏸" else "▶") to {
                    IslandRuntime.mediaPlayPause()
                },
                "⏭" to { IslandRuntime.mediaNext() },
            )
            val diameter = 48f * density
            val total = controls.size * diameter + (controls.size - 1) * 18f * density
            var left = rect.centerX() - total / 2f
            val top = rect.bottom - diameter - 8f * density
            controls.forEach { (glyph, action) ->
                val controlRect = RectF(left, top, left + diameter, top + diameter)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 26
                canvas.drawCircle(controlRect.centerX(), controlRect.centerY(), diameter / 2f, fillPaint)
                bodyPaintSetup(20f)
                bodyPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    glyph, controlRect.centerX(),
                    controlRect.centerY() - (bodyPaint.descent() + bodyPaint.ascent()) / 2f,
                    bodyPaint,
                )
                bodyPaint.textAlign = Paint.Align.LEFT
                rows = rows + (controlRect to {
                    action()
                    scheduleAutoHide()
                    postDelayed({ invalidate() }, 350L)
                })
                left += diameter + 18f * density
            }
        }

        private fun drawBattery(canvas: Canvas, rect: RectF) {
            val intent = context.registerReceiver(
                null, IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            )
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            val temperature = (intent?.getIntExtra(
                BatteryManager.EXTRA_TEMPERATURE, 0,
            ) ?: 0) / 10f
            val voltage = (intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000f
            titlePaint.color = Color.WHITE
            titlePaint.textSize = 44f * density
            titlePaint.isFakeBoldText = true
            canvas.drawText(
                if (percent >= 0) "$percent %" else "—",
                rect.left, rect.top + 52f * density, titlePaint,
            )
            // Barre de niveau.
            val barRect = RectF(rect.left, rect.top + 72f * density, rect.right, rect.top + 86f * density)
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 30
            canvas.drawRoundRect(barRect, 7f * density, 7f * density, fillPaint)
            if (percent >= 0) {
                fillPaint.color = accentColor
                fillPaint.alpha = 255
                canvas.drawRoundRect(
                    RectF(barRect.left, barRect.top, barRect.left + barRect.width() * percent / 100f, barRect.bottom),
                    7f * density, 7f * density, fillPaint,
                )
            }
            bodyPaintSetup(14f, 210)
            line(
                canvas,
                if (charging) "En charge" else "Sur batterie",
                rect, rect.top + 118f * density, bodyPaint,
            )
            line(
                canvas,
                "Température %.1f °C · Tension %.2f V".format(Locale.FRANCE, temperature, voltage),
                rect, rect.top + 144f * density, bodyPaint,
            )
        }

        private fun drawControls(canvas: Canvas, rect: RectF) {
            val audio = context.getSystemService(AudioManager::class.java)
            val maxVolume = audio?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
            val volume = audio?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            val brightness = runCatching {
                Settings.System.getInt(
                    context.contentResolver, Settings.System.SCREEN_BRIGHTNESS,
                )
            }.getOrDefault(128)
            drawSlider(
                canvas, rect, rect.top + 18f * density,
                "Volume", if (maxVolume > 0) volume.toFloat() / maxVolume else 0f,
                isVolume = true,
            )
            drawSlider(
                canvas, rect, rect.top + 92f * density,
                "Luminosité", brightness / 255f,
                isVolume = false,
            )
            if (!Settings.System.canWrite(context)) {
                bodyPaintSetup(12f, 190)
                line(
                    canvas,
                    "Luminosité : autorisation « modifier les réglages » requise, touchez le curseur.",
                    rect, rect.top + 158f * density, bodyPaint,
                )
            }
        }

        private fun drawSlider(
            canvas: Canvas,
            rect: RectF,
            top: Float,
            label: String,
            fraction: Float,
            isVolume: Boolean,
        ) {
            bodyPaintSetup(15f, 255, bold = true)
            canvas.drawText(label, rect.left, top + 18f * density, bodyPaint)
            val track = RectF(
                rect.left, top + 32f * density,
                rect.right, top + 56f * density,
            )
            fillPaint.color = Color.WHITE
            fillPaint.alpha = 30
            canvas.drawRoundRect(track, 12f * density, 12f * density, fillPaint)
            fillPaint.color = accentColor
            fillPaint.alpha = 255
            canvas.drawRoundRect(
                RectF(track.left, track.top, track.left + track.width() * fraction.coerceIn(0f, 1f), track.bottom),
                12f * density, 12f * density, fillPaint,
            )
            sliderRects = sliderRects + (track to isVolume)
        }

        private fun drawClipboard(canvas: Canvas, rect: RectF) {
            val texts = (settings.savedTexts + settings.clipboardHistory).distinct()
            if (texts.isEmpty()) {
                bodyPaintSetup()
                line(canvas, "Aucun texte enregistré.", rect, rect.top + 24f * density, bodyPaint)
                bodyPaintSetup(13f, 180)
                line(canvas, "Ajoutez-en dans Zones et widgets.", rect, rect.top + 50f * density, bodyPaint)
                return
            }
            var y = rect.top + 4f * density
            texts.take(7).forEach { text ->
                val rowRect = RectF(rect.left, y, rect.right, y + 40f * density)
                fillPaint.color = Color.WHITE
                fillPaint.alpha = 16
                canvas.drawRoundRect(rowRect, 14f * density, 14f * density, fillPaint)
                bodyPaintSetup(14f)
                line(
                    canvas, text.replace('\n', ' '),
                    RectF(rect.left + 12f * density, rect.top, rect.right - 8f * density, rect.bottom),
                    y + 27f * density, bodyPaint,
                )
                rows = rows + (rowRect to {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Orbit Touch", text))
                    Toast.makeText(context, "Texte copié", Toast.LENGTH_SHORT).show()
                    hide()
                })
                y += 48f * density
            }
        }

        private fun applySlider(isVolume: Boolean, fraction: Float) {
            val clamped = fraction.coerceIn(0f, 1f)
            if (isVolume) {
                val audio = context.getSystemService(AudioManager::class.java) ?: return
                val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    (clamped * maxVolume).toInt().coerceIn(0, maxVolume),
                    0,
                )
            } else {
                if (!Settings.System.canWrite(context)) {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                                Uri.parse("package:${context.packageName}"),
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                    Toast.makeText(
                        context,
                        "Autorisez Orbit Touch à modifier les réglages système",
                        Toast.LENGTH_LONG,
                    ).show()
                    return
                }
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                    )
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        (clamped * 255f).toInt().coerceIn(1, 255),
                    )
                }
            }
            scheduleAutoHide()
            invalidate()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val layoutParams = params ?: return true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    scheduleAutoHide()
                    val slider = sliderRects.firstOrNull { it.first.contains(event.x, event.y) }
                    if (slider != null) {
                        applySlider(
                            slider.second,
                            (event.x - slider.first.left) / slider.first.width(),
                        )
                        return true
                    }
                    if (event.y < 56f * density &&
                        event.x < width - 56f * density
                    ) {
                        dragging = true
                        dragStartRawX = event.rawX
                        dragStartRawY = event.rawY
                        dragStartX = layoutParams.x
                        dragStartY = layoutParams.y
                    }
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val slider = sliderRects.firstOrNull {
                        abs(event.y - it.first.centerY()) < 34f * density
                    }
                    if (slider != null && kind == WidgetKind.CONTROLS) {
                        applySlider(
                            slider.second,
                            (event.x - slider.first.left) / slider.first.width(),
                        )
                        return true
                    }
                    if (dragging) {
                        val (screenWidth, screenHeight) = screenSize()
                        layoutParams.x = (dragStartX + (event.rawX - dragStartRawX)).toInt()
                            .coerceIn(0, (screenWidth - width).coerceAtLeast(0))
                        layoutParams.y = (dragStartY + (event.rawY - dragStartRawY)).toInt()
                            .coerceIn(0, (screenHeight - height).coerceAtLeast(0))
                        runCatching { windowManager.updateViewLayout(this, layoutParams) }
                    }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        dragging = false
                        val moved = abs(event.rawX - dragStartRawX) +
                            abs(event.rawY - dragStartRawY) > 12f * density
                        if (moved) {
                            val (screenWidth, screenHeight) = screenSize()
                            val updatedPanel = panel.copy(
                                xPercent = if (screenWidth > width) {
                                    layoutParams.x * 100f / (screenWidth - width)
                                } else {
                                    50f
                                },
                                yPercent = if (screenHeight > height) {
                                    layoutParams.y * 100f / (screenHeight - height)
                                } else {
                                    24f
                                },
                            )
                            panel = updatedPanel
                            val updated = settings.withWidget(updatedPanel)
                            settings = updated
                            onSettingsChanged(updated)
                            return true
                        }
                    }
                    val hit = rows.firstOrNull { it.first.contains(event.x, event.y) }
                    if (hit != null) {
                        performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        hit.second()
                    }
                    return true
                }
                MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
