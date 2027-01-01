package com.abbas.jarvis.ai

import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug build App Check installer.
 * Uses DebugAppCheckProviderFactory so local emulators and test devices can
 * authenticate with Firebase AI Logic while App Check remains enforced.
 * Register the debug secret printed in Logcat under Firebase Console > Security > App Check.
 */
object AppCheckInstaller {
    const val PROVIDER_NAME = "Debug App Check Provider"

    fun install() {
        Firebase.appCheck.installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
    }
}
