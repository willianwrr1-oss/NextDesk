package com.nextdesk.app.core

import android.content.Context
import com.nextdesk.app.core.images.ImageStore
import com.nextdesk.app.core.security.AppLock
import com.nextdesk.app.core.storage.StorageManager
import com.nextdesk.app.core.settings.SettingsRepository
import com.nextdesk.app.backup.AndroidBackupManager
import com.nextdesk.app.backup.BackupManager
import com.nextdesk.app.data.repository.AgendaRepository
import com.nextdesk.app.notifications.AlarmReminderScheduler
import com.nextdesk.app.notifications.ReminderManager
import com.nextdesk.app.data.repository.CategoryRepository
import com.nextdesk.app.data.repository.NotebookPageRepository
import com.nextdesk.app.data.repository.PageContentRepository
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.data.repository.TaskRepository
import com.nextdesk.app.data.repository.TemplateRepository
import com.nextdesk.app.database.AppDatabase
import com.nextdesk.app.export.AndroidPdfExporter
import com.nextdesk.app.export.PdfExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Injeção de dependências manual: simples, sem biblioteca extra. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Escopo que sobrevive às telas: usado para gravar o conteúdo ao sair do editor. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val updateManager: com.nextdesk.app.update.UpdateManager by lazy {
        com.nextdesk.app.update.UpdateManager(appContext, settingsRepository, appScope)
    }
    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }
    val notebookRepository: NotebookRepository by lazy { NotebookRepository(database.notebookDao()) }
    val reminderManager: ReminderManager by lazy {
        ReminderManager(database.agendaEventDao(), database.taskDao(), AlarmReminderScheduler(appContext))
    }
    val agendaRepository: AgendaRepository by lazy { AgendaRepository(database.agendaEventDao(), reminderManager) }
    val categoryRepository: CategoryRepository by lazy { CategoryRepository(database.categoryDao()) }
    val pageRepository: NotebookPageRepository by lazy {
        NotebookPageRepository(database.notebookPageDao(), database.pageElementDao(), database.notebookDao()) {
            val p = settingsRepository.current()
            com.nextdesk.app.data.repository.PageDefaults(p.defPaper, p.defOrientation, p.defBackground)
        }
    }
    val pageContentRepository: PageContentRepository by lazy {
        PageContentRepository(database, database.notebookPageDao(), database.pageElementDao(), database.notebookDao())
    }
    val templateRepository: TemplateRepository by lazy {
        TemplateRepository(
            database, database.templateDao(), database.notebookPageDao(), database.pageElementDao(), database.notebookDao(),
        )
    }
    val imageStore: ImageStore by lazy { ImageStore(appContext) }
    val backupManager: BackupManager by lazy { AndroidBackupManager(appContext, database) }
    val appLock = AppLock()
    val storageManager: StorageManager by lazy { StorageManager(appContext) }
    val pdfExporter: PdfExporter by lazy {
        AndroidPdfExporter(appContext, database.notebookPageDao(), database.pageElementDao(), imageStore)
    }
    val taskRepository: TaskRepository by lazy { TaskRepository(database.taskDao(), reminderManager) }
}
