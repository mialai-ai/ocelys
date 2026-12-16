/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Panneaux flottants et caféine (1.0.0-refonte.11). Fenêtres limitées à
 * leurs bornes visibles, FLAG_NOT_TOUCH_MODAL : le reste de l'écran,
 * clavier compris, reste utilisable. Aucun polling.
 */

package com.agupta07505.smartisland.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.agupta07505.smartisland.R
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.NoteItem
import com.agupta07505.smartisland.model.PanelKind
import com.agupta07505.smartisland.model.SavedText
import com.agupta07505.smartisland.model.TaskItem
import com.agupta07505.smartisland.model.ToolsSettings
import com.agupta07505.smartisland.util.CalendarReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class ToolsPanelController(
    private val context: Context,
    private val onPasteText: (String) -> Boolean
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var panelView: View? = null
    private var currentKind: PanelKind? = null

    fun toggle(kind: PanelKind) {
        if (panelView != null && currentKind == kind) {
            close()
            return
        }
        show(kind)
    }

    fun show(kind: PanelKind) {
        val settings = ToolsStore.load(context)
        if (!settings.panelEnabled(kind)) {
            toast(context.getString(R.string.tools_panel_disabled))
            return
        }
        close()
        currentKind = kind
        val density = context.resources.displayMetrics.density
        val metrics = context.resources.displayMetrics
        val width = min((metrics.widthPixels * 0.92f).toInt(), (560f * density).toInt())
        val height = min((metrics.heightPixels * 0.72f).toInt(), (640f * density).toInt())
        val view = buildPanel(kind)
        val params = WindowManager.LayoutParams(
            width,
            height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching { windowManager.addView(view, params) }
            .onSuccess {
                panelView = view
                autoCloseHandler.removeCallbacks(autoCloseRunnable)
                autoCloseHandler.postDelayed(autoCloseRunnable, 90_000L)
            }
            .onFailure { currentKind = null }
    }

    private val autoCloseHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val autoCloseRunnable = Runnable { close() }

    fun close() {
        autoCloseHandler.removeCallbacks(autoCloseRunnable)
        panelView?.let { view -> runCatching { windowManager.removeView(view) } }
        panelView = null
        currentKind = null
    }

    private fun refresh() {
        val kind = currentKind ?: return
        show(kind)
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    private fun buildPanel(kind: PanelKind): View {
        val root = object : LinearLayout(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    close()
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(16))
            val tools = ToolsStore.load(context)
            val alpha = (tools.opacityFor(kind) * 255f / 100f).toInt().coerceIn(0, 255)
            background = GradientDrawable().apply {
                cornerRadius = dp(28).toFloat()
                // Opacité par panneau + noir pur OLED optionnel.
                if (tools.panelOledBlack) {
                    setColor(Color.argb(alpha, 0, 0, 0))
                } else {
                    setColor(Color.argb(alpha, 10, 13, 17))
                }
                setStroke(dp(1), Color.argb(120, 103, 232, 249))
            }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            TextView(context).apply {
                text = context.getString(
                    when (kind) {
                        PanelKind.Clipboard -> R.string.tools_clipboard_title
                        PanelKind.Tasks -> R.string.tools_tasks_title
                        PanelKind.Notes -> R.string.tools_notes_title
                        PanelKind.Volume -> R.string.tools_panel_volume
                        PanelKind.Brightness -> R.string.tools_panel_brightness
                        PanelKind.Agenda -> R.string.tools_agenda_title
                        PanelKind.Recents -> R.string.tools_panel_recents
                        PanelKind.Breezy -> R.string.tools_panel_breezy
                        PanelKind.TasksOrg -> R.string.tools_panel_tasksorg
                    }
                )
                setTextColor(Color.WHITE)
                textSize = 18f
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(Button(context).apply {
            text = context.getString(R.string.tools_close)
            setOnClickListener { close() }
        })
        root.addView(header)

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        when (kind) {
            PanelKind.Clipboard -> buildClipboard(content)
            PanelKind.Tasks -> buildTasks(content)
            PanelKind.Notes -> buildNotes(content)
            PanelKind.Volume -> buildVolume(content)
            PanelKind.Brightness -> buildBrightness(content)
            PanelKind.Agenda -> buildAgenda(content)
            PanelKind.Recents -> buildRecents(content)
            PanelKind.Breezy -> buildBreezy(content)
            PanelKind.TasksOrg -> buildTasksOrg(content)
        }
        root.addView(
            ScrollView(context).apply { addView(content) },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
        )
        return root
    }

    private fun label(text: String): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.argb(210, 255, 255, 255))
        textSize = 14f
        setPadding(0, dp(10), 0, dp(4))
    }

    private fun row(): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4), 0, dp(4))
    }

    private fun smallButton(textRes: Int, onClick: () -> Unit): Button =
        Button(context).apply {
            text = context.getString(textRes)
            setOnClickListener { onClick() }
        }

    private fun editText(hintRes: Int): EditText = EditText(context).apply {
        hint = context.getString(hintRes)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.argb(140, 255, 255, 255))
    }

    private fun copyToClipboard(text: String) {
        val manager = context.getSystemService(ClipboardManager::class.java)
        manager?.setPrimaryClip(ClipData.newPlainText("Ocelys", text))
        toast(context.getString(R.string.tools_copied))
    }

    private fun paste(text: String) {
        copyToClipboard(text)
        close()
        // Laisser le champ d'origine reprendre le focus avant de coller.
        handler.postDelayed({
            if (!onPasteText(text)) {
                toast(context.getString(R.string.tools_paste_failed))
            }
        }, 180L)
    }

    private fun buildClipboard(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        if (settings.clipboardHistoryEnabled) {
            content.addView(smallButton(R.string.tools_capture) {
                val manager = context.getSystemService(ClipboardManager::class.java)
                val text = manager?.primaryClip
                    ?.takeIf { it.itemCount > 0 }
                    ?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (text.isBlank()) {
                    toast(context.getString(R.string.tools_capture_empty))
                } else {
                    val current = ToolsStore.load(context)
                    val entry = SavedText(
                        title = text.lineSequence().firstOrNull().orEmpty().take(60),
                        text = text.take(4_000)
                    )
                    ToolsStore.save(
                        context,
                        current.copy(
                            clipboardHistory = (listOf(entry) + current.clipboardHistory)
                                .distinctBy { it.text }
                                .take(ToolsSettings.MAX_HISTORY)
                        )
                    )
                    refresh()
                }
            })
        }
        content.addView(label(context.getString(R.string.tools_clipboard_saved)))
        if (settings.savedTexts.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_text_empty)))
        }
        settings.savedTexts.forEach { entry -> content.addView(textRow(entry, history = false)) }
        if (settings.clipboardHistoryEnabled) {
            content.addView(label(context.getString(R.string.tools_clipboard_history)))
            if (settings.clipboardHistory.isEmpty()) {
                content.addView(label(context.getString(R.string.tools_history_empty)))
            }
            settings.clipboardHistory.forEach { entry ->
                content.addView(textRow(entry, history = true))
            }
            if (settings.clipboardHistory.isNotEmpty()) {
                content.addView(smallButton(R.string.tools_history_clear) {
                    val current = ToolsStore.load(context)
                    ToolsStore.save(context, current.copy(clipboardHistory = emptyList()))
                    refresh()
                })
            }
        }
    }

    private fun textRow(entry: SavedText, history: Boolean): View {
        val row = row()
        row.addView(
            TextView(context).apply {
                text = entry.title.ifBlank { entry.text }
                setTextColor(Color.WHITE)
                maxLines = 2
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        row.addView(smallButton(R.string.tools_copy) { copyToClipboard(entry.text) })
        row.addView(smallButton(R.string.tools_paste) { paste(entry.text) })
        row.addView(smallButton(R.string.tools_delete) {
            val current = ToolsStore.load(context)
            ToolsStore.save(
                context,
                if (history) {
                    current.copy(
                        clipboardHistory = current.clipboardHistory
                            .filterNot { it.id == entry.id }
                    )
                } else {
                    current.copy(
                        savedTexts = current.savedTexts.filterNot { it.id == entry.id }
                    )
                }
            )
            refresh()
        })
        return row
    }

    private fun buildTasks(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        val input = editText(R.string.tools_task_hint)
        val addRow = row()
        addRow.addView(
            input,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        addRow.addView(smallButton(R.string.tools_task_add) {
            val title = input.text.toString().trim()
            if (title.isNotBlank()) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(
                        tasks = (current.tasks + TaskItem(title = title.take(200)))
                            .take(ToolsSettings.MAX_TASKS)
                    )
                )
                refresh()
            }
        })
        content.addView(addRow)
        if (settings.tasks.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_tasks_empty)))
        }
        settings.tasks.forEach { task ->
            val row = row()
            row.addView(CheckBox(context).apply {
                isChecked = task.done
                setOnCheckedChangeListener { _, checked ->
                    val current = ToolsStore.load(context)
                    ToolsStore.save(
                        context,
                        current.copy(
                            tasks = current.tasks.map {
                                if (it.id == task.id) it.copy(done = checked) else it
                            }
                        )
                    )
                }
            })
            row.addView(
                TextView(context).apply {
                    text = task.title
                    setTextColor(Color.WHITE)
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(smallButton(R.string.tools_delete) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(tasks = current.tasks.filterNot { it.id == task.id })
                )
                refresh()
            })
            content.addView(row)
        }
    }

    private fun buildNotes(content: LinearLayout) {
        val settings = ToolsStore.load(context)
        val titleInput = editText(R.string.tools_note_title_hint)
        val bodyInput = editText(R.string.tools_note_body_hint)
        content.addView(titleInput)
        content.addView(bodyInput)
        content.addView(smallButton(R.string.tools_note_add) {
            val title = titleInput.text.toString().trim()
            val body = bodyInput.text.toString().trim()
            if (title.isNotBlank() || body.isNotBlank()) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(
                        notes = (listOf(
                            NoteItem(title = title.take(120), body = body.take(4_000))
                        ) + current.notes).take(ToolsSettings.MAX_NOTES)
                    )
                )
                refresh()
            }
        })
        if (settings.notes.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_notes_empty)))
        }
        settings.notes.forEach { note ->
            val row = row()
            row.addView(
                TextView(context).apply {
                    text = listOf(note.title, note.body)
                        .filter { it.isNotBlank() }.joinToString("\n")
                    setTextColor(Color.WHITE)
                    maxLines = 4
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(smallButton(R.string.tools_copy) {
                copyToClipboard(listOf(note.title, note.body)
                    .filter { it.isNotBlank() }.joinToString("\n"))
            })
            row.addView(smallButton(R.string.tools_delete) {
                val current = ToolsStore.load(context)
                ToolsStore.save(
                    context,
                    current.copy(notes = current.notes.filterNot { it.id == note.id })
                )
                refresh()
            })
            content.addView(row)
        }
    }

    private fun buildVolume(content: LinearLayout) {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        val maxVolume = max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
        val valueLabel = label("")
        fun showValue() {
            val percent = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / maxVolume
            valueLabel.text = "$percent %"
        }
        content.addView(valueLabel)
        content.addView(SeekBar(context).apply {
            max = maxVolume
            progress = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, value, 0)
                        showValue()
                    }
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
        showValue()
    }

    private fun buildBrightness(content: LinearLayout) {
        if (!Settings.System.canWrite(context)) {
            content.addView(smallButton(R.string.btn_grant) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}")
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                close()
            })
            return
        }
        val current = runCatching {
            Settings.System.getInt(
                context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128
            )
        }.getOrDefault(128)
        val valueLabel = label("${current * 100 / 255} %")
        content.addView(valueLabel)
        content.addView(SeekBar(context).apply {
            max = 255
            progress = current
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    if (fromUser) {
                        runCatching {
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS_MODE,
                                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                            )
                            Settings.System.putInt(
                                context.contentResolver,
                                Settings.System.SCREEN_BRIGHTNESS,
                                value.coerceIn(1, 255)
                            )
                        }
                        valueLabel.text = "${value * 100 / 255} %"
                    }
                }

                override fun onStartTrackingTouch(bar: SeekBar?) = Unit
                override fun onStopTrackingTouch(bar: SeekBar?) = Unit
            })
        })
    }

    private fun buildAgenda(content: LinearLayout) {
        val events = CalendarReader.todayEvents(context, System.currentTimeMillis())
        if (events.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_agenda_empty)))
            return
        }
        val format = SimpleDateFormat("HH:mm", Locale.getDefault())
        events.forEach { event ->
            val allDay = event.endMs - event.beginMs >= 23L * 60L * 60L * 1000L
            val whenText = if (allDay) {
                context.getString(R.string.tools_agenda_all_day)
            } else {
                "${format.format(Date(event.beginMs))} – ${format.format(Date(event.endMs))}"
            }
            content.addView(label("$whenText  ${event.title}"))
        }
    }
    private fun buildRecents(content: LinearLayout) {
        val tools = ToolsStore.load(context)
        if (!tools.recentsTrackingEnabled) {
            content.addView(label(context.getString(R.string.tools_recents_tracking_off)))
        }
        val packages = RecentAppsStore.list(context)
        if (packages.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_recents_empty)))
        }
        val pm = context.packageManager
        packages.forEach { pkg ->
            val appLabel = runCatching {
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull() ?: return@forEach
            val row = row()
            runCatching { pm.getApplicationIcon(pkg) }.getOrNull()?.let { icon ->
                row.addView(
                    ImageView(context).apply { setImageDrawable(icon) },
                    LinearLayout.LayoutParams(dp(36), dp(36))
                )
            }
            row.addView(
                label(appLabel),
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.setOnClickListener {
                val launch = pm.getLaunchIntentForPackage(pkg)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(launch) }
                }
                close()
            }
            content.addView(row)
        }
        content.addView(label(context.getString(R.string.tools_recents_hint)))
        if (packages.isNotEmpty()) {
            content.addView(smallButton(R.string.tools_recents_clear) {
                RecentAppsStore.clear(context)
                refresh()
            })
        }
    }

    private fun buildBreezy(content: LinearLayout) {
        if (!BreezyStore.installed(context)) {
            content.addView(label(context.getString(R.string.tools_breezy_absent)))
            return
        }
        val weather = BreezyStore.load(context)
        if (weather == null) {
            content.addView(label(context.getString(R.string.tools_breezy_waiting)))
        } else {
            val temp = weather.tempCelsius?.let { "$it °C" } ?: "—"
            content.addView(label(
                listOf(weather.location, temp, weather.condition)
                    .filter { it.isNotBlank() }.joinToString(" · ")
            ))
            val range = listOfNotNull(
                weather.minCelsius?.let { "min $it °C" },
                weather.maxCelsius?.let { "max $it °C" },
                weather.humidity?.let { "$it %" }
            ).joinToString(" · ")
            if (range.isNotBlank()) content.addView(label(range))
            if (weather.updatedAtMs > 0L) {
                val format = SimpleDateFormat("HH:mm", Locale.getDefault())
                content.addView(label(context.getString(
                    R.string.tools_breezy_updated, format.format(Date(weather.updatedAtMs))
                )))
            }
        }
        content.addView(smallButton(R.string.tools_open_app) {
            val launch = context.packageManager
                .getLaunchIntentForPackage(BreezyStore.PACKAGE)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }
            }
            close()
        })
    }

    private fun buildTasksOrg(content: LinearLayout) {
        if (!TasksOrgReader.installed(context)) {
            content.addView(label(context.getString(R.string.tools_tasksorg_absent)))
            return
        }
        if (!TasksOrgReader.hasPermission(context)) {
            content.addView(label(context.getString(R.string.tools_tasksorg_permission)))
            return
        }
        val tasks = TasksOrgReader.upcoming(context)
        if (tasks.isEmpty()) {
            content.addView(label(context.getString(R.string.tools_tasksorg_empty)))
        }
        val format = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        tasks.forEach { task ->
            val due = task.dueMs?.let {
                " · " + context.getString(
                    R.string.tools_tasksorg_due, format.format(Date(it))
                )
            }.orEmpty()
            content.addView(label("• ${task.title}$due"))
        }
        content.addView(smallButton(R.string.tools_open_app) {
            val launch = context.packageManager
                .getLaunchIntentForPackage(TasksOrgReader.PACKAGE)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }
            }
            close()
        })
    }
}

