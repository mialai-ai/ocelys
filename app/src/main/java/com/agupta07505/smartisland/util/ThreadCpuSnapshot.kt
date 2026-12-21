/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.util

import android.os.Process
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * Temps CPU d'un fil du processus, lu dans /proc/self/task/<tid>/stat.
 * [comm] est le nom du fil tel que le noyau le garde (tronqué à
 * 15 caractères par Linux). [startTimeTicks] distingue deux fils qui
 * auraient réutilisé le même tid pendant la fenêtre de mesure.
 */
data class ThreadCpu(
    val tid: Int,
    val comm: String,
    val userTicks: Long,
    val systemTicks: Long,
    val startTimeTicks: Long
) {
    val totalTicks: Long get() = userTicks + systemTicks
}

/** Instantané de tous les fils vivants du processus à un moment donné. */
data class ThreadCpuSnapshot(
    val pid: Int,
    val ticksPerSecond: Long,
    val threads: List<ThreadCpu>
) {
    fun ticksToMs(ticks: Long): Long =
        if (ticksPerSecond > 0L) ticks * 1000L / ticksPerSecond else 0L
}

/** Delta CPU d'un fil entre la base et la lecture du rapport. */
data class ThreadCpuDelta(
    val tid: Int,
    val comm: String,
    val deltaMs: Long,
    /** Fil né pendant la fenêtre (absent de la base) : delta = son total. */
    val bornDuringWindow: Boolean
)

/**
 * Lecture CPU par fil pour le diagnostic batterie (BUG-020).
 * N'est appelé que diagnostic activé (base à l'activation/remise à
 * zéro, lecture au rapport) : aucun /proc lu diagnostic coupé.
 * Échec gracieux : [capture] rend null, le rapport dit « indisponible ».
 */
object ThreadCpuReader {

    /**
     * Analyse une ligne de /proc/<pid>/task/<tid>/stat. Le nom (comm)
     * est entre la première '(' et la DERNIÈRE ')' : il peut contenir
     * espaces et parenthèses. Après la parenthèse fermante, les champs
     * reprennent au champ 3 (state) ; utime = champ 14, stime = 15,
     * starttime = 22, soit les index 11, 12 et 19 de la suite.
     * Rend null si la ligne est illisible.
     */
    fun parseStatLine(line: String): ThreadCpu? {
        val open = line.indexOf('(')
        val close = line.lastIndexOf(')')
        if (open <= 0 || close <= open) return null
        val tid = line.substring(0, open).trim().toIntOrNull() ?: return null
        val comm = line.substring(open + 1, close)
        val rest = line.substring(close + 1).trim().split(WHITESPACE)
        if (rest.size <= 19) return null
        val user = rest[11].toLongOrNull() ?: return null
        val system = rest[12].toLongOrNull() ?: return null
        val start = rest[19].toLongOrNull() ?: return null
        return ThreadCpu(tid, comm, user, system, start)
    }

    /** Ticks noyau par seconde (CLK_TCK), repli 100 (valeur Linux usuelle). */
    fun ticksPerSecond(): Long =
        runCatching { Os.sysconf(OsConstants._SC_CLK_TCK) }
            .getOrNull()?.takeIf { it > 0L } ?: FALLBACK_TICKS_PER_SECOND

    /** Instantané des fils du processus, null si /proc est illisible. */
    fun capture(): ThreadCpuSnapshot? = runCatching {
        val taskDir = File("/proc/self/task")
        val entries = taskDir.listFiles() ?: return@runCatching null
        val threads = entries.mapNotNull { entry ->
            if (!entry.name.all { it.isDigit() }) return@mapNotNull null
            val line = runCatching {
                File(entry, "stat").bufferedReader().use { it.readLine() }
            }.getOrNull() ?: return@mapNotNull null
            parseStatLine(line)
        }
        if (threads.isEmpty()) null
        else ThreadCpuSnapshot(Process.myPid(), ticksPerSecond(), threads)
    }.getOrNull()

    /**
     * Deltas par fil entre [base] et [now], triés du plus gros au plus
     * petit. Un fil de la base absent de [now] est mort pendant la
     * fenêtre : son CPU n'apparaît pas ici, il tombe dans le
     * « non attribué » du rapport. Un tid réutilisé (starttime
     * différent) compte comme un fil nouveau.
     */
    fun deltas(base: ThreadCpuSnapshot, now: ThreadCpuSnapshot): List<ThreadCpuDelta> {
        val baseByKey = base.threads.associateBy { it.tid to it.startTimeTicks }
        return now.threads.map { thread ->
            val before = baseByKey[thread.tid to thread.startTimeTicks]
            val deltaTicks = if (before == null) {
                thread.totalTicks
            } else {
                (thread.totalTicks - before.totalTicks).coerceAtLeast(0L)
            }
            ThreadCpuDelta(
                tid = thread.tid,
                comm = thread.comm,
                deltaMs = now.ticksToMs(deltaTicks),
                bornDuringWindow = before == null
            )
        }.sortedByDescending { it.deltaMs }
    }

    private val WHITESPACE = Regex("\\s+")
    private const val FALLBACK_TICKS_PER_SECOND = 100L
}
