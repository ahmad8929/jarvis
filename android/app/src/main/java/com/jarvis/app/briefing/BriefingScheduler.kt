package com.jarvis.app.briefing

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BriefingScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        const val REQUEST_CODE_MORNING = 90001
        const val REQUEST_CODE_EVENING = 90002
        const val EXTRA_BRIEFING_TYPE  = "briefing_type"
        const val TYPE_MORNING         = "MORNING"
        const val TYPE_EVENING         = "EVENING"
    }

    fun scheduleMorning(prefs: BriefingPreferences) {
        if (!prefs.morningEnabled) { cancelMorning(); return }
        schedule(REQUEST_CODE_MORNING, TYPE_MORNING, prefs.morningHour, prefs.morningMinute, prefs.enabledDays)
    }

    fun scheduleEvening(prefs: BriefingPreferences) {
        if (!prefs.eveningEnabled) { cancelEvening(); return }
        schedule(REQUEST_CODE_EVENING, TYPE_EVENING, prefs.eveningHour, prefs.eveningMinute, prefs.enabledDays)
    }

    fun cancelMorning() = cancel(REQUEST_CODE_MORNING, TYPE_MORNING)
    fun cancelEvening() = cancel(REQUEST_CODE_EVENING, TYPE_EVENING)

    private fun schedule(requestCode: Int, type: String, hour: Int, minute: Int, enabledDays: Set<Int>) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(requestCode, type)
        val triggerMs = nextOccurrence(hour, minute, enabledDays)
        // On API 31+ exact alarms need runtime permission; fall back to inexact if not granted.
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else true
        if (canExact) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMs, pi), pi)
        } else {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, triggerMs, AlarmManager.INTERVAL_DAY, pi)
        }
    }

    private fun cancel(requestCode: Int, type: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(requestCode, type))
    }

    private fun pendingIntent(requestCode: Int, type: String): PendingIntent {
        val intent = Intent(context, BriefingReceiver::class.java).apply {
            putExtra(EXTRA_BRIEFING_TYPE, type)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Returns epoch-ms for the next enabled day at the given hour:minute (always future).
    private fun nextOccurrence(hour: Int, minute: Int, enabledDays: Set<Int>): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // If already past today's time, start from tomorrow
        if (cal.timeInMillis <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        if (enabledDays.isEmpty()) return cal.timeInMillis
        // Walk forward up to 7 days to find an enabled day
        repeat(7) {
            // Calendar.DAY_OF_WEEK: 1=Sun,2=Mon…7=Sat; convert to our 1=Mon…7=Sun
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val mapped = if (dow == Calendar.SUNDAY) 7 else dow - 1
            if (mapped in enabledDays) return cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }
}
