/*
 * Smart Island (2026)
 * © Animesh Gupta — github.com/agupta07505
 * Licensed under the GNU GPL v3 License
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.agupta07505.smartisland.model

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

data class LyricLine(val timeMs: Long, val text: String)

data class TrackLyricsQuery(
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSec: Int? = null
) {
    val cacheKey: String
        get() = listOf(
            title.trim().lowercase(),
            artist.trim().lowercase(),
            album.orEmpty().trim().lowercase(),
            durationSec ?: -1
        ).joinToString("|")

    val cleanTitle: String get() = MusicLyricsMatcher.cleanTitle(title)
    val cleanArtist: String get() = MusicLyricsMatcher.cleanArtist(artist)
    val primaryArtist: String get() = MusicLyricsMatcher.primaryArtist(cleanArtist)
}

object MusicLyricsMatcher {
    private const val MIN_SONG_DURATION_SEC = 15
    private const val MAX_SONG_DURATION_SEC = 20 * 60
    private const val MAX_DURATION_DELTA_SEC = 15

    private val TITLE_NOISE_REGEX = Regex(
        """\s*[\[(](?:official\s*(?:music\s*)?(?:video|audio|lyric(?:s)?\s*video|visualizer)|""" +
            """lyric(?:s)?(?:\s*video)?|audio|visualizer|hd|4k|hq|mv|explicit|clean|""" +
            """(?:feat|ft)\.?\s+[^)\]]+)[\])]""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_FEAT_REGEX = Regex(
        """\s+(?:feat|ft)\.?\s+.+$""",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_SUFFIX_REGEX = Regex(
        """\s+-\s+(?:remaster(?:ed)?(?:\s*\d{4})?|radio\s+edit|single\s+version|explicit)$""",
        RegexOption.IGNORE_CASE
    )
    private val MULTI_ARTIST_SPLIT = Regex("""\s*(?:,|&|\bx\b|\bfeat\.?\b|\bft\.?\b|;|\|)\s*""", RegexOption.IGNORE_CASE)
    private val NON_ALNUM = Regex("""[^\p{L}\p{N}]+""")
    private val WHITESPACE = Regex("""\s+""")

    fun resolveTrackQuery(
        title: String?,
        artist: String?,
        album: String? = null,
        durationMs: Long? = null
    ): TrackLyricsQuery? {
        val rawTitle = title?.trim().orEmpty()
        if (rawTitle.isBlank()) return null

        val durationSec = durationMs?.takeIf { it > 0L }?.let { (it / 1000L).toInt() }
        if (durationSec != null && durationSec !in MIN_SONG_DURATION_SEC..MAX_SONG_DURATION_SEC) {
            return null
        }

        var resolvedTitle = rawTitle
        var resolvedArtist = extractArtistPart(artist?.trim().orEmpty())

        if (resolvedArtist.isBlank()) {
            val split = splitCombinedTitle(rawTitle) ?: return null
            resolvedArtist = split.first
            resolvedTitle = split.second
        }

        if (resolvedTitle.isBlank() || resolvedArtist.isBlank()) return null
        return TrackLyricsQuery(
            title = resolvedTitle,
            artist = resolvedArtist,
            album = album?.trim()?.takeIf { it.isNotBlank() },
            durationSec = durationSec
        )
    }

    internal fun cleanTitle(raw: String): String {
        var cleaned = raw.replace(TITLE_NOISE_REGEX, " ")
        cleaned = cleaned.replace(TRAILING_FEAT_REGEX, "")
        cleaned = cleaned.replace(TRAILING_SUFFIX_REGEX, "")
        cleaned = cleaned.replace(WHITESPACE, " ").trim()
        return cleaned.ifBlank { raw.trim() }
    }

    internal fun cleanArtist(raw: String): String {
        var cleaned = extractArtistPart(raw)
        if (cleaned.endsWith(" - Topic", ignoreCase = true)) {
            cleaned = cleaned.dropLast(" - Topic".length).trim()
        }
        return cleaned.replace(WHITESPACE, " ").trim().ifBlank { raw.trim() }
    }

    internal fun primaryArtist(cleanedArtist: String): String =
        MULTI_ARTIST_SPLIT.split(cleanedArtist, limit = 2).firstOrNull()?.trim()
            ?.takeIf { it.isNotBlank() } ?: cleanedArtist

    private fun extractArtistPart(rawArtist: String): String {
        if (rawArtist.isBlank()) return ""
        val bulletIdx = rawArtist.indexOfFirst { it == '•' || it == '·' }
        return (if (bulletIdx > 0) rawArtist.substring(0, bulletIdx) else rawArtist).trim()
    }

    private fun splitCombinedTitle(rawTitle: String): Pair<String, String>? {
        val idx = rawTitle.indexOf(" - ")
        if (idx <= 0 || idx + 3 >= rawTitle.length) return null
        val left = rawTitle.substring(0, idx).trim()
        val right = rawTitle.substring(idx + 3).trim()
        if (left.isBlank() || right.isBlank()) return null
        return left to right
    }

    fun parseSingleResponse(jsonBody: String): List<LyricLine>? {
        val obj = runCatching { JSONObject(jsonBody) }.getOrNull() ?: return null
        return parseRecordObject(obj)
    }

    fun pickBestCandidate(jsonBody: String, query: TrackLyricsQuery): List<LyricLine>? {
        val array = runCatching { JSONArray(jsonBody) }.getOrNull() ?: return null
        val wantedTitle = normalizeTokens(query.cleanTitle)
        val wantedArtist = normalizeTokens(query.primaryArtist)
        val targetDuration = query.durationSec

        var bestLines: List<LyricLine>? = null
        var bestScore = Int.MIN_VALUE

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val lines = parseRecordObject(obj) ?: continue
            val candDuration = obj.optDouble("duration", -1.0).takeIf { it > 0.0 }?.toInt()
            if (targetDuration != null && candDuration != null &&
                abs(candDuration - targetDuration) > MAX_DURATION_DELTA_SEC
            ) {
                continue
            }
            val candTitle = normalizeTokens(obj.optString("trackName"))
            val candArtist = normalizeTokens(obj.optString("artistName"))
            if (!tokensRelated(wantedTitle, candTitle)) continue
            if (wantedArtist.isNotEmpty() && !tokensRelated(wantedArtist, candArtist)) continue

            val durationPenalty = if (targetDuration != null && candDuration != null) {
                abs(candDuration - targetDuration)
            } else 8
            val exactBonus = (if (candTitle == wantedTitle) 20 else 0) +
                (if (candArtist == wantedArtist) 15 else 0)
            val score = exactBonus - durationPenalty
            if (score > bestScore) {
                bestScore = score
                bestLines = lines
            }
        }
        return bestLines
    }

    private fun parseRecordObject(obj: JSONObject): List<LyricLine>? {
        if (obj.optBoolean("instrumental", false)) return null
        val rawSynced = obj.optString("syncedLyrics", "").trim()
        if (rawSynced.isBlank()) return null
        return LrcParser.parse(rawSynced).takeIf { it.isNotEmpty() }
    }

    private fun normalizeTokens(text: String): Set<String> =
        text.lowercase()
            .replace(NON_ALNUM, " ")
            .trim()
            .split(WHITESPACE)
            .filter { it.isNotBlank() }
            .toSet()

    private fun tokensRelated(wanted: Set<String>, candidate: Set<String>): Boolean {
        if (wanted.isEmpty() || candidate.isEmpty()) return false
        return wanted.count { it in candidate } * 2 >= wanted.size
    }
}

object LrcParser {
    private val LINE_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?\]""")
    private val INLINE_WORD_TAG_REGEX = Regex("""<\d{1,3}:\d{1,2}(?:[.:]\d{1,3})?>""")
    private val OFFSET_TAG_REGEX = Regex("""^\[offset:([+-]?\d+)\]$""", RegexOption.IGNORE_CASE)
    private val META_TAG_REGEX = Regex("""^\[[a-zA-Z]+:.*\]$""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        var offsetMs = 0L
        val rawLines = raw.lineSequence().toList()
        for (line in rawLines) {
            val match = OFFSET_TAG_REGEX.matchEntire(line.trim())
            if (match != null) {
                offsetMs = match.groupValues[1].toLongOrNull() ?: 0L
                break
            }
        }

        val parsed = ArrayList<LyricLine>()
        for (line in rawLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val matches = LINE_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (META_TAG_REGEX.matches(trimmed)) continue
                continue
            }
            val lyricStart = matches.last().range.last + 1
            val rawText = if (lyricStart <= trimmed.length) trimmed.substring(lyricStart) else ""
            val cleanText = rawText
                .replace(INLINE_WORD_TAG_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()

            for (m in matches) {
                val timeMs = parseTimestampMs(m) ?: continue
                parsed += LyricLine((timeMs - offsetMs).coerceAtLeast(0L), cleanText)
            }
        }

        if (parsed.none { it.text.isNotBlank() }) return emptyList()

        // Prefer non-blank text when two entries share an identical timestamp, then keep strictly non-decreasing time
        val merged = parsed
            .sortedWith(compareBy<LyricLine> { it.timeMs }.thenBy { it.text.isBlank() })
            .fold(ArrayList<LyricLine>(parsed.size)) { acc, item ->
                val last = acc.lastOrNull()
                when {
                    last == null && item.text.isBlank() -> Unit
                    last != null && last.timeMs == item.timeMs -> {
                        if (last.text.isBlank() && item.text.isNotBlank()) acc[acc.lastIndex] = item
                    }
                    last != null && last.text.isBlank() && item.text.isBlank() -> Unit
                    else -> acc += item
                }
                acc
            }
        return if (merged.any { it.text.isNotBlank() }) merged else emptyList()
    }

    private fun parseTimestampMs(match: MatchResult): Long? {
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        if (seconds !in 0L..59L) return null
        val fracRaw = match.groupValues[3]
        val millis = if (fracRaw.isEmpty()) 0L else fracRaw.padEnd(3, '0').take(3).toLongOrNull() ?: return null
        return (minutes * 60L + seconds) * 1000L + millis
    }
}

object LyricsSync {
    /** Index of the active [LyricLine] at [positionMs], or `-1` before the first timestamp. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines[0].timeMs) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }
}

/**
 * Paroles trouvées localement (#40). [synced] vrai seulement avec
 * de vrais horodatages (.lrc ou SYLT) ; un texte simple USLT est
 * affiché tel quel, sans fausse synchronisation inventée.
 */
