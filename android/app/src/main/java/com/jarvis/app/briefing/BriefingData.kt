package com.jarvis.app.briefing

import com.jarvis.app.data.local.entity.ReminderEntity
import com.jarvis.app.data.local.entity.RoutineEntity
import com.jarvis.app.data.local.entity.TaskEntity

enum class BriefingType { MORNING, EVENING }

data class BriefingData(
    val type: BriefingType,
    val greeting: String,
    val dateLabel: String,
    val pendingTasks: List<TaskEntity>,
    val overdueTasks: List<TaskEntity>,
    val completedToday: List<TaskEntity>,
    val upcomingReminders: List<ReminderEntity>,
    val todayRoutines: List<RoutineEntity>
)
