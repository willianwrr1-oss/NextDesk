package com.nextdesk.app.ui.templates

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.data.repository.TemplateRepository
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.Template
import com.nextdesk.app.domain.templates.BuiltInTemplates
import com.nextdesk.app.domain.templates.TemplateDef
import com.nextdesk.app.domain.templates.TemplateGroup
import com.nextdesk.app.domain.templates.TemplateJson
import com.nextdesk.app.domain.templates.TemplateStructure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Um template na biblioteca: embutido (definido em código) ou do usuário (no banco). */
class LibraryItem(val def: TemplateDef?, val template: Template?) {
    val builtIn get() = def != null
    val id: String get() = def?.key ?: "user-${template?.id}"
    val name: String get() = def?.name ?: template?.name.orEmpty()
    val group: TemplateGroup get() = def?.group ?: TemplateGroup.MEUS
    val description: String get() = def?.description ?: ""

    fun structure(): TemplateStructure? =
        def?.build()?.toStructure() ?: template?.let { TemplateJson.decode(it.structureJson) }
}

sealed interface UseTarget {
    data class NewNotebook(val name: String) : UseTarget
    data class Existing(val notebookId: Long) : UseTarget
}

class TemplatesViewModel(
    private val repository: TemplateRepository,
    notebookRepository: NotebookRepository,
) : ViewModel() {
    var query by mutableStateOf("")
    var group by mutableStateOf<TemplateGroup?>(null)
    var message by mutableStateOf<Int?>(null)

    val userTemplates: StateFlow<List<Template>> =
        repository.observeUser().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val notebooks: StateFlow<List<Notebook>> =
        notebookRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val builtIn: List<LibraryItem> = BuiltInTemplates.all.map { LibraryItem(it, null) }

    fun use(item: LibraryItem, target: UseTarget, onPage: (Long) -> Unit) {
        val structure = item.structure() ?: run { message = com.nextdesk.app.R.string.templates_error; return }
        viewModelScope.launch {
            val templateId = item.template?.id
            val pageId = when (target) {
                is UseTarget.NewNotebook -> repository.createNotebookFrom(target.name, structure, templateId).second
                is UseTarget.Existing -> repository.addPageTo(target.notebookId, structure, templateId)
            }
            onPage(pageId)
        }
    }

    /** Cópia editável em "Meus templates". */
    fun duplicate(item: LibraryItem) {
        val structure = item.structure() ?: return
        viewModelScope.launch { repository.save(item.name + " (cópia)", structure) }
    }

    fun rename(template: Template, name: String) {
        viewModelScope.launch { repository.rename(template, name) }
    }

    fun delete(template: Template) {
        viewModelScope.launch { repository.delete(template) }
    }

    fun import(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            }
            val shared = text?.let { TemplateJson.decodeShared(it) }
            if (shared == null) message = com.nextdesk.app.R.string.templates_import_error
            else { repository.import(shared); message = com.nextdesk.app.R.string.templates_imported }
        }
    }
}