data class LyricsContent(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val source: LyricsSource
)

enum class LyricsSource { ManualImport, LocalLrc, EmbeddedTags }

object PlainLyrics {
    /** Texte simple : lignes non vides bornées, aucun horodatage. */
    fun parse(raw: String): List<LyricLine> =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(400)
            .map { LyricLine(0L, it.take(300)) }
            .toList()

    /** .lrc horodaté si possible, sinon texte simple honnête. */
    fun content(raw: String, source: LyricsSource): LyricsContent? {
        val synced = LrcParser.parse(raw)
        if (synced.isNotEmpty()) return LyricsContent(synced, true, source)
        val plain = parse(raw)
        return if (plain.isEmpty()) null
        else LyricsContent(plain, false, source)
    }
}

/**
 * Lecture bornée des paroles embarquées ID3v2 des MP3 (#40,
 * priorité de Miai : ses MP3 ont leurs paroles intégrées).
 * SYLT = synchronisé, USLT = texte simple (ou .lrc embarqué).
 * Aucun décodeur externe, aucune estimation.
 */
object Id3LyricsParser {

    fun parse(bytes: ByteArray): LyricsContent? {
        if (bytes.size < 10) return null
        if (bytes[0] != 'I'.code.toByte() ||
            bytes[1] != 'D'.code.toByte() ||
            bytes[2] != '3'.code.toByte()
        ) {
            return null
        }
        val major = bytes[3].toInt() and 0xFF
        if (major !in 2..4) return null
        val tagSize = synchsafe(bytes, 6) ?: return null
        val end = minOf(bytes.size, 10 + tagSize)
        var pos = 10
        // En-tête étendu éventuel (v2.3/v2.4) : sauté proprement.
        if (bytes[5].toInt() and 0x40 != 0 && pos + 4 <= end) {
            val extSize = if (major == 4) {
                synchsafe(bytes, pos) ?: return null
            } else {
                int32(bytes, pos) + 4
            }
            if (extSize < 0) return null
            pos += extSize
        }
        var plain: String? = null
        while (pos + 10 <= end) {
            val id = String(bytes, pos, 4, Charsets.ISO_8859_1)
            if (id.any { it.code == 0 }) break
            val frameSize = if (major == 4) {
                synchsafe(bytes, pos + 4) ?: break
            } else {
                int32(bytes, pos + 4)
            }
            if (frameSize <= 0 || pos + 10 + frameSize > end) break
            val frame = bytes.copyOfRange(pos + 10, pos + 10 + frameSize)
            when (id) {
                "SYLT" -> parseSylt(frame)?.let {
                    return LyricsContent(
                        it, true, LyricsSource.EmbeddedTags
                    )
                }
                "USLT" -> if (plain == null) plain = parseUslt(frame)
            }
            pos += 10 + frameSize
        }
        val text = plain?.takeIf { it.isNotBlank() } ?: return null
        return PlainLyrics.content(text, LyricsSource.EmbeddedTags)
    }

