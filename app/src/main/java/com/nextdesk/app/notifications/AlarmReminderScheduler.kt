package com.nextdesk.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** Agenda lembretes com o AlarmManager; usa alarme exato quando o Android permite. */
class AlarmReminderScheduler(context: Context) : ReminderScheduler {
    private val appContext = context.applicationContext
    private val alarms = appContext.getSystemService(AlarmManager::class.java)

    private fun intent(requestId: Long) =
        Intent(appContext, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION)

    override fun schedule(requestId: Long, triggerAtMillis: Long, title: String, text: String) {
        val pending = PendingIntent.getBroadcast(
            appContext, requestId.toInt(),
            intent(requestId).putExtra(ReminderReceiver.EXTRA_ID, requestId.toInt())
                .putExtra(ReminderReceiver.EXTRA_TITLE, title).putExtra(ReminderReceiver.EXTRA_TEXT, text),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } catch (e: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
    }

    override fun cancel(requestId: Long) {
        val pending = PendingIntent.getBroadcast(
            appContext, requestId.toInt(), intent(requestId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        alarms.cancel(pending)
        pending.cancel()
    }
}
