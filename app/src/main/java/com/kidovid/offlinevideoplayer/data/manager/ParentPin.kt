package com.kidovid.offlinevideoplayer.data.manager

import java.security.MessageDigest
import java.security.SecureRandom

/** Salted-hash storage for the optional parent PIN, so the PIN itself is never written to disk. */
object ParentPin {
    const val LENGTH = 4
    private const val SALT_BYTES = 16
    private const val SEPARATOR = ":"
    private const val HEX_RADIX = 16
    private const val HEX_DIGITS_PER_BYTE = 2

    /** Returns `salt:hash` for [pin]. */
    fun create(pin: String, salt: ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }): String =
        toHex(salt) + SEPARATOR + toHex(hash(salt, pin))

    fun matches(pin: String, stored: String): Boolean {
        val parts = stored.split(SEPARATOR)
        if (parts.size != 2) return false
        val salt = fromHex(parts[0]) ?: return false
        val expected = fromHex(parts[1]) ?: return false
        return MessageDigest.isEqual(hash(salt, pin), expected)
    }

    fun isValid(pin: String): Boolean = pin.length == LENGTH && pin.all(Char::isDigit)

    private fun hash(salt: ByteArray, pin: String): ByteArray =
        MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))

    private fun toHex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String): ByteArray? {
        if (hex.isEmpty() || hex.length % HEX_DIGITS_PER_BYTE != 0) return null
        return hex.chunked(HEX_DIGITS_PER_BYTE).map { it.toIntOrNull(HEX_RADIX)?.toByte() ?: return null }.toByteArray()
    }
}
