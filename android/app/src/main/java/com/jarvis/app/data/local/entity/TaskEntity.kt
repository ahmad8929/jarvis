package com.jarvis.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey
    val id: String,                  // UUID string, generated on Android
    val title: String,
    val description: String?,
    val status: String,              // pending | completed | cancelled
    val priority: String,            // low | normal | high
    @ColumnInfo(name = "due_at")
    val dueAt: Long?,                // epoch millis, null = no due date
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
