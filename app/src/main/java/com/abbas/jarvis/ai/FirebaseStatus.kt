package com.abbas.jarvis.ai

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.initialize

object FirebaseStatus {
    @Volatile
    var isConfigured: Boolean = false
        private set

    @Volatile
    var statusDetail: String = "Firebase not initialized"
        private set

    fun initialize(context: Context) {
        val resId = context.resources.getIdentifier("google_app_id", "string", context.packageName)
        if (resId == 0) {
            isConfigured = false
            statusDetail = "Missing app/google-services.json. Add it from Firebase Console and rebuild."
            return
        }

        try {
            val app = FirebaseApp.getApps(context).firstOrNull() ?: Firebase.initialize(context = context)
            if (app != null) {
                AppCheckInstaller.install()
                isConfigured = true
                statusDetail = "Connected with ${AppCheckInstaller.PROVIDER_NAME}"
            } else {
                isConfigured = false
                statusDetail = "FirebaseApp returned null. Check app/google-services.json."
            }
        } catch (e: Exception) {
            isConfigured = false
            statusDetail = "Firebase init error: ${e.message ?: "Unknown error"}"
        }
    }
}
