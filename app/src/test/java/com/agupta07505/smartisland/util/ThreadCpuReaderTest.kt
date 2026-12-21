package com.agupta07505.smartisland.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThreadCpuReaderTest {

    // Ligne /proc/<tid>/stat : pid (comm) state ppid ... utime(14)
    // stime(15) ... starttime(22). Après la parenthèse : index 11/12/19.
    private fun statLine(tid: Int, comm: String, utime: Long, stime: Long, start: Long): String {
        val rest = MutableList(30) { "0" }
        rest[0] = "S"
        rest[11] = utime.toString()
        rest[12] = stime.toString()
        rest[19] = start.toString()
        return "$tid ($comm) " + rest.joinToString(" ")
    }

    @Test fun parseSimple() {
        val parsed = ThreadCpuReader.parseStatLine(
            statLine(1234, "RenderThread", utime = 150, stime = 50, start = 9999))
        assertEquals(1234, parsed?.tid)
        assertEquals("RenderThread", parsed?.comm)
        assertEquals(150L, parsed?.userTicks)
        assertEquals(50L, parsed?.systemTicks)
        assertEquals(200L, parsed?.totalTicks)
        assertEquals(9999L, parsed?.startTimeTicks)
    }

    @Test fun parseCommWithSpacesAndParentheses() {
        // comm peut contenir espaces et parenthèses : première '(' et
        // dernière ')' bornent le nom, les champs suivent après.
        val parsed = ThreadCpuReader.parseStatLine(
            statLine(42, "pool-1 (worker) x", utime = 7, stime = 3, start = 123))
        assertEquals(42, parsed?.tid)
        assertEquals("pool-1 (worker) x", parsed?.comm)
        assertEquals(7L, parsed?.userTicks)
        assertEquals(3L, parsed?.systemTicks)
        assertEquals(123L, parsed?.startTimeTicks)
    }

    @Test fun parseInvalid() {
        assertNull(ThreadCpuReader.parseStatLine(""))
        assertNull(ThreadCpuReader.parseStatLine("pas de parenthèses"))
        assertNull(ThreadCpuReader.parseStatLine("12 (comm) S 0 0"))
        assertNull(ThreadCpuReader.parseStatLine("abc (comm) " + "0 ".repeat(30)))
    }

    @Test fun deltasBornAndDeadThreads() {
        val base = ThreadCpuSnapshot(
            pid = 100, ticksPerSecond = 100,
            threads = listOf(
                ThreadCpu(100, "main", 100, 0, 10),
                ThreadCpu(101, "mort", 500, 0, 10)
            )
        )
        val now = ThreadCpuSnapshot(
            pid = 100, ticksPerSecond = 100,
            threads = listOf(
                ThreadCpu(100, "main", 250, 50, 10),
                ThreadCpu(102, "nouveau", 30, 10, 20)
            )
        )
        val deltas = ThreadCpuReader.deltas(base, now)
        assertEquals(2, deltas.size)
        // main : (300-100) ticks à 100 Hz = 2000 ms, en tête.
        assertEquals(100, deltas[0].tid)
        assertEquals(2000L, deltas[0].deltaMs)
        assertEquals(false, deltas[0].bornDuringWindow)
        // nouveau : total complet, né pendant la fenêtre.
        assertEquals(102, deltas[1].tid)
        assertEquals(400L, deltas[1].deltaMs)
        assertEquals(true, deltas[1].bornDuringWindow)
        // Le fil mort n'apparaît pas : il ira dans le non attribué.
    }

    @Test fun deltasTidReusedCountsAsBorn() {
        val base = ThreadCpuSnapshot(100, 100, listOf(ThreadCpu(101, "vieux", 900, 0, 10)))
        val now = ThreadCpuSnapshot(100, 100, listOf(ThreadCpu(101, "neuf", 20, 0, 99)))
        val deltas = ThreadCpuReader.deltas(base, now)
        assertEquals(200L, deltas[0].deltaMs)
        assertEquals(true, deltas[0].bornDuringWindow)
    }
}

class TimedCounterTest {
    @Test fun countTotalMaxAverage() {
        val counter = TimedCounter()
        counter.record(1_000_000L)
        counter.record(3_000_000L)
        counter.record(2_000_000L)
        val snap = counter.snapshot()
        assertEquals(3L, snap.count)
        assertEquals(6_000_000L, snap.totalNs)
        assertEquals(3_000_000L, snap.maxNs)
        assertEquals(2_000_000L, snap.averageNs)
    }

    @Test fun resetAndNegativeIgnored() {
        val counter = TimedCounter()
        counter.record(-5L)
        assertEquals(0L, counter.snapshot().count)
        counter.record(10L)
        counter.reset()
        val snap = counter.snapshot()
        assertEquals(0L, snap.count)
        assertEquals(0L, snap.totalNs)
        assertEquals(0L, snap.maxNs)
        assertEquals(0L, snap.averageNs)
    }
}
