package com.tasks3d.app.data

import android.content.Context
import com.tasks3d.app.alarm.TaskReminderScheduler
import com.tasks3d.app.widget.TasksWidgetProvider
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class SortOption { MY_ORDER, DUE_DATE, STARRED_FIRST, PRIORITY_HIGH }
enum class AppLanguage(val code: String) { ARABIC("ar"), ENGLISH("en") }

class TasksRepository(private val context: Context) {
    private val dao = TasksDatabase.getInstance(context).taskDao()
    private val prefs = context.getSharedPreferences("tasks_3d_prefs", Context.MODE_PRIVATE)
    private val scheduler = TaskReminderScheduler(context.applicationContext)
    val authHelper = FirebaseAuthHelper(context.applicationContext)

    fun observeLists(): Flow<List<TaskListEntity>> = dao.observeAllLists()
    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>> = dao.observeTasksForList(listId)
    fun observeStarredTasks(): Flow<List<TaskEntity>> = dao.observeStarredTasks()
    fun observeTrashTasks(): Flow<List<TaskEntity>> = dao.observeTrashTasks()

    suspend fun getTaskById(taskId: Long): TaskEntity? = dao.getTaskById(taskId)

    suspend fun getOverdueTasks(): List<TaskEntity> = dao.getOverdueTasksOnce(System.currentTimeMillis() - 3L * 60 * 60 * 1000)

    suspend fun purgeOldTrash() { dao.purgeOldTrash(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000) }
    suspend fun restoreFromTrash(taskId: Long) {
        dao.restoreFromTrash(taskId)
        dao.getTaskById(taskId)?.let { scheduler.schedule(it) }
        TasksWidgetProvider.refreshWidgets(context)
    }
    suspend fun emptyTrash() = dao.emptyTrash()

    suspend fun ensureDefaultList(defaultName: String): Long {
        if (dao.getListCount() == 0) return dao.insertList(TaskListEntity(name = defaultName, isDefault = true, sortOrder = 0))
        return -1L
    }

    suspend fun createList(name: String, sortOrder: Int): Long = dao.insertList(TaskListEntity(name = name.trim(), isDefault = false, sortOrder = sortOrder))
    suspend fun renameList(list: TaskListEntity, newName: String) = dao.updateList(list.copy(name = newName.trim()))
    suspend fun toggleListLock(list: TaskListEntity) = dao.updateList(list.copy(isLocked = !list.isLocked))
    suspend fun deleteList(list: TaskListEntity) { if (!list.isDefault) dao.deleteList(list) }

    suspend fun addTask(
        listId: Long, title: String, notes: String = "", dueDateMillis: Long? = null,
        hasTime: Boolean = false, isStarred: Boolean = false, priority: Int = 0,
        reminderMode: Int = 0, repeatRule: Int = 0, repeatDaysMask: Int = 0,
        alarmSoundUri: String = "", parentTaskId: Long? = null
    ): Long {
        val entity = TaskEntity(
            listId = listId, parentTaskId = parentTaskId, title = title.trim(), notes = notes.trim(),
            dueDateMillis = dueDateMillis, hasTime = hasTime, isStarred = isStarred, priority = priority,
            reminderMode = reminderMode, repeatRule = repeatRule, repeatDaysMask = repeatDaysMask,
            visibleFromMillis = 0L, alarmSoundUri = alarmSoundUri, sortOrder = (System.currentTimeMillis() / 1000L).toInt()
        )
        val id = dao.insertTask(entity)
        scheduler.schedule(entity.copy(id = id))
        TasksWidgetProvider.refreshWidgets(context)
        runCatching { authHelper.syncTasksToCloud(dao.getAllTasksOnce()) }
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        dao.updateTask(task)
        scheduler.schedule(task)
        TasksWidgetProvider.refreshWidgets(context)
        runCatching { authHelper.syncTasksToCloud(dao.getAllTasksOnce()) }
    }

    suspend fun swapTaskOrder(a: TaskEntity, b: TaskEntity) {
        val orderA = a.sortOrder
        val orderB = if (a.sortOrder == b.sortOrder) a.sortOrder + 1 else b.sortOrder
        dao.updateTasks(listOf(a.copy(sortOrder = orderB), b.copy(sortOrder = orderA)))
        TasksWidgetProvider.refreshWidgets(context)
    }

    suspend fun markTaskCompletedById(taskId: Long) {
        val task = dao.getTaskById(taskId) ?: return
        if (!task.isCompleted) toggleTaskCompleted(task)
    }

