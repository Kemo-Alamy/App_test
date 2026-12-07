package com.tasks3d.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM task_lists ORDER BY sortOrder ASC, createdAt ASC")
    fun observeAllLists(): Flow<List<TaskListEntity>>

    @Query("SELECT COUNT(*) FROM task_lists")
    suspend fun getListCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: TaskListEntity): Long

    @Update
    suspend fun updateList(list: TaskListEntity)

    @Delete
    suspend fun deleteList(list: TaskListEntity)

    @Query("SELECT * FROM tasks WHERE listId = :listId ORDER BY sortOrder ASC, createdAt DESC")
    fun observeTasksForList(listId: Long): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isStarred = 1 ORDER BY sortOrder ASC, createdAt DESC")
    fun observeStarredTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE parentTaskId = :parentId")
    suspend fun getSubtasksOnce(parentId: Long): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE isCompleted = 0 AND parentTaskId IS NULL AND dueDateMillis IS NOT NULL AND dueDateMillis < :now AND visibleFromMillis <= :now")
    suspend fun getOverdueTasksOnce(now: Long): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Update
    suspend fun updateTasks(tasks: List<TaskEntity>)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE parentTaskId = :parentId")
    suspend fun deleteSubtasksOf(parentId: Long)

    @Query("DELETE FROM tasks WHERE listId = :listId AND isCompleted = 1")
    suspend fun deleteCompletedInList(listId: Long)

    @Query("UPDATE tasks SET isCompleted = 1, completedAt = :now WHERE listId = :listId AND isCompleted = 0 AND visibleFromMillis <= :now")
    suspend fun completeAllInList(listId: Long, now: Long)

    @Query("DELETE FROM tasks WHERE listId = :listId")
    suspend fun deleteAllInList(listId: Long)
}
