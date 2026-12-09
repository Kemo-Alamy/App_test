package com.tasks3d.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.tasks3d.app.MainActivity
import com.tasks3d.app.QuickAddTaskActivity
import com.tasks3d.app.R
import com.tasks3d.app.data.TasksDatabase
import com.tasks3d.app.data.TasksRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class TasksWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_COMPLETE_TASK -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
                if (taskId > 0L) {
                    CoroutineScope(Dispatchers.IO).launch {
                        TasksRepository(context).markTaskCompletedById(taskId)
                        refreshWidgets(context)
                    }
                }
            }
            ACTION_NEXT_LIST -> {
                CoroutineScope(Dispatchers.IO).launch {
                    val lists = TasksDatabase.getInstance(context).taskDao().getAllListsOnce()
                    if (lists.isNotEmpty()) {
                        val prefs = context.getSharedPreferences("tasks_3d_prefs", Context.MODE_PRIVATE)
                        val cur = prefs.getLong("widget_list_id", -1L)
                        val idx = lists.indexOfFirst { it.id == cur }
                        val next = lists[(idx + 1) % lists.size]
                        prefs.edit().putLong("widget_list_id", next.id).apply()
                    }
                    refreshWidgets(context)
                }
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE_TASK = "com.tasks3d.app.WIDGET_COMPLETE_TASK"
        const val ACTION_NEXT_LIST = "com.tasks3d.app.WIDGET_NEXT_LIST"
        const val EXTRA_TASK_ID = "widget_task_id"

        fun refreshWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TasksWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateAllWidgets(context, manager, ids)
        }

        private fun updateAllWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            CoroutineScope(Dispatchers.IO).launch {
                val dao = TasksDatabase.getInstance(context).taskDao()
                val lists = runCatching { dao.getAllListsOnce() }.getOrDefault(emptyList())
                val prefs = context.getSharedPreferences("tasks_3d_prefs", Context.MODE_PRIVATE)
                val savedListId = prefs.getLong("widget_list_id", -1L)
                val activeList = lists.firstOrNull { it.id == savedListId } ?: lists.firstOrNull()
                val now = System.currentTimeMillis()
                val allTasks = runCatching { dao.getAllTasksOnce() }.getOrDefault(emptyList())
                val tasks = allTasks.filter {
                    !it.isCompleted && it.deletedAt == null && it.parentTaskId == null &&
                        it.visibleFromMillis <= now && (activeList == null || it.listId == activeList.id)
                }.sortedBy { it.dueDateMillis ?: Long.MAX_VALUE }.take(5)

                val openAppIntent = PendingIntent.getActivity(
                    context, 10,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val openAddIntent = PendingIntent.getActivity(
                    context, 11,
                    Intent(context, QuickAddTaskActivity::class.java).apply {
                        putExtra("widget_list_id", activeList?.id ?: -1L)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val nextListIntent = PendingIntent.getBroadcast(
                    context, 12,
                    Intent(context, TasksWidgetProvider::class.java).apply { action = ACTION_NEXT_LIST },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val rowIds = intArrayOf(R.id.widget_row_0, R.id.widget_row_1, R.id.widget_row_2, R.id.widget_row_3, R.id.widget_row_4)
                val checkIds = intArrayOf(R.id.widget_check_0, R.id.widget_check_1, R.id.widget_check_2, R.id.widget_check_3, R.id.widget_check_4)
                val titleIds = intArrayOf(R.id.widget_title_0, R.id.widget_title_1, R.id.widget_title_2, R.id.widget_title_3, R.id.widget_title_4)
                val dueIds = intArrayOf(R.id.widget_due_0, R.id.widget_due_1, R.id.widget_due_2, R.id.widget_due_3, R.id.widget_due_4)

                ids.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.tasks_widget)
                    views.setTextViewText(R.id.widget_list_name, "${activeList?.name ?: "Tasks"} ▾")
                    views.setOnClickPendingIntent(R.id.widget_list_name, nextListIntent)
                    views.setOnClickPendingIntent(R.id.widget_add_btn, openAddIntent)
                    views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)

                    if (tasks.isEmpty()) {
                        views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_empty, View.GONE)
                    }

                    for (i in 0 until 5) {
                        if (i < tasks.size) {
                            val t = tasks[i]
                            views.setViewVisibility(rowIds[i], View.VISIBLE)
                            views.setTextViewText(titleIds[i], t.title)
                            val isOverdue = t.dueDateMillis != null && t.dueDateMillis + 3L * 60 * 60 * 1000 < now
                            views.setImageViewResource(checkIds[i], if (isOverdue) R.drawable.widget_circle_overdue else R.drawable.widget_circle_normal)
                            if (t.dueDateMillis != null) {
                                val fmt = SimpleDateFormat(if (t.hasTime) "EEE • h:mm a" else "EEE, d MMM", Locale.getDefault())
                                views.setTextViewText(dueIds[i], "🕒 ${fmt.format(Date(t.dueDateMillis))}")
                                views.setTextColor(dueIds[i], if (isOverdue) 0xFFEF4444.toInt() else 0xFF7AB2E1.toInt())
                                views.setViewVisibility(dueIds[i], View.VISIBLE)
                            } else {
                                views.setViewVisibility(dueIds[i], View.GONE)
                            }
                            val completeIntent = PendingIntent.getBroadcast(
                                context, (200 + t.id).toInt(),
                                Intent(context, TasksWidgetProvider::class.java).apply {
                                    action = ACTION_COMPLETE_TASK
                                    putExtra(EXTRA_TASK_ID, t.id)
                                },
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            views.setOnClickPendingIntent(checkIds[i], completeIntent)
                            views.setOnClickPendingIntent(rowIds[i], openAppIntent)
                        } else {
                            views.setViewVisibility(rowIds[i], View.GONE)
                        }
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
