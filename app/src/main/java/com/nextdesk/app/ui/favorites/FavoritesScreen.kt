package com.nextdesk.app.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.R
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.ui.notebooks.NotebookCard
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavoritesViewModel(private val notebooks: NotebookRepository) : ViewModel() {
    val items: StateFlow<List<Notebook>> =
        notebooks.observeFavorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun unfavorite(notebook: Notebook) {
        viewModelScope.launch { notebooks.setFavorite(notebook.id, false) }
    }
}

@Composable
fun FavoritesScreen(viewModel: FavoritesViewModel, onOpen: (Long) -> Unit) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    if (items.isEmpty()) {
        Text(
            stringResource(R.string.favorites_empty),
            modifier = Modifier.padding(24.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(220.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(items, key = { it.id }) { notebook ->
            NotebookCard(
                notebook,
                onOpen = { onOpen(notebook.id) },
                onFavorite = { viewModel.unfavorite(notebook) },
                onEdit = null,
                onDelete = null,
            )
        }
    }
}
