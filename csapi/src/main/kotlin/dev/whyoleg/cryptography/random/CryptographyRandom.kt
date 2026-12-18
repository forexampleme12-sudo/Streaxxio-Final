package dev.whyoleg.cryptography.random

import kotlin.random.Random

/** JCE/kotlin-backed replacement matching dev.whyoleg.cryptography.random.CryptographyRandom. */
object CryptographyRandom {
    fun nextBytes(count: Int): ByteArray = Random.nextBytes(count)
}
