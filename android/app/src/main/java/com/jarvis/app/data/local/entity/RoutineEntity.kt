package com.jarvis.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val description: String?,
    // recurrenceRule: DAILY | WEEKLY | WEEKDAYS | WEEKENDS
    @ColumnInfo(name = "recurrence_rule")
    val recurrenceRule: String,
    // scheduledTime: "HH:MM" in device local time
    @ColumnInfo(name = "scheduled_time")
    val scheduledTime: String,
    @ColumnInfo(name = "is_enabled")
    val isEnabled: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
