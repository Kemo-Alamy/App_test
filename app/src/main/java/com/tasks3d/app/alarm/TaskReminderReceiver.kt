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
import androidx.core.content.ContextCompat
import com.tasks3d.app.BuildConfig
import com.tasks3d.app.MainActivity
import com.tasks3d.app.R
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.data.GeminiAssistantClient
import com.tasks3d.app.data.TasksRepository
import com.tasks3d.app.ui.theme.ArStrings
import com.tasks3d.app.ui.theme.EnStrings
import com.tasks3d.app.ui.theme.HumorEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = TasksRepository(context)
        val lang = repo.getSavedLanguage()
        val strings = if (lang == AppLanguage.ENGLISH) EnStrings else ArStrings
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, 0L)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: strings.appName
        val notes = intent.getStringExtra(EXTRA_NOTES).orEmpty()
        val isAlarm = intent.getBooleanExtra(EXTRA_IS_ALARM, false)
        val soundUriStr = intent.getStringExtra(EXTRA_SOUND_URI).orEmpty()

        if (isAlarm) {
            ContextCompat.startForegroundService(context, Intent(context, AlarmSoundService::class.java).apply {
                putExtra(EXTRA_TASK_ID, taskId); putExtra(EXTRA_TITLE, title); putExtra(EXTRA_NOTES, notes); putExtra(EXTRA_SOUND_URI, soundUriStr)
            })
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val aiJoke = if (repo.getSassyMode()) {
                    withTimeoutOrNull(4500L) {
                        GeminiAssistantClient.generateAiJoke("notification", title, repo.getUserName(), lang, BuildConfig.GEMINI_PROXY_URL)
                    } ?: HumorEngine.notificationJoke(title, repo.getUserName(), lang)
                } else null

                val notifBody = if (aiJoke != null) {
                    if (notes.isNotBlank()) "$aiJoke\n$notes" else aiJoke
                } else {
                    if (notes.isNotBlank()) notes else strings.appName
                }

                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                ensureChannel(context, manager)
                val contentPending = PendingIntent.getActivity(context, taskId.toInt(), Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val completePending = PendingIntent.getBroadcast(context, (taskId + 4000).toInt(), Intent(context, NotificationActionReceiver::class.java).apply { action = NotificationActionReceiver.ACTION_MARK_COMPLETE; putExtra(EXTRA_TASK_ID, taskId) }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                val snoozePending = PendingIntent.getBroadcast(context, (taskId + 4500).toInt(), Intent(context, NotificationActionReceiver::class.java).apply { action = NotificationActionReceiver.ACTION_SNOOZE; putExtra(EXTRA_TASK_ID, taskId) }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

                val builder = NotificationCompat.Builder(context, CHANNEL_NOTIF)
                    .setSmallIcon(R.drawable.ic_notif_task)
                    .setColor(0xFFD4A373.toInt())
                    .setSubText(if (lang == AppLanguage.ARABIC) "تذكير مهمة" else "Task Reminder")
                    .setContentTitle(title)
                    .setContentText(notifBody)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
                    .setVibrate(longArrayOf(0, 250, 150, 250))
                    .setContentIntent(contentPending)
                    .addAction(android.R.drawable.checkbox_on_background, strings.markComplete, completePending)
                    .addAction(android.R.drawable.ic_popup_reminder, strings.snooze5m, snoozePending)

                manager.notify(taskId.toInt(), builder.build())
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun ensureChannel(context: Context, manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL_NOTIF) != null) return
        val audioAttr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        manager.createNotificationChannel(NotificationChannel(CHANNEL_NOTIF, context.getString(R.string.channel_notif_name), NotificationManager.IMPORTANCE_HIGH).apply {
            enableVibration(true); setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), audioAttr)
        })
    }

    companion object {
        const val CHANNEL_NOTIF = "tasks3d_notif_channel"
        const val EXTRA_TASK_ID = "extra_task_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_NOTES = "extra_notes"
        const val EXTRA_IS_ALARM = "extra_is_alarm"
        const val EXTRA_SOUND_URI = "extra_sound_uri"
    }
}
