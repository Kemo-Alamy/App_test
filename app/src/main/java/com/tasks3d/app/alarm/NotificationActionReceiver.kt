package com.tasks3d.app.alarm

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tasks3d.app.data.TasksRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(TaskReminderReceiver.EXTRA_TASK_ID, 0L)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        context.stopService(Intent(context, AlarmSoundService::class.java))
        if (taskId > 0L) manager.cancel(taskId.toInt())

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = TasksRepository(context.applicationContext)
                when (intent.action) {
                    ACTION_MARK_COMPLETE -> if (taskId > 0L) repo.markTaskCompletedById(taskId)
                    ACTION_SNOOZE -> if (taskId > 0L) repo.snoozeTaskById(taskId, 5)
                }
            } finally { pendingResult.finish() }
        }
    }
    companion object {
        const val ACTION_STOP_ALARM = "com.tasks3d.app.ACTION_STOP_ALARM"
        const val ACTION_MARK_COMPLETE = "com.tasks3d.app.ACTION_MARK_COMPLETE"
        const val ACTION_SNOOZE = "com.tasks3d.app.ACTION_SNOOZE"
    }
}
