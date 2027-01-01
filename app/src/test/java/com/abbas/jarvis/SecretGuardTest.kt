package com.abbas.jarvis

import com.abbas.jarvis.domain.SecretGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecretGuardTest {

    @Test
    fun blocksOtpCode() {
        assertTrue(SecretGuard.checkForSecret("My OTP is 482913").isBlocked)
        assertTrue(SecretGuard.checkForSecret("1234 is my ATM PIN").isBlocked)
        assertTrue(SecretGuard.checkForSecret("CVV 842").isBlocked)
    }

    @Test
    fun blocksCardNumber() {
        assertTrue(SecretGuard.checkForSecret("Card 4111 1111 1111 1111").isBlocked)
        assertTrue(SecretGuard.checkForSecret("4111-1111-1111-1111").isBlocked)
    }

    @Test
    fun allowsNormalPreferences() {
        assertFalse(SecretGuard.checkForSecret("Prefer morning study at 6:30 AM").isBlocked)
        assertFalse(SecretGuard.checkForSecret("Likes spoken Tamil and short replies").isBlocked)
    }

    @Test
    fun flagsSuspiciousLinksAndSensitiveActions() {
        assertTrue(SecretGuard.containsSuspiciousLink("Urgent! https://bit.ly/kyc-update now"))
        assertFalse(SecretGuard.containsSuspiciousLink("Check https://developer.android.com"))
        assertTrue(SecretGuard.looksLikeSensitiveAction("Current bill kattidu"))
        assertTrue(SecretGuard.looksLikeSensitiveAction("Pay ₹500 via UPI"))
        assertTrue(SecretGuard.looksLikeSensitiveAction("பணம் அனுப்பு"))
        assertFalse(SecretGuard.looksLikeSensitiveAction("Good morning Jarvis"))
    }
}
