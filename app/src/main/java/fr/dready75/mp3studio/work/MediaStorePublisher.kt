package fr.dready75.mp3studio.work

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import fr.dready75.mp3studio.domain.FileNames
import java.io.File
import java.io.IOException

data class PublishedFile(
    val uri: String,
    val displayName: String,
)

/** Publie le MP3 dans la bibliothèque Musique, dossier MP3 Studio (sans permission stockage). */
class MediaStorePublisher(private val context: Context) {
    fun publish(mp3: File, title: String): PublishedFile {
        val baseName = FileNames.sanitizeTitle(title)
        val displayName = "$baseName.mp3"
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/MP3 Studio")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
            put(MediaStore.Audio.Media.TITLE, baseName)
        }
        val uri = resolver.insert(collection, values)
            ?: throw IOException("MediaStore n'a pas créé de fichier.")
        try {
            resolver.openOutputStream(uri, "w")?.use { output ->
                mp3.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException("Flux de sortie MediaStore indisponible.")
            val completed = ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }
            resolver.update(uri, completed, null, null)
            return PublishedFile(uri = uri.toString(), displayName = displayName)
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }
}

