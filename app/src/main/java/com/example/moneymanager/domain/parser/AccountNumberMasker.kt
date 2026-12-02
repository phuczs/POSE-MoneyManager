package com.example.moneymanager.domain.parser

data class MaskedAccountNumber(
    val last4Digits: String,
    val masked: String
)

/**
 * Normalizes and masks user-entered bank account numbers so full raw account numbers
 * are never persisted in local or cloud storage.
 *
 * Accepts either:
 * - Last 4 digits directly (e.g. "1234"), or
 * - Full account number with 6..19 digits (spaces, dashes, dots ignored).
 */
object AccountNumberMasker {

    fun normalizeAndMask(rawInput: String): MaskedAccountNumber? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        // Allow already-masked input like "****1234" or "xxxx1234"
        val strippedMask = trimmed.replace("*", "").replace("x", "", ignoreCase = true)
        val cleaned = trimmed.replace(Regex("[\\s\\-.]"), "")

        val digitsOnly = if (strippedMask.length == 4 && strippedMask.all { it.isDigit() } &&
            trimmed.all { it.isDigit() || it == '*' || it == 'x' || it == 'X' || it.isWhitespace() || it == '-' }
        ) {
            strippedMask
        } else {
            if (!cleaned.all { it.isDigit() }) return null
            if (cleaned.length != 4 && cleaned.length !in 6..19) return null
            cleaned
        }

        val last4 = digitsOnly.takeLast(4)
        return MaskedAccountNumber(
            last4Digits = last4,
            masked = "****$last4"
        )
    }
}
