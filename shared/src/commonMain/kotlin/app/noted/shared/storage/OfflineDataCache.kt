package app.noted.shared.storage

import app.noted.shared.NotEdConfig
import app.noted.shared.model.HomeworkPayload
import app.noted.shared.model.MessagesPayload
import com.russhwolf.settings.Settings
import kotlinx.serialization.json.Json

/**
 * Cache hors ligne persistant par élève pour les **Devoirs** et les **Messages**
 * (complète [OfflineNotesCache] et `TimetableSnapshotStore` pour un switch
 * multi-élèves instantané sans re-télécharger à chaque changement d'enfant).
 */
class OfflineDataCache(
    private val settings: Settings,
    private val json: Json = NotEdConfig.json,
) {
    fun saveHomework(studentId: Long, payload: HomeworkPayload) {
        val raw = runCatching { json.encodeToString(HomeworkPayload.serializer(), payload) }.getOrNull() ?: return
        settings.putString(homeworkKey(studentId), raw)
    }

    fun loadHomework(studentId: Long): HomeworkPayload? {
        val raw = settings.getStringOrNull(homeworkKey(studentId)) ?: return null
        return runCatching { json.decodeFromString(HomeworkPayload.serializer(), raw) }.getOrNull()
    }

    fun saveMessages(studentId: Long, payload: MessagesPayload) {
        if (payload.folderType != "received" || payload.folderId != 0L) return
        val raw = runCatching { json.encodeToString(MessagesPayload.serializer(), payload) }.getOrNull() ?: return
        settings.putString(messagesKey(studentId), raw)
    }

    fun loadMessages(studentId: Long): MessagesPayload? {
        val raw = settings.getStringOrNull(messagesKey(studentId)) ?: return null
        return runCatching { json.decodeFromString(MessagesPayload.serializer(), raw) }.getOrNull()
    }

    fun clearStudent(studentId: Long) {
        settings.remove(homeworkKey(studentId))
        settings.remove(messagesKey(studentId))
    }

    private fun homeworkKey(studentId: Long): String = "noted.cache.homework.$studentId"
    private fun messagesKey(studentId: Long): String = "noted.cache.messages.inbox.$studentId"
}
