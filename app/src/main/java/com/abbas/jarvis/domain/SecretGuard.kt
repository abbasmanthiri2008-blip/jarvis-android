package com.abbas.jarvis.domain

/**
 * Client-side defense-in-depth guard enforcing Section 7, 8, and 9 of the Jarvis Master Prompt.
 * Never allows secrets (OTP, PIN, password, card number, CVV, bank account) to be saved to memory,
 * and flags likely sensitive intents or suspicious links.
 */
object SecretGuard {

    data class GuardResult(
        val isBlocked: Boolean,
        val reason: String? = null
    )

    private val secretKeywordRegex = Regex(
        pattern = """\b(otp|one[- ]?time password|pin|atm pin|upi pin|mpin|password|passcode|cvv|cvc|card number|credit card|debit card|account number|bank account|ifsc|routing number|secret key|api key|seed phrase|recovery phrase)\b""",
        option = RegexOption.IGNORE_CASE
    )

    // Matches 13-19 digit card-like numbers (allowing spaces or hyphens).
    private val cardNumberRegex = Regex("""(?<!\d)(?:\d[ -]?){13,19}(?!\d)""")

    // Matches 4-6 digit code when paired with verification keywords.
    private val otpValueRegex = Regex(
        pattern = """\b(otp|pin|cvv|code|passcode)\b.{0,12}\b\d{4,6}\b|\b\d{4,6}\b.{0,12}\b(otp|pin|cvv)\b""",
        option = RegexOption.IGNORE_CASE
    )

    private val suspiciousUrlRegex = Regex(
        pattern = """https?://[^\s]*(?:bit\.ly|tinyurl|free-gift|claim-prize|kyc-update|verify-bank|urgent-upi|login-secure)[^\s]*""",
        option = RegexOption.IGNORE_CASE
    )

    private val sensitiveActionRegex = Regex(
        pattern = """\b(pay |payment|bill kattidu|bill pay|transfer|send money|upi|gpay|phonepe|paytm|buy |purchase|subscribe|subscription|bank account|delete file|remove file|uninstall|install app|send email|send message|whatsapp|post on|tweet|publish)\b|பணம்|பில்|அனுப்பு|நீக்கு|கணக்கு""",
        option = RegexOption.IGNORE_CASE
    )

    fun checkForSecret(text: String): GuardResult {
        if (otpValueRegex.containsMatchIn(text)) {
            return GuardResult(
                isBlocked = true,
                reason = "Looks like an OTP, PIN, or CVV. Jarvis never stores or reads secrets — please type them only in the official app yourself."
            )
        }
        val digitsOnly = text.replace(Regex("[ -]"), "")
        if (cardNumberRegex.containsMatchIn(text) && Regex("""\d{13,19}""").containsMatchIn(digitsOnly)) {
            return GuardResult(
                isBlocked = true,
                reason = "Looks like a card or bank account number. Jarvis never stores sensitive numbers."
            )
        }
        if (secretKeywordRegex.containsMatchIn(text) && text.any { it.isDigit() }) {
            return GuardResult(
                isBlocked = true,
                reason = "Contains sensitive credential details (OTP/PIN/password/bank info). Jarvis cannot store this."
            )
        }
        return GuardResult(isBlocked = false)
    }

    fun containsSuspiciousLink(text: String): Boolean {
        return suspiciousUrlRegex.containsMatchIn(text)
    }

    fun looksLikeSensitiveAction(text: String): Boolean {
        return sensitiveActionRegex.containsMatchIn(text)
    }
}
