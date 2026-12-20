package fr.dready75.mp3studio.work

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

data class JobMeta(
    val title: String,
    val kind: JobKind,
    val bitrateKbps: Int,
    val createdAt: Long,
    val inputPath: String? = null,
)

/**
 * WorkInfo n'expose pas les données d'entrée. Ce petit journal local conserve
 * donc le titre, le type, le débit et le chemin temporaire de chaque tâche.
 */
class JobMetaStore(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private val _metas = MutableStateFlow(load())
    val metas: StateFlow<Map<String, JobMeta>> = _metas.asStateFlow()

    @Synchronized
    fun put(id: String, meta: JobMeta) {
        val updated = _metas.value + (id to meta)
        _metas.value = updated
        save(updated)
    }

    private fun load(): Map<String, JobMeta> {
        val raw = preferences.getString(KEY_METADATA, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val ids = root.keys()
                while (ids.hasNext()) {
                    val id = ids.next()
                    val item = root.optJSONObject(id) ?: continue
                    val kind = runCatching { JobKind.valueOf(item.optString("kind")) }
                        .getOrDefault(JobKind.FILE)
                    put(
                        id,
                        JobMeta(
                            title = item.optString("title", "Audio"),
                            kind = kind,
                            bitrateKbps = item.optInt("bitrate", 192),
                            createdAt = item.optLong("createdAt", 0L),
                            inputPath = item.optString("inputPath").takeIf { it.isNotBlank() },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun save(metas: Map<String, JobMeta>) {
        val root = JSONObject()
        for ((id, meta) in metas) {
            root.put(
                id,
                JSONObject().apply {
                    put("title", meta.title)
                    put("kind", meta.kind.name)
                    put("bitrate", meta.bitrateKbps)
                    put("createdAt", meta.createdAt)
                    if (meta.inputPath != null) put("inputPath", meta.inputPath)
                },
            )
        }
        preferences.edit().putString(KEY_METADATA, root.toString()).apply()
    }

    private companion object {
        const val PREFERENCES = "mp3studio_jobs"
        const val KEY_METADATA = "metadata"
    }
}

