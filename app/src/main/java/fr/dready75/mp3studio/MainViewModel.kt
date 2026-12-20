package fr.dready75.mp3studio

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asFlow
import androidx.lifecycle.viewModelScope
import androidx.work.BackoffPolicy
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import fr.dready75.mp3studio.domain.ConversionPlan
import fr.dready75.mp3studio.domain.FileNames
import fr.dready75.mp3studio.domain.MediaUrlPolicy
import fr.dready75.mp3studio.domain.UrlVerdict
import fr.dready75.mp3studio.work.JobContract
import fr.dready75.mp3studio.work.JobKind
import fr.dready75.mp3studio.work.JobMeta
import fr.dready75.mp3studio.work.JobMetaStore
import fr.dready75.mp3studio.work.JobStatus
import fr.dready75.mp3studio.work.JobUi
import fr.dready75.mp3studio.work.Mp3Worker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val workManager = WorkManager.getInstance(application)
    private val preferences = application.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val jobMetaStore = JobMetaStore(application)

    private val _bitrate = MutableStateFlow(
        preferences.getInt(KEY_BITRATE, ConversionPlan.DEFAULT_BITRATE)
            .takeIf { it in ConversionPlan.ALLOWED_BITRATES }
            ?: ConversionPlan.DEFAULT_BITRATE,
    )
    val bitrate: StateFlow<Int> = _bitrate.asStateFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    private val messages = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = messages.receiveAsFlow()

    val jobs: StateFlow<List<JobUi>> = combine(
        workManager.getWorkInfosByTagLiveData(JobContract.TAG).asFlow(),
        jobMetaStore.metas,
    ) { infos, metas ->
        infos.mapNotNull { info -> toUi(info, metas[info.id.toString()]) }.sortedWith(
                compareBy<JobUi> { if (it.isActive) 0 else 1 }
                    .thenByDescending { it.createdAt },
            )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        cleanupOrphanedStagingFiles()
    }

    fun selectBitrate(value: Int) {
        if (value !in ConversionPlan.ALLOWED_BITRATES || value == _bitrate.value) return
        _bitrate.value = value
        preferences.edit().putInt(KEY_BITRATE, value).apply()
    }

    /** Retourne true si la requête a été mise en file d'attente. */
    fun queueLink(rawUrl: String): Boolean {
        return when (val verdict = MediaUrlPolicy.check(rawUrl)) {
            is UrlVerdict.Rejected -> {
                postMessage(verdict.message)
                false
            }

            is UrlVerdict.Allowed -> {
                val title = MediaUrlPolicy.suggestedTitle(verdict.normalizedUrl)
                enqueue(JobKind.LINK, title, url = verdict.normalizedUrl)
                true
            }
        }
    }

    /** Importe une ou plusieurs sources choisies via le sélecteur Android. */
    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (!_isImporting.compareAndSet(expect = false, update = true)) {
            postMessage("Un import est déjà en cours. Attendez qu'il se termine.")
            return
        }
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    uris.forEach { uri -> importOne(uri) }
                }
            } finally {
                _isImporting.value = false
            }
        }
    }

    fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SEND -> {
                val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (stream != null) {
                    importUris(listOf(stream))
                } else {
                    handleSharedText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
                }
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val streams = IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java,
                )
                if (!streams.isNullOrEmpty()) {
                    importUris(streams)
                } else {
                    handleSharedText(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
                }
            }
        }
    }

    fun cancelJob(id: String) {
        runCatching { workManager.cancelWorkById(UUID.fromString(id)) }
    }

    fun playJob(job: JobUi) {
        val uri = job.outputUri?.let(Uri::parse) ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "audio/mpeg")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            getApplication<Application>().startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            postMessage("Aucune application de lecture audio n'est disponible.")
        } catch (_: SecurityException) {
            postMessage("Impossible d'ouvrir ce MP3. Retrouvez-le dans Musique/MP3 Studio.")
        }
    }

    fun shareJob(job: JobUi) {
        val uri = job.outputUri?.let(Uri::parse) ?: return
        val app = getApplication<Application>()
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "audio/mpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, job.title)
            clipData = ClipData.newUri(app.contentResolver, job.title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Partager le MP3").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            app.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            postMessage("Aucune application de partage n'est disponible.")
        }
    }

    private suspend fun importOne(uri: Uri) {
        val displayName = queryDisplayName(uri)
        val title = FileNames.titleFromFileName(displayName)
        val stagingDirectory = File(getApplication<Application>().filesDir, STAGING_DIRECTORY).apply {
            mkdirs()
        }
        val staged = File(stagingDirectory, "${UUID.randomUUID()}.source")
        try {
            val resolver = getApplication<Application>().contentResolver
            resolver.openInputStream(uri)?.use { input ->
                staged.outputStream().use { output -> input.copyTo(output, COPY_BUFFER_BYTES) }
            } ?: throw IOException("flux de lecture indisponible")
            if (staged.length() == 0L) throw IOException("fichier vide")
            enqueue(JobKind.FILE, title, inputPath = staged.absolutePath)
        } catch (error: Exception) {
            staged.delete()
            Log.w(TAG, "Import impossible : ${error.message}")
            postMessage("Impossible d'importer « $displayName » : ${error.message ?: "lecture refusée"}.")
        }
    }

    private fun handleSharedText(text: String?) {
        if (text.isNullOrBlank()) {
            postMessage("Aucun média détecté dans ce partage.")
            return
        }
        val url = MediaUrlPolicy.extractUrl(text)
        if (url == null) {
            postMessage("Aucune URL HTTPS directe détectée dans ce partage.")
            return
        }
        queueLink(url)
    }

    private fun enqueue(kind: JobKind, title: String, url: String? = null, inputPath: String? = null) {
        val bitrateAtEnqueue = _bitrate.value
        val createdAt = System.currentTimeMillis()
        val builder = Data.Builder()
            .putString(
                JobContract.KIND,
                if (kind == JobKind.FILE) JobContract.KIND_LOCAL else JobContract.KIND_LINK,
            )
            .putString(JobContract.TITLE, title)
            .putInt(JobContract.BITRATE, bitrateAtEnqueue)
            .putLong(JobContract.CREATED_AT, createdAt)
        if (url != null) builder.putString(JobContract.URL, url)
        if (inputPath != null) builder.putString(JobContract.INPUT_PATH, inputPath)
        val request = OneTimeWorkRequestBuilder<Mp3Worker>()
            .setInputData(builder.build())
            .addTag(JobContract.TAG)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        jobMetaStore.put(
            request.id.toString(),
            JobMeta(
                title = title,
                kind = kind,
                bitrateKbps = bitrateAtEnqueue,
                createdAt = createdAt,
                inputPath = inputPath,
            ),
        )
        workManager.enqueue(request)
    }

    private fun queryDisplayName(uri: Uri): String {
        val resolver = getApplication<Application>().contentResolver
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val column = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (column >= 0 && cursor.moveToFirst()) {
                    cursor.getString(column)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Média"
    }

    private fun cleanupOrphanedStagingFiles() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val stagingDirectory = File(getApplication<Application>().filesDir, STAGING_DIRECTORY)
                val infos: List<WorkInfo> = workManager.getWorkInfosByTag(JobContract.TAG).get()
                val metas = jobMetaStore.metas.value
                val active = infos
                    .filter { !it.state.isFinished }
                    .mapNotNull { metas[it.id.toString()]?.inputPath }
                    .toSet()
                val cutoff = System.currentTimeMillis() - STAGING_GRACE_MS
                stagingDirectory.listFiles()
                    ?.filter { file ->
                        file.isFile && file.absolutePath !in active && file.lastModified() < cutoff
                    }
                    ?.forEach { it.delete() }
            }
        }
    }

    private fun postMessage(message: String) {
        messages.trySend(message)
    }

    private fun toUi(info: WorkInfo, meta: JobMeta?): JobUi {
        val progressData = info.progress
        val title = meta?.title ?: info.outputData.getString(JobContract.OUTPUT_TITLE)
            ?.takeIf { it.isNotBlank() }
            ?: "Audio"
        val kind = meta?.kind ?: JobKind.FILE
        val bitrate = meta?.bitrateKbps ?: ConversionPlan.DEFAULT_BITRATE
        val doneTitle = info.outputData.getString(JobContract.OUTPUT_TITLE) ?: title
        val base = JobUi(
            id = info.id.toString(),
            title = title,
            kind = kind,
            bitrateKbps = bitrate,
            status = JobStatus.QUEUED,
            createdAt = meta?.createdAt ?: 0L,
        )
        return when (info.state) {
            WorkInfo.State.SUCCEEDED -> base.copy(
                title = doneTitle,
                status = JobStatus.DONE,
                progress = 100,
                outputUri = info.outputData.getString(JobContract.OUTPUT_URI),
                outputName = info.outputData.getString(JobContract.OUTPUT_NAME),
            )

            WorkInfo.State.FAILED -> base.copy(
                status = JobStatus.FAILED,
                error = info.outputData.getString(JobContract.ERROR)
                    ?: "La conversion a échoué sans message détaillé.",
            )

            WorkInfo.State.CANCELLED -> base.copy(status = JobStatus.CANCELLED)
            WorkInfo.State.RUNNING -> base.copy(
                status = JobStatus.RUNNING,
                phase = progressData.getString(JobContract.PHASE),
                progress = progressData.getInt(JobContract.PERCENT, -1).takeIf { it in 0..100 },
                bytes = progressData.getLong(JobContract.BYTES, 0L),
            )

            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> base
        }
    }

    private companion object {
        const val TAG = "MP3Studio/viewmodel"
        const val PREFERENCES = "mp3studio_preferences"
        const val KEY_BITRATE = "bitrate_kbps"
        const val STAGING_DIRECTORY = "staging"
        const val COPY_BUFFER_BYTES = 64 * 1024
        const val STAGING_GRACE_MS = 10 * 60_000L
    }
}
