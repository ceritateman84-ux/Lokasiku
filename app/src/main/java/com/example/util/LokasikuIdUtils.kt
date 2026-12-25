package com.example.util

import java.math.BigInteger

/**
 * Generates a unique, deterministic, typo-checked Lokasiku Friend ID ("LK-XXXX-XXXX-...")
 * mapped 1-to-1 to a normalized WhatsApp phone number.
 *
 * Uses Crockford Base32 (no ambiguous I, L, O, U) plus a weighted checksum character so:
 * - Two different WhatsApp numbers always produce strictly different IDs.
 * - Users can share and add friends using either their Lokasiku ID or WhatsApp number
 *   with zero extra public Firestore lookup collections.
 */
object LokasikuIdUtils {

    private const val PREFIX = "LK"
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private val BASE = BigInteger.valueOf(32L)
    private const val CHECK_MOD = 32

    fun encodeFromPhone(rawPhone: String): String {
        val norm = PhoneUtils.normalizePhone(rawPhone)
        if (norm.length !in 6..16 || !norm.all { it.isDigit() }) return ""
        return try {
            val number = BigInteger(norm)
            val rawBase32 = encodeBase32(number)
            val checkChar = ALPHABET[computeChecksum(rawBase32)]
            val body = rawBase32 + checkChar
            "$PREFIX-${body.chunked(4).joinToString("-")}"
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Validates a Lokasiku ID (with or without "LK-" prefix, dashes, or spaces)
     * and decodes it back to the normalized WhatsApp digits string.
     * Returns null if invalid or if the checksum fails.
     */
    fun decodeToPhone(rawId: String): String? {
        val cleaned = normalizeIdInput(rawId)
        if (cleaned.length < 3) return null
        val payload = cleaned.dropLast(1)
        val checkChar = cleaned.last()
        if (payload.any { it !in ALPHABET } || checkChar !in ALPHABET) return null
        if (ALPHABET[computeChecksum(payload)] != checkChar) return null
        return try {
            val value = decodeBase32(payload)
            val digits = value.toString()
            if (digits.length in 6..16 && digits.all { it.isDigit() }) digits else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns true when the input looks like a Lokasiku ID rather than a plain phone number.
     */
    fun isIdInput(rawInput: String): Boolean {
        val trimmed = rawInput.trim().uppercase()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("$PREFIX-") || trimmed.startsWith(PREFIX)) return true
        return trimmed.any { it.isLetter() }
    }

    /**
     * Resolves either a Lokasiku ID ("LK-...") or a WhatsApp number ("0812...", "+62...")
     * into normalized WhatsApp digits suitable for Firestore friend invites.
     */
    fun resolveTargetPhone(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        return if (isIdInput(trimmed)) {
            decodeToPhone(trimmed)
        } else {
            val norm = PhoneUtils.normalizePhone(trimmed)
            if (PhoneUtils.isValidWaPhone(norm)) norm else null
        }
    }

    private fun normalizeIdInput(raw: String): String {
        val compact = raw.trim().uppercase()
            .replace(" ", "")
            .replace("-", "")
        val withoutPrefix = if (compact.startsWith(PREFIX)) compact.removePrefix(PREFIX) else compact
        return withoutPrefix
            .replace("O", "0")
            .replace("I", "1")
            .replace("L", "1")
    }

    private fun encodeBase32(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "0"
        val sb = StringBuilder()
        var current = value
        while (current > BigInteger.ZERO) {
            val (quot, rem) = current.divideAndRemainder(BASE)
            sb.append(ALPHABET[rem.toInt()])
            current = quot
        }
        return sb.reverse().toString()
    }

    private fun decodeBase32(encoded: String): BigInteger {
        var result = BigInteger.ZERO
        for (ch in encoded) {
            val idx = ALPHABET.indexOf(ch)
            if (idx < 0) throw IllegalArgumentException("Invalid Base32 char: $ch")
            result = result.multiply(BASE).add(BigInteger.valueOf(idx.toLong()))
        }
        return result
    }

    private fun computeChecksum(payload: String): Int {
        var sum = 0
        payload.forEachIndexed { index, ch ->
            val v = ALPHABET.indexOf(ch).coerceAtLeast(0)
            sum = (sum + v * (index + 3)) % CHECK_MOD
        }
        return (CHECK_MOD - sum) % CHECK_MOD
    }
}
