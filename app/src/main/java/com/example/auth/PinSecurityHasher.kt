package com.example.auth

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class PinValidationError {
    NONE,
    INVALID_LENGTH_OR_DIGITS,
    MISMATCH
}

object PinSecurityHasher {
    private const val PBKDF2_PREFIX = "pbkdf2_sha256"
    private const val ITERATIONS = 10_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val secureRandom = SecureRandom()
    private val PIN_DIGITS_REGEX = Regex("^\\d{4,6}$")

    fun validateNewNumericPin(pin: String, confirmPin: String): PinValidationError {
        val cleanPin = pin.trim()
        val cleanConfirm = confirmPin.trim()
        if (!PIN_DIGITS_REGEX.matches(cleanPin)) {
            return PinValidationError.INVALID_LENGTH_OR_DIGITS
        }
        if (cleanPin != cleanConfirm) {
            return PinValidationError.MISMATCH
        }
        return PinValidationError.NONE
    }

    fun hashSecret(raw: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = pbkdf2(raw.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        return "$PBKDF2_PREFIX$$ITERATIONS$${toHex(salt)}$${toHex(derived)}"
    }

    fun verifySecret(raw: String, storedHash: String): Boolean {
        if (storedHash.isBlank() || raw.isEmpty()) return false
        if (storedHash.startsWith("$PBKDF2_PREFIX$")) {
            val parts = storedHash.split("$")
            if (parts.size != 4) return false
            val iterations = parts[1].toIntOrNull()?.takeIf { it > 0 } ?: return false
            val salt = fromHex(parts[2]) ?: return false
            val expected = fromHex(parts[3]) ?: return false
            val actual = pbkdf2(raw.toCharArray(), salt, iterations, expected.size * 8)
            return MessageDigest.isEqual(actual, expected)
        }
        // Legacy SHA-256 hex compatibility
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val expectedBytes = fromHex(storedHash) ?: return false
        return MessageDigest.isEqual(digest, expectedBytes)
    }

    fun generateNumericOtpCode(digits: Int = 5): String {
        val max = (1..digits).fold(1) { acc, _ -> acc * 10 }
        val num = secureRandom.nextInt(max)
        return num.toString().padStart(digits, '0')
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray, iterations: Int, keyBits: Int): ByteArray {
        val spec = PBEKeySpec(chars, salt, iterations, keyBits)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.length % 2 != 0 || hex.isEmpty()) return null
        return runCatching {
            ByteArray(hex.length / 2) { idx ->
                hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
