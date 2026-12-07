package com.tasks3d.app.data

import android.content.Context
import com.tasks3d.app.alarm.TaskReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

enum class SortOption {
    MY_ORDER,
    DUE_DATE,
    STARRED_FIRST,
    PRIORITY_HIGH
}

enum class AppLanguage(val code: String) {
    ARABIC("ar"),
    ENGLISH("en")
}

class TasksRepository(context: Context) {
    private val dao = TasksDatabase.getInstance(context).taskDao()
    private val prefs = context.getSharedPreferences("tasks_3d_prefs", Context.MODE_PRIVATE)
    private val scheduler = TaskReminderScheduler(context.applicationContext)

    fun observeLists(): Flow<List<TaskListEntity>> = dao.observeAllLists()

    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>> = dao.observeTasksForList(listId)

    fun observeStarredTasks(): Flow<List<TaskEntity>> = dao.observeStarredTasks()

    suspend fun getOverdueTasks(): List<TaskEntity> = dao.getOverdueTasksOnce(System.currentTimeMillis())

    suspend fun ensureDefaultList(defaultName: String): Long {
        if (dao.getListCount() == 0) {
            return dao.insertList(
                TaskListEntity(
                    name = defaultName,
                    isDefault = true,
                    sortOrder = 0
                )
            )
        }
        return -1L
    }

    suspend fun createList(name: String, sortOrder: Int): Long {
        return dao.insertList(
            TaskListEntity(
                name = name.trim(),
                isDefault = false,
                sortOrder = sortOrder
            )
        )
    }

    suspend fun renameList(list: TaskListEntity, newName: String) {
        dao.updateList(list.copy(name = newName.trim()))
    }

    suspend fun deleteList(list: TaskListEntity) {
        if (!list.isDefault) {
            dao.deleteList(list)
        }
    }

    suspend fun addTask(
        listId: Long,
        title: String,
        notes: String = "",
        dueDateMillis: Long? = null,
        hasTime: Boolean = false,
        isStarred: Boolean = false,
        priority: Int = 0,
        reminderMode: Int = 0,
        repeatRule: Int = 0,
        repeatDaysMask: Int = 0,
        alarmSoundUri: String = "",
        parentTaskId: Long? = null
    ): Long {
        val entity = TaskEntity(
            listId = listId,
            parentTaskId = parentTaskId,
            title = title.trim(),
            notes = notes.trim(),
            dueDateMillis = dueDateMillis,
            hasTime = hasTime,
            isStarred = isStarred,
            priority = priority,
            reminderMode = reminderMode,
            repeatRule = repeatRule,
            repeatDaysMask = repeatDaysMask,
            visibleFromMillis = 0L,
            alarmSoundUri = alarmSoundUri,
            sortOrder = (System.currentTimeMillis() / 1000L).toInt()
        )
        val id = dao.insertTask(entity)
        scheduler.schedule(entity.copy(id = id))
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        dao.updateTask(task)
        scheduler.schedule(task)
    }

    suspend fun swapTaskOrder(a: TaskEntity, b: TaskEntity) {
        val orderA = if (a.sortOrder == b.sortOrder) a.sortOrder else a.sortOrder
        val orderB = if (a.sortOrder == b.sortOrder) a.sortOrder + 1 else b.sortOrder
        dao.updateTasks(
            listOf(
                a.copy(sortOrder = orderB),
                b.copy(sortOrder = orderA)
            )
        )
    }

    suspend fun markTaskCompletedById(taskId: Long) {
        val task = dao.getTaskById(taskId) ?: return
        if (!task.isCompleted) {
            toggleTaskCompleted(task)
        }
    }

    suspend fun completeAllInList(listId: Long) {
        dao.completeAllInList(listId, System.currentTimeMillis())
    }

    suspend fun deleteAllInList(listId: Long) {
        dao.deleteAllInList(listId)
    }

    suspend fun toggleTaskCompleted(task: TaskEntity): TaskEntity {
        val nowCompleted = !task.isCompleted
        val updated = task.copy(
            isCompleted = nowCompleted,
            completedAt = if (nowCompleted) System.currentTimeMillis() else null
        )
        dao.updateTask(updated)
        if (nowCompleted) {
            scheduler.cancel(updated.id)
            if (updated.repeatRule > 0 && updated.parentTaskId == null) {
                val nextDue = computeNextOccurrence(
                    updated.dueDateMillis ?: System.currentTimeMillis(),
                    updated.repeatRule,
                    updated.repeatDaysMask
                )
                val visibleFrom = startOfDayMillis(nextDue)
                val nextTask = updated.copy(
                    id = 0,
                    isCompleted = false,
                    completedAt = null,
                    dueDateMillis = nextDue,
                    visibleFromMillis = visibleFrom,
                    createdAt = System.currentTimeMillis()
                )
                val newId = dao.insertTask(nextTask)
                scheduler.schedule(nextTask.copy(id = newId))
            }
        } else {
            scheduler.schedule(updated)
        }
        return updated
    }

    private fun startOfDayMillis(millis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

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
                            cal.add(Calendar.DAY_OF_YEAR, 1)
                            dayGuard++
                        }
                    }
                }
                else -> break
            }
            guard++
        } while ((cal.timeInMillis <= now || startOfDayMillis(cal.timeInMillis) <= startOfDayMillis(now)) && guard < 400)
        return cal.timeInMillis
    }

    suspend fun toggleTaskStarred(task: TaskEntity) {
        dao.updateTask(task.copy(isStarred = !task.isStarred))
    }

    suspend fun deleteTaskWithSubtasks(task: TaskEntity): List<TaskEntity> {
        val subtasks = dao.getSubtasksOnce(task.id)
        scheduler.cancel(task.id)
        dao.deleteSubtasksOf(task.id)
        dao.deleteTask(task)
        return listOf(task) + subtasks
    }

    suspend fun restoreTasks(tasks: List<TaskEntity>) {
        tasks.forEach {
            val id = dao.insertTask(it)
            scheduler.schedule(it.copy(id = id))
        }
    }

    suspend fun deleteCompletedInList(listId: Long) {
        dao.deleteCompletedInList(listId)
    }

    fun getSavedDarkTheme(): Boolean = prefs.getBoolean("dark_theme", true)
    fun saveDarkTheme(isDark: Boolean) = prefs.edit().putBoolean("dark_theme", isDark).apply()

    fun getSavedLanguage(): AppLanguage {
        val code = prefs.getString("app_lang", "ar") ?: "ar"
        return if (code == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC
    }

    fun saveLanguage(lang: AppLanguage) {
        prefs.edit().putString("app_lang", lang.code).apply()
    }

    fun getSavedSortOption(): SortOption {
        val ordinal = prefs.getInt("sort_option", 0)
        return SortOption.entries.getOrElse(ordinal) { SortOption.MY_ORDER }
    }

    fun saveSortOption(option: SortOption) {
        prefs.edit().putInt("sort_option", option.ordinal).apply()
    }
}
