package fr.dready75.mp3studio.domain

/** Fabrique des noms de fichiers lisibles et sûrs pour MediaStore. */
object FileNames {
    private val forbiddenCharacters = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val repeatedWhitespace = Regex("\\s+")

    private val knownExtensions = listOf(
        "mp3", "m4a", "m4b", "mp4", "m4v", "mov", "3gp", "3g2", "mkv", "webm",
        "avi", "flv", "ts", "mts", "m2ts", "wav", "flac", "ogg", "oga", "opus",
        "aac", "amr", "aiff", "aif", "wma",
    )

    fun titleFromFileName(fileName: String): String {
        val trimmed = fileName.trim()
        val extension = knownExtensions.firstOrNull {
            trimmed.endsWith(".$it", ignoreCase = true)
        }
        val withoutExtension = extension?.let {
            trimmed.dropLast(it.length + 1)
        } ?: trimmed
        return sanitizeTitle(withoutExtension)
    }

    fun sanitizeTitle(raw: String): String {
        val cleaned = raw
            .replace(forbiddenCharacters, " ")
            .replace(repeatedWhitespace, " ")
            .trim()
            .trim('.', ' ')
            .take(MAX_TITLE_LENGTH)
            .trim()
            .trim('.', ' ')
        return cleaned.ifBlank { "Audio" }
    }

    const val MAX_TITLE_LENGTH = 100
}

