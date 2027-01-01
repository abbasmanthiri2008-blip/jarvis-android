package com.abbas.jarvis.ai

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release build App Check installer.
 * Uses Play Integrity attestation for production builds. No debug provider is shipped in release.
 */
object AppCheckInstaller {
    const val PROVIDER_NAME = "Play Integrity App Check"

    fun install() {
        Firebase.appCheck.installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
    }
}