    private fun synchsafe(bytes: ByteArray, offset: Int): Int? {
        if (offset + 4 > bytes.size) return null
        var value = 0
        for (i in 0 until 4) {
            val b = bytes[offset + i].toInt() and 0xFF
            if (b and 0x80 != 0) return null
            value = (value shl 7) or b
        }
        return value
    }

    private fun int32(bytes: ByteArray, offset: Int): Int {
        if (offset + 4 > bytes.size) return -1
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }

    private fun charset(encoding: Int): java.nio.charset.Charset =
        when (encoding) {
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.ISO_8859_1
        }

    /** USLT : encodage, langue (3), description terminée, texte. */
    private fun parseUslt(frame: ByteArray): String? {
        if (frame.size < 5) return null
        val encoding = frame[0].toInt() and 0xFF
        val start = skipTerminated(frame, 4, encoding) ?: return null
        if (start >= frame.size) return null
        return String(
            frame, start, frame.size - start, charset(encoding)
        ).trim().trim('\u0000').takeIf { it.isNotBlank() }
    }

    /**
     * SYLT : encodage, langue (3), format d'horodatage (1 = ms),
     * type de contenu, description terminée, puis paires
     * texte terminé + horodatage 32 bits.
     */
    private fun parseSylt(frame: ByteArray): List<LyricLine>? {
        if (frame.size < 7) return null
        val encoding = frame[0].toInt() and 0xFF
        val timestampFormat = frame[4].toInt() and 0xFF
        if (timestampFormat != 2) return null // 2 = millisecondes
        var pos = skipTerminated(frame, 6, encoding) ?: return null
        val lines = mutableListOf<LyricLine>()
        while (pos < frame.size && lines.size < 600) {
            val textEnd = terminatedEnd(frame, pos, encoding) ?: break
            val text = String(
                frame, pos, textEnd - pos, charset(encoding)
            ).trim().trim('\u0000')
            pos = textEnd + terminatorSize(encoding)
            if (pos + 4 > frame.size) break
            val timeMs = int32(frame, pos).toLong() and 0xFFFFFFFFL
            pos += 4
            if (text.isNotBlank()) {
                lines += LyricLine(timeMs, text.take(300))
            }
        }
        return lines.sortedBy { it.timeMs }.takeIf { it.isNotEmpty() }
    }

