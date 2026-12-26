package app.noted.shared.domain

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encodage/décodage Base64 UTF-8 multiplateforme pour la double authentification QCM.
 */
@OptIn(ExperimentalEncodingApi::class)
object Base64Codec {
    fun decodeUtf8(encoded: String): String {
        val cleaned = encoded.filterNot { it == '\n' || it == '\r' || it == ' ' || it == '\t' }
        if (cleaned.isEmpty()) return ""
        val padded = when (cleaned.length % 4) {
            2 -> "$cleaned=="
            3 -> "$cleaned="
            else -> cleaned
        }
        return Base64.decode(padded).decodeToString()
    }

    fun encodeUtf8(plainText: String): String =
        Base64.encode(plainText.encodeToByteArray())
}
