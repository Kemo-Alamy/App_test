package com.tasks3d.app.data

import android.content.Context
import com.tasks3d.app.alarm.TaskReminderScheduler
import com.tasks3d.app.widget.TasksWidgetProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    private val syncMutex = Mutex()
    private var lastUniqueTs = 0L

    @Synchronized
    private fun nextUniqueTimestamp(): Long {
        val now = System.currentTimeMillis()
        lastUniqueTs = if (now <= lastUniqueTs) lastUniqueTs + 1 else now
        return lastUniqueTs
    }

    fun observeLists(): Flow<List<TaskListEntity>> = dao.observeAllLists()
    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>> = dao.observeTasksForList(listId)
    fun observeStarredTasks(): Flow<List<TaskEntity>> = dao.observeStarredTasks()
    fun observeTrashTasks(): Flow<List<TaskEntity>> = dao.observeTrashTasks()

    suspend fun getTaskById(taskId: Long): TaskEntity? = dao.getTaskById(taskId)

    suspend fun getOverdueTasks(): List<TaskEntity> = dao.getOverdueTasksOnce(System.currentTimeMillis() - 3L * 60 * 60 * 1000)

    suspend fun syncToCloud() {
        runCatching {
            authHelper.syncAllToCloud(dao.getAllListsOnce(), dao.getAllTasksIncludingDeletedOnce())
        }
    }

    suspend fun pullAndMergeFromCloud() {
        val (lists, tasks) = authHelper.pullFromCloudOnce()
        if (lists.isNotEmpty()) mergeCloudLists(lists)
        if (tasks.isNotEmpty()) mergeCloudTasks(tasks)
    }

    suspend fun mergeCloudLists(cloudLists: List<CloudTaskList>) = syncMutex.withLock {
        val localLists = dao.getAllListsOnce()
        cloudLists.forEach { cl ->
            if (cl.isDefault) {
                val def = localLists.firstOrNull { it.isDefault }
                if (def == null) {
                    dao.insertList(TaskListEntity(name = cl.name, isDefault = true, isLocked = cl.isLocked, sortOrder = cl.sortOrder, createdAt = cl.createdAt))
                }
            } else {
                val existing = dao.getListByCreatedAt(cl.createdAt)
                    ?: localLists.firstOrNull { !it.isDefault && it.name == cl.name }
                if (existing == null) {
                    dao.insertList(TaskListEntity(name = cl.name, isDefault = false, isLocked = cl.isLocked, sortOrder = cl.sortOrder, createdAt = cl.createdAt))
                } else if (existing.name != cl.name || existing.isLocked != cl.isLocked || existing.sortOrder != cl.sortOrder) {
                    dao.updateList(existing.copy(name = cl.name, isLocked = cl.isLocked, sortOrder = cl.sortOrder))
                }
            }
        }
    }

    suspend fun mergeCloudTasks(cloudTasks: List<CloudTask>) = syncMutex.withLock {
        if (cloudTasks.isEmpty()) return@withLock
        var changed = false
        val allLists = dao.getAllListsOnce().toMutableList()
        val defaultList = allLists.firstOrNull { it.isDefault } ?: allLists.firstOrNull()

        suspend fun resolveListId(listKey: String, listName: String): Long {
            if (listKey == "default" && defaultList != null) return defaultList.id
            val ts = listKey.removePrefix("list_").toLongOrNull()
            if (ts != null) {
                allLists.firstOrNull { it.createdAt == ts }?.let { return it.id }
            }
            allLists.firstOrNull { it.name == listName }?.let { return it.id }
            val createdAt = ts ?: nextUniqueTimestamp()
            val newId = dao.insertList(TaskListEntity(name = listName.ifBlank { "My Tasks" }, isDefault = false, sortOrder = allLists.size, createdAt = createdAt))
            dao.getListByCreatedAt(createdAt)?.let { allLists.add(it) }
            return newId
        }

        val parents = cloudTasks.filter { it.parentCreatedAt == null }
        val subtasks = cloudTasks.filter { it.parentCreatedAt != null }

        suspend fun upsertCloudTask(ct: CloudTask, parentLocalId: Long?) {
            val targetListId = resolveListId(ct.listKey, ct.listName)
            val local = dao.getTaskByCreatedAt(ct.createdAt)
            if (local == null) {
                val entity = TaskEntity(
                    listId = targetListId,
                    parentTaskId = parentLocalId,
                    title = ct.title,
                    notes = ct.notes,
                    dueDateMillis = ct.dueDateMillis,
                    hasTime = ct.hasTime,
                    isCompleted = ct.isCompleted,
                    completedAt = ct.completedAt,
                    isStarred = ct.isStarred,
                    priority = ct.priority,
                    reminderMode = ct.reminderMode,
                    repeatRule = ct.repeatRule,
                    repeatDaysMask = ct.repeatDaysMask,
                    visibleFromMillis = ct.visibleFromMillis,
                    deletedAt = ct.deletedAt,
                    alarmSoundUri = ct.alarmSoundUri,
                    sortOrder = ct.sortOrder,
                    createdAt = ct.createdAt
                )
                val newId = dao.insertTask(entity)
                if (!entity.isCompleted && entity.deletedAt == null && entity.reminderMode > 0) {
                    scheduler.schedule(entity.copy(id = newId))
                }
                changed = true
            } else {
                val differs = local.listId != targetListId ||
                    local.parentTaskId != parentLocalId ||
                    local.title != ct.title ||
                    local.notes != ct.notes ||
                    local.dueDateMillis != ct.dueDateMillis ||
                    local.hasTime != ct.hasTime ||
                    local.isCompleted != ct.isCompleted ||
                    local.completedAt != ct.completedAt ||
                    local.isStarred != ct.isStarred ||
                    local.priority != ct.priority ||
                    local.reminderMode != ct.reminderMode ||
                    local.repeatRule != ct.repeatRule ||
                    local.repeatDaysMask != ct.repeatDaysMask ||
                    local.visibleFromMillis != ct.visibleFromMillis ||
                    local.deletedAt != ct.deletedAt ||
                    local.alarmSoundUri != ct.alarmSoundUri ||
                    local.sortOrder != ct.sortOrder
                if (differs) {
                    val updated = local.copy(
                        listId = targetListId,
                        parentTaskId = parentLocalId,
                        title = ct.title,
                        notes = ct.notes,
                        dueDateMillis = ct.dueDateMillis,
                        hasTime = ct.hasTime,
                        isCompleted = ct.isCompleted,
                        completedAt = ct.completedAt,
                        isStarred = ct.isStarred,
                        priority = ct.priority,
                        reminderMode = ct.reminderMode,
                        repeatRule = ct.repeatRule,
                        repeatDaysMask = ct.repeatDaysMask,
                        visibleFromMillis = ct.visibleFromMillis,
                        deletedAt = ct.deletedAt,
                        alarmSoundUri = ct.alarmSoundUri,
                        sortOrder = ct.sortOrder
                    )
                    dao.updateTask(updated)
                    if (updated.isCompleted || updated.deletedAt != null || updated.reminderMode == 0) {
                        scheduler.cancel(updated.id)
                    } else {
                        scheduler.schedule(updated)
                    }
                    changed = true
                }
            }
        }

        parents.forEach { upsertCloudTask(it, null) }
        subtasks.forEach { st ->
            val parentId = st.parentCreatedAt?.let { dao.getTaskByCreatedAt(it)?.id }
            if (parentId != null) upsertCloudTask(st, parentId)
        }

        if (changed) TasksWidgetProvider.refreshWidgets(context)
    }

    suspend fun purgeOldTrash() { dao.purgeOldTrash(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000) }
    suspend fun restoreFromTrash(taskId: Long) {
        dao.restoreFromTrash(taskId)
        dao.getTaskById(taskId)?.let { scheduler.schedule(it) }
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
    }
    suspend fun emptyTrash() = dao.emptyTrash()

    suspend fun ensureDefaultList(defaultName: String): Long {
        if (dao.getListCount() == 0) return dao.insertList(TaskListEntity(name = defaultName, isDefault = true, sortOrder = 0, createdAt = nextUniqueTimestamp()))
        return -1L
    }

    suspend fun createList(name: String, sortOrder: Int): Long {
        val id = dao.insertList(TaskListEntity(name = name.trim(), isDefault = false, sortOrder = sortOrder, createdAt = nextUniqueTimestamp()))
        syncToCloud()
        return id
    }
    suspend fun renameList(list: TaskListEntity, newName: String) {
        dao.updateList(list.copy(name = newName.trim()))
        syncToCloud()
    }
    suspend fun toggleListLock(list: TaskListEntity) {
        dao.updateList(list.copy(isLocked = !list.isLocked))
        syncToCloud()
    }
    suspend fun deleteList(list: TaskListEntity) {
        if (!list.isDefault) {
            dao.getAllTasksOnce().filter { it.listId == list.id }.forEach { scheduler.cancel(it.id) }
            dao.deleteList(list)
            TasksWidgetProvider.refreshWidgets(context)
            runCatching { authHelper.deleteListFromCloud(list) }
        }
    }

    suspend fun addTask(
        listId: Long, title: String, notes: String = "", dueDateMillis: Long? = null,
        hasTime: Boolean = false, isStarred: Boolean = false, priority: Int = 0,
        reminderMode: Int = 0, repeatRule: Int = 0, repeatDaysMask: Int = 0,
        alarmSoundUri: String = "", parentTaskId: Long? = null
    ): Long {
        val ts = nextUniqueTimestamp()
        val entity = TaskEntity(
            listId = listId, parentTaskId = parentTaskId, title = title.trim(), notes = notes.trim(),
            dueDateMillis = dueDateMillis, hasTime = hasTime, isStarred = isStarred, priority = priority,
            reminderMode = reminderMode, repeatRule = repeatRule, repeatDaysMask = repeatDaysMask,
            visibleFromMillis = 0L, alarmSoundUri = alarmSoundUri, sortOrder = (ts / 1000L).toInt(),
            createdAt = ts
        )
        val id = dao.insertTask(entity)
        scheduler.schedule(entity.copy(id = id))
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
        return id
    }

    suspend fun updateTask(task: TaskEntity) {
        dao.updateTask(task)
        scheduler.schedule(task)
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
    }

    suspend fun swapTaskOrder(a: TaskEntity, b: TaskEntity) {
        val orderA = a.sortOrder
        val orderB = if (a.sortOrder == b.sortOrder) a.sortOrder + 1 else b.sortOrder
        dao.updateTasks(listOf(a.copy(sortOrder = orderB), b.copy(sortOrder = orderA)))
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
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
        syncToCloud()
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
        syncToCloud()
        return active.size
    }

    suspend fun completeAllInList(listId: Long) { dao.completeAllInList(listId, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context); syncToCloud() }
    suspend fun deleteAllInList(listId: Long) { dao.softDeleteAllInList(listId, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context); syncToCloud() }

    suspend fun toggleTaskCompleted(task: TaskEntity): TaskEntity {
        val nowCompleted = !task.isCompleted
        val updated = task.copy(isCompleted = nowCompleted, completedAt = if (nowCompleted) System.currentTimeMillis() else null)
        dao.updateTask(updated)
        if (nowCompleted) {
            recordDailyStreak()
            scheduler.cancel(updated.id)
            if (updated.repeatRule > 0 && updated.parentTaskId == null) {
                val nextDue = computeNextOccurrence(updated.dueDateMillis ?: System.currentTimeMillis(), updated.repeatRule, updated.repeatDaysMask)
                val nextTask = updated.copy(id = 0, isCompleted = false, completedAt = null, dueDateMillis = nextDue, visibleFromMillis = startOfDayMillis(nextDue), createdAt = nextUniqueTimestamp())
                val newId = dao.insertTask(nextTask)
                scheduler.schedule(nextTask.copy(id = newId))
            }
        } else {
            scheduler.schedule(updated)
        }
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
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

    suspend fun toggleTaskStarred(task: TaskEntity) { dao.updateTask(task.copy(isStarred = !task.isStarred)); syncToCloud() }
    suspend fun softDeleteTask(task: TaskEntity) { scheduler.cancel(task.id); dao.softDeleteTaskAndSubtasks(task.id, System.currentTimeMillis()); TasksWidgetProvider.refreshWidgets(context); syncToCloud() }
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
            idMap[obj.getLong("id")] = dao.insertList(TaskListEntity(name = obj.getString("name"), isDefault = false, isLocked = obj.optBoolean("isLocked", false), sortOrder = obj.optInt("sortOrder", i), createdAt = nextUniqueTimestamp()))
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
                repeatDaysMask = obj.optInt("repeatDaysMask", 0), sortOrder = obj.optInt("sortOrder", i),
                createdAt = nextUniqueTimestamp()
            )
            val id = dao.insertTask(entity)
            scheduler.schedule(entity.copy(id = id))
            count++
        }
        TasksWidgetProvider.refreshWidgets(context)
        syncToCloud()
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
    fun getSavedCurvedShelfMode(): Boolean = prefs.getBoolean("curved_shelf_mode", true)
    fun saveCurvedShelfMode(enabled: Boolean) = prefs.edit().putBoolean("curved_shelf_mode", enabled).apply()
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
