package com.nextdesk.app.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.AppSettings
import com.nextdesk.app.database.entity.Attachment
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.PageElement
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.database.entity.Template
import kotlinx.coroutines.flow.Flow

@Dao
interface NotebookDao {
    @Query("SELECT * FROM notebooks ORDER BY updatedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<Notebook>>

    @Query("SELECT * FROM notebooks ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Notebook>>

    @Query("SELECT * FROM notebooks WHERE favorite = 1 ORDER BY updatedAt DESC")
    fun observeFavorites(): Flow<List<Notebook>>

    @Query("SELECT * FROM notebooks WHERE id = :id")
    fun observeById(id: Long): Flow<Notebook?>

    @Query("UPDATE notebooks SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE notebooks SET updatedAt = :time WHERE id = :id")
    suspend fun touch(id: Long, time: Long)

    @Insert suspend fun insert(notebook: Notebook): Long
    @Update suspend fun update(notebook: Notebook)
    @Delete suspend fun delete(notebook: Notebook)
}

@Dao
interface NotebookPageDao {
    @Query("SELECT * FROM notebook_pages WHERE notebookId = :notebookId ORDER BY position")
    fun observeByNotebook(notebookId: Long): Flow<List<NotebookPage>>

    @Query("SELECT * FROM notebook_pages WHERE notebookId = :notebookId ORDER BY position")
    suspend fun getByNotebook(notebookId: Long): List<NotebookPage>

    @Query("SELECT * FROM notebook_pages WHERE id = :id")
    suspend fun getById(id: Long): NotebookPage?

    @Query("UPDATE notebook_pages SET background = :background, updatedAt = :time WHERE id = :id")
    suspend fun updateBackground(id: Long, background: String, time: Long)

    @Query("SELECT MAX(position) FROM notebook_pages WHERE notebookId = :notebookId")
    suspend fun maxPosition(notebookId: Long): Int?

    @Insert suspend fun insert(page: NotebookPage): Long
    @Update suspend fun update(page: NotebookPage)
    @Delete suspend fun delete(page: NotebookPage)
}

@Dao
interface PageElementDao {
    @Query("SELECT * FROM page_elements WHERE pageId = :pageId ORDER BY zIndex")
    fun observeByPage(pageId: Long): Flow<List<PageElement>>

    @Query("DELETE FROM page_elements WHERE pageId = :pageId")
    suspend fun deleteByPage(pageId: Long)

    @Insert suspend fun insertAll(elements: List<PageElement>)

    @Query("SELECT * FROM page_elements WHERE pageId = :pageId ORDER BY zIndex")
    suspend fun getByPage(pageId: Long): List<PageElement>

    @Insert suspend fun insert(element: PageElement): Long
    @Update suspend fun update(element: PageElement)
    @Delete suspend fun delete(element: PageElement)
}

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY groupName, name COLLATE NOCASE")
    fun observeAll(): Flow<List<Template>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(template: Template): Long
    @Update suspend fun update(template: Template)
    @Delete suspend fun delete(template: Template)
}

@Dao
interface AgendaEventDao {
    /** Inclui eventos que se repetem e começaram antes do período; quem decide o dia é `occursOn`. */
    @Query(
        "SELECT * FROM agenda_events WHERE (startAt < :to AND endAt >= :from) " +
            "OR (recurrenceRule IS NOT NULL AND startAt < :to) ORDER BY startAt",
    )
    fun observeBetween(from: Long, to: Long): Flow<List<AgendaEvent>>

    @Query("SELECT * FROM agenda_events WHERE reminderMinutes IS NOT NULL")
    suspend fun withReminder(): List<AgendaEvent>

    @Insert suspend fun insert(event: AgendaEvent): Long
    @Update suspend fun update(event: AgendaEvent)
    @Delete suspend fun delete(event: AgendaEvent)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE status != 'DONE' ORDER BY priority DESC, dueAt IS NULL, dueAt LIMIT :limit")
    fun observePending(limit: Int): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY dueAt IS NULL, dueAt, priority DESC, createdAt")
    fun observeAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE reminderAt IS NOT NULL AND status != 'DONE'")
    suspend fun withReminder(): List<Task>

    @Insert suspend fun insert(task: Task): Long
    @Update suspend fun update(task: Task)
    @Delete suspend fun delete(task: Task)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Insert suspend fun insert(category: Category): Long
    @Update suspend fun update(category: Category)
    @Delete suspend fun delete(category: Category)
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId")
    fun observeByOwner(ownerType: String, ownerId: Long): Flow<List<Attachment>>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM attachments")
    fun observeTotalBytes(): Flow<Long>

    @Insert suspend fun insert(attachment: Attachment): Long
    @Delete suspend fun delete(attachment: Attachment)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(setting: AppSettings)
}