    private fun terminatorSize(encoding: Int): Int =
        if (encoding == 1 || encoding == 2) 2 else 1

    private fun terminatedEnd(
        frame: ByteArray,
        start: Int,
        encoding: Int
    ): Int? {
        var i = start
        if (encoding == 1 || encoding == 2) {
            while (i + 1 < frame.size) {
                if (frame[i].toInt() == 0 && frame[i + 1].toInt() == 0) {
                    return i
                }
                i += 2
            }
            return null
        }
        while (i < frame.size) {
            if (frame[i].toInt() == 0) return i
            i++
        }
        return null
    }

    private fun skipTerminated(
        frame: ByteArray,
        start: Int,
        encoding: Int
    ): Int? {
        val end = terminatedEnd(frame, start, encoding) ?: return null
        return end + terminatorSize(encoding)
    }
}

/**
 * Paroles embarquées Ogg Opus/Vorbis (retour Miai : dossiers et
 * sous-dossiers de MP3/Opus). Lit les paquets Ogg bornés, trouve
 * OpusTags ou l'en-tête commentaire Vorbis, puis les champs
 * LYRICS / SYNCEDLYRICS / UNSYNCEDLYRICS. Un champ contenant des
 * horodatages LRC est synchronisé ; sinon texte simple honnête.
 */
