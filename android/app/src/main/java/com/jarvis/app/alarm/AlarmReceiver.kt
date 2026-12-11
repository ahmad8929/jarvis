package com.jarvis.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jarvis.app.data.local.db.JarvisDatabase
import com.jarvis.app.notification.NotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * AlarmReceiver handles three intents:
 *  ACTION_FIRE       — fired by AlarmManager when a reminder is due
 *  ACTION_COMPLETE   — user tapped "Done" in the notification
 *  ACTION_POSTPONE   — user tapped "Postpone 15m" in the notification
 */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE    = "com.jarvis.app.ACTION_ALARM_FIRE"
        const val EXTRA_TITLE    = "reminder_title"
        const val POSTPONE_MS    = 15 * 60 * 1000L // 15 minutes
    }

    @Inject lateinit var db: JarvisDatabase

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId  = intent.getStringExtra(NotificationHelper.EXTRA_REMINDER_ID) ?: return
        val requestCode = intent.getIntExtra(NotificationHelper.EXTRA_REQUEST_CODE, 0)

        when (intent.action) {
            ACTION_FIRE -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Reminder"
                NotificationHelper.showReminderNotification(
                    context, requestCode, reminderId, title, null, requestCode
                )
                // Mark as "fired" (still scheduled until user acts)
            }

            NotificationHelper.ACTION_COMPLETE -> {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.cancel(requestCode)
                CoroutineScope(Dispatchers.IO).launch {
                    val now = System.currentTimeMillis()
                    db.reminderDao().updateStatus(reminderId, "completed", now)
                }
            }

            NotificationHelper.ACTION_POSTPONE -> {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
                nm.cancel(requestCode)
                CoroutineScope(Dispatchers.IO).launch {
                    val newTime = System.currentTimeMillis() + POSTPONE_MS
                    val now = System.currentTimeMillis()
                    db.reminderDao().reschedule(reminderId, newTime, now)
                    // Re-read the reminder to get its title for rescheduling
                    db.reminderDao().getById(reminderId)?.let { reminder ->
                        AlarmScheduler.schedule(context, reminder.id, reminder.title, newTime, requestCode)
                    }
                }
            }
        }
    }
}
