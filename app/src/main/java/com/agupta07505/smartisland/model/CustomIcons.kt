/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Icônes personnalisées (idée 45, choisie par Miai le 2026-12-19,
 * « si ça peut être compatible cuscon »). Cuscon est lui-même un
 * pack d'icônes Android standard (paquets com.froxot.cuscon et
 * com.froxot.cuscon.foss, compatible lanceurs) : Ocelys lit donc les
 * packs installés au format standard des lanceurs (appfilter.xml),
 * Cuscon compris, sans format propriétaire ni affiliation.
 *
 * Un choix d'icône ne contient que des noms (paquet du pack, nom du
 * drawable, nom d'icône intégrée) : jamais d'image. L'export/import
 * ne transporte donc que ces noms ; si le pack est absent sur
 * l'appareil de destination, repli propre sur l'icône par défaut.
 */

package com.agupta07505.smartisland.model

/** Icônes vectorielles intégrées à Ocelys, proposées par application/action. */
enum class BuiltInIcon {
    Star, Pin, Apps, History, Reminder, Translate, CopyText, OneHand, Check
}

enum class CustomIconKind {
    /** Icône d'origine, même si un pack global est choisi. */
    Default,

    /** Icône vectorielle intégrée à Ocelys. */
    BuiltIn,

    /** Icône précise d'un pack installé (paquet + nom de drawable). */
    PackDrawable
}

/**
 * Choix d'icône explicite pour une application ou une action.
 * Absence de choix = suit le pack global (s'il est activé), sinon
 * icône par défaut. Encodage texte borné et validé à la lecture.
 */
data class CustomIconChoice(
    val kind: CustomIconKind = CustomIconKind.Default,
    val builtIn: BuiltInIcon = BuiltInIcon.Star,
    val packPackage: String = "",
    val drawableName: String = ""
) {
    fun encode(): String = when (kind) {
        CustomIconKind.Default -> "default"
        CustomIconKind.BuiltIn -> "vector:${builtIn.name}"
        CustomIconKind.PackDrawable -> "pack:$packPackage/$drawableName"
    }

    companion object {
        val Default = CustomIconChoice()

        fun builtIn(icon: BuiltInIcon) =
            CustomIconChoice(kind = CustomIconKind.BuiltIn, builtIn = icon)

        fun pack(packPackage: String, drawableName: String): CustomIconChoice? {
            if (!isValidPackageName(packPackage) ||
                !isValidDrawableName(drawableName)
            ) {
                return null
            }
            return CustomIconChoice(
                kind = CustomIconKind.PackDrawable,
                packPackage = packPackage,
                drawableName = drawableName
            )
        }

        /** Lecture tolérante : tout encodage inconnu ou invalide est ignoré. */
        fun decode(raw: String?): CustomIconChoice? {
            val value = raw?.trim()?.take(340) ?: return null
            return when {
                value == "default" -> Default
                value.startsWith("vector:") ->
                    BuiltInIcon.entries
                        .firstOrNull { it.name == value.removePrefix("vector:") }
                        ?.let { builtIn(it) }
                value.startsWith("pack:") -> {
                    val rest = value.removePrefix("pack:")
                    val slash = rest.lastIndexOf('/')
                    if (slash <= 0) null else pack(
                        rest.substring(0, slash),
                        rest.substring(slash + 1)
                    )
                }
                else -> null
            }
        }

        fun isValidPackageName(name: String): Boolean =
            name.length in 1..200 &&
                name.none { it.isWhitespace() || it == '/' || it == ':' }

        /** Noms de ressources Android : minuscules, chiffres, _ et . */
        fun isValidDrawableName(name: String): Boolean =
            name.length in 1..120 &&
                name.all { it.isLowerCase() || it.isDigit() || it == '_' || it == '.' }
    }
}
