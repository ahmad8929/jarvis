package com.jarvis.app.di

import android.content.Context
import androidx.room.Room
import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import com.jarvis.app.data.local.db.JarvisDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): JarvisDatabase =
        Room.databaseBuilder(context, JarvisDatabase::class.java, JarvisDatabase.DATABASE_NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun provideTaskDao(db: JarvisDatabase): TaskDao = db.taskDao()
    @Provides fun provideReminderDao(db: JarvisDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideRoutineDao(db: JarvisDatabase): RoutineDao = db.routineDao()
}
