package com.nextdesk.app.data.repository

import androidx.room.withTransaction
import com.nextdesk.app.database.AppDatabase
import com.nextdesk.app.database.dao.NotebookDao
import com.nextdesk.app.database.dao.NotebookPageDao
import com.nextdesk.app.database.dao.PageElementDao
import com.nextdesk.app.database.dao.TemplateDao
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.database.entity.Template
import com.nextdesk.app.domain.templates.SharedTemplate
import com.nextdesk.app.domain.templates.TemplateGroup
import com.nextdesk.app.domain.templates.TemplateJson
import com.nextdesk.app.domain.templates.TemplateStructure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Templates do usuário (gravados no banco) e criação de páginas a partir de qualquer template. */
class TemplateRepository(
    private val db: AppDatabase,
    private val templates: TemplateDao,
    private val pages: NotebookPageDao,
    private val elements: PageElementDao,
    private val notebooks: NotebookDao,
) {
    fun observeUser(): Flow<List<Template>> = templates.observeAll().map { list -> list.filter { !it.builtIn } }

    /** Cria uma página no caderno com o conteúdo do template. Devolve o id da página. */
    suspend fun addPageTo(notebookId: Long, structure: TemplateStructure, templateId: Long? = null): Long =
        db.withTransaction { insertPage(notebookId, structure, templateId) }

    /** Cria um caderno novo com uma página do template. Devolve (caderno, página). */
    suspend fun createNotebookFrom(name: String, structure: TemplateStructure, templateId: Long? = null): Pair<Long, Long> =
        db.withTransaction {
            val notebookId = notebooks.insert(Notebook(name = name.trim().ifEmpty { "Caderno" }))
            notebookId to insertPage(notebookId, structure, templateId)
        }

    private suspend fun insertPage(notebookId: Long, structure: TemplateStructure, templateId: Long?): Long {
        val now = System.currentTimeMillis()
        val position = (pages.maxPosition(notebookId) ?: -1) + 1
        val pageId = pages.insert(
            NotebookPage(
                notebookId = notebookId, position = position, templateId = templateId,
                paperSize = structure.paperSize,
                orientation = if (structure.landscape) "LANDSCAPE" else "PORTRAIT",
                background = structure.background,
            ),
        )
        elements.insertAll(structure.rows.mapIndexed { i, row -> row.copy(id = 0, pageId = pageId, zIndex = i) })
        notebooks.touch(notebookId, now)
        return pageId
    }

    suspend fun save(name: String, structure: TemplateStructure): Long =
        templates.insert(
            Template(
                name = name.trim().ifEmpty { "Meu template" }, groupName = TemplateGroup.MEUS.key,
                builtIn = false, structureJson = TemplateJson.encode(structure),
            ),
        )

    suspend fun import(shared: SharedTemplate): Long = save(shared.name, shared.structure)

    suspend fun rename(template: Template, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) templates.update(template.copy(name = clean, updatedAt = System.currentTimeMillis()))
    }

    suspend fun delete(template: Template) = templates.delete(template)
}
