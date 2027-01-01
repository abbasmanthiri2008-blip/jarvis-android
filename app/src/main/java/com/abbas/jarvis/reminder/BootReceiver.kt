package com.abbas.jarvis.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.abbas.jarvis.data.JarvisStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val tasks = JarvisStore(context).getTasks()
                tasks.filter { !it.completed && it.reminderEnabled }.forEach { task ->
                    TaskReminderScheduler.schedule(context, task)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
