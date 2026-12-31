package app.noted.shared.storage

import app.noted.shared.NotEdConfig
import app.noted.shared.model.TimetablePayload
import app.noted.shared.model.TimetableSlot
import com.russhwolf.settings.Settings
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class TimetableChangeKind {
    CANCELLED,
    MODIFIED,
    ADDED,
    REMOVED,
    EXEMPT,
}

@Serializable
data class TimetableChange(
    val id: String,
    val matchKey: String = "",
    val date: String,
    val timeLabel: String = "",
    val subjectCode: String = "",
    val subjectName: String = "",
    val description: String,
    val kind: TimetableChangeKind,
)

/**
 * Conserve localement le dernier snapshot d'EDT par élève et par semaine,
 * ainsi que les changements silencieux détectés par diff entre deux synchronisations.
 */
class TimetableSnapshotStore(
    private val settings: Settings,
    private val json: Json = NotEdConfig.json,
) {
    fun loadSnapshot(studentId: Long, mondayIso: String): TimetablePayload? {
        val raw = settings.getStringOrNull(snapshotKey(studentId, mondayIso)) ?: return null
        return runCatching { json.decodeFromString<TimetablePayload>(raw) }.getOrNull()
    }

    fun loadDiffs(studentId: Long, mondayIso: String): List<TimetableChange> {
        val raw = settings.getStringOrNull(diffKey(studentId, mondayIso)) ?: return emptyList()
        return runCatching { json.decodeFromString<List<TimetableChange>>(raw) }.getOrDefault(emptyList())
    }

    /**
     * Enregistre le nouveau snapshot de la semaine, calcule le diff avec le précédent
     * et retourne les changements détectés (persistés pour survivre aux rafraîchissements suivants).
     */
    fun recordAndDiff(
        studentId: Long,
        mondayIso: String,
        newPayload: TimetablePayload,
    ): List<TimetableChange> {
        val previous = loadSnapshot(studentId, mondayIso)
        saveSnapshot(studentId, mondayIso, newPayload)

        if (previous == null) {
            return loadDiffs(studentId, mondayIso)
        }

        val existing = loadDiffs(studentId, mondayIso)
        val fresh = diffPayloads(previous, newPayload)

        val currentKeys = newPayload.slots.map { slotMatchKey(it, newPayload.slots) }.toSet()
        // Retire un éventuel "Cours supprimé" si le créneau est réapparu entre-temps.
        val cleanedExisting = existing.filterNot { it.kind == TimetableChangeKind.REMOVED && it.matchKey in currentKeys }

        val mergedByKey = linkedMapOf<String, TimetableChange>()
        cleanedExisting.forEach { mergedByKey[it.matchKey.ifBlank { it.id }] = it }
        fresh.forEach { mergedByKey[it.matchKey.ifBlank { it.id }] = it }

        val merged = mergedByKey.values.toList()
        saveDiffs(studentId, mondayIso, merged)
        return merged
    }

    private fun saveSnapshot(studentId: Long, mondayIso: String, payload: TimetablePayload) {
        val encoded = runCatching { json.encodeToString(payload) }.getOrNull() ?: return
        settings.putString(snapshotKey(studentId, mondayIso), encoded)
    }

    private fun saveDiffs(studentId: Long, mondayIso: String, diffs: List<TimetableChange>) {
        val encoded = runCatching { json.encodeToString(diffs) }.getOrNull() ?: return
        settings.putString(diffKey(studentId, mondayIso), encoded)
    }

    private fun snapshotKey(studentId: Long, mondayIso: String): String =
        "noted.cache.edt.$studentId.$mondayIso"

    private fun diffKey(studentId: Long, mondayIso: String): String =
        "noted.cache.edt.diff.$studentId.$mondayIso"

    companion object {
        private val genericLabels = setOf("EVENEMENT", "CONGE", "CONGES", "FERIE", "VACANCE", "VACANCES", "COURS", "AUTRE")

        fun buildUpcomingChanges(
            weekPayloads: Map<String, TimetablePayload>,
            diffsByWeek: Map<String, List<TimetableChange>>,
            todayIso: String,
            limit: Int = 3,
        ): List<TimetableChange> {
            val result = linkedMapOf<String, TimetableChange>()

            val sortedWeeks = (weekPayloads.keys + diffsByWeek.keys).toSortedSet()
            for (weekKey in sortedWeeks) {
                val payload = weekPayloads[weekKey]
                val diffs = diffsByWeek[weekKey].orEmpty()
                val diffByMatchKey = diffs.associateBy { it.matchKey.ifBlank { it.id } }

                if (payload != null) {
                    val slots = payload.slots
                    for (slot in slots) {
                        val date = slot.startDate.take(10)
                        if (date.length != 10 || date < todayIso) continue
                        if (isGenericEvent(slot) && !slot.isCancelled && !slot.isModified) continue

                        val time = extractTime(slot.startDate)
                        val matchKey = slotMatchKey(slot, slots)
                        val diff = diffByMatchKey[matchKey]

                        when {
                            slot.isCancelled -> {
                                result[matchKey] = TimetableChange(
                                    id = "api_cancel_${slot.id}",
                                    matchKey = matchKey,
                                    date = date,
                                    timeLabel = time,
                                    subjectCode = slot.subjectCode,
                                    subjectName = slot.subjectName,
                                    description = "Cours annulé",
                                    kind = TimetableChangeKind.CANCELLED,
                                )
                            }
                            diff != null && diff.kind != TimetableChangeKind.REMOVED -> {
                                result[matchKey] = diff.copy(
                                    date = date,
                                    timeLabel = time,
                                    subjectCode = slot.subjectCode.ifBlank { diff.subjectCode },
                                    subjectName = slot.subjectName.ifBlank { diff.subjectName },
                                )
                            }
                            slot.isModified -> {
                                result[matchKey] = TimetableChange(
                                    id = "api_mod_${slot.id}",
                                    matchKey = matchKey,
                                    date = date,
                                    timeLabel = time,
                                    subjectCode = slot.subjectCode,
                                    subjectName = slot.subjectName,
                                    description = "Cours modifié",
                                    kind = TimetableChangeKind.MODIFIED,
                                )
                            }
                            slot.isExempt -> {
                                result[matchKey] = TimetableChange(
                                    id = "api_exempt_${slot.id}",
                                    matchKey = matchKey,
                                    date = date,
                                    timeLabel = time,
                                    subjectCode = slot.subjectCode,
                                    subjectName = slot.subjectName,
                                    description = "Dispensé",
                                    kind = TimetableChangeKind.EXEMPT,
                                )
                            }
                        }
                    }
                }

                // Inclut les créneaux supprimés silencieusement entre deux snapshots.
                for (diff in diffs) {
                    if (diff.kind == TimetableChangeKind.REMOVED && diff.date >= todayIso) {
                        val key = diff.matchKey.ifBlank { diff.id }
                        if (!result.containsKey(key)) {
                            result[key] = diff
                        }
                    }
                }
            }

            return result.values
                .sortedWith(compareBy<TimetableChange> { it.date }.thenBy { it.timeLabel }.thenBy { it.subjectCode })
                .take(limit)
        }

        internal fun diffPayloads(
            previous: TimetablePayload,
            current: TimetablePayload,
        ): List<TimetableChange> {
            val prevMap = previous.slots
                .filterNot { isGenericEvent(it) }
                .associateBy { slotMatchKey(it, previous.slots) }
            val currMap = current.slots
                .filterNot { isGenericEvent(it) }
                .associateBy { slotMatchKey(it, current.slots) }

            val changes = mutableListOf<TimetableChange>()

            for ((key, newSlot) in currMap) {
                val oldSlot = prevMap[key]
                val date = newSlot.startDate.take(10)
                val time = extractTime(newSlot.startDate)

                if (oldSlot == null) {
                    changes += TimetableChange(
                        id = "diff_add_${newSlot.id}",
                        matchKey = key,
                        date = date,
                        timeLabel = time,
                        subjectCode = newSlot.subjectCode,
                        subjectName = newSlot.subjectName,
                        description = if (time.isNotBlank()) "Nouveau cours ($time)" else "Nouveau cours",
                        kind = TimetableChangeKind.ADDED,
                    )
                    continue
                }

                val reasons = mutableListOf<String>()
                if (newSlot.isCancelled && !oldSlot.isCancelled) {
                    changes += TimetableChange(
                        id = "diff_cancel_${newSlot.id}",
                        matchKey = key,
                        date = date,
                        timeLabel = time,
                        subjectCode = newSlot.subjectCode,
                        subjectName = newSlot.subjectName,
                        description = "Cours annulé",
                        kind = TimetableChangeKind.CANCELLED,
                    )
                    continue
                }

                val oldStart = extractTime(oldSlot.startDate)
                val oldEnd = extractTime(oldSlot.endDate)
                val newEnd = extractTime(newSlot.endDate)
                if (oldStart.isNotBlank() && time.isNotBlank() && (oldStart != time || oldEnd != newEnd)) {
                    reasons += "$oldStart → $time"
                }

                val oldRoom = oldSlot.room.trim()
                val newRoom = newSlot.room.trim()
                if (oldRoom != newRoom && (oldRoom.isNotBlank() || newRoom.isNotBlank())) {
                    reasons += when {
                        oldRoom.isNotBlank() && newRoom.isNotBlank() -> "$oldRoom → $newRoom"
                        newRoom.isNotBlank() -> "Salle $newRoom"
                        else -> "Salle retirée"
                    }
                }

                val oldTeacher = oldSlot.teacherName.trim()
                val newTeacher = newSlot.teacherName.trim()
                if (oldTeacher != newTeacher && oldTeacher.isNotBlank() && newTeacher.isNotBlank()) {
                    reasons += "Prof : $newTeacher"
                }

                if (oldSlot.subjectName != newSlot.subjectName && oldSlot.subjectCode != newSlot.subjectCode && newSlot.subjectName.isNotBlank()) {
                    reasons += "Remplacé par ${newSlot.subjectName}"
                }

                if (reasons.isNotEmpty()) {
                    changes += TimetableChange(
                        id = "diff_mod_${newSlot.id}",
                        matchKey = key,
                        date = date,
                        timeLabel = time,
                        subjectCode = newSlot.subjectCode,
                        subjectName = newSlot.subjectName,
                        description = reasons.joinToString(" · "),
                        kind = TimetableChangeKind.MODIFIED,
                    )
                }
            }

            for ((key, oldSlot) in prevMap) {
                if (key !in currMap) {
                    val date = oldSlot.startDate.take(10)
                    val time = extractTime(oldSlot.startDate)
                    changes += TimetableChange(
                        id = "diff_rem_${oldSlot.id}",
                        matchKey = key,
                        date = date,
                        timeLabel = time,
                        subjectCode = oldSlot.subjectCode,
                        subjectName = oldSlot.subjectName,
                        description = if (time.isNotBlank()) "Cours supprimé ($time)" else "Cours supprimé",
                        kind = TimetableChangeKind.REMOVED,
                    )
                }
            }

            return changes
        }

        private fun slotMatchKey(slot: TimetableSlot, allWeekSlots: List<TimetableSlot>): String {
            val prefix = slot.id.substringBeforeLast('_', missingDelimiterValue = "")
            if (prefix.isNotBlank() && prefix.all { it.isDigit() }) {
                val numericKey = "id:$prefix"
                val count = allWeekSlots.count {
                    it.id.substringBeforeLast('_', missingDelimiterValue = "") == prefix
                }
                if (count == 1) return numericKey
            }
            return "fb:${slot.startDate.take(10)}_${slot.subjectCode}_${extractTime(slot.startDate)}"
        }

        private fun extractTime(rawDateTime: String): String =
            rawDateTime.substringAfter(' ', missingDelimiterValue = "").trim().take(5)

        private fun isGenericEvent(slot: TimetableSlot): Boolean {
            val type = slot.typeCours.trim().uppercase()
            val code = slot.subjectCode.trim().uppercase()
            if (type in genericLabels && type != "COURS") return true
            if (code in genericLabels && slot.teacherName.isBlank() && slot.room.isBlank()) return true
            return false
        }
    }
}
