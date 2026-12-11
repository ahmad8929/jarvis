package com.jarvis.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey
    val id: String,                      // UUID string
    val title: String,
    val description: String?,
    @ColumnInfo(name = "scheduled_at")
    val scheduledAt: Long,               // epoch millis (UTC)
    val status: String,                  // scheduled | completed | dismissed | cancelled
    @ColumnInfo(name = "related_task_id")
    val relatedTaskId: String?,
    // alarmRequestCode is a stable int used to cancel/reschedule the exact alarm.
    // We store it here so we can cancel it on status change.
    @ColumnInfo(name = "alarm_request_code")
    val alarmRequestCode: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
