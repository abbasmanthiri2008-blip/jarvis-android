package com.abbas.jarvis

import android.app.Application
import com.abbas.jarvis.ai.FirebaseStatus
import com.abbas.jarvis.data.JarvisStore
import com.abbas.jarvis.domain.ConfirmationGate
import com.abbas.jarvis.local.LocalLlmEngine
import com.abbas.jarvis.local.LocalModelManager
import com.abbas.jarvis.reminder.TaskReminderScheduler

class JarvisApplication : Application() {

    lateinit var store: JarvisStore
        private set

    lateinit var localModelManager: LocalModelManager
        private set

    lateinit var localLlmEngine: LocalLlmEngine
        private set

    val confirmationGate: ConfirmationGate = ConfirmationGate()

    override fun onCreate() {
        super.onCreate()
        store = JarvisStore(this)
        localModelManager = LocalModelManager(this, store)
        localLlmEngine = LocalLlmEngine(this)
        TaskReminderScheduler.ensureNotificationChannel(this)
        FirebaseStatus.initialize(this)
    }
}
