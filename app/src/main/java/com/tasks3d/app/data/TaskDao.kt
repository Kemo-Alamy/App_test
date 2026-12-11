package com.tasks3d.app.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllLists(): Flow<List<TaskListEntity>>

    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllListsOnce(): List<TaskListEntity>

    @Query("SELECT * FROM task_lists WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultListOnce(): TaskListEntity?

    @Query("SELECT * FROM task_lists WHERE createdAt = :createdAt LIMIT 1")
    suspend fun getListByCreatedAt(createdAt: Long): TaskListEntity?

    @Query("SELECT COUNT(*) FROM task_lists")
    suspend fun getListCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: TaskListEntity): Long

    @Update
    suspend fun updateList(list: TaskListEntity)

    @Delete
    suspend fun deleteList(list: TaskListEntity)

    @Query("SELECT * FROM tasks WHERE listId = :listId AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt DESC")
    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isStarred = 1 AND deletedAt IS NULL ORDER BY sortOrder ASC, createdAt DESC")
    fun observeStarredTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeTrashTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL")
    suspend fun getAllTasksOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks")
    suspend fun getAllTasksIncludingDeletedOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE createdAt = :createdAt LIMIT 1")
    suspend fun getTaskByCreatedAt(createdAt: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE parentTaskId = :parentId AND deletedAt IS NULL")
    suspend fun getSubtasksOnce(parentId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND isCompleted = 0 AND parentTaskId IS NULL AND dueDateMillis IS NOT NULL AND dueDateMillis < :now AND visibleFromMillis <= :now")
    suspend fun getOverdueTasksOnce(now: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND isCompleted = 0 AND reminderMode > 0 AND dueDateMillis IS NOT NULL AND dueDateMillis > :now")
    suspend fun getScheduledTasksOnce(now: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE deletedAt IS NULL AND isCompleted = 0 AND parentTaskId IS NULL AND visibleFromMillis <= :now ORDER BY sortOrder ASC, createdAt DESC LIMIT 5")
    suspend fun getWidgetTasksOnce(now: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("UPDATE tasks SET deletedAt = :now WHERE id = :taskId OR parentTaskId = :taskId")
    suspend fun softDeleteTaskAndSubtasks(taskId: Long, now: Long)

    @Query("UPDATE tasks SET deletedAt = NULL WHERE id = :taskId OR parentTaskId = :taskId")
    suspend fun restoreFromTrash(taskId: Long)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL AND deletedAt < :cutoff")
    suspend fun purgeOldTrash(cutoff: Long)

    @Query("DELETE FROM tasks WHERE deletedAt IS NOT NULL")
    suspend fun emptyTrash()

    @Query("DELETE FROM tasks WHERE listId = :listId AND isCompleted = 1 AND deletedAt IS NULL")
    suspend fun deleteCompletedInList(listId: Long)

    @Query("UPDATE tasks SET isCompleted = 1, completedAt = :now WHERE listId = :listId AND isCompleted = 0 AND deletedAt IS NULL AND visibleFromMillis <= :now")
    suspend fun completeAllInList(listId: Long, now: Long)

    @Query("UPDATE tasks SET deletedAt = :now WHERE listId = :listId AND deletedAt IS NULL")
    suspend fun softDeleteAllInList(listId: Long, now: Long)
}
