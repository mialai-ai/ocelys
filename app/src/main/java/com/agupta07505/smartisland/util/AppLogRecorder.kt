/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.util

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log
import com.agupta07505.smartisland.BuildConfig
import com.agupta07505.smartisland.data.SmartIslandSettings
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.service.StepCounterController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileWriter
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

object AppLogRecorder {
    private const val TAG = "SmartIslandLog"
    private const val MAX_IN_MEMORY_LOGS = 3000
    private const val LOG_FILE_NAME = "smartisland_debug_log.txt"
    private const val MAX_FILE_BYTES = 1_000_000L
    private const val ENTRY_SEPARATOR = '\u001E'
    private const val STATE_PREFS = "smartisland_log_state"
    private const val KEY_RECORDING = "recording"

    // Batterie : SimpleDateFormat réutilisé, un par fil (il n'est pas
    // thread-safe) au lieu d'en reconstruire un à chaque entrée.
    private val timestampFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    }

    private val inMemoryLogs = ConcurrentLinkedQueue<String>()
    private val logCount = AtomicInteger(0)

    // Disk copy: an OEM task killer takes the in-memory buffer with the process
    // One thread keeps the file writes in order
    private val diskExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "SmartIslandLogWriter")
        .apply { isDaemon = true } }
    @Volatile private var logFile: File? = null

    @Volatile private var appContext: Context? = null

    // Batterie : l'historique disque n'est lu qu'à la demande
    // (activation de l'enregistrement, rapport/export, compteur),
    // pas à chaque démarrage de processus sur le fil principal.
    @Volatile private var historyLoaded = false
    private val historyLock = Any()

    @Volatile
    var isRecording: Boolean = false
        private set(value) {
            field = value
            if (value) MainThreadWatchdog.start(appContext) else MainThreadWatchdog.stop()
        }

    /** Safe on every settings emission, only acts when the value changes. */
    fun applySetting(context: Context, enabled: Boolean) {
        attach(context)
        if (enabled != isRecording) updateRecordingState(context, enabled)
    }

    /** Call early in each process so a system restart gets logged. */
    fun restore(context: Context) {
        attach(context)
    }

    fun updateRecordingState(context: Context, enabled: Boolean) {
        attach(context)
        if (enabled) {
            ensureHistoryLoaded()
            isRecording = true
            saveRecordingFlag(context, true)
            record("I", TAG, "Diagnostic log recording started for Smart Island v${BuildConfig.VERSION_NAME} (pid ${Process.myPid()})")
            record("I", TAG, "Environment: " + runCatching { EnvironmentDiagnostics.snapshot(context) }
                .getOrDefault("unavailable"))
        } else {
            record("I", TAG, "Diagnostic log recording paused")
            isRecording = false
            saveRecordingFlag(context, false)
        }
    }

    private fun saveRecordingFlag(context: Context, value: Boolean) {
        runCatching {
            context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_RECORDING, value).apply()
        }
    }

    /**
     * Pose chemin et contexte, lit le drapeau d'enregistrement
     * d'abord. L'historique n'est chargé que si l'enregistrement
     * reprend (ou plus tard, à la demande) ; [loadHistory] faux pour
     * clear(), qui ne doit pas charger ce qu'il va effacer.
     */
    @Synchronized
    private fun attach(context: Context, loadHistory: Boolean = true) {
        appContext = context.applicationContext
        if (logFile != null) return
        val file = runCatching { File(context.applicationContext.filesDir, LOG_FILE_NAME) }.getOrNull() ?: return
        logFile = file
        val wasRecording = runCatching {
            context.applicationContext.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_RECORDING, false)
        }.getOrDefault(false)
        if (wasRecording) {
            if (loadHistory) ensureHistoryLoaded()
            isRecording = true
            if (loadHistory) {
                record("I", TAG, "Process started (pid ${Process.myPid()}, v${BuildConfig.VERSION_NAME}); recording resumed from the last session. Earlier lines above belong to the previous process.")
            }
        }
    }

    /** Charge l'historique disque une seule fois, avant les entrées déjà en mémoire. */
    private fun ensureHistoryLoaded() {
        if (historyLoaded) return
        val file = logFile ?: return
        synchronized(historyLock) {
            if (historyLoaded) return
            val entries = runCatching { readHistoryTail(file) }.getOrDefault(emptyList())
            historyLoaded = true
            if (entries.isEmpty()) return
            val existing = inMemoryLogs.toList()
            inMemoryLogs.clear()
            inMemoryLogs.addAll(entries)
            inMemoryLogs.addAll(existing)
            var total = entries.size + existing.size
            while (total > MAX_IN_MEMORY_LOGS) {
                if (inMemoryLogs.poll() == null) break
                total--
            }
            logCount.set(total)
        }
    }

    /** Queue bornée du fichier : au plus [MAX_FILE_BYTES] relus, première entrée partielle jetée. */
    private fun readHistoryTail(file: File): List<String> {
        if (!file.exists()) return emptyList()
        val length = file.length()
        val start = maxOf(0L, length - MAX_FILE_BYTES)
        val bytes = java.io.RandomAccessFile(file, "r").use { raf ->
            raf.seek(start)
            val buffer = ByteArray((length - start).toInt())
            raf.readFully(buffer)
            buffer
        }
        var text = String(bytes, Charsets.UTF_8)
        if (start > 0) {
            val cut = text.indexOf(ENTRY_SEPARATOR)
            text = if (cut >= 0) text.substring(cut + 1) else ""
        }
        return text.split(ENTRY_SEPARATOR)
            .map { it.trim('\n') }
            .filter { it.isNotBlank() }
            .takeLast(MAX_IN_MEMORY_LOGS)
    }

    fun record(level: String, tag: String, message: String, tr: Throwable? = null) {
        // Diagnostic batterie : durée de record() (sort avant nanoTime
        // si le diagnostic est coupé).
        BatteryDiagnostics.timed(BatteryDiagnostics.logRecordTime) {
            recordInternal(level, tag, message, tr)
        }
    }

    private fun recordInternal(level: String, tag: String, message: String, tr: Throwable?) {
        if (BuildConfig.DEBUG) mirrorToLogcat(level, tag, message, tr)
        if (!isRecording) return

        val timestamp = timestampFormat.get()!!.format(Date())
        val threadName = Thread.currentThread().name
        val entry = buildString {
            append("[$timestamp] [Thread: $threadName] [$level/$tag] $message")
            if (tr != null) {
                append("\n").append(Log.getStackTraceString(tr))
            }
        }

        // Pendant le chargement paresseux, ne pas perdre l'entrée
        // dans la reconstruction du tampon.
        if (!historyLoaded) {
            synchronized(historyLock) {
                inMemoryLogs.add(entry)
                logCount.incrementAndGet()
            }
        } else {
            inMemoryLogs.add(entry)
            logCount.incrementAndGet()
        }
        // Re-read each pass, a stale count would spin forever once full
        while (logCount.get() > MAX_IN_MEMORY_LOGS) {
            if (inMemoryLogs.poll() == null) break
            logCount.decrementAndGet()
        }
        appendToDisk(entry)
    }

    private fun mirrorToLogcat(level: String, tag: String, message: String, tr: Throwable?) {
        runCatching {
            when (level) {
                "E" -> Log.e(tag, message, tr)
                "W" -> Log.w(tag, message, tr)
            }
        }
    }

    private fun appendToDisk(entry: String) {
        val file = logFile ?: return
        runCatching {
            diskExecutor.execute {
                // Diagnostic batterie : durée réelle d'écriture, sur le
                // fil d'écriture.
                BatteryDiagnostics.timed(BatteryDiagnostics.logDiskWriteTime) {
                    runCatching {
                        if (file.exists() && file.length() > MAX_FILE_BYTES) {
                            val text = file.readText(Charsets.UTF_8)
                            val cut = text.indexOf(ENTRY_SEPARATOR, text.length / 2)
                            file.writeText(if (cut >= 0) text.substring(cut + 1) else "", Charsets.UTF_8)
                        }
                        FileWriter(file, true).use { it.write(entry + ENTRY_SEPARATOR + "\n") }
                    }
                }
            }
        }
    }

    fun d(tag: String, message: String) = record("D", tag, message)
    fun i(tag: String, message: String) = record("I", tag, message)
    fun w(tag: String, message: String, tr: Throwable? = null) = record("W", tag, message, tr)
    fun e(tag: String, message: String, tr: Throwable? = null) = record("E", tag, message, tr)

    // Variantes paresseuses pour les chemins fréquents : la chaîne n'est
    // construite que si elle sera réellement journalisée (enregistrement
    // actif ou build debug, miroir logcat).
    inline fun d(tag: String, message: () -> String) {
        if (isRecording || BuildConfig.DEBUG) record("D", tag, message())
    }

    inline fun i(tag: String, message: () -> String) {
        if (isRecording || BuildConfig.DEBUG) record("I", tag, message())
    }

    inline fun w(tag: String, message: () -> String) {
        if (isRecording || BuildConfig.DEBUG) record("W", tag, message())
    }

    fun getLogCount(): Int {
        ensureHistoryLoaded()
        return logCount.get()
    }

    /** Synchronous, the process is dying. Records even when the recorder is off. */
    fun recordCrash(thread: Thread, error: Throwable) {
        val timestamp = timestampFormat.get()!!.format(Date())
        val entry = "[$timestamp] [Thread: ${thread.name}] [E/CRASH] Uncaught exception, process is dying\n" +
            Log.getStackTraceString(error)
        inMemoryLogs.add(entry)
        logCount.incrementAndGet()
        val file = logFile ?: return
        runCatching { FileWriter(file, true).use { it.write(entry + ENTRY_SEPARATOR + "\n") } }
    }

    internal fun startRecordingForTest() {
        resetForTest()
        isRecording = true
    }

    internal fun resetForTest() {
        isRecording = false
        inMemoryLogs.clear()
        logCount.set(0)
        historyLoaded = true
    }

    internal fun lastEntryForTest(): String? = inMemoryLogs.lastOrNull()

    fun clear(context: Context) {
        // Ne charge pas l'historique qu'on s'apprête à effacer, et
        // empêche un chargement ultérieur de le ressusciter.
        attach(context, loadHistory = false)
        synchronized(historyLock) {
            historyLoaded = true
            inMemoryLogs.clear()
            logCount.set(0)
        }
        val file = logFile
        runCatching { diskExecutor.execute { runCatching { if (file != null && file.exists()) file.delete() } } }
        record("I", TAG, "Log buffer cleared by user")
    }

    fun getProcessLogcat(): String {
        return runCatching {
            val pid = Process.myPid()
            val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d", "-v", "threadtime", "--pid=$pid"))
            val reader = BufferedReader(InputStreamReader(process.inputStream))
            val sb = StringBuilder()
            var line: String?
            var lineCount = 0
            while (reader.readLine().also { line = it } != null) {
                sb.append(line).append("\n")
                lineCount++
                if (lineCount >= 4000) break
            }
            reader.close()
            process.destroy()
            if (sb.isEmpty()) "No process logcat entries captured." else sb.toString()
        }.getOrElse { "Failed to read process logcat: ${it.localizedMessage}" }
    }

    suspend fun generateDiagnosticReport(context: Context, settings: SmartIslandSettings): String =
            withContext(Dispatchers.IO) {
        // Le rapport contient l'ancien tampon : historique chargé ici.
        attach(context)
        ensureHistoryLoaded()
        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())
        val displayMetrics = context.resources.displayMetrics
        val overlayAllowed = Settings.canDrawOverlays(context)

        buildString {
            appendLine("================================================================")
            appendLine(" SMART ISLAND DIAGNOSTIC LOG REPORT")
            appendLine(" Generated at: $now")
            appendLine("================================================================")
            appendLine()
            appendLine("--- 1. APP & ENVIRONMENT ---")
            appendLine("App Version: ${BuildConfig.VERSION_NAME} (Code: ${BuildConfig.VERSION_CODE})")
            appendLine("Build Type: ${BuildConfig.BUILD_TYPE}")
            appendLine("Package Name: ${context.packageName}")
            appendLine("Target SDK: ${context.applicationInfo.targetSdkVersion}")
            appendLine("Process PID: ${Process.myPid()}")
            appendLine()
            appendLine("--- 2. DEVICE & SYSTEM ---")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Brand: ${Build.BRAND}")
            appendLine("Model: ${Build.MODEL}")
            appendLine("Device: ${Build.DEVICE}")
            appendLine("Product: ${Build.PRODUCT}")
            appendLine("Hardware: ${Build.HARDWARE}")
            appendLine("Android Release: ${Build.VERSION.RELEASE} (API Level: ${Build.VERSION.SDK_INT})")
            appendLine("Security Patch: ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Display Metrics: ${displayMetrics.widthPixels}x${displayMetrics.heightPixels} @ ${displayMetrics.densityDpi}dpi (density=${displayMetrics.density})")
            appendLine("OEM Protection Rules: ${OemDeviceRules.detectCurrentDevice()}")
            appendLine()
            appendLine("--- 3. PERMISSION & SERVICE STATUS ---")
            appendLine("Can Draw Overlays: $overlayAllowed")
            appendLine("Notification Listener Enabled: ${isNotificationListenerEnabled(context)}")
            appendLine("App Usage Access: not used by Ocelys (local recent-apps tracking only)")
            appendLine("Environment now: ${runCatching { EnvironmentDiagnostics.snapshot(context) }.getOrDefault("unavailable")}")
            // États utiles aux retours pas/paroles/vibrations :
            // valeurs et compteurs seulement, aucun chemin, titre
            // ni texte personnel.
            runCatching {
                val tools = ToolsStore.load(context)
                val steps = StepCounterController.state.value
                appendLine(
                    "Ocelys features: stepEnabled=${tools.stepCounter.enabled} " +
                        "stepSensor=${StepCounterController.hasSensor(context)} " +
                        "stepPermission=${StepCounterController.hasPermission(context)} " +
                        "stepAvailability=${steps.availability} " +
                        "stepToday=${steps.todaySteps} " +
                        "stepSensorTotal=${steps.sensorTotal} " +
                        "stepLastReadingAt=${steps.lastReadingAt} " +
                        "stepListening=${steps.listening} " +
                        "stepDiagnostic=[${steps.diagnostic}] " +
                        "lyricsEnabled=${settings.showMusicLyrics} " +
                        "lyricsFolderChosen=${tools.lyricsFolderUri.isNotBlank()} " +
                        "lyricsDiagnostic=${MusicLyricsRepository.lastDiagnostic} " +
                        "noVibrationInDnd=${tools.noVibrationInDndMode} " +
                        "noVibrationInSilent=${tools.noVibrationInSilentMode} " +
                        "vibrationAllowedNow=${VibrationGate.shouldVibrate(context)}"
                )
            }
            // BUG-091 : raison de masquage de l'île, dernière bascule
            // widgets/notifications et dernière réactivation.
            appendLine(
                com.agupta07505.smartisland.model.IslandVisibilityDiagnostic
                    .reportLine()
            )
            appendLine()
            appendLine("--- 4. SMART ISLAND SETTINGS SNAPSHOT ---")
            appendLine(settings.toJson(appVersion = BuildConfig.VERSION_NAME))
            appendLine()
            appendLine("--- 5. IN-APP RECORDED LOG BUFFER (${inMemoryLogs.size} ENTRIES) ---")
            if (inMemoryLogs.isEmpty()) {
                appendLine("(No in-app recording entries. Ensure 'Record Logs' was enabled while reproducing the issue.)")
            } else {
                inMemoryLogs.forEach { entry ->
                    appendLine(entry)
                }
            }
            appendLine()
            appendLine("--- 6. PROCESS LOGCAT CAPTURE ---")
            appendLine(getProcessLogcat())
            appendLine()
            appendLine("================================================================")
            appendLine(" END OF REPORT")
            appendLine("================================================================")
        }
    }

    suspend fun exportLogsToUri(
        context: Context,
        uri: Uri,
        settings: SmartIslandSettings
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runSuspendCatching {
            val report = generateDiagnosticReport(context, settings)
            context.contentResolver.openOutputStream(uri)?.use { outStream ->
                outStream.write(report.toByteArray(Charsets.UTF_8))
                outStream.flush()
            } ?: throw IllegalStateException("Unable to open output stream for selected storage destination")
        }
    }

    private fun isNotificationListenerEnabled(context: Context): Boolean {
        return runCatching {
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            )
            enabled?.split(":")?.any {
                ComponentName.unflattenFromString(it)?.packageName == context.packageName
            } == true
        }.getOrDefault(false)
    }
}
