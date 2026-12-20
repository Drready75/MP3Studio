package fr.dready75.mp3studio.domain

import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

sealed interface UrlVerdict {
    data class Allowed(val normalizedUrl: String) : UrlVerdict
    data class Rejected(val message: String) : UrlVerdict
}

/**
 * Politique volontairement fermée : HTTPS uniquement, pas de client local,
 * et aucun extracteur pour les services de streaming soumis à DRM/conditions.
 */
object MediaUrlPolicy {
    const val MAX_URL_LENGTH = 2048

    const val YOUTUBE_MESSAGE =
        "YouTube n'autorise pas l'extraction de ses flux. Utilisez uniquement " +
            "un fichier que vous possédez ou exporté avec l'accord du titulaire des droits."
    const val SPOTIFY_MESSAGE =
        "Spotify est protégé par DRM et ne propose pas de téléchargement MP3. " +
            "Ce lien ne peut pas être converti ici."
    const val SOUNDCLOUD_MESSAGE =
        "Les pages et flux SoundCloud ne sont pas extractibles ici. Utilisez le " +
            "téléchargement fourni par l'artiste s'il est activé, puis convertissez ce fichier."

    private val blockedDomains = mapOf(
        "youtube.com" to YOUTUBE_MESSAGE,
        "youtu.be" to YOUTUBE_MESSAGE,
        "youtube-nocookie.com" to YOUTUBE_MESSAGE,
        "googlevideo.com" to YOUTUBE_MESSAGE,
        "ytimg.com" to YOUTUBE_MESSAGE,
        "spotify.com" to SPOTIFY_MESSAGE,
        "spoti.fi" to SPOTIFY_MESSAGE,
        "scdn.co" to SPOTIFY_MESSAGE,
        "spotifycdn.com" to SPOTIFY_MESSAGE,
        "soundcloud.com" to SOUNDCLOUD_MESSAGE,
        "sndcdn.com" to SOUNDCLOUD_MESSAGE,
    )

    private val forbiddenHostSuffixes = listOf(".local", ".localhost", ".internal", ".home.arpa")
    private val urlInText = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)
    private val trailingPunctuation = charArrayOf(
        '.', ',', ';', ':', '!', '?', ')', ']', '}', '»', '”', '\'', '"',
    )
    private val ipv4Literal = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")

    fun check(raw: String): UrlVerdict {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return UrlVerdict.Rejected("Saisissez une URL HTTPS directe.")
        if (trimmed.length > MAX_URL_LENGTH) {
            return UrlVerdict.Rejected("L'URL dépasse $MAX_URL_LENGTH caractères.")
        }

        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return UrlVerdict.Rejected("L'adresse n'est pas une URL valide.")
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme != "https") {
            return UrlVerdict.Rejected("Seules les URL HTTPS sont acceptées.")
        }
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) {
            return UrlVerdict.Rejected("Une URL avec identifiants intégrés n'est pas acceptée.")
        }
        val host = uri.host?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return UrlVerdict.Rejected(
            "L'adresse n'est pas une URL valide.",
        )
        if (host.isBlank() || uri.port == 0 || uri.port > 65535) {
            return UrlVerdict.Rejected("L'adresse n'est pas une URL valide.")
        }

        blockedDomains.entries.firstOrNull { (domain, _) ->
            host == domain || host.endsWith(".$domain")
        }?.let { return UrlVerdict.Rejected(it.value) }

        if (isForbiddenHost(host)) {
            return UrlVerdict.Rejected("Les adresses locales ou privées ne sont pas autorisées.")
        }

        val normalized = if (uri.rawFragment != null) trimmed.substringBefore('#') else trimmed
        return UrlVerdict.Allowed(normalized)
    }

    fun extractUrl(text: String): String? {
        val match = urlInText.find(text) ?: return null
        return match.value.trimEnd(*trailingPunctuation).takeIf { it.isNotBlank() }
    }

    fun suggestedTitle(rawUrl: String): String {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return "Média en ligne"
        val segment = uri.rawPath
            ?.trimEnd('/')
            ?.substringAfterLast('/')
            ?.takeIf { it.isNotBlank() }
            ?: return "Média en ligne"
        val decoded = runCatching {
            URLDecoder.decode(segment.replace("+", "%2B"), StandardCharsets.UTF_8.name())
        }.getOrDefault(segment)
        return FileNames.titleFromFileName(decoded)
    }

    private fun isForbiddenHost(host: String): Boolean {
        val bare = host.removePrefix("[").removeSuffix("]")
        if (bare == "localhost" || forbiddenHostSuffixes.any { bare.endsWith(it) }) return true

        if (ipv4Literal.matches(bare) || bare.contains(':')) {
            val address = runCatching { InetAddress.getByName(bare) }.getOrNull() ?: return true
            return !NetworkGuards.isPublicAddress(address)
        }
        return false
    }
}

