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
import com.agupta07505.smartisland.model.PlainLyrics
import com.agupta07505.smartisland.model.TrackLyricsQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Normalizer

object MusicLyricsRepository {

    private const val MAX_LRC_BYTES = 512 * 1024
    private const val MAX_TAG_BYTES = 4 * 1024 * 1024
    private const val MAX_FOLDER_FILES = 2_000
    private const val MAX_METADATA_FILES = 300
    private const val MAX_DEPTH = 4

    private val cache = mutableMapOf<String, LyricsContent?>()
    private var indexedFolderUri: String = ""
    private var folderFiles: List<FolderFile> = emptyList()

    private data class FolderFile(
        val uri: Uri,
        val name: String,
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
            .firstOrNull { matches(it.name, query) }
            ?.let { file ->
                readText(context, file.uri)?.let { raw ->
                    PlainLyrics.content(raw, LyricsSource.LocalLrc)
                        ?.let { return it }
                }
            }
        // 3) Tags embarqués des MP3 du dossier (priorité de Miai
        // pour ses fichiers ; après le .lrc explicite seulement).
        val audio = files.filter { it.isAudio }
        val byName = audio.filter { matches(it.name, query) }
        for (file in byName) {
            embedded(context, file.uri)?.let { return it }
        }
        // Nom de fichier peu parlant : métadonnées titre/artiste,
        // bornées, une seule passe par piste inconnue.
        var checked = 0
        for (file in audio) {
            if (file in byName || checked >= MAX_METADATA_FILES) continue
            checked++
            if (metadataMatches(context, file.uri, query)) {
                embedded(context, file.uri)?.let { return it }
            }
        }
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
        fun walk(documentId: String, depth: Int) {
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
                        walk(id, depth + 1)
                    } else {
                        val lower = name.lowercase()
                        val isLrc = lower.endsWith(".lrc")
                        val isAudio = lower.endsWith(".mp3") ||
                            mime.startsWith("audio/")
                        if (isLrc || isAudio) {
                            result += FolderFile(
                                DocumentsContract
                                    .buildDocumentUriUsingTree(tree, id),
                                name, isLrc, isAudio
                            )
                        }
                    }
                }
            }
        }
        walk(rootId, 0)
        indexedFolderUri = folderUri
        folderFiles = result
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
        return Id3LyricsParser.parse(bytes)
    }

    private fun metadataMatches(
        context: Context,
        uri: Uri,
        query: TrackLyricsQuery
    ): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_TITLE
            ).orEmpty()
            val artist = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_ARTIST
            ).orEmpty()
            normalize(title) == normalize(query.cleanTitle) &&
                (artist.isBlank() ||
                    normalize(artist).contains(
                        normalize(query.primaryArtist)
                    ) ||
                    normalize(query.primaryArtist).contains(
                        normalize(artist)
                    ))
        } catch (_: Exception) {
            false
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readText(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                if (bytes.size > MAX_LRC_BYTES) null
                else String(bytes, Charsets.UTF_8)
            }
        }.getOrNull()

    /** Nom de fichier « Artiste - Titre.lrc » ou titre seul. */
    private fun matches(fileName: String, query: TrackLyricsQuery): Boolean {
        val base = normalize(
            fileName.substringBeforeLast('.')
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
