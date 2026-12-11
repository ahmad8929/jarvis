package com.jarvis.app.briefing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.app.data.local.dao.ReminderDao
import com.jarvis.app.data.local.dao.RoutineDao
import com.jarvis.app.data.local.dao.TaskDao
import com.jarvis.app.notification.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BriefingReceiver : BroadcastReceiver() {

    @Inject lateinit var taskDao: TaskDao
    @Inject lateinit var reminderDao: ReminderDao
    @Inject lateinit var routineDao: RoutineDao
    @Inject lateinit var scheduler: BriefingScheduler
    @Inject lateinit var prefsRepo: BriefingPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val typeStr = intent.getStringExtra(BriefingScheduler.EXTRA_BRIEFING_TYPE) ?: return
        val type = if (typeStr == BriefingScheduler.TYPE_MORNING) BriefingType.MORNING else BriefingType.EVENING

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val data  = BriefingBuilder.build(taskDao, reminderDao, routineDao, type)
                val title = if (type == BriefingType.MORNING) "Good morning ☀️" else "Evening summary 🌙"
                val body  = BriefingBuilder.formatSummaryLine(data)
                val full  = BriefingBuilder.formatText(data)
                NotificationHelper.showBriefingNotification(context, title, body, full)

                // Reschedule for next occurrence
                val prefs = prefsRepo.preferences.first()
                if (type == BriefingType.MORNING) scheduler.scheduleMorning(prefs)
                else scheduler.scheduleEvening(prefs)
            } finally {
                pending.finish()
            }
        }
    }
}
