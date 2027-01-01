package com.abbas.jarvis

import android.app.Application
import com.abbas.jarvis.ai.FirebaseStatus
import com.abbas.jarvis.data.JarvisStore
import com.abbas.jarvis.domain.ConfirmationGate
import com.abbas.jarvis.reminder.TaskReminderScheduler

class JarvisApplication : Application() {

    lateinit var store: JarvisStore
        private set

    val confirmationGate: ConfirmationGate = ConfirmationGate()

    override fun onCreate() {
        super.onCreate()
        store = JarvisStore(this)
        TaskReminderScheduler.ensureNotificationChannel(this)
        FirebaseStatus.initialize(this)
    }
}
