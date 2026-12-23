package app.noted.shared.repository

import app.noted.shared.api.EcoleDirecteApi
import app.noted.shared.demo.DemoProfileProvider
import app.noted.shared.domain.Anonymizer
import app.noted.shared.model.LoginResult
import app.noted.shared.model.StudentSummary
import app.noted.shared.model.TrustedDeviceTokens
import app.noted.shared.storage.CachedNotesEntry
import app.noted.shared.storage.OfflineNotesCache
import app.noted.shared.storage.SecureStorage

/**
 * Façade principale consommée par SwiftUI (`/iosApp`) et plus tard Jetpack Compose (`/androidApp`).
 */
class NotEdRepository(
    private val api: EcoleDirecteApi,
    private val secureStorage: SecureStorage,
    private val offlineCache: OfflineNotesCache,
) {
    private var currentToken: String? = secureStorage.getAuthToken()
    private var pendingIdentifier: String? = null
    private var pendingPassword: String? = null
    private var pendingDoubleAuthToken: String? = null

    suspend fun login(identifier: String, password: String): LoginResult {
        pendingIdentifier = identifier
        pendingPassword = password
        val trustedTokens = secureStorage.getTrustedDeviceTokens(identifier)
        val deviceUuid = secureStorage.getDeviceUuid().orEmpty()

        val result = api.login(
            identifier = identifier,
            password = password,
            uuid = deviceUuid,
            trustedTokens = trustedTokens,
        )

        when (result) {
            is LoginResult.Authenticated -> {
                currentToken = result.token
                secureStorage.saveAuthToken(result.token)
                secureStorage.saveCredentials(identifier, password)
            }

            is LoginResult.RequiresDoubleAuth -> {
                pendingDoubleAuthToken = result.sessionToken
            }

            is LoginResult.Failure -> Unit
        }
        return result
    }

    suspend fun confirmDoubleAuthAndLogin(selectedProposition: String): LoginResult {
        val tempToken = pendingDoubleAuthToken
            ?: return LoginResult.Failure(0, "Aucune vérification QCM en cours.")
        val identifier = pendingIdentifier ?: secureStorage.getIdentifier()
            ?: return LoginResult.Failure(0, "Identifiant manquant.")
        val password = pendingPassword ?: secureStorage.getPassword()
            ?: return LoginResult.Failure(0, "Mot de passe manquant.")

        val tokens: TrustedDeviceTokens = api.submitDoubleAuthAnswer(
            token = tempToken,
            selectedProposition = selectedProposition,
        )
        secureStorage.saveTrustedDeviceTokens(identifier, tokens)
        pendingDoubleAuthToken = null
        return login(identifier, password)
    }

    suspend fun fetchNotes(
        studentId: Long,
        nowEpochMillis: Long,
    ): CachedNotesEntry {
        val token = currentToken ?: secureStorage.getAuthToken()
            ?: return offlineCache.load(studentId)
                ?: throw IllegalStateException("Aucune session active ni cache hors ligne disponible.")

        val (rawJson, payload) = api.fetchNotes(token = token, studentId = studentId)
        offlineCache.save(studentId = studentId, rawJson = rawJson, syncedAtEpochMillis = nowEpochMillis)
        return CachedNotesEntry(
            rawJson = rawJson,
            payload = payload,
            syncedAtEpochMillis = nowEpochMillis,
        )
    }

    fun loadCachedNotes(studentId: Long): CachedNotesEntry? =
        offlineCache.load(studentId)

    fun loadDemoNotes(nowEpochMillis: Long): CachedNotesEntry =
        CachedNotesEntry(
            rawJson = DemoProfileProvider.createRawEnvelopeJson(),
            payload = DemoProfileProvider.createNotesPayload(),
            syncedAtEpochMillis = nowEpochMillis,
        )

    fun exportAnonymizedNotesJson(
        student: StudentSummary,
        rawJson: String? = null,
    ): String {
        val source = rawJson
            ?: offlineCache.load(student.id)?.rawJson
            ?: DemoProfileProvider.createRawEnvelopeJson()
        return Anonymizer.anonymizeNotesJson(
            rawJson = source,
            studentIdToMask = student.id,
            knownNames = listOf(student.firstName, student.lastName),
        )
    }

    fun logout() {
        currentToken = null
        pendingDoubleAuthToken = null
        pendingPassword = null
        secureStorage.clearSession()
    }
}
