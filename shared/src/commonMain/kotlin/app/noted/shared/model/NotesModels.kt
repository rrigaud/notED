package app.noted.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class NotesRequest(
    val anneeScolaire: String = "",
)

@Serializable
data class NotesPayloadDto(
    val periodes: List<PeriodDto> = emptyList(),
    val notes: List<GradeDto> = emptyList(),
    val parametrage: NotesSettingsDto? = null,
)

@Serializable
data class PeriodDto(
    val idPeriode: String = "",
    val codePeriode: String = "",
    val periode: String = "",
    val annuel: Boolean = false,
    val dateDebut: String = "",
    val dateFin: String = "",
    val ensembleMatieres: EnsembleMatieresDto? = null,
)

@Serializable
data class EnsembleMatieresDto(
    val dateCalcul: String = "",
    val moyenneGenerale: String = "",
    val moyenneClasse: String = "",
    val moyenneMin: String = "",
    val moyenneMax: String = "",
    val disciplines: List<DisciplineDto> = emptyList(),
)

@Serializable
data class DisciplineDto(
    val id: Long = 0,
    val codeMatiere: String = "",
    val codeSousMatiere: String = "",
    val discipline: String = "",
    val moyenne: String = "",
    val moyenneClasse: String = "",
    val moyenneMin: String = "",
    val moyenneMax: String = "",
    val coef: Double = 1.0,
    val rang: Int = 0,
    val groupeMatiere: Boolean = false,
    val idGroupeMatiere: Long = 0,
    val option: Int = 0,
    val sousMatiere: Boolean = false,
    val sMatiereCodeS: String = "",
    val professeurs: List<TeacherDto> = emptyList(),
)

@Serializable
data class TeacherDto(
    val id: Long = 0,
    val nom: String = "",
)

@Serializable
data class GradeDto(
    val id: Long = 0,
    val devoir: String = "",
    val codePeriode: String = "",
    val codeMatiere: String = "",
    val libelleMatiere: String = "",
    val codeSousMatiere: String = "",
    val typeDevoir: String = "",
    val enLettre: Boolean = false,
    val coef: String = "1",
    val noteSur: String = "20",
    val valeur: String = "",
    val nonSignificatif: Boolean = false,
    val date: String = "",
    val dateSaisie: String = "",
    val valeurisee: Boolean = false,
    val moyenneClasse: String = "",
    val minClasse: String = "",
    val maxClasse: String = "",
    val commentaire: String = "",
)

@Serializable
data class NotesSettingsDto(
    val couleurNotation: Boolean = true,
    val libelleDevoir: Boolean = true,
    val coefficientNote: Boolean = true,
    val notePositive: Boolean = false,
    val noteNegative: Boolean = false,
    val moyenneGenerale: Boolean = true,
    val moyenneClasse: Boolean = true,
    val moyenneMin: Boolean = true,
    val moyenneMax: Boolean = true,
)
