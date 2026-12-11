package com.tasks3d.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tasks3d.app.data.TasksDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = TasksDatabase.getInstance(context.applicationContext).taskDao()
                val scheduler = TaskReminderScheduler(context.applicationContext)
                dao.getScheduledTasksOnce(System.currentTimeMillis()).forEach { scheduler.schedule(it) }
            } finally { pending.finish() }
        }
    }
}