/**
 * Caféine : une fenêtre 1×1 non tactile avec FLAG_KEEP_SCREEN_ON garde
 * l'écran allumé sans permission supplémentaire. Arrêt propre à la fin
 * du délai, au second appui ou à l'arrêt du service.
 */
class CaffeineController(
    private val context: Context,
    private val onStateChanged: (active: Boolean, minutesLeft: Int) -> Unit
) {
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var keepView: View? = null
    private var endAtMs: Long = 0L

    val active: Boolean get() = keepView != null

    private val tick = object : Runnable {
        override fun run() {
            val leftMs = endAtMs - System.currentTimeMillis()
            if (leftMs <= 0L) {
                stop()
                return
            }
            onStateChanged(true, ((leftMs + 59_999L) / 60_000L).toInt())
            handler.postDelayed(this, 30_000L)
        }
    }

    fun toggle(minutes: Int) {
        if (active) stop() else start(minutes)
    }

    fun start(minutes: Int) {
        stop(notify = false)
        val view = View(context)
        val params = WindowManager.LayoutParams(
            1,
            1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        val added = runCatching { windowManager.addView(view, params) }.isSuccess
        if (!added) return
        keepView = view
        endAtMs = System.currentTimeMillis() + minutes.coerceIn(1, 240) * 60_000L
        onStateChanged(true, minutes.coerceIn(1, 240))
        handler.postDelayed(tick, 30_000L)
    }

    fun stop(notify: Boolean = true) {
        handler.removeCallbacks(tick)
        keepView?.let { view -> runCatching { windowManager.removeView(view) } }
        val wasActive = keepView != null
        keepView = null
        endAtMs = 0L
        if (notify && wasActive) onStateChanged(false, 0)
    }
}
