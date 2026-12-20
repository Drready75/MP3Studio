package fr.dready75.mp3studio.work

import fr.dready75.mp3studio.domain.MediaUrlPolicy
import fr.dready75.mp3studio.domain.NetworkGuards
import fr.dready75.mp3studio.domain.UrlVerdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.Locale

class MediaDownloadException(
    message: String,
    val retryable: Boolean = false,
) : IOException(message)

data class DownloadResult(
    val file: File,
    val fileName: String?,
    val totalBytes: Long,
)

/**
 * Télécharge une URL HTTPS directe. Chaque redirection est revérifiée et les
 * hôtes qui se résolvent vers une adresse locale/privée sont refusés.
 */
object HttpsMediaDownloader {
    const val MAX_BYTES = 512L * 1024L * 1024L
    private const val MAX_REDIRECTS = 5
    private const val CONNECT_TIMEOUT_MS = 20_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val PROGRESS_INTERVAL_NS = 250_000_000L

    private val redirectCodes = setOf(301, 302, 303, 307, 308)
    private val allowedNonAudioTypes = setOf(
        "application/octet-stream",
        "binary/octet-stream",
        "application/ogg",
        "application/x-ogg",
        "application/mp3",
        "application/x-matroska",
    )
    private val utf8FileNameStar = Regex("(?i)filename\\*=([^']*)'[^']*'([^;]+)")
    private val quotedFileName = Regex("(?i)filename\\s*=\\s*\"([^\"]+)\"")
    private val plainFileName = Regex("(?i)filename\\s*=\\s*([^;]+)")

    suspend fun download(
        rawUrl: String,
        target: File,
        onProgress: (readBytes: Long, totalBytes: Long?) -> Unit,
    ): DownloadResult = withContext(Dispatchers.IO) {
        var current = URI(rawUrl)
        var redirects = 0

        while (true) {
            currentCoroutineContext().ensureActive()
            val verdict = MediaUrlPolicy.check(current.toString())
            if (verdict is UrlVerdict.Rejected) {
                throw MediaDownloadException(verdict.message)
            }
            current = URI((verdict as UrlVerdict.Allowed).normalizedUrl)
            requirePublicHost(current.host ?: throw MediaDownloadException("URL sans hôte."))

            val connection = (URL(current.toString()).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                useCaches = false
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty(
                    "Accept",
                    "audio/*, video/*, application/ogg;q=0.9, application/octet-stream;q=0.8",
                )
                setRequestProperty("User-Agent", "MP3Studio/0.1 (Android; conversion locale autorisée)")
            }

            try {
                val status = try {
                    connection.responseCode
                } catch (error: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw MediaDownloadException(
                        "Impossible de joindre le serveur : ${error.message ?: "erreur réseau"}.",
                        retryable = true,
                    )
                }

                if (status in redirectCodes) {
                    redirects += 1
                    if (redirects > MAX_REDIRECTS) {
                        throw MediaDownloadException("Trop de redirections successives.")
                    }
                    val location = connection.getHeaderField("Location")
                        ?: throw MediaDownloadException("Redirection sans destination.")
                    current = try {
                        current.resolve(location.trim())
                    } catch (_: Exception) {
                        throw MediaDownloadException("Redirection invalide.")
                    }
                    continue
                }

                if (status !in 200..299) {
                    throw MediaDownloadException(httpErrorMessage(status), retryable = isRetryable(status))
                }

                val contentType = connection.contentType
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase(Locale.ROOT)
                if (contentType != null && !isAcceptedContentType(contentType)) {
                    throw MediaDownloadException(
                        "Ce lien renvoie « $contentType », pas un fichier audio ou vidéo direct.",
                    )
                }

                val contentLength = connection.contentLengthLong.takeIf { it > 0 }
                if (contentLength != null && contentLength > MAX_BYTES) {
                    throw MediaDownloadException(tooLargeMessage())
                }
                val proposedName = fileNameFromDisposition(connection.getHeaderField("Content-Disposition"))

                try {
                    connection.inputStream.use { input ->
                        target.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            var lastReport = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > MAX_BYTES) throw MediaDownloadException(tooLargeMessage())
                                output.write(buffer, 0, read)
                                val now = System.nanoTime()
                                if (now - lastReport >= PROGRESS_INTERVAL_NS) {
                                    lastReport = now
                                    onProgress(total, contentLength)
                                }
                            }
                            if (total == 0L) {
                                throw MediaDownloadException("Le fichier téléchargé est vide.", retryable = true)
                            }
                            onProgress(total, contentLength ?: total)
                            return@withContext DownloadResult(
                                file = target,
                                fileName = proposedName,
                                totalBytes = total,
                            )
                        }
                    }
                } catch (error: MediaDownloadException) {
                    throw error
                } catch (error: IOException) {
                    currentCoroutineContext().ensureActive()
                    throw MediaDownloadException(
                        "Téléchargement interrompu : ${error.message ?: "erreur réseau"}.",
                        retryable = true,
                    )
                }
            } finally {
                connection.disconnect()
            }
        }
        @Suppress("UNREACHABLE_CODE")
        throw IllegalStateException("Boucle de téléchargement terminée sans résultat.")
    }

    private fun requirePublicHost(host: String) {
        val bareHost = host.removePrefix("[").removeSuffix("]")
        val addresses = try {
            InetAddress.getAllByName(bareHost)
        } catch (_: UnknownHostException) {
            throw MediaDownloadException("Nom d'hôte introuvable : $bareHost.", retryable = true)
        }
        if (addresses.isEmpty() || addresses.any { !NetworkGuards.isPublicAddress(it) }) {
            throw MediaDownloadException("Cette URL pointe vers une adresse locale ou privée, refusée.")
        }
    }

    private fun isAcceptedContentType(contentType: String): Boolean {
        return contentType.startsWith("audio/") ||
            contentType.startsWith("video/") ||
            contentType in allowedNonAudioTypes
    }

    private fun isRetryable(status: Int): Boolean {
        return status == 408 || status == 425 || status == 429 || status >= 500
    }

    private fun httpErrorMessage(status: Int): String = when (status) {
        401, 403 -> "Accès refusé (HTTP $status). Ce média n'est peut-être pas public ou nécessite une autorisation."
        404, 410 -> "Média introuvable (HTTP $status)."
        408 -> "Le serveur a mis trop de temps à répondre (HTTP 408)."
        429 -> "Le serveur limite les requêtes (HTTP 429). Réessayez plus tard."
        in 500..599 -> "Le serveur distant est indisponible (HTTP $status)."
        else -> "Le serveur a refusé la requête (HTTP $status)."
    }

    private fun tooLargeMessage(): String =
        "Le fichier dépasse la limite de ${MAX_BYTES / (1024 * 1024)} Mo pour un lien direct."

    private fun fileNameFromDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        utf8FileNameStar.find(header)?.let { match ->
            val encoded = match.groupValues[2].trim().trim('"')
            val decoded = runCatching {
                URLDecoder.decode(encoded.replace("+", "%2B"), StandardCharsets.UTF_8.name())
            }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded
        }
        val quoted = quotedFileName.find(header)?.groupValues?.get(1)
        val plain = plainFileName.find(header)?.groupValues?.get(1)?.trim()?.trim('"')
        return (quoted ?: plain)?.takeIf { it.isNotBlank() }
    }
}
