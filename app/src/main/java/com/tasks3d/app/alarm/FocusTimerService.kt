package com.tasks3d.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tasks3d.app.MainActivity
import com.tasks3d.app.R
import com.tasks3d.app.data.AppLanguage
import com.tasks3d.app.data.TasksRepository
import com.tasks3d.app.ui.theme.ArStrings
import com.tasks3d.app.ui.theme.EnStrings
import kotlinx.coroutines.*
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow

data class FocusTimerState(
    val isActive: Boolean = false,
    val isRunning: Boolean = false,
    val secondsLeft: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60
)

class FocusTimerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val secs = intent.getIntExtra(EXTRA_SECONDS, 25 * 60).coerceAtLeast(1)
                state.value = FocusTimerState(isActive = true, isRunning = true, secondsLeft = secs, totalSeconds = secs)
                startForeground(NOTIF_ID, buildNotification())
                startTicking()
            }
            ACTION_PAUSE -> {
                tickJob?.cancel()
                state.value = state.value.copy(isRunning = false)
                updateNotification()
            }
            ACTION_RESUME -> {
                if (state.value.isActive && state.value.secondsLeft > 0) {
                    state.value = state.value.copy(isRunning = true)
                    startForeground(NOTIF_ID, buildNotification())
                    startTicking()
                }
            }
            ACTION_CANCEL -> {
                tickJob?.cancel()
                state.value = FocusTimerState(isActive = false, isRunning = false, secondsLeft = state.value.totalSeconds, totalSeconds = state.value.totalSeconds)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_STICKY
    }

    private fun startTicking() {
        tickJob?.cancel()
        tickJob = serviceScope.launch {
            while (state.value.isRunning && state.value.secondsLeft > 0) {
                delay(1000L)
                if (!state.value.isRunning) break
                val next = (state.value.secondsLeft - 1).coerceAtLeast(0)
                state.value = state.value.copy(secondsLeft = next)
                if (next == 0) {
                    onTimerCompleted()
                    break
                } else {
                    updateNotification()
                }
            }
        }
    }

    private fun onTimerCompleted() {
        val lang = TasksRepository(this).getSavedLanguage()
        val strings = if (lang == AppLanguage.ENGLISH) EnStrings else ArStrings
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_DONE) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, strings.focusTimerTitle, NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true)
                }
            )
        }
        val openPending = PendingIntent.getActivity(
            this, 901,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val doneNotif = NotificationCompat.Builder(this, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notif_timer)
            .setColor(0xFFD4A373.toInt())
            .setContentTitle(strings.focusTimerTitle)
            .setContentText(if (lang == AppLanguage.ARABIC) "انتهى وقت التركيز! أحسنت 🎉" else "Focus session complete! Great job 🎉")
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .build()

        state.value = FocusTimerState(isActive = false, isRunning = false, secondsLeft = state.value.totalSeconds, totalSeconds = state.value.totalSeconds)
        stopForeground(STOP_FOREGROUND_REMOVE)
        manager.notify(NOTIF_DONE_ID, doneNotif)
        stopSelf()
    }

    private fun updateNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): android.app.Notification {
        val lang = TasksRepository(this).getSavedLanguage()
        val strings = if (lang == AppLanguage.ENGLISH) EnStrings else ArStrings
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_TIMER) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_TIMER, strings.focusTimerTitle, NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
        }

        val st = state.value
        val hhmmss = String.format(Locale.US, "%02d:%02d:%02d", st.secondsLeft / 3600, (st.secondsLeft % 3600) / 60, st.secondsLeft % 60)
        val isAr = lang == AppLanguage.ARABIC
        val statusText = if (st.isRunning) {
            if (isAr) "جلسة التركيز شغالة في الخلفية 🔥" else "Focus session running 🔥"
        } else {
            if (isAr) "متوقف مؤقتاً — اضغط كمل للمتابعة ⏸️" else "Paused — tap Resume to continue ⏸️"
        }

        val openPending = PendingIntent.getActivity(
            this, 900,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = Intent(this, FocusTimerService::class.java).apply {
            action = if (st.isRunning) ACTION_PAUSE else ACTION_RESUME
        }
        val togglePending = PendingIntent.getService(
            this, 902, toggleActionIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleLabel = if (st.isRunning) {
            if (isAr) "إيقاف" else "Stop"
        } else {
            if (isAr) "كمل" else "Resume"
        }

        val cancelPending = PendingIntent.getService(
            this, 903,
            Intent(this, FocusTimerService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelLabel = if (isAr) "إلغاء" else "Cancel"

        return NotificationCompat.Builder(this, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notif_timer)
            .setColor(0xFFD4A373.toInt())
            .setContentTitle("${strings.focusTimerTitle} • $hhmmss")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(st.totalSeconds.coerceAtLeast(1), (st.totalSeconds - st.secondsLeft).coerceAtLeast(0), false)
            .setContentIntent(openPending)
            .addAction(
                if (st.isRunning) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                toggleLabel,
                togglePending
            )
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, cancelLabel, cancelPending)
            .build()
    }

    override fun onDestroy() {
        tickJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        val state = MutableStateFlow(FocusTimerState())
        const val CHANNEL_TIMER = "tasks3d_focus_channel"
        const val CHANNEL_DONE = "tasks3d_focus_done_channel"
        const val NOTIF_ID = 7701
        const val NOTIF_DONE_ID = 7702
        const val ACTION_START = "com.tasks3d.app.FOCUS_START"
        const val ACTION_PAUSE = "com.tasks3d.app.FOCUS_PAUSE"
        const val ACTION_RESUME = "com.tasks3d.app.FOCUS_RESUME"
        const val ACTION_CANCEL = "com.tasks3d.app.FOCUS_CANCEL"
        const val EXTRA_SECONDS = "extra_focus_seconds"

        fun start(context: Context, seconds: Int) {
            ContextCompat.startForegroundService(context, Intent(context, FocusTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_SECONDS, seconds)
            })
        }

        fun pause(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).apply { action = ACTION_PAUSE })
        }

        fun resume(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, FocusTimerService::class.java).apply { action = ACTION_RESUME })
        }

        fun cancel(context: Context) {
            context.startService(Intent(context, FocusTimerService::class.java).apply { action = ACTION_CANCEL })
        }
    }
}
