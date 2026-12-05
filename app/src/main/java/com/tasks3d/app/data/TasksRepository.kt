package com.tasks3d.app.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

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

    fun observeLists(): Flow<List<TaskListEntity>> = dao.observeAllLists()

    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>> = dao.observeTasksForList(listId)

    fun observeStarredTasks(): Flow<List<TaskEntity>> = dao.observeStarredTasks()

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
        parentTaskId: Long? = null
    ): Long {
        return dao.insertTask(
            TaskEntity(
                listId = listId,
                parentTaskId = parentTaskId,
                title = title.trim(),
                notes = notes.trim(),
                dueDateMillis = dueDateMillis,
                hasTime = hasTime,
                isStarred = isStarred,
                priority = priority
            )
        )
    }

    suspend fun updateTask(task: TaskEntity) {
        dao.updateTask(task)
    }

    suspend fun toggleTaskCompleted(task: TaskEntity): TaskEntity {
        val nowCompleted = !task.isCompleted
        val updated = task.copy(
            isCompleted = nowCompleted,
            completedAt = if (nowCompleted) System.currentTimeMillis() else null
        )
        dao.updateTask(updated)
        return updated
    }

    suspend fun toggleTaskStarred(task: TaskEntity) {
        dao.updateTask(task.copy(isStarred = !task.isStarred))
    }

    suspend fun deleteTaskWithSubtasks(task: TaskEntity): List<TaskEntity> {
        val subtasks = dao.getSubtasksOnce(task.id)
        dao.deleteSubtasksOf(task.id)
        dao.deleteTask(task)
        return listOf(task) + subtasks
    }

    suspend fun restoreTasks(tasks: List<TaskEntity>) {
        tasks.forEach { dao.insertTask(it) }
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
