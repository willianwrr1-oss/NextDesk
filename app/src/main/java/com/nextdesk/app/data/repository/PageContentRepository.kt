package com.nextdesk.app.data.repository

import androidx.room.withTransaction
import com.nextdesk.app.database.AppDatabase
import com.nextdesk.app.database.dao.NotebookDao
import com.nextdesk.app.database.dao.NotebookPageDao
import com.nextdesk.app.database.dao.PageElementDao
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.PageElement

data class PageContent(val page: NotebookPage, val elements: List<PageElement>, val siblingIds: List<Long>)

/** Leitura e gravação do conteúdo de uma página (elementos estruturados). */
class PageContentRepository(
    private val db: AppDatabase,
    private val pages: NotebookPageDao,
    private val elements: PageElementDao,
    private val notebooks: NotebookDao,
) {
    suspend fun load(pageId: Long): PageContent? {
        val page = pages.getById(pageId) ?: return null
        return PageContent(
            page = page,
            elements = elements.getByPage(pageId),
            siblingIds = pages.getByNotebook(page.notebookId).map { it.id },
        )
    }

    /** Troca todo o conteúdo da página de uma vez, em transação (tudo ou nada). */
    suspend fun replaceElements(page: NotebookPage, newElements: List<PageElement>) {
        db.withTransaction {
            elements.deleteByPage(page.id)
            elements.insertAll(newElements)
            val now = System.currentTimeMillis()
            pages.update(pages.getById(page.id)?.copy(updatedAt = now) ?: return@withTransaction)
            notebooks.touch(page.notebookId, now)
        }
    }

    suspend fun updateBackground(pageId: Long, background: String) {
        pages.updateBackground(pageId, background, System.currentTimeMillis())
    }

    suspend fun updatePaper(pageId: Long, paperSize: String, orientation: String) {
        val page = pages.getById(pageId) ?: return
        pages.update(page.copy(paperSize = paperSize, orientation = orientation, updatedAt = System.currentTimeMillis()))
    }
}
