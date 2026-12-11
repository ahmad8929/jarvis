package com.jarvis.app.briefing

import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ContextBuilder @Inject constructor(
    private val taskDao: TaskDao,
    private val reminderDao: ReminderDao,
    private val routineDao: RoutineDao
) {
    companion object {
        private val TASK_KEYWORDS     = setOf("task", "todo", "tasks", "pending", "overdue", "complete", "done", "finish")
        private val REMINDER_KEYWORDS = setOf("reminder", "remind", "reminders", "schedule", "appointment", "meeting")
        private val ROUTINE_KEYWORDS  = setOf("routine", "routines", "habit", "habits", "daily", "exercise", "morning", "evening")
        private const val MAX_CHARS   = 800
    }

    // Returns a context string to inject into the Gemini prompt, or empty if not relevant.
    suspend fun buildFor(userMessage: String): String {
        val lower = userMessage.lowercase(Locale.getDefault())
        val wantsTask     = TASK_KEYWORDS.any { lower.contains(it) }
        val wantsReminder = REMINDER_KEYWORDS.any { lower.contains(it) }
        val wantsRoutine  = ROUTINE_KEYWORDS.any { lower.contains(it) }

        if (!wantsTask && !wantsReminder && !wantsRoutine) return ""

        val sb = StringBuilder()
        val now = System.currentTimeMillis()

        if (wantsTask) {
            val pending = taskDao.getAllPending().take(5)
            val overdue = taskDao.getOverdue(now).take(3)
            if (pending.isNotEmpty()) {
                sb.appendLine("Pending tasks (up to 5):")
                pending.forEach { sb.appendLine("- ${it.title}") }
            }
            if (overdue.isNotEmpty()) {
                sb.appendLine("Overdue tasks:")
                overdue.forEach { sb.appendLine("- ${it.title}") }
            }
        }

        if (wantsReminder) {
            val reminders = reminderDao.getAllActiveAfter(now).take(5)
            if (reminders.isNotEmpty()) {
                sb.appendLine("Upcoming reminders:")
                reminders.forEach { r ->
                    val time = BriefingBuilder.formatTime(r.scheduledAt)
                    sb.appendLine("- ${r.title} at $time")
                }
            }
        }

        if (wantsRoutine) {
            val routines = routineDao.getAllEnabled().take(5)
            if (routines.isNotEmpty()) {
                sb.appendLine("Active routines:")
                routines.forEach { sb.appendLine("- ${it.title}") }
            }
        }

        val result = sb.toString().trim()
        return if (result.length > MAX_CHARS) result.take(MAX_CHARS) else result
    }
}
