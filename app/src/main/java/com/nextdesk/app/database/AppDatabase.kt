package com.nextdesk.app.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.nextdesk.app.database.dao.AgendaEventDao
import com.nextdesk.app.database.dao.AppSettingsDao
import com.nextdesk.app.database.dao.AttachmentDao
import com.nextdesk.app.database.dao.CategoryDao
import com.nextdesk.app.database.dao.NotebookDao
import com.nextdesk.app.database.dao.NotebookPageDao
import com.nextdesk.app.database.dao.PageElementDao
import com.nextdesk.app.database.dao.TaskDao
import com.nextdesk.app.database.dao.TemplateDao
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.AppSettings
import com.nextdesk.app.database.entity.Attachment
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.PageElement
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.database.entity.Template

/** Versão atual do esquema; o backup guarda este número para recusar bancos mais novos. */
const val DB_VERSION = 1

/**
 * Banco local do NextDesk. Toda mudança de esquema exige subir [version] e criar uma
 * Migration; os esquemas exportados ficam em app/schemas e entram no Git.
 */
@Database(
    entities = [
        Category::class, Notebook::class, Template::class, NotebookPage::class,
        PageElement::class, AgendaEvent::class, Task::class, Attachment::class, AppSettings::class,
    ],
    version = DB_VERSION,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun notebookDao(): NotebookDao
    abstract fun notebookPageDao(): NotebookPageDao
    abstract fun pageElementDao(): PageElementDao
    abstract fun templateDao(): TemplateDao
    abstract fun agendaEventDao(): AgendaEventDao
    abstract fun taskDao(): TaskDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        const val FILE_NAME = "nextdesk.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, FILE_NAME)
                // Migrações futuras entram aqui: .addMigrations(MIGRATION_1_2)
                .build()
    }
}
