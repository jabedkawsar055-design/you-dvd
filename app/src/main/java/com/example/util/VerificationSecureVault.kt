package com.example.util

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.local.UserEntity
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class VerificationSensitiveSnapshot(
    val nidCardNumber: String = "",
    val passportOrAltIdNumber: String = "",
    val dateOfBirth: String = "",
    val nidFrontImageUri: String = "",
    val nidBackImageUri: String = "",
    val passportOrAltIdImageUri: String = "",
    val selfieImageUri: String = "",
    val mobileNumber: String = "",
    val alternatePhone: String = "",
    val emailAddress: String = ""
)

/**
 * Encrypts sensitive KYC fields at rest using AES-256-GCM (AndroidKeyStore on device,
 * locally persisted 256-bit AES key in MODE_PRIVATE prefs on JVM/Robolectric) and enforces RBAC.
 */
class VerificationSecureVault(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("tubox_kyc_secure_vault", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ALIAS = "tubox_kyc_master_aes_key"
        private const val PREF_LOCAL_AES_KEY = "kyc_local_aes_key_v1"
        private const val GCM_TAG_BITS = 128

        fun canAccessSensitiveKyc(actor: UserEntity?, channelOwnerUserId: String): Boolean {
            if (actor == null) return false
            return actor.isAppOwner || actor.isAdmin || actor.id == channelOwnerUserId
        }

        fun computeDocumentFingerprint(
            docNumber: String,
            countryCode: String = ""
        ): String {
            val normalized = docNumber.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (normalized.isBlank()) return ""
            val input = "${countryCode.trim().uppercase()}|$normalized"
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(StandardCharsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun maskIdNumber(raw: String): String {
            val clean = raw.trim()
            if (clean.length <= 4) return if (clean.isEmpty()) "" else "••••"
            return "${clean.take(3)}••••••${clean.takeLast(3)}"
        }
    }

    fun encryptSensitiveSnapshot(channelId: String, snapshot: VerificationSensitiveSnapshot): String {
        val vaultRef = "kyc_vault_${channelId}"
        val json = JSONObject().apply {
            put("nidCardNumber", snapshot.nidCardNumber)
            put("passportOrAltIdNumber", snapshot.passportOrAltIdNumber)
            put("dateOfBirth", snapshot.dateOfBirth)
            put("nidFrontImageUri", snapshot.nidFrontImageUri)
            put("nidBackImageUri", snapshot.nidBackImageUri)
            put("passportOrAltIdImageUri", snapshot.passportOrAltIdImageUri)
            put("selfieImageUri", snapshot.selfieImageUri)
            put("mobileNumber", snapshot.mobileNumber)
            put("alternatePhone", snapshot.alternatePhone)
            put("emailAddress", snapshot.emailAddress)
        }.toString()

        val key = resolveSecretKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(json.toByteArray(StandardCharsets.UTF_8))
        val iv = cipher.iv
        prefs.edit()
            .putString("${vaultRef}_cipher", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("${vaultRef}_iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            .apply()
        return vaultRef
    }

    fun decryptSensitiveSnapshot(
        vaultRef: String,
        actor: UserEntity?,
        channelOwnerUserId: String
    ): Result<VerificationSensitiveSnapshot> {
        if (!canAccessSensitiveKyc(actor, channelOwnerUserId)) {
            return Result.failure(
                SecurityException("অননুমোদিত অ্যাক্সেস: চ্যানেলের ব্যক্তিগত KYC তথ্য দেখার অনুমতি নেই।")
            )
        }
        val cipherB64 = prefs.getString("${vaultRef}_cipher", null)
        val ivB64 = prefs.getString("${vaultRef}_iv", null)
        if (cipherB64.isNullOrBlank() || ivB64.isNullOrBlank()) {
            return Result.failure(IllegalStateException("Encrypted KYC payload not found or erased."))
        }
        return runCatching {
            val key = resolveSecretKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val spec = GCMParameterSpec(GCM_TAG_BITS, Base64.decode(ivB64, Base64.NO_WRAP))
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            val plainBytes = cipher.doFinal(Base64.decode(cipherB64, Base64.NO_WRAP))
            val obj = JSONObject(String(plainBytes, StandardCharsets.UTF_8))
            VerificationSensitiveSnapshot(
                nidCardNumber = obj.optString("nidCardNumber", ""),
                passportOrAltIdNumber = obj.optString("passportOrAltIdNumber", ""),
                dateOfBirth = obj.optString("dateOfBirth", ""),
                nidFrontImageUri = obj.optString("nidFrontImageUri", ""),
                nidBackImageUri = obj.optString("nidBackImageUri", ""),
                passportOrAltIdImageUri = obj.optString("passportOrAltIdImageUri", ""),
                selfieImageUri = obj.optString("selfieImageUri", ""),
                mobileNumber = obj.optString("mobileNumber", ""),
                alternatePhone = obj.optString("alternatePhone", ""),
                emailAddress = obj.optString("emailAddress", "")
            )
        }
    }

    fun readCipherPreview(vaultRef: String): String {
        return prefs.getString("${vaultRef}_cipher", "")?.take(32).orEmpty()
    }

    fun eraseSensitiveSnapshot(vaultRef: String) {
        if (vaultRef.isBlank()) return
        prefs.edit()
            .remove("${vaultRef}_cipher")
            .remove("${vaultRef}_iv")
            .apply()
    }

    private fun resolveSecretKey(): SecretKey {
        val ksResult = runCatching {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing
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
            generator.generateKey()
        }
        if (ksResult.isSuccess) return ksResult.getOrThrow()

        // Local AES-256 key fallback for Robolectric / environments without AndroidKeyStore
        val storedB64 = prefs.getString(PREF_LOCAL_AES_KEY, null)
        if (!storedB64.isNullOrBlank()) {
            val bytes = Base64.decode(storedB64, Base64.NO_WRAP)
            if (bytes.size == 32) {
                return SecretKeySpec(bytes, "AES")
            }
        }
        val gen = KeyGenerator.getInstance("AES").apply { init(256) }
        val newKey = gen.generateKey()
        prefs.edit()
            .putString(PREF_LOCAL_AES_KEY, Base64.encodeToString(newKey.encoded, Base64.NO_WRAP))
            .apply()
        return newKey
    }
}
