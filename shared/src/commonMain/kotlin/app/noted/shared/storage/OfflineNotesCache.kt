package app.noted.shared.storage

import app.noted.shared.NotEdConfig
import app.noted.shared.model.ApiEnvelope
import app.noted.shared.model.NotesPayloadDto
import com.russhwolf.settings.Settings
import kotlinx.serialization.json.Json

data class CachedNotesEntry(
    val rawJson: String,
    val payload: NotesPayloadDto,
    val syncedAtEpochMillis: Long,
)

/**
 * Cache hors ligne du dernier JSON valide des notes par élève.
 */
class OfflineNotesCache(
    private val settings: Settings,
    private val json: Json = NotEdConfig.json,
) {
    fun save(studentId: Long, rawJson: String, syncedAtEpochMillis: Long) {
        settings.putString(rawKey(studentId), rawJson)
        settings.putLong(syncTimeKey(studentId), syncedAtEpochMillis)
    }

    fun load(studentId: Long): CachedNotesEntry? {
        val raw = settings.getStringOrNull(rawKey(studentId)) ?: return null
        val syncedAt = settings.getLong(syncTimeKey(studentId), 0L)
        val payload = runCatching {
            json.decodeFromString<ApiEnvelope<NotesPayloadDto>>(raw).data
        }.getOrNull() ?: return null
        return CachedNotesEntry(
            rawJson = raw,
            payload = payload,
            syncedAtEpochMillis = syncedAt,
        )
    }

    fun clear(studentId: Long) {
        settings.remove(rawKey(studentId))
        settings.remove(syncTimeKey(studentId))
    }

    private fun rawKey(studentId: Long): String = "noted.cache.notes.$studentId"
    private fun syncTimeKey(studentId: Long): String = "noted.cache.notes.ts.$studentId"
}
