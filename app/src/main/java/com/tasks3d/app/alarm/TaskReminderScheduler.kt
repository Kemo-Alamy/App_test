package com.tasks3d.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.tasks3d.app.MainActivity
import com.tasks3d.app.data.TaskEntity

class TaskReminderScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(task: TaskEntity) {
        cancel(task.id)
        val rawTrigger = task.dueDateMillis ?: return
        if (task.reminderMode == 0 || task.isCompleted || task.deletedAt != null) return
        val now = System.currentTimeMillis()
        if (rawTrigger <= now - 60_000L) return
        val triggerAt = maxOf(rawTrigger, now + 1500L)

        val pending = PendingIntent.getBroadcast(
            context, task.id.toInt(),
            Intent(context, TaskReminderReceiver::class.java).apply {
                putExtra(TaskReminderReceiver.EXTRA_TASK_ID, task.id)
                putExtra(TaskReminderReceiver.EXTRA_TITLE, task.title)
                putExtra(TaskReminderReceiver.EXTRA_NOTES, task.notes)
                putExtra(TaskReminderReceiver.EXTRA_IS_ALARM, task.reminderMode == 2)
                putExtra(TaskReminderReceiver.EXTRA_SOUND_URI, task.alarmSoundUri)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (task.reminderMode == 2) {
            val showIntent = PendingIntent.getActivity(
                context, task.id.toInt(),
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, showIntent), pending)
            return
        }

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true
        if (canExact) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        else alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
    }

    fun cancel(taskId: Long) {
        val pending = PendingIntent.getBroadcast(context, taskId.toInt(), Intent(context, TaskReminderReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
        if (pending != null) { alarmManager.cancel(pending); pending.cancel() }
    }
}
