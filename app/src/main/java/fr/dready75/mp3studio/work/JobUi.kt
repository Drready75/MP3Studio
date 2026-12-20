package fr.dready75.mp3studio.work

enum class JobKind { FILE, LINK }

enum class JobStatus { QUEUED, RUNNING, DONE, FAILED, CANCELLED }

data class JobUi(
    val id: String,
    val title: String,
    val kind: JobKind,
    val bitrateKbps: Int,
    val status: JobStatus,
    val phase: String? = null,
    val progress: Int? = null,
    val bytes: Long = 0L,
    val outputUri: String? = null,
    val outputName: String? = null,
    val error: String? = null,
    val createdAt: Long = 0L,
) {
    val isActive: Boolean get() = status == JobStatus.QUEUED || status == JobStatus.RUNNING
    val isFinished: Boolean get() = status == JobStatus.DONE || status == JobStatus.FAILED || status == JobStatus.CANCELLED
}

