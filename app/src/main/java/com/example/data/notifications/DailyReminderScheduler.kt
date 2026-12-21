package com.example.data.notifications

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar
import java.util.TimeZone

/**
 * Schedules or cancels an optional local daily puzzle reminder at 10:00 AM device local time.
 * Uses battery-friendly inexact repeating alarms and zero exact-alarm permissions.
 */
class DailyReminderScheduler(context: Context) {

    private val appContext = context.applicationContext

    fun sync(enabled: Boolean) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent()

        if (!enabled) {
            runCatching { alarmManager.cancel(pendingIntent) }
            return
        }

        val notifManager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (notifManager != null) {
            runCatching { DailyReminderReceiver.ensureChannel(appContext, notifManager) }
        }

        val triggerAt = nextTriggerAtMillis(System.currentTimeMillis())
        runCatching {
            alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
        }
    }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(appContext, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val REQUEST_CODE = 4202
        private const val REMINDER_HOUR_LOCAL = 10

        internal fun nextTriggerAtMillis(
            nowMs: Long,
            timeZone: TimeZone = TimeZone.getDefault()
        ): Long {
            val cal = Calendar.getInstance(timeZone).apply {
                timeInMillis = nowMs
                set(Calendar.HOUR_OF_DAY, REMINDER_HOUR_LOCAL)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (cal.timeInMillis <= nowMs + 60_000L) {
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
            return cal.timeInMillis
        }
    }
}
