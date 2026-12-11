package com.jarvis.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.app.briefing.BriefingPreferencesRepository
import com.jarvis.app.briefing.BriefingScheduler
import com.jarvis.app.data.local.db.JarvisDatabase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var db: JarvisDatabase
    @Inject lateinit var briefingScheduler: BriefingScheduler
    @Inject lateinit var briefingPrefs: BriefingPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != "android.intent.action.QUICKBOOT_POWERON") return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Restore reminder alarms
                val now = System.currentTimeMillis()
                val activeReminders = db.reminderDao().getAllActiveAfter(now)
                for (reminder in activeReminders) {
                    AlarmScheduler.schedule(
                        context,
                        reminder.id,
                        reminder.title,
                        reminder.scheduledAt,
                        reminder.alarmRequestCode
                    )
                }

                // Restore briefing alarms
                val prefs = briefingPrefs.preferences.first()
                briefingScheduler.scheduleMorning(prefs)
                briefingScheduler.scheduleEvening(prefs)
            } finally {
                pending.finish()
            }
        }
    }
}
