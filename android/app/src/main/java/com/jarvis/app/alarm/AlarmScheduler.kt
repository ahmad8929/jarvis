package com.jarvis.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jarvis.app.notification.NotificationHelper

/**
 * AlarmScheduler wraps AlarmManager to schedule and cancel JARVIS reminders.
 *
 * Uses setAlarmClock() on API 26+ which:
 *  - Is exact (fires even in Doze)
 *  - Shows in the system status bar
 *  - Does NOT require SCHEDULE_EXACT_ALARM permission
 *
 * Limitation: setAlarmClock() can be delayed by the system when in extreme
 * low-battery states. For production reliability on Android 12+, consider
 * also requesting USE_EXACT_ALARM (API 33) or SCHEDULE_EXACT_ALARM (API 31)
 * and using setExactAndAllowWhileIdle() as a fallback.
 */
object AlarmScheduler {

    fun schedule(context: Context, reminderId: String, title: String, scheduledAtMillis: Long, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, reminderId, title, requestCode)

        // setAlarmClock is exact on all API levels we support (minSdk 26)
        // and doesn't require any special permission.
        val info = AlarmManager.AlarmClockInfo(scheduledAtMillis, pi)
        am.setAlarmClock(info, pi)
    }

    fun cancel(context: Context, reminderId: String, title: String, requestCode: Int) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = buildPendingIntent(context, reminderId, title, requestCode)
        am.cancel(pi)
        pi.cancel()
    }

    private fun buildPendingIntent(context: Context, reminderId: String, title: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(NotificationHelper.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmReceiver.EXTRA_TITLE, title)
            putExtra(NotificationHelper.EXTRA_REQUEST_CODE, requestCode)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Returns a stable int request code from the UUID's lower 32 bits. */
    fun requestCodeFor(id: String): Int = id.hashCode() and Int.MAX_VALUE
}
