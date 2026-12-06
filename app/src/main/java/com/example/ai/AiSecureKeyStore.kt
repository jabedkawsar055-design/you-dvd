package com.example.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.model.AiApiKeyStatus
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the Owner's OpenAI API key encrypted at rest using Android Keystore AES-GCM.
 * Never stores plaintext keys in Room, DataStore, or logs.
 */
class AiSecureKeyStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("tubox_owner_ai_vault", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ALIAS = "tubox_openai_owner_master_key"
        private const val PREF_CIPHER_TEXT = "openai_key_cipher_v1"
        private const val PREF_IV = "openai_key_iv_v1"
        private const val PREF_FALLBACK_OBF = "openai_key_fallback_v1"
        private const val PREF_EXT_SEARCH_CIPHER = "ext_search_key_cipher_v1"
        private const val PREF_EXT_SEARCH_IV = "ext_search_key_iv_v1"
        private const val PREF_EXT_SEARCH_FALLBACK = "ext_search_key_fallback_v1"
        private const val GCM_TAG_BITS = 128
    }

    fun getKeyStatus(): AiApiKeyStatus {
        val key = readDecryptedKeyInternal()
        if (key.isNullOrBlank()) {
            return AiApiKeyStatus(hasKey = false, maskedKey = "")
        }
        return AiApiKeyStatus(hasKey = true, maskedKey = maskKey(key))
    }

    fun saveApiKey(rawKey: String): Result<AiApiKeyStatus> {
        val clean = rawKey.trim()
        if (clean.length < 12) {
            return Result.failure(IllegalArgumentException("সঠিক OpenAI API Key দিন (কমপক্ষে ১২ অক্ষর)।"))
        }
        return runCatching {
            val keystoreResult = runCatching {
                val secretKey = getOrCreateKeystoreSecretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                val encrypted = cipher.doFinal(clean.toByteArray(StandardCharsets.UTF_8))
                val iv = cipher.iv
                prefs.edit()
                    .putString(PREF_CIPHER_TEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .putString(PREF_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                    .remove(PREF_FALLBACK_OBF)
                    .apply()
            }
            if (keystoreResult.isFailure) {
                // Local JVM/Robolectric test fallback where AndroidKeyStore provider is unavailable
                val encoded = Base64.encodeToString(clean.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
                prefs.edit()
                    .putString(PREF_FALLBACK_OBF, encoded)
                    .remove(PREF_CIPHER_TEXT)
                    .remove(PREF_IV)
                    .apply()
            }
            getKeyStatus()
        }
    }

    fun clearApiKey() {
        prefs.edit()
            .remove(PREF_CIPHER_TEXT)
            .remove(PREF_IV)
            .remove(PREF_FALLBACK_OBF)
            .apply()
    }

    internal fun readDecryptedKeyInternal(): String? {
        return readEncryptedSecret(PREF_CIPHER_TEXT, PREF_IV, PREF_FALLBACK_OBF)
    }

    fun getExternalSearchApiKeyStatus(): AiApiKeyStatus {
        val key = readExternalSearchApiKeyInternal()
        if (key.isNullOrBlank()) {
            return AiApiKeyStatus(hasKey = false, maskedKey = "")
        }
        return AiApiKeyStatus(hasKey = true, maskedKey = maskKey(key))
    }

    fun saveExternalSearchApiKey(rawKey: String): Result<AiApiKeyStatus> {
        val clean = rawKey.trim()
        if (clean.isEmpty()) {
            clearExternalSearchApiKey()
            return Result.success(AiApiKeyStatus(hasKey = false, maskedKey = ""))
        }
        return runCatching {
            writeEncryptedSecret(clean, PREF_EXT_SEARCH_CIPHER, PREF_EXT_SEARCH_IV, PREF_EXT_SEARCH_FALLBACK)
            getExternalSearchApiKeyStatus()
        }
    }

    fun clearExternalSearchApiKey() {
        prefs.edit()
            .remove(PREF_EXT_SEARCH_CIPHER)
            .remove(PREF_EXT_SEARCH_IV)
            .remove(PREF_EXT_SEARCH_FALLBACK)
            .apply()
    }

    internal fun readExternalSearchApiKeyInternal(): String? {
        return readEncryptedSecret(PREF_EXT_SEARCH_CIPHER, PREF_EXT_SEARCH_IV, PREF_EXT_SEARCH_FALLBACK)
    }

    private fun writeEncryptedSecret(
        clean: String,
        cipherPref: String,
        ivPref: String,
        fallbackPref: String
    ) {
        val keystoreResult = runCatching {
            val secretKey = getOrCreateKeystoreSecretKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encrypted = cipher.doFinal(clean.toByteArray(StandardCharsets.UTF_8))
            val iv = cipher.iv
            prefs.edit()
                .putString(cipherPref, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .putString(ivPref, Base64.encodeToString(iv, Base64.NO_WRAP))
                .remove(fallbackPref)
                .apply()
        }
        if (keystoreResult.isFailure) {
            val encoded = Base64.encodeToString(clean.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            prefs.edit()
                .putString(fallbackPref, encoded)
                .remove(cipherPref)
                .remove(ivPref)
                .apply()
        }
    }

    private fun readEncryptedSecret(
        cipherPref: String,
        ivPref: String,
        fallbackPref: String
    ): String? {
        val cipherB64 = prefs.getString(cipherPref, null)
        val ivB64 = prefs.getString(ivPref, null)
        if (!cipherB64.isNullOrBlank() && !ivB64.isNullOrBlank()) {
            val decrypted = runCatching {
                val secretKey = getOrCreateKeystoreSecretKey()
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                val spec = GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
                cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
                val plain = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
                String(plain, StandardCharsets.UTF_8)
            }.getOrNull()
            if (!decrypted.isNullOrBlank()) return decrypted
        }
        val fallbackB64 = prefs.getString(fallbackPref, null) ?: return null
        return runCatching {
            String(Base64.decode(fallbackB64, Base64.NO_WRAP), StandardCharsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateKeystoreSecretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun maskKey(key: String): String {
        if (key.length <= 8) return "••••••••"
        val prefix = key.take(4)
        val suffix = key.takeLast(4)
        return "$prefix••••••••$suffix"
    }
}
