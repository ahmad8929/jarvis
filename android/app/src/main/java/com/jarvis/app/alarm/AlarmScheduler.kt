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
        val info = AlarmManager.AlarmClockInfo(scheduledAtMillis, pi)
        // On API 31+ exact alarms need SCHEDULE_EXACT_ALARM; fall back to inexact if not granted.
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        try {
            if (canExact) {
                am.setAlarmClock(info, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMillis, pi)
            }
        } catch (e: SecurityException) {
            // Last-resort fallback — permission revoked between check and call
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, scheduledAtMillis, pi)
        }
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
