package com.jarvis.app.data.local.db

import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity

@Database(
    entities = [TaskEntity::class, ReminderEntity::class, RoutineEntity::class],
    version = 1,
    exportSchema = false
)
abstract class JarvisDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun reminderDao(): ReminderDao
    abstract fun routineDao(): RoutineDao

    companion object {
        const val DATABASE_NAME = "jarvis_local.db"
    }
}
