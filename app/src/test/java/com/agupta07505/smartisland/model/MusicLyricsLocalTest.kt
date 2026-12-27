package com.agupta07505.smartisland.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicLyricsLocalTest {

    private fun frame(id: String, payload: ByteArray): ByteArray {
        val size = payload.size
        return id.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(
            (size shr 24).toByte(), (size shr 16).toByte(),
            (size shr 8).toByte(), size.toByte(), 0, 0
        ) + payload
    }

    private fun tag(vararg frames: ByteArray): ByteArray {
        val body = frames.fold(ByteArray(0)) { acc, f -> acc + f }
        val size = body.size
        val header = byteArrayOf(
            'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
            3, 0, 0,
            ((size shr 21) and 0x7F).toByte(),
            ((size shr 14) and 0x7F).toByte(),
            ((size shr 7) and 0x7F).toByte(),
            (size and 0x7F).toByte()
        )
        return header + body
    }

    @Test
    fun usltPlainIsNotFakeSynced() {
        val payload = byteArrayOf(3) +
            "fra".toByteArray() + byteArrayOf(0) +
            "Première ligne\nDeuxième ligne".toByteArray(Charsets.UTF_8)
        val content = Id3LyricsParser.parse(tag(frame("USLT", payload)))
        assertTrue(content != null)
        assertFalse(content!!.synced)
        assertEquals(2, content.lines.size)
        assertEquals("Première ligne", content.lines[0].text)
    }

    @Test
    fun usltWithLrcTimestampsIsSynced() {
        val payload = byteArrayOf(3) +
            "fra".toByteArray() + byteArrayOf(0) +
            "[00:01.00]Un\n[00:03.50]Deux".toByteArray(Charsets.UTF_8)
        val content = Id3LyricsParser.parse(tag(frame("USLT", payload)))
        assertTrue(content!!.synced)
        assertEquals(1_000L, content.lines[0].timeMs)
        assertEquals(3_500L, content.lines[1].timeMs)
    }

    @Test
    fun syltIsSynced() {
        fun entry(text: String, timeMs: Int): ByteArray =
            text.toByteArray(Charsets.UTF_8) + byteArrayOf(0) +
                byteArrayOf(
                    (timeMs shr 24).toByte(), (timeMs shr 16).toByte(),
                    (timeMs shr 8).toByte(), timeMs.toByte()
                )
        val payload = byteArrayOf(3) +
            "fra".toByteArray() + byteArrayOf(2, 1, 0) +
            entry("Un", 1_000) + entry("Deux", 2_500)
        val content = Id3LyricsParser.parse(tag(frame("SYLT", payload)))
        assertTrue(content!!.synced)
        assertEquals(listOf("Un", "Deux"), content.lines.map { it.text })
        assertEquals(2_500L, content.lines[1].timeMs)
    }

    @Test
    fun plainContentFallback() {
        val content = PlainLyrics.content(
            "Ligne un\n\nLigne deux", LyricsSource.LocalLrc
        )
        assertFalse(content!!.synced)
        assertEquals(2, content.lines.size)
    }
}
