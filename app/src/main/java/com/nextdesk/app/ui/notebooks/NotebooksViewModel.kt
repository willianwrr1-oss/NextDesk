package com.nextdesk.app.ui.notebooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.CategoryRepository
import com.nextdesk.app.data.repository.NotebookPageRepository
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotebooksViewModel(
    private val notebooks: NotebookRepository,
    private val pages: NotebookPageRepository,
    categoryRepository: CategoryRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    val queryText: StateFlow<String> = query

    val items: StateFlow<List<Notebook>> = combine(notebooks.observeAll(), query) { all, q ->
        val needle = q.trim()
        if (needle.isEmpty()) all
        else all.filter { it.name.contains(needle, ignoreCase = true) || it.description.contains(needle, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> =
        categoryRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { categoryRepository.ensureDefaults() }
    }

    fun setQuery(text: String) { query.value = text }

    /** Caderno novo já nasce com uma página em branco. */
    fun save(existing: Notebook?, draft: Notebook) {
        viewModelScope.launch {
            if (existing == null) {
                val id = notebooks.create(draft)
                pages.add(id)
            } else {
                notebooks.update(draft.copy(id = existing.id, createdAt = existing.createdAt, favorite = existing.favorite))
            }
        }
    }

    fun toggleFavorite(notebook: Notebook) {
        viewModelScope.launch { notebooks.setFavorite(notebook.id, !notebook.favorite) }
    }

    fun delete(notebook: Notebook) {
        viewModelScope.launch { notebooks.delete(notebook) }
    }
}
