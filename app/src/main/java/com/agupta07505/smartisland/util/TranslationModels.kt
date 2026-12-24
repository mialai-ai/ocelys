/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License.
 *
 * Traduction locale Bergamot (en→fr) : modèles récupérés depuis
 * Ocelys Downloader par son ContentProvider lecture seule opt-in
 * (même bridge que les modèles OCR, voir OcrModels.kt).
 * Ocelys garde zéro permission réseau et n'envoie jamais texte
 * à l'extension : seuls des fichiers de modèles publics transitent,
 * dans l'autre sens.
 *
 * Vérification symétrique : package dev.miai.ocelys.downloader et
 * certificat de signature stable épinglé (même que OcrModels).
 * Catalogue épinglé dans Ocelys : taille et SHA-256 attendus ne
 * viennent jamais de l'extension seule. Installation atomique.
 *
 * Les empreintes sont celles du catalogue Ocelys Downloader
 * (translation-en-fr, modèles Firefox Translations de Mozilla,
 * MPL-2.0, vérifiés le 2026-12-20).
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import java.io.File
import java.security.MessageDigest

data class TranslationModelFile(
    val fileName: String,
    val downloadSizeBytes: Long,
    val downloadSha256: String,
    val installedSizeBytes: Long,
    val installedSha256: String,
    val gzip: Boolean = false
)

data class TranslationModel(
    val id: String,
    val displayName: String,
    val language: String,
    val files: List<TranslationModelFile>
) {
    val installedBytes: Long get() = files.sumOf { it.installedSizeBytes }
}

object TranslationModels {
    const val DOWNLOADER_PACKAGE = "dev.miai.ocelys.downloader"
    private const val AUTHORITY = "dev.miai.ocelys.downloader.models"

    /** Certificat stable d'Ocelys Downloader (même que OcrModels). */
    const val DOWNLOADER_CERT_SHA256 =
        "b0eb1f24d2adf41eed080fa67a556f25a7115c349b87cf4770cbc276774089a4"

    val catalog = listOf(
        TranslationModel(
            id = "translation-en-fr",
            displayName = "Traduction anglais → français",
            language = "en-fr",
            files = listOf(
                TranslationModelFile(
                    fileName = "model.enfr.intgemm.alphas.bin",
                    downloadSizeBytes = 23_045_432L,
                    downloadSha256 = "22cdaf3dc9a1da6e5818b5576737182467f3cd97e6fd6f94e4273eb7b56d1e3f",
                    installedSizeBytes = 31_561_787L,
                    installedSha256 = "6322e296d4fecfe395a8d5723da4ec37ecbe6d7613bb1dfcf4b28e2a47498b68",
                    gzip = true
                ),
                TranslationModelFile(
                    fileName = "vocab.enfr.spm",
                    downloadSizeBytes = 409_706L,
                    downloadSha256 = "5dcadaad8191fb4eb7677bce07098a20221dec95976a4db796f3a17cc82b4541",
                    installedSizeBytes = 814_404L,
                    installedSha256 = "783abf3abe075afdf8d85d233994bef2c3a064e935ab1bed946820aff6ac002a",
                    gzip = true
                ),
                TranslationModelFile(
                    fileName = "lex.50.50.enfr.s2t.bin",
                    downloadSizeBytes = 2_297_334L,
                    downloadSha256 = "055987f0b585b61c4914fb4469e2392fda0b25d3f7784275974f920e7b631997",
                    installedSizeBytes = 4_372_936L,
                    installedSha256 = "2585ed98d3af0bc949865aedeb390493d591f56870814376e73e4144c41ed059",
                    gzip = true
                )
            )
        )
    )

    fun modelsDir(context: Context): File =
        File(context.filesDir, "translation/models").apply { mkdirs() }

    fun fileFor(context: Context, model: TranslationModel, file: TranslationModelFile): File =
        File(modelsDir(context), file.fileName)

    fun isInstalled(context: Context, model: TranslationModel): Boolean =
        model.files.all { file ->
            val f = fileFor(context, model, file)
            f.isFile && f.length() == file.installedSizeBytes
        }

    fun installedBytes(context: Context): Long =
        catalog.filter { isInstalled(context, it) }.sumOf { it.installedBytes }

