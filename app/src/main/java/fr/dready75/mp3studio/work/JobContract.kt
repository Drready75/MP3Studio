package fr.dready75.mp3studio.work

/** Clés stables entre l'interface, WorkManager et le worker de conversion. */
object JobContract {
    const val TAG = "mp3studio.job"

    const val KIND = "kind"
    const val KIND_LOCAL = "local"
    const val KIND_LINK = "link"

    const val TITLE = "title"
    const val INPUT_PATH = "input_path"
    const val URL = "url"
    const val BITRATE = "bitrate"
    const val CREATED_AT = "created_at"

    const val PHASE = "phase"
    const val PHASE_DOWNLOADING = "downloading"
    const val PHASE_CONVERTING = "converting"
    const val PHASE_SAVING = "saving"
    const val PERCENT = "percent"
    const val BYTES = "bytes"

    const val OUTPUT_URI = "output_uri"
    const val OUTPUT_NAME = "output_name"
    const val OUTPUT_TITLE = "output_title"
    const val ERROR = "error"
}

