/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Images des épingles capture : fichiers privés de l'app
 * (filesDir/pins), jamais partagés, jamais exportés par la
 * sauvegarde, aucun réseau. Noms validés (aucun chemin, aucune
 * traversée de dossier).
 */

package com.agupta07505.smartisland.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.agupta07505.smartisland.model.PinItem
import java.io.File
import java.io.FileOutputStream

object PinImages {

    fun dir(context: Context): File =
        File(context.applicationContext.filesDir, "pins").apply { mkdirs() }

    fun file(context: Context, imageFile: String): File? {
        if (!PinItem.isSafeImageFile(imageFile)) return null
        return File(dir(context), imageFile)
    }

    /** Écrit une miniature JPEG bornée ; retourne le nom ou null. */
    fun save(context: Context, bitmap: Bitmap, id: String): String? {
        val safeId = id.filter { it.isLetterOrDigit() || it == '-' }.take(48)
        if (safeId.isBlank()) return null
        val name = "pin_$safeId.jpg"
        val target = File(dir(context), name)
        return runCatching {
            FileOutputStream(target).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (target.length() > 0L) name else null
        }.getOrNull()
    }

    /** Décode en échantillonnant pour ne pas charger l'image entière. */
    fun decodeSampled(context: Context, imageFile: String, maxWidthPx: Int): Bitmap? {
        val file = file(context, imageFile) ?: return null
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= maxWidthPx.coerceAtLeast(48)) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath, options)
        }.getOrNull()
    }

    fun delete(context: Context, imageFile: String) {
        file(context, imageFile)?.let { runCatching { it.delete() } }
    }

    /** Supprime les images orphelines (épingle supprimée ou écartée). */
    fun prune(context: Context, keep: Set<String>) {
        runCatching {
            dir(context).listFiles()?.forEach { file ->
                if (file.isFile && file.name !in keep) file.delete()
            }
        }
    }
}