    fun delete(context: Context, model: TranslationModel): Boolean {
        var allDeleted = true
        model.files.forEach { file ->
            allDeleted = fileFor(context, model, file).delete() && allDeleted
        }
        return allDeleted
    }

    /** Empreinte SHA-256 du certificat unique de l'extension, ou null. */
    fun downloaderCertSha256(context: Context): String? = runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(
                DOWNLOADER_PACKAGE,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(DOWNLOADER_PACKAGE, PackageManager.GET_SIGNATURES)
        }
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return null
            if (signing.hasMultipleSigners()) return null
            signing.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        val signature = signatures?.singleOrNull() ?: return null
        MessageDigest.getInstance("SHA-256")
            .digest(signature.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }.getOrNull()

    sealed interface FetchResult {
        data object Ok : FetchResult
        data class Failed(val message: String) : FetchResult
    }

    /**
     * Récupère un modèle via le bridge, seulement si l'extension
     * installée porte le certificat stable épinglé.
     * Installation atomique : chaque fichier est téléchargé dans un
     * temporaire, vérifié (taille + SHA-256), puis renommé.
     */
    fun fetch(context: Context, model: TranslationModel): FetchResult {
        val cert = downloaderCertSha256(context)
            ?: return FetchResult.Failed(
                "Ocelys Downloader introuvable ou signature illisible."
            )
        if (!cert.equals(DOWNLOADER_CERT_SHA256, ignoreCase = true)) {
            return FetchResult.Failed(
                "L'Ocelys Downloader installé n'a pas la signature stable attendue."
            )
        }
        model.files.forEach { file ->
            val uri = Uri.parse("content://$AUTHORITY/models/${model.id}/${file.fileName}")
            val temp = File(modelsDir(context), file.fileName + ".part")
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return FetchResult.Failed("Fichier absent dans l'extension : ${file.fileName}")
                var copied = 0L
                val digest = MessageDigest.getInstance("SHA-256")
                input.use { stream ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            copied += read
                            if (copied > file.downloadSizeBytes) {
                                temp.delete()
                                return FetchResult.Failed("Taille inattendue : ${file.fileName}")
                            }
                            digest.update(buffer, 0, read)
                            out.write(buffer, 0, read)
                        }
                    }
                }
                val sha = digest.digest().joinToString("") { "%02x".format(it) }
                if (copied != file.downloadSizeBytes || sha != file.downloadSha256) {
                    temp.delete()
                    return FetchResult.Failed("Empreinte invalide : ${file.fileName}")
                }
                // Décompression si gzip
                val target = fileFor(context, model, file)
                if (file.gzip) {
                    val gunzipped = java.util.zip.GZIPInputStream(temp.inputStream())
                    target.outputStream().use { out ->
                        gunzipped.copyTo(out)
                    }
                    gunzipped.close()
                    temp.delete()
                    // Vérifier la taille et l'empreinte après décompression
                    if (target.length() != file.installedSizeBytes) {
                        target.delete()
                        return FetchResult.Failed("Taille décompressée invalide : ${file.fileName}")
                    }
                    val installedDigest = MessageDigest.getInstance("SHA-256")
                    target.inputStream().use { inst ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val read = inst.read(buf)
                            if (read < 0) break
                            installedDigest.update(buf, 0, read)
                        }
                    }
                    val installedSha = installedDigest.digest().joinToString("") { "%02x".format(it) }
                    if (installedSha != file.installedSha256) {
                        target.delete()
                        return FetchResult.Failed("Empreinte décompressée invalide : ${file.fileName}")
                    }
                } else {
                    if (!temp.renameTo(target)) {
                        temp.copyTo(target, overwrite = true)
                        temp.delete()
                    }
                }
            } catch (e: SecurityException) {
                temp.delete()
                return FetchResult.Failed(
                    "Bridge refusé : active « Autoriser Ocelys à récupérer les modèles » dans Ocelys Downloader."
                )
            } catch (e: Exception) {
                temp.delete()
                return FetchResult.Failed("Transfert impossible : ${e.message ?: "erreur"}")
            }
        }
        return FetchResult.Ok
    }
}
