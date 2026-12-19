package com.nextdesk.app.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Senha do app: nunca guardada em texto; só um PBKDF2-HMAC-SHA256 com sal aleatório. */
object PinHasher {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 32
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    fun isValidNewPin(pin: String): Boolean = pin.length in MIN_LENGTH..MAX_LENGTH

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().withoutPadding().encodeToString(bytes)
    }

    fun hash(pin: String, salt: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), Base64.getDecoder().decode(salt), ITERATIONS, KEY_BITS)
        try {
            val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return Base64.getEncoder().withoutPadding().encodeToString(key)
        } finally {
            spec.clearPassword()
        }
    }

    fun verify(pin: String, salt: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(hash(pin, salt).toByteArray(), expectedHash.toByteArray())
}

/** Espera obrigatória depois de erros seguidos de senha. */
object LockoutPolicy {
    fun delaySeconds(failures: Int): Int = when {
        failures < 5 -> 0
        failures == 5 -> 30
        failures == 6 -> 60
        else -> 300
    }
}
