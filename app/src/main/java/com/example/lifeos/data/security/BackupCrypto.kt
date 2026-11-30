package com.example.lifeos.data.security

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = BackupCrypto.FORMAT_V1,
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = BackupCrypto.PBKDF2_ITERATIONS,
    val cipher: String = "AES/GCM/NoPadding",
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String,
    val createdAt: Long = System.currentTimeMillis(),
)

object BackupCrypto {
    const val FORMAT_V1 = "LIFEOS_ENC_BACKUP_V1"
    const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val rng = SecureRandom()

    fun isEncryptedBackup(raw: String): Boolean =
        raw.trimStart().startsWith("{") && raw.contains("\"$FORMAT_V1\"")

    fun encryptBackup(plainJson: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.length >= 8) { "Passphrase must be at least 8 characters." }
        require(plainJson.isNotBlank()) { "Backup payload is empty." }

        val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }
        val keySpec = deriveKey(passphrase, salt, PBKDF2_ITERATIONS)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(FORMAT_V1.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

        val encoder = Base64.getEncoder()
        val envelope = EncryptedBackupEnvelope(
            saltB64 = encoder.encodeToString(salt),
            ivB64 = encoder.encodeToString(iv),
            ciphertextB64 = encoder.encodeToString(encrypted),
        )
        json.encodeToString(envelope)
    }

    fun decryptBackup(encryptedPayload: String, passphrase: String): Result<String> = runCatching {
        require(passphrase.isNotEmpty()) { "Enter the backup passphrase." }
        val env = json.decodeFromString<EncryptedBackupEnvelope>(encryptedPayload)
        require(env.format == FORMAT_V1) { "Unsupported encrypted backup format: ${env.format}" }
        require(env.iterations in 10_000..1_000_000) { "Invalid key derivation iteration count." }

        val decoder = Base64.getDecoder()
        val salt = decoder.decode(env.saltB64)
        val iv = decoder.decode(env.ivB64)
        val ciphertext = decoder.decode(env.ciphertextB64)
        require(salt.size == SALT_BYTES && iv.size == IV_BYTES && ciphertext.isNotEmpty()) {
            "Corrupted encrypted backup header."
        }

        val keySpec = deriveKey(passphrase, salt, env.iterations)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(env.format.toByteArray(Charsets.UTF_8))
        val plain = try {
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            throw IllegalArgumentException("Incorrect passphrase or tampered encrypted backup file.")
        }
        plain.toString(Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            val secret = factory.generateSecret(spec).encoded
            SecretKeySpec(secret, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
