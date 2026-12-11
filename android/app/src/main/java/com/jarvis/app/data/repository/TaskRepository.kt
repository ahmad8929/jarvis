package com.jarvis.app.data.repository

import android.content.Context
import com.jarvis.app.alarm.AlarmScheduler
import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TaskRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskDao: TaskDao,
    private val reminderDao: ReminderDao,
    private val routineDao: RoutineDao
) {
    // ── Tasks ────────────────────────────────────────────────────────────────

    fun observePendingTasks(): Flow<List<TaskEntity>> = taskDao.observePending()
    fun observeCompletedTasks(): Flow<List<TaskEntity>> = taskDao.observeCompleted()
    fun observeTodayTasks(startOfDay: Long, endOfDay: Long): Flow<List<TaskEntity>> =
        taskDao.observeToday(startOfDay, endOfDay)

    suspend fun createTask(title: String, description: String?, priority: String, dueAt: Long?): TaskEntity {
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            description = description?.trim(),
            status = "pending",
            priority = priority.ifBlank { "normal" },
            dueAt = dueAt,
            createdAt = now,
            updatedAt = now
        )
        taskDao.insert(task)
        return task
    }

    suspend fun completeTask(id: String) {
        taskDao.updateStatus(id, "completed", System.currentTimeMillis())
    }

    suspend fun cancelTask(id: String) {
        taskDao.updateStatus(id, "cancelled", System.currentTimeMillis())
    }

    // ── Reminders ────────────────────────────────────────────────────────────

    fun observeUpcomingReminders(): Flow<List<ReminderEntity>> =
        reminderDao.observeUpcoming(System.currentTimeMillis())

    suspend fun createReminder(title: String, description: String?, scheduledAtMs: Long, relatedTaskId: String? = null): ReminderEntity {
        val id = UUID.randomUUID().toString()
        val requestCode = AlarmScheduler.requestCodeFor(id)
        val now = System.currentTimeMillis()
        val reminder = ReminderEntity(
            id = id,
            title = title.trim(),
            description = description?.trim(),
            scheduledAt = scheduledAtMs,
            status = "scheduled",
            relatedTaskId = relatedTaskId,
            alarmRequestCode = requestCode,
            createdAt = now,
            updatedAt = now
        )
        reminderDao.insert(reminder)

        // Only schedule if the time is in the future
        if (scheduledAtMs > System.currentTimeMillis()) {
            AlarmScheduler.schedule(context, id, title, scheduledAtMs, requestCode)
        }
        return reminder
    }

    suspend fun postponeReminder(id: String, addMinutes: Long) {
        val reminder = reminderDao.getById(id) ?: return
        val newTime = System.currentTimeMillis() + addMinutes * 60_000L
        reminderDao.reschedule(id, newTime, System.currentTimeMillis())
        AlarmScheduler.cancel(context, id, reminder.title, reminder.alarmRequestCode)
        AlarmScheduler.schedule(context, id, reminder.title, newTime, reminder.alarmRequestCode)
    }

    suspend fun cancelReminder(id: String) {
        val reminder = reminderDao.getById(id) ?: return
        AlarmScheduler.cancel(context, id, reminder.title, reminder.alarmRequestCode)
        reminderDao.updateStatus(id, "cancelled", System.currentTimeMillis())
    }

    suspend fun completeReminder(id: String) {
        val reminder = reminderDao.getById(id) ?: return
        AlarmScheduler.cancel(context, id, reminder.title, reminder.alarmRequestCode)
        reminderDao.updateStatus(id, "completed", System.currentTimeMillis())
    }

    // ── Routines ─────────────────────────────────────────────────────────────

    fun observeRoutines(): Flow<List<RoutineEntity>> = routineDao.observeAll()

    suspend fun createRoutine(title: String, description: String?, recurrence: String, time: String): RoutineEntity {
        val now = System.currentTimeMillis()
        val routine = RoutineEntity(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            description = description?.trim(),
            recurrenceRule = recurrence.uppercase().ifBlank { "DAILY" },
            scheduledTime = time.ifBlank { "09:00" },
            isEnabled = true,
            createdAt = now,
            updatedAt = now
        )
        routineDao.insert(routine)
        return routine
    }

    suspend fun toggleRoutine(id: String, enabled: Boolean) {
        routineDao.setEnabled(id, enabled, System.currentTimeMillis())
    }

    suspend fun deleteRoutine(id: String) {
        routineDao.delete(id)
    }
}
