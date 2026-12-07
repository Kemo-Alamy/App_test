package com.tasks3d.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(entity = TaskListEntity::class, parentColumns = ["id"], childColumns = ["listId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("listId"), Index("parentTaskId")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val listId: Long,
    val parentTaskId: Long? = null,
    val title: String,
    val notes: String = "",
    val dueDateMillis: Long? = null,
    val hasTime: Boolean = false,
    val isCompleted: Boolean = false,
    val completedAt: Long? = null,
    val isStarred: Boolean = false,
    val priority: Int = 0,
    val reminderMode: Int = 0,
    val repeatRule: Int = 0,
    val repeatDaysMask: Int = 0,
    val visibleFromMillis: Long = 0L,
    val deletedAt: Long? = null,
    val alarmSoundUri: String = "",
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
