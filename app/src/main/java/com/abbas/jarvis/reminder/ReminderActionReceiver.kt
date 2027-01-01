package com.abbas.jarvis.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.abbas.jarvis.data.JarvisStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(TaskReminderScheduler.EXTRA_TASK_ID) ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                JarvisStore(context).updateTask(taskId) { it.copy(completed = true) }
                TaskReminderScheduler.cancel(context, taskId)
                NotificationManagerCompat.from(context).cancel(taskId.hashCode())
            } finally {
                pendingResult.finish()
            }
        }
    }
}
