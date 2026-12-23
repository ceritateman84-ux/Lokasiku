package com.example.util

object PhoneUtils {

    /**
     * Normalizes WhatsApp / phone numbers into digits-only format so cross-device matching works
     * regardless of whether a user types "0812-3456-789", "+62 812 3456 789", or "628123456789".
     */
    fun normalizePhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("8") && digits.length in 9..13 -> "62$digits"
            else -> digits
        }.take(16)
    }

    fun formatPhoneDisplay(raw: String): String {
        val norm = normalizePhone(raw)
        return if (norm.isNotEmpty()) "+$norm" else raw.trim()
    }

    fun isValidWaPhone(raw: String): Boolean {
        val norm = normalizePhone(raw)
        return norm.length in 8..16 && norm.all { it.isDigit() }
    }

    fun buildWhatsAppInviteUrl(phoneNormalized: String, message: String): String {
        val encoded = java.net.URLEncoder.encode(message, "UTF-8")
        return "https://wa.me/$phoneNormalized?text=$encoded"
    }
}
