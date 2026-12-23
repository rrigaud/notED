package app.noted.shared.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encodage/décodage Base64 UTF-8 multiplateforme pour la double authentification QCM.
 */
@OptIn(ExperimentalEncodingApi::class)
object Base64Codec {
    fun decodeUtf8(encoded: String): String {
        val cleaned = encoded.trim()
        if (cleaned.isEmpty()) return ""
        return Base64.decode(cleaned).decodeToString()
    }

    fun encodeUtf8(plainText: String): String =
        Base64.encode(plainText.encodeToByteArray())
}