    suspend fun snoozeTaskById(taskId: Long, minutes: Int) {
        val task = dao.getTaskById(taskId) ?: return
        val snoozeTime = System.currentTimeMillis() + minutes * 60_000L
        val updated = task.copy(dueDateMillis = snoozeTime, hasTime = true, reminderMode = if (task.reminderMode == 0) 1 else task.reminderMode)
        dao.updateTask(updated)
        scheduler.schedule(updated)
    }

    suspend fun postponeTodayTasksToTomorrow(): Int {
        val now = System.currentTimeMillis()
        val endOfToday = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59) }.timeInMillis
        val tomorrow9Am = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
        val active = dao.getAllTasksOnce().filter { !it.isCompleted && it.parentTaskId == null && it.visibleFromMillis <= now && (it.dueDateMillis == null || it.dueDateMillis <= endOfToday) }
        active.forEach { t ->
            val updated = t.copy(dueDateMillis = tomorrow9Am, hasTime = true)
            dao.updateTask(updated)
            scheduler.schedule(updated)
        }
        TasksWidgetProvider.refreshWidgets(context)
        return active.size
    }

    suspend fun completeAllInList(listId: Long) { dao.completeAllInList(listId, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context) }
    suspend fun deleteAllInList(listId: Long) { dao.softDeleteAllInList(listId, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context) }

    suspend fun toggleTaskCompleted(task: TaskEntity): TaskEntity {
        val nowCompleted = !task.isCompleted
        val updated = task.copy(isCompleted = nowCompleted, completedAt = if (nowCompleted) System.currentTimeMillis() else null)
        dao.updateTask(updated)
        if (nowCompleted) {
            recordDailyStreak()
            scheduler.cancel(updated.id)
            if (updated.repeatRule > 0 && updated.parentTaskId == null) {
                val nextDue = computeNextOccurrence(updated.dueDateMillis ?: System.currentTimeMillis(), updated.repeatRule, updated.repeatDaysMask)
                val nextTask = updated.copy(id = 0, isCompleted = false, completedAt = null, dueDateMillis = nextDue, visibleFromMillis = startOfDayMillis(nextDue), createdAt = System.currentTimeMillis())
                val newId = dao.insertTask(nextTask)
                scheduler.schedule(nextTask.copy(id = newId))
            }
        } else {
            scheduler.schedule(updated)
        }
        TasksWidgetProvider.refreshWidgets(context)
        runCatching { authHelper.syncTasksToCloud(dao.getAllTasksOnce()) }
        return updated
    }

    private fun startOfDayMillis(millis: Long): Long = Calendar.getInstance().apply { timeInMillis = millis; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    private fun computeNextOccurrence(baseMillis: Long, repeatRule: Int, repeatDaysMask: Int): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply { timeInMillis = baseMillis }
        var guard = 0
        do {
            when (repeatRule) {
                1 -> cal.add(Calendar.DAY_OF_YEAR, 1)
                2 -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                3 -> cal.add(Calendar.MONTH, 1)
                4 -> {
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    if (repeatDaysMask != 0) {
                        var dayGuard = 0
                        while (dayGuard < 8) {
                            val dowBit = 1 shl (cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY)
                            if ((repeatDaysMask and dowBit) != 0) break
                            cal.add(Calendar.DAY_OF_YEAR, 1); dayGuard++
                        }
                    }
                }
                else -> break
            }
            guard++
        } while ((cal.timeInMillis <= now || startOfDayMillis(cal.timeInMillis) <= startOfDayMillis(now)) && guard < 400)
        return cal.timeInMillis
    }

    suspend fun toggleTaskStarred(task: TaskEntity) { dao.updateTask(task.copy(isStarred = !task.isStarred)) }
    suspend fun softDeleteTask(task: TaskEntity) { scheduler.cancel(task.id); dao.softDeleteTaskAndSubtasks(task.id, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context); runCatching { authHelper.syncTasksToCloud(dao.getAllTasksOnce()) } }
    suspend fun deleteCompletedInList(listId: Long) { dao.deleteCompletedInList(listId); TasksWidgetProvider.refreshWidgets(context) }

    suspend fun exportBackupJson(): String {
        val lists = dao.getAllListsOnce()
        val tasks = dao.getAllTasksOnce()
        val root = JSONObject()
        val listsArr = JSONArray()
        lists.forEach { l -> listsArr.put(JSONObject().apply { put("id", l.id); put("name", l.name); put("isDefault", l.isDefault); put("isLocked", l.isLocked); put("sortOrder", l.sortOrder) }) }
        val tasksArr = JSONArray()
        tasks.forEach { t ->
            tasksArr.put(JSONObject().apply {
                put("listId", t.listId); put("title", t.title); put("notes", t.notes); put("dueDateMillis", t.dueDateMillis ?: JSONObject.NULL)
                put("hasTime", t.hasTime); put("isCompleted", t.isCompleted); put("isStarred", t.isStarred); put("priority", t.priority)
                put("reminderMode", t.reminderMode); put("repeatRule", t.repeatRule); put("repeatDaysMask", t.repeatDaysMask); put("sortOrder", t.sortOrder)
            })
        }
        root.put("lists", listsArr); root.put("tasks", tasksArr)
        return root.toString(2)
    }

    suspend fun importBackupJson(json: String): Int {
        val root = JSONObject(json)
        val listsArr = root.getJSONArray("lists")
        val idMap = mutableMapOf<Long, Long>()
        for (i in 0 until listsArr.length()) {
            val obj = listsArr.getJSONObject(i)
            idMap[obj.getLong("id")] = dao.insertList(TaskListEntity(name = obj.getString("name"), isDefault = false, isLocked = obj.optBoolean("isLocked", false), sortOrder = obj.optInt("sortOrder", i)))
        }
        val defaultListId = dao.getAllListsOnce().firstOrNull()?.id ?: 1L
        val tasksArr = root.getJSONArray("tasks")
        var count = 0
        for (i in 0 until tasksArr.length()) {
            val obj = tasksArr.getJSONObject(i)
            val entity = TaskEntity(
                listId = idMap[obj.optLong("listId")] ?: defaultListId,
                title = obj.getString("title"), notes = obj.optString("notes", ""),
                dueDateMillis = if (obj.isNull("dueDateMillis")) null else obj.getLong("dueDateMillis"),
                hasTime = obj.optBoolean("hasTime", false), isCompleted = obj.optBoolean("isCompleted", false),
                isStarred = obj.optBoolean("isStarred", false), priority = obj.optInt("priority", 0),
                reminderMode = obj.optInt("reminderMode", 0), repeatRule = obj.optInt("repeatRule", 0),
                repeatDaysMask = obj.optInt("repeatDaysMask", 0), sortOrder = obj.optInt("sortOrder", i)
            )
            val id = dao.insertTask(entity)
            scheduler.schedule(entity.copy(id = id))
            count++
        }
        TasksWidgetProvider.refreshWidgets(context)
        return count
    }

    private fun recordDailyStreak() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val lastDay = prefs.getString("streak_last_day", "")
        val total = prefs.getInt("total_completed_all_time", 0) + 1
        prefs.edit().putInt("total_completed_all_time", total).apply()
        if (lastDay == today) return
        val yesterday = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 24L * 60 * 60 * 1000))
        val currentStreak = if (lastDay == yesterday) prefs.getInt("streak_days", 0) + 1 else 1
        prefs.edit().putString("streak_last_day", today).putInt("streak_days", currentStreak).apply()
    }

    fun getStreakDays(): Int = prefs.getInt("streak_days", 0)
    fun getTotalCompletedAllTime(): Int = prefs.getInt("total_completed_all_time", 0)
    fun getSavedDarkTheme(): Boolean = prefs.getBoolean("dark_theme", true)
    fun saveDarkTheme(isDark: Boolean) = prefs.edit().putBoolean("dark_theme", isDark).apply()
    fun getSavedLanguage(): AppLanguage = if ((prefs.getString("app_lang", "ar") ?: "ar") == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC
    fun saveLanguage(lang: AppLanguage) = prefs.edit().putString("app_lang", lang.code).apply()
    fun getSavedSortOption(): SortOption = SortOption.entries.getOrElse(prefs.getInt("sort_option", 0)) { SortOption.MY_ORDER }
    fun saveSortOption(option: SortOption) = prefs.edit().putInt("sort_option", option.ordinal).apply()
    fun getSassyMode(): Boolean = prefs.getBoolean("sassy_mode", true)
    fun saveSassyMode(enabled: Boolean) = prefs.edit().putBoolean("sassy_mode", enabled).apply()
    fun getUserName(): String = prefs.getString("user_name", "") ?: ""
    fun saveUserName(name: String) = prefs.edit().putString("user_name", name.trim()).apply()
    fun getGeminiProxyUrl(): String = prefs.getString("gemini_proxy_url", "") ?: ""
    fun saveGeminiProxyUrl(url: String) = prefs.edit().putString("gemini_proxy_url", url.trim()).apply()
}