object OggLyricsParser {

    fun parse(bytes: ByteArray): LyricsContent? {
        val packets = packets(bytes)
        for (packet in packets) {
            val comments = when {
                startsWith(packet, "OpusTags") ->
                    vorbisComments(packet, 8)
                packet.size > 7 && packet[0].toInt() == 3 &&
                    startsWith(packet.copyOfRange(1, packet.size), "vorbis") ->
                    vorbisComments(packet, 7)
                else -> null
            } ?: continue
            val synced = comments["SYNCEDLYRICS"]?.firstOrNull()
            if (!synced.isNullOrBlank()) {
                PlainLyrics.content(synced, LyricsSource.EmbeddedTags)
                    ?.let { return it }
            }
            val lyrics = comments["LYRICS"]?.firstOrNull()
                ?: comments["UNSYNCEDLYRICS"]?.firstOrNull()
                ?: comments["LYRIC"]?.firstOrNull()
            if (!lyrics.isNullOrBlank()) {
                return PlainLyrics.content(
                    lyrics, LyricsSource.EmbeddedTags
                )
            }
        }
        return null
    }

    private fun startsWith(bytes: ByteArray, prefix: String): Boolean {
        val raw = prefix.toByteArray(Charsets.ISO_8859_1)
        if (bytes.size < raw.size) return false
        return raw.indices.all { bytes[it] == raw[it] }
    }

    private fun packets(bytes: ByteArray): List<ByteArray> {
        val result = mutableListOf<ByteArray>()
        var current = mutableListOf<Byte>()
        var pos = 0
        while (pos + 27 <= bytes.size && result.size < 32) {
            if (!startsWith(bytes.copyOfRange(pos, bytes.size), "OggS")) {
                val next = indexOfOgg(bytes, pos + 1)
                if (next < 0) break
                pos = next
                continue
            }
            val segments = bytes[pos + 26].toInt() and 0xFF
            val tableStart = pos + 27
            if (tableStart + segments > bytes.size) break
            var payloadPos = tableStart + segments
            for (i in 0 until segments) {
                val size = bytes[tableStart + i].toInt() and 0xFF
                if (payloadPos + size > bytes.size) return result
                for (j in 0 until size) current += bytes[payloadPos + j]
                payloadPos += size
                if (size < 255) {
                    result += current.toByteArray()
                    current = mutableListOf()
                    if (result.size >= 32) break
                }
            }
            pos = payloadPos
        }
        return result
    }

    private fun indexOfOgg(bytes: ByteArray, from: Int): Int {
        var i = from.coerceAtLeast(0)
        while (i + 4 <= bytes.size) {
            if (bytes[i] == 'O'.code.toByte() &&
                bytes[i + 1] == 'g'.code.toByte() &&
                bytes[i + 2] == 'g'.code.toByte() &&
                bytes[i + 3] == 'S'.code.toByte()
            ) return i
            i++
        }
        return -1
    }

    private fun vorbisComments(
        packet: ByteArray,
        offset: Int
    ): Map<String, List<String>>? {
        var pos = offset
        fun u32(): Int? {
            if (pos + 4 > packet.size) return null
            val value = (packet[pos].toInt() and 0xFF) or
                ((packet[pos + 1].toInt() and 0xFF) shl 8) or
                ((packet[pos + 2].toInt() and 0xFF) shl 16) or
                ((packet[pos + 3].toInt() and 0xFF) shl 24)
            pos += 4
            return value
        }
        val vendorLength = u32() ?: return null
        if (vendorLength < 0 || pos + vendorLength > packet.size) return null
        pos += vendorLength
        val count = u32() ?: return null
        if (count !in 0..512) return null
        val result = mutableMapOf<String, MutableList<String>>()
        repeat(count) {
            val length = u32() ?: return result
            if (length < 0 || pos + length > packet.size) return result
            val entry = String(packet, pos, length, Charsets.UTF_8)
            pos += length
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase()
                result.getOrPut(key) { mutableListOf() } +=
                    entry.substring(eq + 1)
            }
        }
        return result
    }

    private fun MutableList<Byte>.toByteArray(): ByteArray =
        ByteArray(size) { this[it] }
}
