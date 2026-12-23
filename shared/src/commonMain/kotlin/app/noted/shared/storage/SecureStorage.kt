package app.noted.shared.storage

import app.noted.shared.NotEdConfig
import app.noted.shared.model.StoredSession
import app.noted.shared.model.TrustedDeviceTokens
import com.russhwolf.settings.Settings
import kotlinx.serialization.json.Json

/**
 * Abstraction du stockage sécurisé (Keychain sur iOS, Keystore sur Android)
 * alimentée par `multiplatform-settings`.
 */
class SecureStorage(
    private val settings: Settings,
    private val json: Json = NotEdConfig.json,
) {
    fun saveCredentials(identifier: String, password: String) {
        settings.putString(KEY_IDENTIFIER, identifier)
        settings.putString(KEY_PASSWORD, password)
    }

    fun getIdentifier(): String? = settings.getStringOrNull(KEY_IDENTIFIER)

    fun getPassword(): String? = settings.getStringOrNull(KEY_PASSWORD)

    fun saveAuthToken(token: String) {
        settings.putString(KEY_AUTH_TOKEN, token)
    }

    fun getAuthToken(): String? = settings.getStringOrNull(KEY_AUTH_TOKEN)

    fun saveTrustedDeviceTokens(identifier: String, tokens: TrustedDeviceTokens) {
        val encoded = json.encodeToString(TrustedDeviceTokens.serializer(), tokens)
        settings.putString(trustedKey(identifier), encoded)
    }

    fun getTrustedDeviceTokens(identifier: String): TrustedDeviceTokens? {
        val raw = settings.getStringOrNull(trustedKey(identifier)) ?: return null
        return runCatching {
            json.decodeFromString(TrustedDeviceTokens.serializer(), raw)
        }.getOrNull()
    }

    fun saveDeviceUuid(uuid: String) {
        settings.putString(KEY_DEVICE_UUID, uuid)
    }

    fun getDeviceUuid(): String? = settings.getStringOrNull(KEY_DEVICE_UUID)

    fun saveSession(session: StoredSession) {
        val encoded = json.encodeToString(StoredSession.serializer(), session)
        settings.putString(KEY_SESSION, encoded)
    }

    fun getSession(): StoredSession? {
        val raw = settings.getStringOrNull(KEY_SESSION) ?: return null
        return runCatching {
            json.decodeFromString(StoredSession.serializer(), raw)
        }.getOrNull()
    }

    fun updateSelectedStudentId(studentId: Long) {
        val existing = getSession() ?: return
        saveSession(existing.copy(selectedStudentId = studentId))
    }

    fun clearSession() {
        settings.remove(KEY_AUTH_TOKEN)
        settings.remove(KEY_PASSWORD)
        settings.remove(KEY_SESSION)
    }

    fun clearAll() {
        settings.clear()
    }

    private fun trustedKey(identifier: String): String = "$KEY_TRUSTED_PREFIX${identifier.trim().lowercase()}"

    private companion object {
        const val KEY_IDENTIFIER = "noted.auth.identifier"
        const val KEY_PASSWORD = "noted.auth.password"
        const val KEY_AUTH_TOKEN = "noted.auth.token"
        const val KEY_SESSION = "noted.auth.session"
        const val KEY_DEVICE_UUID = "noted.device.uuid"
        const val KEY_TRUSTED_PREFIX = "noted.auth.trusted."
    }
}

/**
 * Fabrique de [Settings] sécurisé par plateforme :
 * - iOS : `KeychainSettings`
 * - JVM : stockage mémoire (tests unitaires)
 */
expect fun createPlatformSecureSettings(serviceName: String = "app.noted.client"): Settings
