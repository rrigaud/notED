package app.noted.shared.api

import app.noted.shared.NotEdConfig
import app.noted.shared.domain.Base64Codec
import app.noted.shared.model.ApiEnvelope
import app.noted.shared.model.DoubleAuthAnswerRequest
import app.noted.shared.model.DoubleAuthAnswerResponse
import app.noted.shared.model.DoubleAuthChallenge
import app.noted.shared.model.DoubleAuthFactor
import app.noted.shared.model.DoubleAuthQuestionDto
import app.noted.shared.model.LoginData
import app.noted.shared.model.LoginRequest
import app.noted.shared.model.LoginResult
import app.noted.shared.model.NotesPayloadDto
import app.noted.shared.model.NotesRequest
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TrustedDeviceTokens
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.contentType
import io.ktor.http.formUrlEncode
import io.ktor.http.setCookie
import kotlinx.serialization.json.Json

class EcoleDirecteApiException(
    val code: Int,
    override val message: String,
) : Exception(message)

/**
 * Client réseau pour l'API EcoleDirecte v3.
 *
 * Prend en charge :
 * - le flux préalable `gtk=1` -> cookie `gtk` -> header `X-Gtk`,
 * - la double authentification QCM encodée en Base64 (code retour `250`),
 * - les comptes Élève (`typeCompte == "E"`) et Famille/Parent (`"1"` ou `"2"`).
 */
