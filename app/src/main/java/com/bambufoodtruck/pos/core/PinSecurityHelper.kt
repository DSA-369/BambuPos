package com.bambufoodtruck.pos.core

import java.security.MessageDigest
import java.security.SecureRandom

object PinSecurityHelper {
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 10_000
    private val secureRandom = SecureRandom()

    fun hashPin(pin: String): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val derived = deriveHash(salt, pin.trim())
        return "${salt.toHex()}:${derived.toHex()}"
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        val parts = storedHash.split(":")
        if (parts.size != 2) return false
        val salt = parts[0].hexToBytes() ?: return false
        val expected = parts[1].hexToBytes() ?: return false
        val actual = deriveHash(salt, pin.trim())
        return MessageDigest.isEqual(expected, actual)
    }

    private fun deriveHash(salt: ByteArray, pin: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        var digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        repeat(ITERATIONS - 1) {
            md.reset()
            md.update(salt)
            digest = md.digest(digest)
        }
        return digest
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray? {
        if (length % 2 != 0 || isEmpty()) return null
        return runCatching {
            ByteArray(length / 2) { idx ->
                substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}