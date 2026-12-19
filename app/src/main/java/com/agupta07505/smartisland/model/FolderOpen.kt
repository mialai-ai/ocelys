/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.model

/**
 * BUG-058 (raccourci dossier : Material Files en erreur, gestionnaire
 * Android OK). Cause prouvée côté Material Files : il travaille sur
 * des chemins de fichiers, pas sur les URI de documents SAF. Il
 * déclare pourtant ouvrir les dossiers (`vnd.android.document/
 * directory`), convertit l'URI `content://` reçue en chemin de
 * contenu, puis son listage lève inconditionnellement
 * `UnsupportedOperationException` — l'écran « Erreur » de la capture
 * de Miai (dossier GenshinImpact). Aucune variante d'URI SAF
 * (document, arbre), de type MIME ni de drapeau de permission ne
 * peut donc marcher chez lui, et Android interdit d'envoyer un
 * `file://` depuis une application moderne (FileUriExposedException,
 * API 24+). Le gestionnaire d'Android (DocumentsUI), lui, ouvre
 * l'URI de document SAF sans problème.
 *
 * Stratégie : intention SAF standard enrichie du chemin absolu en
 * extra OpenIntents (pour les gestionnaires tiers qui le lisent),
 * et routage qui n'envoie plus l'utilisateur dans l'écran d'erreur
 * de Material Files quand un autre gestionnaire peut ouvrir le
 * dossier. Si Material Files est le seul gestionnaire, on l'ouvre
 * quand même en expliquant sa limite, plutôt qu'un échec muet.
 */

/** Paquet de Material Files, gestionnaire connu incapable de lister un dossier SAF. */
const val MATERIAL_FILES_PACKAGE = "me.zhanghai.android.files"

/** Extra OpenIntents du chemin absolu, lu par certains gestionnaires tiers. */
const val EXTRA_ABSOLUTE_PATH = "org.openintents.extra.ABSOLUTE_PATH"

enum class FolderOpenRoute {
    /** Intention implicite ordinaire : le gestionnaire par défaut sait ouvrir. */
    Implicit,

    /** Material Files est le défaut mais un autre gestionnaire existe : l'ouvrir avec lui, en l'expliquant. */
    BypassBrokenDefault,

    /** Pas de défaut : sélecteur sans Material Files, qui ne sait pas ouvrir ce dossier. */
    ChooserExcludingBroken,

    /** Material Files seul gestionnaire : l'ouvrir en expliquant sa limite. */
    BrokenOnly
}

fun folderOpenRoute(
    defaultPackage: String?,
    handlerPackages: List<String>,
    ownPackage: String
): FolderOpenRoute {
    val handlers = handlerPackages.distinct().filter { it != ownPackage }
    val brokenPresent = MATERIAL_FILES_PACKAGE in handlers
    val alternativePresent = handlers.any { it != MATERIAL_FILES_PACKAGE }
    return when {
        defaultPackage == MATERIAL_FILES_PACKAGE && alternativePresent ->
            FolderOpenRoute.BypassBrokenDefault
        defaultPackage == MATERIAL_FILES_PACKAGE ->
            FolderOpenRoute.BrokenOnly
        // Pas de gestionnaire par défaut (le résolveur système répond) :
        // ne pas proposer un choix qui finit en écran d'erreur.
        defaultPackage == null && brokenPresent && alternativePresent ->
            FolderOpenRoute.ChooserExcludingBroken
        defaultPackage == null && brokenPresent ->
            FolderOpenRoute.BrokenOnly
        else -> FolderOpenRoute.Implicit
    }
}

/**
 * Chemin absolu déduit d'une URI d'arbre du fournisseur de stockage
 * externe (`primary:GenshinImpact` → `<racine primaire>/GenshinImpact`,
 * `1234-5678:Photos` → `/storage/1234-5678/Photos`), pour l'extra
 * OpenIntents. Null pour tout autre fournisseur (cloud, etc.) : on
 * n'invente pas de chemin. Les segments `..` sont refusés.
 */
fun folderAbsolutePath(
    authority: String?,
    treeDocumentId: String?,
    primaryStorageRoot: String
): String? {
    if (authority != "com.android.externalstorage.documents") return null
    val documentId = treeDocumentId?.takeIf { it.isNotBlank() } ?: return null
    val separator = documentId.indexOf(':')
    if (separator <= 0) return null
    val volume = documentId.substring(0, separator)
    val relative = documentId.substring(separator + 1).trim('/')
    if (relative.split('/').any { it == ".." }) return null
    val root = if (volume == "primary") {
        primaryStorageRoot.trimEnd('/')
    } else {
        if (volume.contains('/') || volume == "..") return null
        "/storage/$volume"
    }
    if (root.isBlank()) return null
    return if (relative.isEmpty()) root else "$root/$relative"
}