class EcoleDirecteApi(
    private val httpClient: HttpClient = createPlatformHttpClient(),
    private val json: Json = NotEdConfig.json,
    private val userAgent: String = EcoleDirecteEndpoints.DEFAULT_USER_AGENT,
    private val apiVersion: String = EcoleDirecteEndpoints.DEFAULT_API_VERSION,
) {
    private var gtkToken: String? = null
    private var cookieHeader: String? = null

    /**
     * Récupère le jeton GTK requis par EcoleDirecte avant un `login.awp`.
     */
    suspend fun fetchGtkCookie(): String? {
        val response = httpClient.get(EcoleDirecteEndpoints.gtkUrl(apiVersion)) {
            header(HttpHeaders.UserAgent, userAgent)
        }
        val cookies = response.setCookie()
        val gtkCookie = cookies.firstOrNull { it.name.equals("gtk", ignoreCase = true) }?.value
        if (!gtkCookie.isNullOrBlank()) {
            gtkToken = gtkCookie
            cookieHeader = cookies.joinToString("; ") { "${it.name}=${it.value}" }
        }
        return gtkToken
    }

    /**
     * Authentifie l'utilisateur et déclenche automatiquement la récupération du QCM si code `250`.
     */
    suspend fun login(
        identifier: String,
        password: String,
        uuid: String = "",
        trustedTokens: TrustedDeviceTokens? = null,
    ): LoginResult {
        if (gtkToken.isNullOrBlank()) {
            runCatching { fetchGtkCookie() }
        }

        val payload = LoginRequest(
            identifiant = identifier,
            motdepasse = password,
            isRelogin = false,
            uuid = uuid,
            fa = trustedTokens?.let { listOf(DoubleAuthFactor(cn = it.cn, cv = it.cv)) },
        )
        val rawBody = postForm(
            url = EcoleDirecteEndpoints.loginUrl(apiVersion),
            dataJson = json.encodeToString(LoginRequest.serializer(), payload),
            includeGtk = true,
        )

        val envelope = json.decodeFromString<ApiEnvelope<LoginData>>(rawBody)
        return when (envelope.code) {
            200 -> {
                val accounts = envelope.data?.accounts.orEmpty()
                val primary = accounts.firstOrNull()
                    ?: return LoginResult.Failure(200, "Aucun compte trouvé dans la réponse.")
                val students = extractStudents(accounts)
                LoginResult.Authenticated(
                    token = envelope.token,
                    accountType = primary.typeCompte,
                    students = students,
                )
            }

            250 -> {
                val tempToken = envelope.token
                val challenge = fetchDoubleAuthChallenge(tempToken)
                LoginResult.RequiresDoubleAuth(
                    sessionToken = tempToken,
                    challenge = challenge,
                )
            }

            else -> LoginResult.Failure(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
    }

    /**
     * Récupère et décode en UTF-8 la question QCM et ses propositions (endpoint `doubleauth.awp?verbe=get`).
     */
    suspend fun fetchDoubleAuthChallenge(token: String): DoubleAuthChallenge {
        val rawBody = postForm(
            url = EcoleDirecteEndpoints.DOUBLE_AUTH_GET_URL,
            dataJson = "{}",
            token = token,
            includeGtk = true,
        )
        val envelope = json.decodeFromString<ApiEnvelope<DoubleAuthQuestionDto>>(rawBody)
        if (envelope.code != 200 || envelope.data == null) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        return DoubleAuthChallenge(
            question = Base64Codec.decodeUtf8(envelope.data.question),
            propositions = envelope.data.propositions.map { Base64Codec.decodeUtf8(it) },
        )
    }

    /**
     * Envoie la réponse choisie (encodée en Base64) pour obtenir les jetons de confiance `cn` et `cv`.
     */
    suspend fun submitDoubleAuthAnswer(
        token: String,
        selectedProposition: String,
    ): TrustedDeviceTokens {
        val request = DoubleAuthAnswerRequest(
            choix = Base64Codec.encodeUtf8(selectedProposition),
        )
        val rawBody = postForm(
            url = EcoleDirecteEndpoints.DOUBLE_AUTH_POST_URL,
            dataJson = json.encodeToString(DoubleAuthAnswerRequest.serializer(), request),
            token = token,
            includeGtk = true,
        )
        val envelope = json.decodeFromString<ApiEnvelope<DoubleAuthAnswerResponse>>(rawBody)
        val data = envelope.data
        if (envelope.code != 200 || data == null || data.cn.isBlank() || data.cv.isBlank()) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        return TrustedDeviceTokens(cn = data.cn, cv = data.cv)
    }

    /**
     * Récupère les notes brutes (JSON) et désérialisées pour un élève donné.
     */
    suspend fun fetchNotes(
        token: String,
        studentId: Long,
        schoolYear: String = "",
    ): Pair<String, NotesPayloadDto> {
        val request = NotesRequest(anneeScolaire = schoolYear)
        val rawBody = postForm(
            url = EcoleDirecteEndpoints.notesUrl(studentId),
            dataJson = json.encodeToString(NotesRequest.serializer(), request),
            token = token,
            includeGtk = false,
        )
        val envelope = json.decodeFromString<ApiEnvelope<NotesPayloadDto>>(rawBody)
        if (envelope.code != 200 || envelope.data == null) {
            throw EcoleDirecteApiException(
                code = envelope.code,
                message = mapErrorMessage(envelope.code, envelope.message),
            )
        }
        return rawBody to envelope.data
    }

    /**
     * Extrait la liste normalisée des élèves pour un compte Élève (`"E"`) ou Famille (`"1"`, `"2"`).
     */
    internal fun extractStudents(
        accounts: List<app.noted.shared.model.AccountDto>,
    ): List<StudentSummary> {
        val result = mutableListOf<StudentSummary>()
        for (account in accounts) {
            when (account.typeCompte) {
                "E" -> result += StudentSummary(
                    id = account.id,
                    firstName = account.prenom,
                    lastName = account.nom,
                    className = account.profile?.classe?.libelle.orEmpty(),
                    schoolName = account.nomEtablissement,
                )

                "1", "2" -> {
                    val children = account.profile?.eleves.orEmpty()
                    for (child in children) {
                        result += StudentSummary(
                            id = child.id,
                            firstName = child.prenom,
                            lastName = child.nom,
                            className = child.classe?.libelle.orEmpty(),
                            schoolName = child.nomEtablissement.ifBlank { account.nomEtablissement },
                        )
                    }
                }
            }
        }
        return result
    }

    private suspend fun postForm(
        url: String,
        dataJson: String,
        token: String? = null,
        includeGtk: Boolean = false,
    ): String {
        val formBody = Parameters.build {
            append("data", dataJson)
        }.formUrlEncode()

        val response: HttpResponse = httpClient.post(url) {
            header(HttpHeaders.UserAgent, userAgent)
            contentType(ContentType.Application.FormUrlEncoded)
            if (!token.isNullOrBlank()) {
                header("X-Token", token)
            }
            if (includeGtk) {
                gtkToken?.let { header("X-Gtk", it) }
                cookieHeader?.let { header(HttpHeaders.Cookie, it) }
            }
            setBody(formBody)
        }
        return response.bodyAsText()
    }

    private fun mapErrorMessage(code: Int, serverMessage: String): String =
        when (code) {
            505 -> "Identifiant ou mot de passe incorrect."
            517 -> "Version de l'API EcoleDirecte obsolète (code 517). Une mise à jour est nécessaire."
            520, 525 -> "Session expirée. Veuillez vous reconnecter."
            else -> serverMessage.ifBlank { "Erreur EcoleDirecte (code $code)." }
        }
}
