package app.noted.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class TimetableSlot(
    val id: String,
    val subjectCode: String = "",
    val subjectName: String = "",
    val teacherName: String = "",
    val room: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val isCancelled: Boolean = false,
    val isModified: Boolean = false,
    val isExempt: Boolean = false,
    val typeCours: String = "COURS",
    val colorHex: String = "",
    val text: String = "",
)

@Serializable
data class TimetablePayload(
    val dateDebut: String,
    val dateFin: String,
    val slots: List<TimetableSlot> = emptyList(),
    val rawDetailKeys: List<String> = emptyList(),
)
