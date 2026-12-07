package com.tasks3d.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.tasks3d.app.MainActivity
import com.tasks3d.app.R
import com.tasks3d.app.data.TasksDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TasksWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateAllWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun refreshWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TasksWidgetProvider::class.java))
            if (ids.isNotEmpty()) updateAllWidgets(context, manager, ids)
        }

        private fun updateAllWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            CoroutineScope(Dispatchers.IO).launch {
                val tasks = runCatching {
                    TasksDatabase.getInstance(context).taskDao().getWidgetTasksOnce(System.currentTimeMillis())
                }.getOrDefault(emptyList())
                val summary = if (tasks.isEmpty()) context.getString(R.string.widget_desc) else tasks.joinToString("\n") { "• ${it.title}" }
                val pending = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                ids.forEach { widgetId ->
                    val views = RemoteViews(context.packageName, R.layout.tasks_widget).apply {
                        setTextViewText(R.id.widget_summary, summary)
                        setOnClickPendingIntent(R.id.widget_root, pending)
                    }
                    manager.updateAppWidget(widgetId, views)
                }
            }
        }
    }
}
