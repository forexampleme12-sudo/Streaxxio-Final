package dev.whyoleg.cryptography.algorithms

/**
 * Minimal stand-in for dev.whyoleg.cryptography's algorithm tokens, backed by
 * JCE. Only the surface CloudStream's extractors use is provided.
 */
class Algorithm internal constructor(internal val id: String)

object AES {
    val CBC = Algorithm("AES/CBC")
    val GCM = Algorithm("AES/GCM")

    object Key {
        enum class Format { RAW, PKCS8, SEC1, JWK }
    }
}

val MD5 = Algorithm("MD5")
val SHA1 = Algorithm("SHA-1")
val SHA256 = Algorithm("SHA-256")
