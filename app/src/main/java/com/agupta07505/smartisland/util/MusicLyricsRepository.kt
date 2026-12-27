/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Paroles défilantes locales (#40), choix de Miai : priorité aux
 * paroles intégrées de ses MP3, à terme 1+2+3+4. Ordre des
 * sources : import manuel .lrc (surcharge), .lrc du dossier local
 * SAF, tags embarqués ID3 SYLT/USLT du dossier, puis seulement en
 * dernier recours une récupération via Ocelys Downloader — non
 * livrée ici : aucune source en ligne vérifiée (droits,
 * synchronisation, vie privée), Ocelys reste zéro réseau.
 * Lecture bornée, index du dossier en mémoire seulement, aucun
 * sondage : recherche à chaque changement de piste, écran allumé
 * par construction (carte musique développée).
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.agupta07505.smartisland.data.ToolsStore
import com.agupta07505.smartisland.model.Id3LyricsParser
import com.agupta07505.smartisland.model.LyricsContent
import com.agupta07505.smartisland.model.LyricsSource
import com.agupta07505.smartisland.model.OggLyricsParser
import com.agupta07505.smartisland.model.PlainLyrics
import com.agupta07505.smartisland.model.TrackLyricsQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Normalizer

object MusicLyricsRepository {

    private const val MAX_LRC_BYTES = 512 * 1024
    private const val MAX_TAG_BYTES = 4 * 1024 * 1024
    private const val MAX_FOLDER_FILES = 10_000
    private const val MAX_METADATA_FILES = 120
    private const val MAX_DEPTH = 8

    private val cache = mutableMapOf<String, LyricsContent?>()
    private var indexedFolderUri: String = ""
    private var folderFiles: List<FolderFile> = emptyList()
    private val metadataCache = mutableMapOf<String, TrackMeta?>()

    @Volatile
    var lastDiagnostic: String = ""
        private set

    private data class TrackMeta(
        val title: String,
        val artist: String,
        val album: String,
        val durationSec: Int?
    )

    private data class FolderFile(
        val uri: Uri,
        val name: String,
        val path: String,
        val isLrc: Boolean,
        val isAudio: Boolean
    )

    fun cached(query: TrackLyricsQuery?): LyricsContent? =
        query?.let { synchronized(cache) { cache[it.cacheKey] } }

    /** Invalide après import manuel ou changement de dossier. */
    fun invalidate() {
        synchronized(cache) { cache.clear() }
        indexedFolderUri = ""
        folderFiles = emptyList()
        synchronized(metadataCache) { metadataCache.clear() }
        lastDiagnostic = ""
    }

    suspend fun getLyrics(
        context: Context,
        query: TrackLyricsQuery?
    ): LyricsContent? {
        if (query == null) return null
        cached(query)?.let { return it }
        val result = withContext(Dispatchers.IO) {
            runCatching { lookup(context.applicationContext, query) }
                .getOrNull()
        }
        if (result != null) {
            lastDiagnostic = "Paroles trouvées (${result.source})."
        }
        synchronized(cache) {
            if (cache.size > 64) cache.clear()
            cache[query.cacheKey] = result
        }
        return result
    }

    private fun lookup(
        context: Context,
        query: TrackLyricsQuery
    ): LyricsContent? {
        // 2) Import manuel : surcharge explicite, prioritaire.
        manualImport(context, query)?.let { return it }
        val folderUri = ToolsStore.load(context).lyricsFolderUri
        if (folderUri.isBlank()) return null
        val files = indexFolder(context, folderUri)
        // 1) .lrc local du dossier SAF.
        files.filter { it.isLrc }
            .firstOrNull { matches(it.path, query) }
            ?.let { file ->
                readText(context, file.uri)?.let { raw ->
                    PlainLyrics.content(raw, LyricsSource.LocalLrc)
                        ?.let { return it }
                }
            }
        // 3) Tags embarqués des MP3 du dossier (priorité de Miai
        // pour ses fichiers ; après le .lrc explicite seulement).
        val audio = files.filter { it.isAudio }
        val byName = audio.filter { matches(it.path, query) }
        for (file in byName) {
            embedded(context, file.uri)?.let { return it }
        }
        // Nom de fichier peu parlant : métadonnées titre/artiste,
        // bornées, une seule passe par piste inconnue.
        // Logs Miai 2026-12-27 : MediaMetadataRetriever/ContentProvider
        // très lents sur son appareil. On ne lit les métadonnées que
        // des candidats dont le chemin partage un mot du titre ou de
        // l'artiste, plafonnés, avec cache ; jamais toute la
        // bibliothèque à chaque piste.
        val queryTokens = tokens(query.title) + tokens(query.artist)
        val candidates = audio
            .filter { it !in byName }
            .map { file ->
                file to tokens(file.path).count { it in queryTokens }
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(MAX_METADATA_FILES)
            .map { it.first }
        var checked = 0
        for (file in candidates) {
            checked++
            if (metadataMatches(context, file.uri, query)) {
                embedded(context, file.uri)?.let { return it }
            }
        }
        lastDiagnostic = diagnostic(files, query, found = false) +
            " Métadonnées lues : $checked candidat(s) au chemin proche" +
            " (plafond $MAX_METADATA_FILES, cache en mémoire)."
        // 4) Downloader en ligne : reporté, voir en-tête du fichier.
        return null
    }

    // ---------- Import manuel ----------

    fun importsDir(context: Context): File =
        File(context.filesDir, "lyrics-imports").apply { mkdirs() }

    fun importedCount(context: Context): Int =
        importsDir(context).listFiles()
            ?.count { it.isFile && it.name.endsWith(".lrc", true) } ?: 0

    /** Copie bornée d'un .lrc choisi par l'utilisateur. */
    fun importLrc(context: Context, uri: Uri, displayName: String): Boolean {
        val raw = readText(context, uri) ?: return false
        if (PlainLyrics.content(raw, LyricsSource.ManualImport) == null) {
            return false
        }
        val safe = displayName.substringAfterLast('/')
            .replace(Regex("[^\\p{L}\\p{N} ._-]"), "_")
            .take(120)
            .ifBlank { "paroles.lrc" }
        val name = if (safe.endsWith(".lrc", true)) safe else "$safe.lrc"
        return runCatching {
            File(importsDir(context), name).writeText(raw)
            invalidate()
            true
        }.getOrDefault(false)
    }

    fun clearImports(context: Context) {
        importsDir(context).listFiles()?.forEach { it.delete() }
        invalidate()
    }

    private fun manualImport(
        context: Context,
        query: TrackLyricsQuery
    ): LyricsContent? {
        val files = importsDir(context).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".lrc", true) }
            ?: return null
        val file = files.firstOrNull { matches(it.name, query) }
            ?: return null
        val raw = runCatching {
            if (file.length() > MAX_LRC_BYTES) null else file.readText()
        }.getOrNull() ?: return null
        return PlainLyrics.content(raw, LyricsSource.ManualImport)
    }

    // ---------- Dossier SAF ----------

    private fun indexFolder(
        context: Context,
        folderUri: String
    ): List<FolderFile> {
        if (folderUri == indexedFolderUri && folderFiles.isNotEmpty()) {
            return folderFiles
        }
        val tree = runCatching { Uri.parse(folderUri) }.getOrNull()
            ?: return emptyList()
        val result = mutableListOf<FolderFile>()
        val rootId = runCatching {
            DocumentsContract.getTreeDocumentId(tree)
        }.getOrNull() ?: return emptyList()
        fun walk(documentId: String, depth: Int, parentPath: String = "") {
            if (depth > MAX_DEPTH || result.size >= MAX_FOLDER_FILES) return
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
                tree, documentId
            )
            val cursor = runCatching {
                context.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_MIME_TYPE
                    ),
                    null, null, null
                )
            }.getOrNull() ?: return
            cursor.use {
                while (it.moveToNext() &&
                    result.size < MAX_FOLDER_FILES
                ) {
                    val id = it.getString(0) ?: continue
                    val name = it.getString(1) ?: continue
                    val mime = it.getString(2) ?: ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        walk(id, depth + 1, if (parentPath.isBlank()) name else "$parentPath/$name")
                    } else {
                        val lower = name.lowercase()
                        val isLrc = lower.endsWith(".lrc")
                        val isAudio = lower.endsWith(".mp3") ||
                            lower.endsWith(".opus") ||
                            lower.endsWith(".ogg") ||
                            mime.startsWith("audio/")
                        if (isLrc || isAudio) {
                            result += FolderFile(
                                DocumentsContract
                                    .buildDocumentUriUsingTree(tree, id),
                                name,
                                if (parentPath.isBlank()) name
                                else "$parentPath/$name",
                                isLrc, isAudio
                            )
                        }
                    }
                }
            }
        }
        walk(rootId, 0)
        indexedFolderUri = folderUri
        folderFiles = result
        lastDiagnostic = diagnostic(result, null, found = false)
        return result
    }

    private fun embedded(context: Context, uri: Uri): LyricsContent? {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(MAX_TAG_BYTES)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(
                        buffer, total, buffer.size - total
                    )
                    if (read <= 0) break
                    total += read
                }
                buffer.copyOf(total)
            }
        }.getOrNull() ?: return null
        return Id3LyricsParser.parse(bytes) ?: OggLyricsParser.parse(bytes)
    }

    private fun metadataMatches(
        context: Context,
        uri: Uri,
        query: TrackLyricsQuery
    ): Boolean {
        val meta = synchronized(metadataCache) {
            if (metadataCache.containsKey(uri.toString())) {
                metadataCache[uri.toString()]
            } else {
                val read = readMetadata(context, uri)
                if (metadataCache.size > 4_000) metadataCache.clear()
                metadataCache[uri.toString()] = read
                read
            }
        } ?: return false
        val title = normalize(meta.title)
        val wantedTitle = normalize(query.cleanTitle)
        if (title.isBlank() || wantedTitle.isBlank()) return false
        val titleOk = title == wantedTitle ||
            title.contains(wantedTitle) || wantedTitle.contains(title)
        if (!titleOk) return false
        val artist = normalize(meta.artist)
        val wantedArtist = normalize(query.primaryArtist)
        val artistOk = artist.isBlank() || wantedArtist.isBlank() ||
            artist.contains(wantedArtist) || wantedArtist.contains(artist)
        if (!artistOk) return false
        val album = normalize(meta.album)
        val wantedAlbum = normalize(query.album.orEmpty())
        if (album.isNotBlank() && wantedAlbum.isNotBlank() &&
            album != wantedAlbum && !album.contains(wantedAlbum) &&
            !wantedAlbum.contains(album)
        ) return false
        val duration = meta.durationSec
        val wantedDuration = query.durationSec
        if (duration != null && wantedDuration != null &&
            kotlin.math.abs(duration - wantedDuration) > 20
        ) return false
        return true
    }

    private fun readMetadata(context: Context, uri: Uri): TrackMeta? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            TrackMeta(
                title = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_TITLE
                ).orEmpty(),
                artist = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_ARTIST
                ).orEmpty(),
                album = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_ALBUM
                ).orEmpty(),
                durationSec = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull()?.let { (it / 1000L).toInt() }
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun diagnostic(
        files: List<FolderFile>,
        query: TrackLyricsQuery?,
        found: Boolean
    ): String {
        val mp3 = files.count { it.name.endsWith(".mp3", true) }
        val opus = files.count {
            it.name.endsWith(".opus", true) || it.name.endsWith(".ogg", true)
        }
        val lrc = files.count { it.isLrc }
        val base = "Dossier indexé : $mp3 MP3, $opus Opus/Ogg, $lrc .lrc " +
            "(sous-dossiers inclus, profondeur max $MAX_DEPTH)."
        return when {
            found -> base
            files.isEmpty() ->
                "$base Aucun fichier compatible trouvé : vérifie le dossier choisi."
            query != null ->
                "$base Aucune correspondance sûre pour « ${query.cleanTitle} » " +
                    "de ${query.primaryArtist} : nom de fichier, titre/artiste " +
                    "ou tag paroles absent/différent."
            else -> base
        }
    }

    /** Réindexe au prochain accès, sans scan permanent. */
    fun rescan() = invalidate()

    private fun readText(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                if (bytes.size > MAX_LRC_BYTES) null
                else String(bytes, Charsets.UTF_8)
            }
        }.getOrNull()

    /** Nom de fichier « Artiste - Titre.lrc » ou titre seul. */
    private fun tokens(value: String): Set<String> =
        normalize(value).split(' ')
            .filter { it.length >= 3 }
            .toSet()

    private fun matches(fileName: String, query: TrackLyricsQuery): Boolean {
        val base = normalize(
            fileName.substringBeforeLast('.')
                .replace(Regex("^\\d{1,3}[\\s._-]+"), "")
        )
        val title = normalize(query.cleanTitle)
        val artist = normalize(query.primaryArtist)
        if (title.isBlank()) return false
        return base == title ||
            base == "$artist $title" ||
            base == "$title $artist" ||
            (base.contains(title) &&
                (artist.isBlank() || base.contains(artist)))
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
}
