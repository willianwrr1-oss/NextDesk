package com.nextdesk.app.data.repository

import com.nextdesk.app.database.dao.AgendaEventDao
import com.nextdesk.app.database.dao.CategoryDao
import com.nextdesk.app.database.dao.NotebookDao
import com.nextdesk.app.database.dao.NotebookPageDao
import com.nextdesk.app.database.dao.PageElementDao
import com.nextdesk.app.database.dao.TaskDao
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.domain.minuteOfDay
import com.nextdesk.app.domain.nextTaskOccurrence
import com.nextdesk.app.domain.occursOn
import com.nextdesk.app.notifications.ReminderManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId

class NotebookRepository(private val dao: NotebookDao) {
    fun observeRecent(limit: Int): Flow<List<Notebook>> = dao.observeRecent(limit)
    fun observeAll(): Flow<List<Notebook>> = dao.observeAll()
    fun observeFavorites(): Flow<List<Notebook>> = dao.observeFavorites()
    fun observeById(id: Long): Flow<Notebook?> = dao.observeById(id)
    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)
    suspend fun create(notebook: Notebook): Long = dao.insert(notebook)
    suspend fun update(notebook: Notebook) = dao.update(notebook.copy(updatedAt = System.currentTimeMillis()))
    suspend fun delete(notebook: Notebook) = dao.delete(notebook)
}

class AgendaRepository(private val dao: AgendaEventDao, private val reminders: ReminderManager) {
    fun observeToday(): Flow<List<AgendaEvent>> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.observeBetween(from, to).map { list -> list.filter { it.occursOn(today, zone) }.sortedBy { it.minuteOfDay(zone) } }
    }
    fun observeBetween(from: Long, to: Long): Flow<List<AgendaEvent>> = dao.observeBetween(from, to)
    suspend fun create(event: AgendaEvent): Long {
        val id = dao.insert(event)
        reminders.syncEvent(event.copy(id = id))
        return id
    }
    suspend fun update(event: AgendaEvent) { dao.update(event); reminders.syncEvent(event) }
    suspend fun delete(event: AgendaEvent) { dao.delete(event); reminders.cancelEvent(event.id) }
}

class TaskRepository(private val dao: TaskDao, private val reminders: ReminderManager) {
    fun observePending(limit: Int): Flow<List<Task>> = dao.observePending(limit)
    fun observeAll(): Flow<List<Task>> = dao.observeAll()

    suspend fun create(task: Task): Long {
        val id = dao.insert(task)
        reminders.syncTask(task.copy(id = id))
        return id
    }

    suspend fun update(task: Task) { dao.update(task); reminders.syncTask(task) }

    suspend fun delete(task: Task) { dao.delete(task); reminders.cancelTask(task.id) }

    /** Concluir uma tarefa que se repete cria a próxima. Reabrir só volta o estado. */
    suspend fun setDone(task: Task, done: Boolean) {
        val now = System.currentTimeMillis()
        if (done) {
            val wasOpen = task.status != "DONE"
            update(task.copy(status = "DONE", completedAt = now))
            if (wasOpen) nextTaskOccurrence(task, now)?.let { create(it) }
        } else {
            update(task.copy(status = "TODO", completedAt = null))
        }
    }
}

class CategoryRepository(private val dao: CategoryDao) {
    private val mutex = Mutex()
    fun observeAll(): Flow<List<Category>> = dao.observeAll()

    /** Cria as categorias iniciais na primeira vez. */
    suspend fun ensureDefaults() = mutex.withLock {
        if (dao.count() == 0) {
            listOf(
                Category(name = "Trabalho", color = 0xFF2F4BD0.toInt()),
                Category(name = "Reunião", color = 0xFF2DD4C4.toInt()),
                Category(name = "Qualidade", color = 0xFFF59E0B.toInt()),
                Category(name = "Pessoal", color = 0xFF8B5CF6.toInt()),
            ).forEach { dao.insert(it) }
        }
    }
}

/** Formato das páginas novas. */
class PageDefaults(val paper: String, val orientation: String, val background: String)

/** Páginas de um caderno: mantém `position` contínuo (0, 1, 2...) em toda operação. */
class NotebookPageRepository(
    private val pages: NotebookPageDao,
    private val elements: PageElementDao,
    private val notebooks: NotebookDao,
    /** Papel, orientação e fundo das páginas novas (Configurações > Editor); nulo usa A4 em branco. */
    private val defaults: (suspend () -> PageDefaults)? = null,
) {
    fun observe(notebookId: Long): Flow<List<NotebookPage>> = pages.observeByNotebook(notebookId)

    suspend fun add(notebookId: Long): Long {
        val position = (pages.maxPosition(notebookId) ?: -1) + 1
        val d = defaults?.invoke()
        val id = pages.insert(
            NotebookPage(
                notebookId = notebookId, position = position,
                paperSize = d?.paper ?: "A4", orientation = d?.orientation ?: "PORTRAIT", background = d?.background ?: "BLANK",
            ),
        )
        notebooks.touch(notebookId, System.currentTimeMillis())
        return id
    }

    suspend fun duplicate(page: NotebookPage) {
        val ordered = pages.getByNotebook(page.notebookId).toMutableList()
        val index = ordered.indexOfFirst { it.id == page.id }
        if (index < 0) return
        val now = System.currentTimeMillis()
        val newId = pages.insert(page.copy(id = 0, position = index + 1, createdAt = now, updatedAt = now))
        elements.getByPage(page.id).forEach { elements.insert(it.copy(id = 0, pageId = newId)) }
        renumber(page.notebookId, newId, index + 1)
    }

    suspend fun move(page: NotebookPage, delta: Int) {
        val ordered = pages.getByNotebook(page.notebookId).toMutableList()
        val from = ordered.indexOfFirst { it.id == page.id }
        val to = from + delta
        if (from < 0 || to !in ordered.indices) return
        ordered.add(to, ordered.removeAt(from))
        writePositions(ordered)
    }

    suspend fun delete(page: NotebookPage) {
        pages.delete(page)
        writePositions(pages.getByNotebook(page.notebookId))
        notebooks.touch(page.notebookId, System.currentTimeMillis())
    }

    /** Recoloca a página [pageId] na posição [target] e renumera as demais. */
    private suspend fun renumber(notebookId: Long, pageId: Long, target: Int) {
        val others = pages.getByNotebook(notebookId).filter { it.id != pageId }.toMutableList()
        val moved = pages.getByNotebook(notebookId).first { it.id == pageId }
        others.add(target.coerceIn(0, others.size), moved)
        writePositions(others)
        notebooks.touch(notebookId, System.currentTimeMillis())
    }

    private suspend fun writePositions(ordered: List<NotebookPage>) {
        ordered.forEachIndexed { i, p -> if (p.position != i) pages.update(p.copy(position = i)) }
    }
}
