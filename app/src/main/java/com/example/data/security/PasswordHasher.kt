package com.example.data.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * Hachage sécurisé PBKDF2-HMAC-SHA256 avec sel aléatoire et comparaison en temps constant.
 * Compatible API 24+ sans dépendance externe (100% hors ligne).
 */
object PasswordHasher {
    private const val ITERATIONS = 100_000
    private const val SALT_BYTES = 16
    private const val KEY_BYTES = 32
    private const val PREFIX = "pbkdf2_sha256"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    fun hash(secret: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = pbkdf2HmacSha256(secret.toCharArray(), salt, ITERATIONS, KEY_BYTES)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$PREFIX$$ITERATIONS$$saltB64$$hashB64"
    }

    fun verify(secret: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return false
        val parts = storedHash.split("$")
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations <= 0) return false
        return try {
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expected = Base64.decode(parts[3], Base64.NO_WRAP)
            val actual = pbkdf2HmacSha256(secret.toCharArray(), salt, iterations, expected.size)
            MessageDigest.isEqual(expected, actual)
        } catch (_: Exception) {
            false
        }
    }

    fun generateRecoveryCode(): String {
        val groups = (0 until 4).map {
            buildString {
                repeat(4) {
                    append(ALPHABET[secureRandom.nextInt(ALPHABET.length)])
                }
            }
        }
        return groups.joinToString("-")
    }

    fun normalizeRecoveryCode(code: String): String =
        code.uppercase().replace(Regex("[^A-Z0-9]"), "")

    private fun pbkdf2HmacSha256(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
        dkLen: Int
    ): ByteArray {
        val passwordBytes = String(password).toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(passwordBytes, "HmacSHA256"))
        val hLen = mac.macLength
        val blocks = (dkLen + hLen - 1) / hLen
        val out = ByteArray(dkLen)
        val intBlock = ByteArray(4)
        val u = ByteArray(hLen)
        val t = ByteArray(hLen)

        var offset = 0
        for (i in 1..blocks) {
            intBlock[0] = (i shr 24).toByte()
            intBlock[1] = (i shr 16).toByte()
            intBlock[2] = (i shr 8).toByte()
            intBlock[3] = i.toByte()

            mac.reset()
            mac.update(salt)
            mac.update(intBlock)
            System.arraycopy(mac.doFinal(), 0, u, 0, hLen)
            System.arraycopy(u, 0, t, 0, hLen)

            for (c in 1 until iterations) {
                mac.reset()
                val next = mac.doFinal(u)
                System.arraycopy(next, 0, u, 0, hLen)
                for (j in 0 until hLen) {
                    t[j] = (t[j].toInt() xor u[j].toInt()).toByte()
                }
            }
            val copyLen = minOf(hLen, dkLen - offset)
            System.arraycopy(t, 0, out, offset, copyLen)
            offset += copyLen
        }
        return out
    }
}
