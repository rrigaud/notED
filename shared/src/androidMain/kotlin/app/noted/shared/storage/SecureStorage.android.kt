package app.noted.shared.storage

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import app.noted.shared.NotEdAndroidContext
import com.russhwolf.settings.Settings
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stockage sécurisé Android basé directement sur **Android Keystore (AES-256-GCM)**
 * + `SharedPreferences` standard (sans `EncryptedSharedPreferences` déprécié).
 *
 * Les valeurs sont chiffrées avec une clé matérielle non exportable et préfixées par
 * leur IV Base64 (`v1:<iv>:<ciphertext>`). Les données ne sont jamais incluses dans Auto Backup.
 */
private class KeystoreSettings(
    private val prefs: SharedPreferences,
    private val keyAlias: String,
) : Settings {

    private val lock = Any()

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String = synchronized(lock) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val encrypted = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        "$PREFIX$iv:$encrypted"
    }

    private fun decrypt(stored: String): String? = synchronized(lock) {
        if (!stored.startsWith(PREFIX)) return null
        val parts = stored.removePrefix(PREFIX).split(":", limit = 2)
        if (parts.size != 2) return null
        runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val data = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        }.getOrNull()
    }

    override val keys: Set<String>
        get() = prefs.all.keys

    override val size: Int
        get() = prefs.all.size

    override fun clear() {
        prefs.edit().clear().apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    override fun hasKey(key: String): Boolean = prefs.contains(key)

    override fun putInt(key: String, value: Int) = putString(key, value.toString())
    override fun getInt(key: String, defaultValue: Int): Int = getStringOrNull(key)?.toIntOrNull() ?: defaultValue
    override fun getIntOrNull(key: String): Int? = getStringOrNull(key)?.toIntOrNull()

    override fun putLong(key: String, value: Long) = putString(key, value.toString())
    override fun getLong(key: String, defaultValue: Long): Long = getStringOrNull(key)?.toLongOrNull() ?: defaultValue
    override fun getLongOrNull(key: String): Long? = getStringOrNull(key)?.toLongOrNull()

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, encrypt(value)).apply()
    }

    override fun getString(key: String, defaultValue: String): String = getStringOrNull(key) ?: defaultValue

    override fun getStringOrNull(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        return decrypt(raw) ?: run {
            // Entrée corrompue ou clé réinitialisée : nettoyage silencieux
            prefs.edit().remove(key).apply()
            null
        }
    }

    override fun putFloat(key: String, value: Float) = putString(key, value.toString())
    override fun getFloat(key: String, defaultValue: Float): Float = getStringOrNull(key)?.toFloatOrNull() ?: defaultValue
    override fun getFloatOrNull(key: String): Float? = getStringOrNull(key)?.toFloatOrNull()

    override fun putDouble(key: String, value: Double) = putString(key, value.toString())
    override fun getDouble(key: String, defaultValue: Double): Double = getStringOrNull(key)?.toDoubleOrNull() ?: defaultValue
    override fun getDoubleOrNull(key: String): Double? = getStringOrNull(key)?.toDoubleOrNull()

    override fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = getStringOrNull(key)?.toBooleanStrictOrNull() ?: defaultValue
    override fun getBooleanOrNull(key: String): Boolean? = getStringOrNull(key)?.toBooleanStrictOrNull()

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val PREFIX = "v1:"
    }
}

actual fun createPlatformSecureSettings(serviceName: String): Settings {
    val context = NotEdAndroidContext.requireContext()
    val safeName = serviceName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    val prefs = context.getSharedPreferences("noted_secure_$safeName", Context.MODE_PRIVATE)
    return KeystoreSettings(
        prefs = prefs,
        keyAlias = "noted_aes_$safeName",
    )
}
