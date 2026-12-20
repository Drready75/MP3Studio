package fr.dready75.mp3studio.work

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import fr.dready75.mp3studio.domain.ConversionPlan
import fr.dready75.mp3studio.domain.FileNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Télécharge éventuellement un lien direct autorisé, décode la piste audio,
 * encode en MP3 avec libmp3lame, puis publie le résultat dans Musique.
 */
class Mp3Worker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val inputPath = inputData.getString(JobContract.INPUT_PATH)
        val workDirectory = File(applicationContext.cacheDir, "jobs/${id}").apply {
            deleteRecursively()
            mkdirs()
        }
        var keepStagedSource = false
        try {
            runJob(workDirectory) { keepStagedSource = true }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Échec inattendu du worker", error)
            failure("Une erreur inattendue a empêché la conversion. Réessayez avec un autre fichier.")
        } finally {
            if (!keepStagedSource) deleteStagedSource(inputPath)
            workDirectory.deleteRecursively()
        }
    }

    private suspend fun runJob(workDirectory: File, onRetryRequested: () -> Unit): Result {
        val kind = inputData.getString(JobContract.KIND)
        val bitrate = inputData.getInt(JobContract.BITRATE, ConversionPlan.DEFAULT_BITRATE)
        if (bitrate !in ConversionPlan.ALLOWED_BITRATES) {
            return failure("Débit MP3 non pris en charge.")
        }
        val initialTitle = FileNames.sanitizeTitle(
            inputData.getString(JobContract.TITLE).orEmpty(),
        )
        val source: File
        var title = initialTitle

        when (kind) {
            JobContract.KIND_LOCAL -> {
                val path = inputData.getString(JobContract.INPUT_PATH)
                    ?: return failure("Chemin du fichier source manquant.")
                source = File(path)
                if (!source.isFile || source.length() == 0L) {
                    return failure("Le fichier source est introuvable ou vide.")
                }
            }

            JobContract.KIND_LINK -> {
                val url = inputData.getString(JobContract.URL)
                    ?: return failure("URL manquante.")
                source = File(workDirectory, "source.download")
                val bytes = AtomicLong(0)
                val percent = AtomicInteger(-1)
                val downloadResult = try {
                    withTicker(JobContract.PHASE_DOWNLOADING, percent, bytes) {
                        HttpsMediaDownloader.download(url, source) { read, total ->
                            bytes.set(read)
                            percent.set(
                                if (total != null && total > 0) {
                                    ((read * 100) / total).toInt().coerceIn(0, 99)
                                } else {
                                    -1
                                },
                            )
                        }
                    }
                } catch (error: MediaDownloadException) {
                    Log.w(TAG, "Téléchargement refusé ou interrompu : ${error.message}")
                    if (error.retryable && runAttemptCount < MAX_NETWORK_ATTEMPTS) {
                        onRetryRequested()
                        return Result.retry()
                    }
                    return failure(error.message ?: "Téléchargement impossible.")
                }
                downloadResult.fileName?.let { proposed ->
                    val fromHeader = FileNames.titleFromFileName(proposed)
                    if (fromHeader.isNotBlank()) title = fromHeader
                }
            }

            else -> return failure("Source inconnue.")
        }

        val probe = FfmpegRunner.probe(source.absolutePath)
        if (!probe.hasAudio) {
            return failure("Aucune piste audio exploitable n'a été détectée dans ce média.")
        }

        val output = File(workDirectory, "output.mp3")
        val arguments = ConversionPlan.ffmpegArguments(
            inputPath = source.absolutePath,
            outputPath = output.absolutePath,
            bitrateKbps = bitrate,
            title = title,
        )
        val conversionPercent = AtomicInteger(if (probe.durationMs != null) 0 else -1)
        val encodeError = withTicker(
            JobContract.PHASE_CONVERTING,
            conversionPercent,
            AtomicLong(0),
        ) {
            FfmpegRunner.encode(arguments, probe.durationMs) { value ->
                conversionPercent.set(value ?: -1)
            }
        }
        if (encodeError != null) return failure(encodeError)
        if (!output.isFile || output.length() == 0L) {
            return failure("Le fichier MP3 produit est vide.")
        }

        setProgress(workDataOf(JobContract.PHASE to JobContract.PHASE_SAVING))
        val published = try {
            MediaStorePublisher(applicationContext).publish(output, title)
        } catch (error: Exception) {
            Log.w(TAG, "Publication MediaStore impossible", error)
            return failure("Impossible d'enregistrer le MP3 dans Musique/MP3 Studio.")
        }
        return Result.success(
            workDataOf(
                JobContract.OUTPUT_URI to published.uri,
                JobContract.OUTPUT_NAME to published.displayName,
                JobContract.OUTPUT_TITLE to title,
            ),
        )
    }

    /**
     * Met à jour la progression WorkManager à intervalle régulier pendant
     * qu'un appel bloquant (réseau, FFmpeg) alimente les compteurs atomiques.
     */
    private suspend fun <T> withTicker(
        phase: String,
        percent: AtomicInteger,
        bytes: AtomicLong,
        block: suspend () -> T,
    ): T = coroutineScope {
        suspend fun publishProgress() {
            setProgress(
                workDataOf(
                    JobContract.PHASE to phase,
                    JobContract.PERCENT to percent.get(),
                    JobContract.BYTES to bytes.get(),
                ),
            )
        }
        publishProgress()
        val ticker = launch {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                publishProgress()
            }
        }
        try {
            block()
        } finally {
            ticker.cancel()
        }
    }

    private fun failure(message: String): Result =
        Result.failure(Data.Builder().putString(JobContract.ERROR, message).build())

    private fun deleteStagedSource(path: String?) {
        if (path == null) return
        runCatching {
            val stagingDirectory = File(applicationContext.filesDir, "staging").canonicalFile
            val source = File(path).canonicalFile
            if (source.parentFile == stagingDirectory) source.delete()
        }
    }

    private companion object {
        const val TAG = "MP3Studio/worker"
        const val PROGRESS_INTERVAL_MS = 300L
        const val MAX_NETWORK_ATTEMPTS = 1
    }
}
