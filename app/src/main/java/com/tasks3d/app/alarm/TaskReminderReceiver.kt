package com.tasks3d.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import com.tasks3d.app.MainActivity
import com.tasks3d.app.R

class TaskReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: context.getString(R.string.app_name)
        val notes = intent.getStringExtra(EXTRA_NOTES).orEmpty()
        val isAlarm = intent.getBooleanExtra(EXTRA_IS_ALARM, false)

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = if (isAlarm) CHANNEL_ALARM else CHANNEL_NOTIF
        ensureChannel(context, manager, channelId, isAlarm)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            taskId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val soundUri = if (isAlarm) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(if (notes.isNotBlank()) notes else context.getString(R.string.app_name))
            .setPriority(if (isAlarm) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setSound(soundUri)
            .setVibrate(if (isAlarm) longArrayOf(0, 500, 250, 500, 250, 700) else longArrayOf(0, 250, 150, 250))
            .setContentIntent(contentPending)

        if (isAlarm) {
            builder.setFullScreenIntent(contentPending, true)
        }

        manager.notify(taskId.toInt(), builder.build())
    }

    private fun ensureChannel(
        context: Context,
        manager: NotificationManager,
        channelId: String,
        isAlarm: Boolean
    ) {
        if (manager.getNotificationChannel(channelId) != null) return
        val name = if (isAlarm) {
            context.getString(R.string.channel_alarm_name)
        } else {
            context.getString(R.string.channel_notif_name)
        }
        val soundUri = if (isAlarm) {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        }
        val audioAttr = AudioAttributes.Builder()
            .setUsage(if (isAlarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val channel = NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true)
            setSound(soundUri, audioAttr)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_NOTIF = "tasks3d_notif_channel"
        const val CHANNEL_ALARM = "tasks3d_alarm_channel"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_NOTES = "extra_notes"
        const val EXTRA_IS_ALARM = "extra_is_alarm"
    }
}
