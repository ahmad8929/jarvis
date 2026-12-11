package com.jarvis.app.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.jarvis.app.MainActivity
import com.jarvis.app.alarm.AlarmReceiver

object NotificationHelper {

    const val CHANNEL_REMINDERS = "jarvis_reminders"
    const val CHANNEL_ROUTINES  = "jarvis_routines"
    const val CHANNEL_BRIEFINGS = "jarvis_briefings"

    const val ACTION_COMPLETE    = "com.jarvis.app.ACTION_REMINDER_COMPLETE"
    const val ACTION_POSTPONE    = "com.jarvis.app.ACTION_REMINDER_POSTPONE"
    const val EXTRA_REMINDER_ID  = "reminder_id"
    const val EXTRA_REQUEST_CODE = "request_code"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "JARVIS reminder alerts" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ROUTINES, "Routines", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "JARVIS routine reminders" }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_BRIEFINGS, "Daily Briefings", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "JARVIS morning and evening briefings" }
        )
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        reminderId: String,
        title: String,
        body: String?,
        requestCode: Int
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = PendingIntent.getActivity(
            context, notificationId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = PendingIntent.getBroadcast(
            context, notificationId + 10000,
            Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_COMPLETE
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_REQUEST_CODE, requestCode)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val postponeIntent = PendingIntent.getBroadcast(
            context, notificationId + 20000,
            Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_POSTPONE
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_REQUEST_CODE, requestCode)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        nm.notify(notificationId, NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body ?: "JARVIS reminder")
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(0, "Done", completeIntent)
            .addAction(0, "Postpone 15m", postponeIntent)
            .build())
    }

    fun showBriefingNotification(context: Context, title: String, body: String, fullText: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val openIntent = PendingIntent.getActivity(
            context, 95000,
            Intent(context, MainActivity::class.java).apply {
                putExtra("navigate_to", "dashboard")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        nm.notify(95000, NotificationCompat.Builder(context, CHANNEL_BRIEFINGS)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(fullText))
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build())
    }
}
