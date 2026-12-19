package com.nextdesk.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nextdesk.app.NextDeskApp
import kotlinx.coroutines.launch

/** Recebe o alarme, mostra a notificação e já agenda a próxima repetição, se houver. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        Notifications.show(
            context, intent.getIntExtra(EXTRA_ID, 0),
            intent.getStringExtra(EXTRA_TITLE).orEmpty(), intent.getStringExtra(EXTRA_TEXT).orEmpty(),
        )
        val container = (context.applicationContext as NextDeskApp).container
        val pending = goAsync()
        container.appScope.launch {
            try { container.reminderManager.rescheduleAll() } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION = "com.nextdesk.app.REMINDER"
        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_TEXT = "text"
    }
}
