/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 */

package com.agupta07505.smartisland.model

/**
 * BUG-030 (écran partagé) : cible de l'action « ouvrir en écran
 * partagé » du catalogue. Une ou deux applications choisies, comme
 * dans les applications dédiées (type Split Screen Launcher) :
 * - deux applications : [first] en haut, [second] en bas ;
 * - une seule : [first] en haut, et l'application ouverte au moment
 *   du geste en bas ([second] null).
 * Encodage dans le champ target existant : "paquetHaut|paquetBas",
 * ou "paquetHaut" seul. Aucun nouveau format de sauvegarde.
 */
data class SplitPairTarget(val first: String, val second: String?) {
    fun encode(): String = if (second == null) first else "$first|$second"
}

private val PACKAGE_PATTERN = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

fun decodeSplitPairTarget(target: String): SplitPairTarget? {
    val parts = target.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.size > 2) return null
    if (parts.any { !PACKAGE_PATTERN.matches(it) }) return null
    return SplitPairTarget(parts[0], parts.getOrNull(1))
}

/** Pourquoi une paire ne peut pas être résolue au moment du geste. */
enum class SplitPairProblem { NoForegroundApp, SameAsForeground }

sealed interface SplitPairResolution {
    data class Ready(val top: String, val bottom: String) : SplitPairResolution
    data class Blocked(val problem: SplitPairProblem) : SplitPairResolution
}

/**
 * Résout la paire à ouvrir. Pour une seule application choisie, la
 * deuxième moitié est l'application au premier plan au moment du
 * geste ; l'écran d'accueil, Ocelys et l'interface système ne
 * peuvent pas être une moitié d'écran partagé.
 */
fun resolveSplitPair(
    target: SplitPairTarget,
    foregroundPackage: String?,
    homePackages: Set<String>,
    ownPackage: String
): SplitPairResolution {
    target.second?.let { return SplitPairResolution.Ready(target.first, it) }
    val foreground = foregroundPackage?.takeIf { it.isNotBlank() }
        ?: return SplitPairResolution.Blocked(SplitPairProblem.NoForegroundApp)
    if (foreground == ownPackage || foreground == "com.android.systemui" ||
        foreground in homePackages
    ) {
        return SplitPairResolution.Blocked(SplitPairProblem.NoForegroundApp)
    }
    if (foreground == target.first) {
        return SplitPairResolution.Blocked(SplitPairProblem.SameAsForeground)
    }
    return SplitPairResolution.Ready(target.first, foreground)
}
