package dev.whyoleg.cryptography

import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.Algorithm
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.RequiresOptIn
import kotlin.random.Random

@RequiresOptIn(
    level = RequiresOptIn.Level.WARNING,
    message = "Delicate cryptography API (marker kept for source compatibility)",
)
annotation class DelicateCryptographyApi

/** JCE-backed replacement for CryptographyProvider.Default. */
object CryptographyProvider {
    object Default {
        fun get(algorithm: Algorithm): AlgorithmHandle = AlgorithmHandle(algorithm)
    }
}

class AlgorithmHandle internal constructor(private val algorithm: Algorithm) {
    fun keyDecoder(): KeyDecoder = KeyDecoder(algorithm)
    fun hasher(): Hasher = Hasher(algorithm)
}

class KeyDecoder internal constructor(private val algorithm: Algorithm) {
    fun decodeFromByteArray(format: AES.Key.Format, bytes: ByteArray): CryptoKey =
        CryptoKey(algorithm, bytes)

    fun decodeFromByteArrayBlocking(format: AES.Key.Format, bytes: ByteArray): CryptoKey =
        CryptoKey(algorithm, bytes)
}

class CryptoKey internal constructor(
    private val algorithm: Algorithm,
    private val raw: ByteArray,
) {
    fun cipher(padding: Boolean = true): JceCipher = JceCipher(algorithm, raw, padding)
}

class JceCipher internal constructor(
    private val algorithm: Algorithm,
    private val raw: ByteArray,
    private val padding: Boolean,
) {
    private fun init(mode: Int, iv: ByteArray): Cipher {
        val transformation = when {
            algorithm.id.startsWith("AES/GCM") -> "AES/GCM/NoPadding"
            padding -> "${algorithm.id}/PKCS5Padding"
            else -> "${algorithm.id}/NoPadding"
        }
        val c = Cipher.getInstance(transformation)
        val key = SecretKeySpec(raw, "AES")
        if (algorithm.id.startsWith("AES/GCM")) {
            // 128-bit auth tag, as in the original library's default
            c.init(mode, key, GCMParameterSpec(128, iv))
        } else {
            c.init(mode, key, IvParameterSpec(iv))
        }
        return c
    }

    fun decryptWithIv(iv: ByteArray, data: ByteArray): ByteArray =
        init(Cipher.DECRYPT_MODE, iv).doFinal(data)

    fun decryptWithIvBlocking(iv: ByteArray, data: ByteArray): ByteArray =
        decryptWithIv(iv, data)

    fun encryptWithIv(iv: ByteArray, data: ByteArray): ByteArray =
        init(Cipher.ENCRYPT_MODE, iv).doFinal(data)

    fun encryptWithIvBlocking(iv: ByteArray, data: ByteArray): ByteArray =
        encryptWithIv(iv, data)
}

class Hasher internal constructor(private val algorithm: Algorithm) {
    fun hash(input: ByteArray): ByteArray {
        val md = MessageDigest.getInstance(jceName())
        return md.digest(input)
    }

    fun createHashFunction(): HashFunction = HashFunction(jceName())

    private fun jceName(): String = when (algorithm.id) {
        "MD5" -> "MD5"
        "SHA-1" -> "SHA-1"
        "SHA-256" -> "SHA-256"
        else -> algorithm.id
    }
}

class HashFunction internal constructor(name: String) {
    private val md = MessageDigest.getInstance(name)

    fun update(data: ByteArray) {
        md.update(data)
    }

    fun update(data: ByteArray, startIndex: Int, endIndex: Int) {
        md.update(data, startIndex, endIndex - startIndex)
    }

    fun hashToByteArray(): ByteArray = md.digest()
}
