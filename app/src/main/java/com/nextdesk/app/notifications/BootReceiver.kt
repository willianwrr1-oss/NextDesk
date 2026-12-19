package com.nextdesk.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nextdesk.app.NextDeskApp
import kotlinx.coroutines.launch

/** Os alarmes se perdem ao reiniciar o aparelho ou atualizar o app; aqui eles voltam. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val container = (context.applicationContext as NextDeskApp).container
        val pending = goAsync()
        container.appScope.launch {
            try { container.reminderManager.rescheduleAll() } finally { pending.finish() }
        }
    }
}
