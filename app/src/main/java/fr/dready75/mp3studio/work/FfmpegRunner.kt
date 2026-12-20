package fr.dready75.mp3studio.work

import android.util.Log
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.LogCallback
import com.arthenica.ffmpegkit.MediaInformationSessionCompleteCallback
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class MediaProbe(
    val durationMs: Long?,
    val hasAudio: Boolean,
)

/** Adapte les sessions asynchrones FFmpegKit au modèle suspendu de Kotlin. */
object FfmpegRunner {
    private const val TAG = "MP3Studio/ffmpeg"

    suspend fun probe(path: String): MediaProbe = suspendCancellableCoroutine { continuation ->
        val callback = MediaInformationSessionCompleteCallback { session ->
            if (continuation.isActive) {
                val information = session.getMediaInformation()
                val hasAudio = information?.getStreams()?.any {
                    it.getType()?.equals("audio", ignoreCase = true) == true
                } == true
                val durationMs = information?.getDuration()
                    ?.toDoubleOrNull()
                    ?.let { (it * 1000.0).toLong() }
                    ?.takeIf { it > 0 }
                continuation.resume(MediaProbe(durationMs = durationMs, hasAudio = hasAudio))
            }
        }
        FFprobeKit.getMediaInformationAsync(path, callback)
    }

    /**
     * Retourne null en cas de succès, sinon un message d'erreur présentable.
     * Le pourcentage vaut null si la durée du média n'est pas connue.
     */
    suspend fun encode(
        arguments: List<String>,
        durationMs: Long?,
        onProgress: (Int?) -> Unit,
    ): String? = suspendCancellableCoroutine { continuation ->
        val complete = FFmpegSessionCompleteCallback { session ->
            if (continuation.isActive) {
                val returnCode = session.getReturnCode()
                val failure = when {
                    ReturnCode.isSuccess(returnCode) -> null
                    ReturnCode.isCancel(returnCode) -> "Conversion annulée."
                    else -> {
                        Log.w(TAG, "Échec FFmpeg : ${session.getOutput()?.takeLast(3000)}")
                        "La conversion MP3 a échoué. Le média est peut-être corrompu ou protégé."
                    }
                }
                continuation.resume(failure)
            }
        }
        val logs = LogCallback { /* Les erreurs utiles sont relues à la fin de la session. */ }
        val statistics = StatisticsCallback { value ->
            if (durationMs != null && durationMs > 0) {
                val elapsedMs = value.getTime().coerceAtLeast(0.0)
                val percent = ((elapsedMs * 100.0) / durationMs.toDouble())
                    .toInt()
                    .coerceIn(0, 99)
                onProgress(percent)
            } else {
                onProgress(null)
            }
        }

        val session = FFmpegKit.executeWithArgumentsAsync(
            arguments.toTypedArray(),
            complete,
            logs,
            statistics,
        )
        continuation.invokeOnCancellation {
            FFmpegKit.cancel(session.getSessionId())
        }
    }
}

