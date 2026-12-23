package io.github.ericvalter.firetvhome.domain

import java.security.MessageDigest
import java.security.SecureRandom

/** A senha nunca é guardada, só o resumo dela com um sal aleatório. */
object Pin {
    const val LENGTH = 4

    fun seal(pin: String, salt: String = secret()): String = "$salt:${digest(salt + pin)}"

    fun matches(pin: String, sealed: String): Boolean = seal(pin, sealed.substringBefore(':')) == sealed

    /** 128 bits aleatórios. */
    fun secret(): String = hex(ByteArray(16).also(SecureRandom()::nextBytes))

    private fun digest(text: String) = hex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))

    private fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
}

/** Depois de várias senhas erradas, cada nova tentativa exige uma espera. Usa o relógio que não volta. */
class PinAttempts {
    private var failures = 0
    private var blockedUntil = 0L

    fun waitSeconds(nowMillis: Long): Long = ((blockedUntil - nowMillis + 999) / 1000).coerceAtLeast(0)

    fun failed(nowMillis: Long) {
        failures++
        if (failures >= FREE_TRIES) blockedUntil = nowMillis + WAIT_MILLIS
    }

    fun succeeded() {
        failures = 0
        blockedUntil = 0
    }

    private companion object {
        const val FREE_TRIES = 5
        const val WAIT_MILLIS = 60_000L
    }
}
