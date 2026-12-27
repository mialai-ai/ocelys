/*
 * Ocelys — projet indépendant. Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */
package com.agupta07505.smartisland.service

/**
 * Hypothèse Miai 2026-12-27 (bande de stats) : après le bouton
 * « fermer le clavier » / retour natif, un paquet null, inconnu,
 * le clavier ou SystemUI pouvait être retenu comme application
 * courante et écraser la dernière vraie application (donc sa
 * position de bande). Règle pure et testable : seuls de vrais
 * paquets d'application deviennent le premier plan ; tout le
 * reste est ignoré proprement et la dernière vraie application
 * est conservée. Le paquet d'Ocelys lui-même est traité à part
 * par l'hôte (écrans MainActivity/PickerActivity seulement).
 */
internal object ForegroundPackagePolicy {

    fun isRealApp(
        packageName: String?,
        ownPackage: String,
        isInputMethod: Boolean
    ): Boolean {
        val pkg = packageName?.trim().orEmpty()
        return pkg.isNotEmpty() &&
            pkg != "null" &&
            pkg != ownPackage &&
            pkg != "com.android.systemui" &&
            !isInputMethod &&
            pkg.all { it.isLetterOrDigit() || it == '.' || it == '_' } &&
            '.' in pkg
    }
}
