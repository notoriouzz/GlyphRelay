package com.tartaruzz.glyphrelay.data

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * A backup with a password: PBKDF2-HMAC-SHA256 and AES-256-GCM, both from the platform.
 * Layout: magic, iterations, salt, nonce, ciphertext with tag. Everything before the ciphertext is authenticated too.
 */
internal object PasswordFile {
    private val magic = "GLYPHRELAY1\n".toByteArray()
    private const val ITERATIONS = 600_000
    private const val SALT = 16
    private const val NONCE = 12
    private val headerSize = magic.size + Int.SIZE_BYTES + SALT + NONCE

    fun isSealed(bytes: ByteArray) = bytes.size > headerSize && magic.indices.all { bytes[it] == magic[it] }

    fun seal(plain: ByteArray, password: String): ByteArray {
        val random = ByteArray(SALT + NONCE).also(SecureRandom()::nextBytes)
        val header = ByteBuffer.allocate(headerSize).put(magic).putInt(ITERATIONS).put(random).array()
        return header + cipher(Cipher.ENCRYPT_MODE, header, ITERATIONS, password).doFinal(plain)
    }

    /** Null when the password is wrong or the file is damaged. The two cannot be told apart. */
    fun open(bytes: ByteArray, password: String): ByteArray? {
        val header = bytes.copyOf(headerSize)
        val iterations = ByteBuffer.wrap(header).getInt(magic.size)
        // A file may not decide to keep the phone busy for minutes.
        if (iterations !in 100_000..5_000_000) return null
        return try {
            cipher(Cipher.DECRYPT_MODE, header, iterations, password).doFinal(bytes, headerSize, bytes.size - headerSize)
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    private fun cipher(mode: Int, header: ByteArray, iterations: Int, password: String): Cipher {
        val salt = header.copyOfRange(headerSize - NONCE - SALT, headerSize - NONCE)
        val spec = PBEKeySpec(Normalizer.normalize(password, Normalizer.Form.NFC).toCharArray(), salt, iterations, 256)
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, header, headerSize - NONCE, NONCE))
            updateAAD(header)
        }
    }
}
