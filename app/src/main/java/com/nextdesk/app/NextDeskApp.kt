package com.nextdesk.app

import android.app.Application
import com.nextdesk.app.core.AppContainer
import com.nextdesk.app.notifications.Notifications
import com.nextdesk.app.backup.AutoBackupPolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class NextDeskApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannel(this)
        container.appScope.launch { container.reminderManager.rescheduleAll() }
        container.appScope.launch { runAutoBackupIfDue() }
    }

    /** Backup automático local: roda na abertura do app quando o intervalo escolhido já passou. */
    private suspend fun runAutoBackupIfDue() {
        delay(8_000)
        val prefs = container.settingsRepository.current()
        val now = System.currentTimeMillis()
        if (!prefs.autoBackup || !AutoBackupPolicy.isDue(now, prefs.lastAutoBackupAt, prefs.autoBackupDays)) return
        container.backupManager.autoBackup(prefs.autoBackupKeep).onSuccess {
            container.settingsRepository.update { p -> p.copy(lastAutoBackupAt = now) }
        }
    }
}
