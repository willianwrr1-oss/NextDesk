package com.nextdesk.app.ui.notebooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.NotebookPageRepository
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.NotebookPage
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotebookDetailViewModel(
    private val notebookId: Long,
    private val notebooks: NotebookRepository,
    private val pages: NotebookPageRepository,
) : ViewModel() {

    val notebook: StateFlow<Notebook?> =
        notebooks.observeById(notebookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val pageList: StateFlow<List<NotebookPage>> =
        pages.observe(notebookId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addPage() { viewModelScope.launch { pages.add(notebookId) } }
    fun duplicate(page: NotebookPage) { viewModelScope.launch { pages.duplicate(page) } }
    fun move(page: NotebookPage, delta: Int) { viewModelScope.launch { pages.move(page, delta) } }
    fun delete(page: NotebookPage) { viewModelScope.launch { pages.delete(page) } }
    fun toggleFavorite(current: Notebook) {
        viewModelScope.launch { notebooks.setFavorite(current.id, !current.favorite) }
    }
}
