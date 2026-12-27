/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License.
 *
 * OCR local Tesseract (choix rituel Downloader 1) : modèles
 * anglais/français récupérés depuis Ocelys Downloader par son
 * ContentProvider lecture seule opt-in (docs/BRIDGE.md côté
 * extension). Ocelys garde zéro permission réseau et n'envoie
 * jamais texte, capture ni image à l'extension : seuls des
 * fichiers de modèles publics transitent, dans l'autre sens.
 *
 * Vérification symétrique : package dev.miai.ocelys.downloader et
 * certificat de signature stable épinglé ci-dessous (Downloader
 * 0.2.1 et suivantes). Aucune confiance au premier usage : une
 * autre signature, par exemple l'ancienne debug éphémère, est
 * refusée avec l'explication et la marche à suivre.
 * Catalogue épinglé dans Ocelys : taille et SHA-256 attendus ne
 * viennent jamais de l'extension seule. Installation atomique
 * (temporaire privé, vérification, renommage), suppression et
 * espace affichés dans les réglages.
 */

package com.agupta07505.smartisland.util

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.security.MessageDigest

data class OcrModel(
    val id: String,
    val language: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String
)

object OcrModels {
    const val DOWNLOADER_PACKAGE = "dev.miai.ocelys.downloader"
    private const val AUTHORITY = "dev.miai.ocelys.downloader.models"

    /** Certificat stable d'Ocelys Downloader (0.2.1 et suivantes). */
    const val DOWNLOADER_CERT_SHA256 =
        "b0eb1f24d2adf41eed080fa67a556f25a7115c349b87cf4770cbc276774089a4"

    val catalog = listOf(
        OcrModel(
            "ocr-eng", "eng", "eng.traineddata", 4_113_088L,
            "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2"
        ),
        OcrModel(
            "ocr-fra", "fra", "fra.traineddata", 1_130_365L,
            "ced037562e8c80c13122dece28dd477d399af80911a28791a66a63ac1e3445ca"
        )
    )

    fun tessdataDir(context: Context): File =
        File(context.filesDir, "ocr/tessdata").apply { mkdirs() }

    fun fileFor(context: Context, model: OcrModel): File =
        File(tessdataDir(context), model.fileName)

    fun isInstalled(context: Context, model: OcrModel): Boolean {
        val file = fileFor(context, model)
        return file.isFile && file.length() == model.sizeBytes
    }

    fun installedLanguages(context: Context): List<String> =
        catalog.filter { isInstalled(context, it) }.map { it.language }

    fun installedBytes(context: Context): Long =
        catalog.filter { isInstalled(context, it) }.sumOf { it.sizeBytes }

    fun delete(context: Context, model: OcrModel): Boolean =
        runCatching { fileFor(context, model).delete() }.getOrDefault(false)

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
     */
    fun fetch(context: Context, model: OcrModel): FetchResult {
        val cert = downloaderCertSha256(context)
            ?: return FetchResult.Failed(
                "Ocelys Downloader introuvable ou signature illisible."
            )
        if (!cert.equals(DOWNLOADER_CERT_SHA256, ignoreCase = true)) {
            return FetchResult.Failed(
                "L'Ocelys Downloader installé n'a pas la signature " +
                    "stable attendue : c'est probablement une ancienne " +
                    "version debug. Transfert refusé, rien installé. " +
                    "Désinstalle cet ancien Downloader, installe la " +
                    "version stable 0.2.1 ou plus récente, retélécharge " +
                    "le modèle dedans, puis réessaie ici."
            )
        }
        val uri = Uri.parse("content://$AUTHORITY/models/${model.id}")
        val temp = File(tessdataDir(context), model.fileName + ".part")
        return try {
            val input = context.contentResolver.openInputStream(uri)
                ?: return FetchResult.Failed("Modèle absent dans l'extension.")
            var copied = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            input.use { stream ->
                temp.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > model.sizeBytes) {
                            return FetchResult.Failed(
                                "Taille inattendue, modèle refusé."
                            )
                        }
                        digest.update(buffer, 0, read)
                        out.write(buffer, 0, read)
                    }
                }
            }
            val sha = digest.digest()
                .joinToString("") { "%02x".format(it) }
            if (copied != model.sizeBytes || sha != model.sha256) {
                temp.delete()
                return FetchResult.Failed(
                    "Empreinte du modèle invalide, rien installé."
                )
            }
            val target = fileFor(context, model)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            FetchResult.Ok
        } catch (e: SecurityException) {
            temp.delete()
            FetchResult.Failed(
                "Bridge refusé : active « Autoriser Ocelys à " +
                    "récupérer les modèles » dans Ocelys Downloader."
            )
        } catch (e: Exception) {
            temp.delete()
            FetchResult.Failed(
                "Transfert impossible : ${e.message ?: "erreur inconnue"}"
            )
        }
    }

    /**
     * OCR local borné, action explicite seulement, hors fil principal.
     * #32 : si la capture contient un tableau, les mots et leurs
     * cadres servent à reconstruire lignes et colonnes (cellules
     * séparées par « | ») au lieu d'une seule ligne fusionnée. Repli
     * honnête : géométrie absente, trop peu de mots ou pas de forme
     * de tableau = texte brut Tesseract inchangé, le texte normal
     * n'est jamais dégradé.
     */
    fun recognize(context: Context, bitmap: Bitmap): String? {
        val languages = installedLanguages(context)
        if (languages.isEmpty()) return null
        val api = TessBaseAPI()
        return try {
            val dataPath = File(context.filesDir, "ocr").absolutePath
            if (!api.init(dataPath, languages.joinToString("+"))) return null
            api.setImage(bitmap)
            val raw = api.utF8Text?.trim()?.ifBlank { null }
            val words = runCatching { readWords(api) }
                .getOrDefault(emptyList())
            com.agupta07505.smartisland.model.OcrTableText
                .reconstruct(words, raw)
        } catch (e: Exception) {
            null
        } finally {
            runCatching { api.recycle() }
        }
    }

    /**
     * Mots reconnus et leurs cadres, bornés. Toute erreur d'API
     * (itérateur absent, cadre nul) donne une liste vide ou partielle
     * et la reconstruction retombe alors sur le texte brut.
     */
    private fun readWords(
        api: TessBaseAPI
    ): List<com.agupta07505.smartisland.model.OcrWord> {
        val iterator = api.resultIterator ?: return emptyList()
        val level = TessBaseAPI.PageIteratorLevel.RIL_WORD
        val words = mutableListOf<
            com.agupta07505.smartisland.model.OcrWord>()
        iterator.begin()
        do {
            val text = iterator.getUTF8Text(level)?.trim().orEmpty()
            val box = iterator.getBoundingRect(level)
            if (text.isNotBlank() && box != null) {
                words.add(
                    com.agupta07505.smartisland.model.OcrWord(
                        text = text,
                        left = box.left, top = box.top,
                        right = box.right, bottom = box.bottom,
                        confidence = iterator.confidence(level)
                    )
                )
            }
        } while (words.size < 4000 && iterator.next(level))
        return words
    }
}

/** Résultat OCR en mémoire seulement, effacé à la fermeture du panneau. */
object OcrResultStore {
    @Volatile var text: String? = null
    fun clear() {
        text = null
    }
}
