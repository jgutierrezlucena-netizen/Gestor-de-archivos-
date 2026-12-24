package com.example.services

import java.io.File
import java.io.FileInputStream
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object CryptoService {
    const val MAGIC_MGENC = "MGENC1"
    const val MAGIC_MGBAK = "MGBAK1"
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 100_000

    fun deriveAesKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    fun generateEcdhKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"), SecureRandom())
        return generator.generateKeyPair()
    }

    fun deriveEcdhSharedAesKey(privateKey: PrivateKey, peerPublicKey: PublicKey): SecretKeySpec {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(peerPublicKey, true)
        val sharedSecret = agreement.generateSecret()
        val aesKeyBytes = MessageDigest.getInstance("SHA-256").digest(sharedSecret)
        return SecretKeySpec(aesKeyBytes, "AES")
    }

    fun generateRecoveryCode(): String {
        val random = SecureRandom()
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..4).joinToString("-") {
            (1..4).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }
    }

    fun encryptPackage(magic: String, plaintext: ByteArray, password: String): ByteArray {
        val magicBytes = magic.toByteArray(Charsets.US_ASCII)
        require(magicBytes.size == 6) { "Magic debe tener 6 bytes" }

        val random = SecureRandom()
        val salt = ByteArray(SALT_LEN).apply { random.nextBytes(this) }
        val iv = ByteArray(IV_LEN).apply { random.nextBytes(this) }
        val key = deriveAesKey(password, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(magicBytes)
        val cipherBytes = cipher.doFinal(plaintext)

        return ByteArray(magicBytes.size + salt.size + iv.size + cipherBytes.size).apply {
            var offset = 0
            System.arraycopy(magicBytes, 0, this, offset, magicBytes.size)
            offset += magicBytes.size
            System.arraycopy(salt, 0, this, offset, salt.size)
            offset += salt.size
            System.arraycopy(iv, 0, this, offset, iv.size)
            offset += iv.size
            System.arraycopy(cipherBytes, 0, this, offset, cipherBytes.size)
        }
    }

    fun decryptPackage(expectedMagic: String, packageBytes: ByteArray, password: String): ByteArray {
        val headerMin = 6 + SALT_LEN + IV_LEN + 16
        require(packageBytes.size >= headerMin) { "Archivo cifrado incompleto o corrupto" }

        val magic = String(packageBytes, 0, 6, Charsets.US_ASCII)
        require(magic == expectedMagic) { "Formato inválido: cabecera $magic no coincide" }

        val salt = packageBytes.copyOfRange(6, 6 + SALT_LEN)
        val iv = packageBytes.copyOfRange(6 + SALT_LEN, 6 + SALT_LEN + IV_LEN)
        val cipherBytes = packageBytes.copyOfRange(6 + SALT_LEN + IV_LEN, packageBytes.size)

        val key = deriveAesKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(magic.toByteArray(Charsets.US_ASCII))
        return cipher.doFinal(cipherBytes)
    }

    fun isEncryptedMagic(packageBytes: ByteArray): String? {
        if (packageBytes.size < 6 + SALT_LEN + IV_LEN + 16) return null
        val magic = String(packageBytes, 0, 6, Charsets.US_ASCII)
        return if (magic == MAGIC_MGENC || magic == MAGIC_MGBAK) magic else null
    }

    fun computeSha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
