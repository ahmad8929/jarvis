package com.jarvis.app.briefing

import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity
import java.text.SimpleDateFormat
import java.util.*

object BriefingBuilder {

    // ── Build from DAOs (used by BriefingReceiver and DashboardViewModel) ─────

    suspend fun build(
        taskDao: TaskDao,
        reminderDao: ReminderDao,
        routineDao: RoutineDao,
        type: BriefingType = BriefingType.MORNING
    ): BriefingData {
        val now    = System.currentTimeMillis()
        val cal    = Calendar.getInstance()
        val startOfDay = startOfDay(cal)

        val pending      = taskDao.getAllPending()
        val overdue      = taskDao.getOverdue(now)
        val completedToday = taskDao.getCompletedSince(startOfDay)
        val upcoming     = reminderDao.getAllActiveAfter(now).take(5)
        val routines     = routineDao.getAllEnabled()
        val todayRoutines = routines.filter { appliesToday(it, cal) }

        return BriefingData(
            type              = type,
            greeting          = greeting(cal),
            dateLabel         = dateLabel(cal),
            pendingTasks      = pending,
            overdueTasks      = overdue,
            completedToday    = completedToday,
            upcomingReminders = upcoming,
            todayRoutines     = todayRoutines
        )
    }

    // ── Format from already-loaded data (pure, no DB calls) ──────────────────

    fun formatText(data: BriefingData): String {
        val sb = StringBuilder()
        sb.appendLine(data.greeting)
        sb.appendLine("Today is ${data.dateLabel}.")
        sb.appendLine()

        if (data.overdueTasks.isNotEmpty()) {
            sb.appendLine("⚠ Overdue (${data.overdueTasks.size}): " +
                data.overdueTasks.take(3).joinToString { it.title })
        }

        if (data.pendingTasks.isNotEmpty()) {
            val n = data.pendingTasks.size
            sb.appendLine("📋 $n pending task${if (n != 1) "s" else ""}:")
            data.pendingTasks.take(3).forEach { sb.appendLine("  • ${it.title}") }
            if (n > 3) sb.appendLine("  … and ${n - 3} more")
        } else {
            sb.appendLine("No pending tasks.")
        }

        if (data.upcomingReminders.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("⏰ Upcoming reminders:")
            data.upcomingReminders.take(3).forEach { r ->
                sb.appendLine("  • ${r.title} — ${formatTime(r.scheduledAt)}")
            }
        }

        if (data.todayRoutines.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("🔄 Today's routines: " + data.todayRoutines.joinToString { it.title })
        }

        if (data.type == BriefingType.EVENING && data.completedToday.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("✅ Completed today (${data.completedToday.size}):")
            data.completedToday.take(3).forEach { sb.appendLine("  • ${it.title}") }
        }

        return sb.toString().trimEnd()
    }

    // Compact one-line summary for notification body
    fun formatSummaryLine(data: BriefingData): String {
        val parts = mutableListOf<String>()
        if (data.pendingTasks.isNotEmpty())      parts.add("${data.pendingTasks.size} task${if (data.pendingTasks.size != 1) "s" else ""}")
        if (data.upcomingReminders.isNotEmpty()) parts.add("${data.upcomingReminders.size} reminder${if (data.upcomingReminders.size != 1) "s" else ""}")
        if (data.overdueTasks.isNotEmpty())      parts.add("${data.overdueTasks.size} overdue")
        return if (parts.isEmpty()) "Have a great day!" else parts.joinToString(" · ")
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    fun greeting(cal: Calendar = Calendar.getInstance()): String {
        return when (cal.get(Calendar.HOUR_OF_DAY)) {
            in 5..11  -> "Good morning"
            in 12..16 -> "Good afternoon"
            else      -> "Good evening"
        }
    }

    fun dateLabel(cal: Calendar = Calendar.getInstance()): String =
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(cal.time)

    private fun startOfDay(cal: Calendar): Long {
        val c = cal.clone() as Calendar
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun formatTime(epochMs: Long): String =
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(epochMs))

    private fun appliesToday(routine: RoutineEntity, cal: Calendar): Boolean {
        val dow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun, 2=Mon...7=Sat
        return when (routine.recurrenceRule) {
            "DAILY"    -> true
            "WEEKDAYS" -> dow in Calendar.MONDAY..Calendar.FRIDAY
            "WEEKENDS" -> dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
            "WEEKLY"   -> true  // exact day not stored; include conservatively
            else       -> true
        }
    }
}
