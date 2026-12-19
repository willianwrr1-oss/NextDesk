package com.nextdesk.app.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Versão estrutural dos documentos (schemaVersion): permite abrir cadernos, páginas e
 * templates antigos depois de atualizações do formato do conteúdo (payload JSON).
 */
const val CURRENT_DOCUMENT_SCHEMA = 1

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    /** Uso: NOTEBOOK, EVENT, TASK ou ALL. */
    val kind: String = "ALL",
)

@Entity(
    tableName = "notebooks",
    foreignKeys = [ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("categoryId"), Index("favorite"), Index("updatedAt")],
)
data class Notebook(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val coverColor: Int = 0xFF14215A.toInt(),
    val coverImageUri: String? = null,
    val categoryId: Long? = null,
    val folder: String? = null,
    val favorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val schemaVersion: Int = CURRENT_DOCUMENT_SCHEMA,
)

@Entity(
    tableName = "templates",
    indices = [Index("groupName"), Index("builtIn")],
)
data class Template(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Grupo da biblioteca: PAGINAS, ESTUDO_TRABALHO, GESTAO_INDUSTRIAL etc. */
    val groupName: String,
    val builtIn: Boolean = false,
    /** Estrutura do template em JSON (campos editáveis, tabelas, fundo). */
    val structureJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val schemaVersion: Int = CURRENT_DOCUMENT_SCHEMA,
)

@Entity(
    tableName = "notebook_pages",
    foreignKeys = [
        ForeignKey(Notebook::class, ["id"], ["notebookId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Template::class, ["id"], ["templateId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("notebookId", "position"), Index("templateId")],
)
data class NotebookPage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val notebookId: Long,
    val position: Int,
    val templateId: Long? = null,
    val paperSize: String = "A4",
    val orientation: String = "PORTRAIT",
    val background: String = "BLANK",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val schemaVersion: Int = CURRENT_DOCUMENT_SCHEMA,
)

@Entity(
    tableName = "page_elements",
    foreignKeys = [ForeignKey(NotebookPage::class, ["id"], ["pageId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("pageId", "zIndex")],
)
data class PageElement(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageId: Long,
    /** TEXT, TABLE, IMAGE, STROKE, SHAPE, CHECKLIST, SIGNATURE, DATE_FIELD, HEADER, FOOTER. */
    val type: String,
    val x: Float = 0f,
    val y: Float = 0f,
    val width: Float = 0f,
    val height: Float = 0f,
    val rotation: Float = 0f,
    val zIndex: Int = 0,
    /** Conteúdo estruturado e editável do elemento, em JSON. */
    val payload: String = "{}",
    val schemaVersion: Int = CURRENT_DOCUMENT_SCHEMA,
)

@Entity(
    tableName = "agenda_events",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(Notebook::class, ["id"], ["notebookId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("startAt"), Index("categoryId"), Index("notebookId")],
)
data class AgendaEvent(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val startAt: Long,
    val endAt: Long,
    val allDay: Boolean = false,
    val categoryId: Long? = null,
    val notebookId: Long? = null,
    /** Regra de recorrência (formato RRULE simplificado) ou nulo. */
    val recurrenceRule: String? = null,
    val reminderMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(Category::class, ["id"], ["categoryId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(AgendaEvent::class, ["id"], ["eventId"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(Notebook::class, ["id"], ["notebookId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("status"), Index("dueAt"), Index("categoryId"), Index("eventId"), Index("notebookId")],
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    /** 0 = baixa, 1 = média, 2 = alta, 3 = urgente. */
    val priority: Int = 1,
    val dueAt: Long? = null,
    /** TODO, DOING ou DONE. */
    val status: String = "TODO",
    val categoryId: Long? = null,
    val eventId: Long? = null,
    val notebookId: Long? = null,
    val recurrenceRule: String? = null,
    val reminderAt: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "attachments",
    indices = [Index("ownerType", "ownerId")],
)
data class Attachment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** PAGE_ELEMENT, EVENT, TASK ou NOTEBOOK. */
    val ownerType: String,
    val ownerId: Long,
    val uri: String,
    val mimeType: String,
    val sizeBytes: Long = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val key: String,
    val value: String,
)
