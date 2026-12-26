package app.noted.shared.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val identifiant: String,
    val motdepasse: String,
    val isReLogin: Boolean = false,
    val uuid: String = "",
    val fa: List<DoubleAuthFactor>? = null,
)

@Serializable
data class DoubleAuthFactor(
    val cn: String,
    val cv: String,
)

@Serializable
data class LoginData(
    val accounts: List<AccountDto> = emptyList(),
)

@Serializable
data class AccountDto(
    val id: Long = 0,
    val identifiant: String = "",
    val typeCompte: String = "",
    val codeOgec: String = "",
    val nom: String = "",
    val prenom: String = "",
    val email: String = "",
    val nomEtablissement: String = "",
    val profile: AccountProfileDto? = null,
)

@Serializable
data class AccountProfileDto(
    val nom: String = "",
    val prenom: String = "",
    val photo: String = "",
    val classe: StudentClassDto? = null,
    val eleves: List<StudentDto> = emptyList(),
)

@Serializable
data class StudentDto(
    val id: Long = 0,
    val prenom: String = "",
    val nom: String = "",
    val classe: StudentClassDto? = null,
    val nomEtablissement: String = "",
    val photo: String = "",
)

@Serializable
data class StudentClassDto(
    val id: Long = 0,
    val code: String = "",
    val libelle: String = "",
)

@Serializable
data class DoubleAuthQuestionDto(
    val question: String = "",
    val propositions: List<String> = emptyList(),
)

@Serializable
data class DoubleAuthAnswerRequest(
    val choix: String,
)

@Serializable
data class DoubleAuthAnswerResponse(
    val cn: String = "",
    val cv: String = "",
)

/**
 * Jetons d'appareil de confiance délivrés après validation du QCM.
 */
@Serializable
data class TrustedDeviceTokens(
    val cn: String,
    val cv: String,
)

/**
 * Question QCM décodée en UTF-8, prête à être affichée par l'interface native.
 */
data class DoubleAuthChallenge(
    val question: String,
    val propositions: List<String>,
    val rawPropositions: List<String> = emptyList(),
)

/**
 * Identité d'un élève sélectionnable (compte Élève unique ou enfant d'un compte Famille).
 */
@Serializable
data class StudentSummary(
    val id: Long,
    val firstName: String,
    val lastName: String,
    val className: String = "",
    val classCode: String = "",
    val schoolName: String = "",
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Métadonnées de session persistées dans le Keychain pour rouvrir l'app sans ressaisir ses identifiants.
 */
@Serializable
data class StoredSession(
    val accountId: Long = 0L,
    val accountType: String,
    val accountName: String = "",
    val students: List<StudentSummary> = emptyList(),
    val selectedStudentId: Long? = null,
) {
    val isFamilyAccount: Boolean
        get() = accountType == "1" || accountType == "2"
}

/**
 * Résultat typé de la tentative de connexion (simple et idiomatique côté Swift via SKIE).
 */
sealed interface LoginResult {
    data class Authenticated(
        val token: String,
        val accountId: Long = 0L,
        val accountType: String,
        val accountName: String = "",
        val students: List<StudentSummary>,
    ) : LoginResult

    data class RequiresDoubleAuth(
        val sessionToken: String,
        val challenge: DoubleAuthChallenge,
    ) : LoginResult

    data class Failure(
        val code: Int,
        val message: String,
    ) : LoginResult
}
