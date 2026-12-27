/*
 * Ocelys — projet indépendant, développé par Miai avec l'aide d'une IA.
 * Attention : Code généré par IA
 * Licensed under the GNU GPL v3 License (voir LICENSE et THIRD_PARTY_NOTICES.md).
 *
 * Action « Site web » (#53) : validation pure de l'adresse saisie par
 * l'utilisateur. Seuls http et https sont acceptés ; une adresse sans
 * schéma (« exemple.fr/page ») est complétée en https. Tout le reste
 * est refusé : autre schéma (javascript:, intent:, file:…),
 * identifiants dans l'adresse (utilisateur:motdepasse@hôte, source
 * classique de tromperie sur le vrai site), espaces, hôte absent ou
 * mal formé. La même validation est rejouée à l'exécution et à
 * l'import d'une sauvegarde : une adresse stockée ne peut jamais
 * devenir autre chose qu'une page web ouverte dans le navigateur du
 * système, sur action explicite. Ocelys ne fait aucun réseau.
 */

package com.agupta07505.smartisland.model

import java.net.IDN
import java.net.URI

object WebsiteUrl {

    const val MAX_LENGTH = 2048

    /** Adresse normalisée prête à ouvrir, ou null si refusée. */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_LENGTH) return null
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return null
        if ('\\' in trimmed) return null
        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) ->
                "https://" + trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) ->
                "http://" + trimmed.substring(7)
            // Un schéma explicite autre que http/https est refusé,
            // jamais réinterprété. « exemple.fr:8080 » n'est pas un
            // schéma : ce qui précède « : » contient un point ou est
            // suivi d'un port numérique.
            hasForeignScheme(trimmed) -> return null
            else -> "https://$trimmed"
        }
        // Hôte international (« café.fr ») : URI refuse les caractères
        // non ASCII dans l'autorité, on convertit l'hôte en punycode
        // avant l'analyse, le reste de l'adresse est inchangé.
        val asciiScheme = asciiAuthority(withScheme) ?: return null
        val uri = runCatching { URI(asciiScheme) }.getOrNull() ?: return null
        // Identifiants embarqués refusés : le vrai hôte serait caché
        // derrière un nom qui ressemble à un site de confiance.
        if (uri.userInfo != null) return null
        val host = uri.host ?: return null
        if (!isValidHost(host)) return null
        if (uri.port != -1 && uri.port !in 1..65535) return null
        // Hôte en minuscules, reste de l'adresse inchangé (chemin,
        // requête et fragment sont sensibles à la casse).
        val authority = buildString {
            append(host.lowercase())
            if (uri.port != -1) append(':').append(uri.port)
        }
        return buildString {
            append(uri.scheme.lowercase()).append("://").append(authority)
            append(uri.rawPath.orEmpty())
            uri.rawQuery?.let { append('?').append(it) }
            uri.rawFragment?.let { append('#').append(it) }
        }.takeIf { it.length <= MAX_LENGTH }
    }

    fun isValid(raw: String): Boolean = normalize(raw) != null

    /** Hôte lisible pour le libellé de l'action, ou l'adresse brute. */
    fun hostOf(raw: String): String {
        val normalized = normalize(raw) ?: return raw.trim()
        return runCatching { URI(normalized).host }.getOrNull()
            ?: normalized
    }

    /** Convertit l'hôte de l'autorité en ASCII (punycode), ou null. */
    private fun asciiAuthority(url: String): String? {
        val authorityStart = url.indexOf("://") + 3
        if (authorityStart < 3) return null
        val authorityEnd = url.indexOfAny(charArrayOf('/', '?', '#'), authorityStart)
            .let { if (it < 0) url.length else it }
        val authority = url.substring(authorityStart, authorityEnd)
        if (authority.isEmpty() || '@' in authority) return null
        val colon = authority.lastIndexOf(':')
        val host = if (colon > 0) authority.substring(0, colon) else authority
        val port = if (colon > 0) authority.substring(colon) else ""
        if (port.isNotEmpty() &&
            !port.substring(1).all { it.isDigit() }
        ) {
            return null
        }
        val asciiHost = runCatching { IDN.toASCII(host) }.getOrNull()
            ?: return null
        return url.substring(0, authorityStart) + asciiHost + port +
            url.substring(authorityEnd)
    }

    private fun hasForeignScheme(text: String): Boolean {
        val colon = text.indexOf(':')
        if (colon <= 0) return false
        val before = text.substring(0, colon)
        // « exemple.fr:8080 » : point dans le nom ou port numérique
        // juste après les deux-points = hôte:port, pas un schéma.
        if ('.' in before) return false
        val after = text.substring(colon + 1)
        if (after.isNotEmpty() && after.first().isDigit()) return false
        return before.all { it.isLetterOrDigit() || it in "+-." } &&
            before.first().isLetter()
    }

    private fun isValidHost(host: String): Boolean {
        if (host.isEmpty() || host.length > 253) return false
        if (host.equals("localhost", ignoreCase = true)) return true
        // Adresse IPv4 littérale acceptée (routeur, NAS local…).
        if (host.all { it.isDigit() || it == '.' }) {
            val parts = host.split('.')
            return parts.size == 4 && parts.all { part ->
                part.isNotEmpty() && part.length <= 3 &&
                    (part.toIntOrNull() ?: -1) in 0..255
            }
        }
        // Nom international : converti en punycode pour la forme,
        // refusé si la conversion échoue.
        val ascii = runCatching { IDN.toASCII(host) }.getOrNull()
            ?: return false
        val labels = ascii.split('.')
        // Au moins un point : « intranet » seul est trop ambigu pour
        // une action qui ouvre le navigateur (localhost excepté).
        if (labels.size < 2) return false
        if (labels.any { label ->
                label.isEmpty() || label.length > 63 ||
                    label.startsWith('-') || label.endsWith('-') ||
                    !label.all { it.isLetterOrDigit() || it == '-' }
            }
        ) {
            return false
        }
        // Dernier label : au moins deux lettres (pas un nombre).
        val tld = labels.last()
        return tld.length >= 2 && tld.all { it.isLetter() }
    }
}
