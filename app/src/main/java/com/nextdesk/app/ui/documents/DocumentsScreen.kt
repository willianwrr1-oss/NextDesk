package com.nextdesk.app.ui.documents

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.R
import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.export.PdfExporter
import com.nextdesk.app.ui.export.PdfExportDialog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Documentos: todos os cadernos reunidos numa lista, do mais recente ao mais antigo, com acesso direto ao PDF. */
class DocumentsViewModel(private val notebooks: NotebookRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val onlyFavorites = MutableStateFlow(false)
    val queryText: StateFlow<String> = query
    val favoritesOnly: StateFlow<Boolean> = onlyFavorites

    val items: StateFlow<List<Notebook>> = combine(notebooks.observeRecent(Int.MAX_VALUE), query, onlyFavorites) { all, q, fav ->
        val needle = q.trim()
        all.filter { (!fav || it.favorite) && (needle.isEmpty() || it.name.contains(needle, ignoreCase = true) || it.description.contains(needle, ignoreCase = true)) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(text: String) { query.value = text }
    fun setFavoritesOnly(value: Boolean) { onlyFavorites.value = value }
    fun toggleFavorite(notebook: Notebook) {
        viewModelScope.launch { notebooks.setFavorite(notebook.id, !notebook.favorite) }
    }
}

@Composable
fun DocumentsScreen(viewModel: DocumentsViewModel, exporter: PdfExporter, onOpen: (Long) -> Unit) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val query by viewModel.queryText.collectAsStateWithLifecycle()
    val favoritesOnly by viewModel.favoritesOnly.collectAsStateWithLifecycle()
    var exporting by remember { mutableStateOf<Notebook?>(null) }

    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::setQuery,
            label = { Text(stringResource(R.string.documents_search)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !favoritesOnly, onClick = { viewModel.setFavoritesOnly(false) }, label = { Text(stringResource(R.string.documents_all)) })
            FilterChip(selected = favoritesOnly, onClick = { viewModel.setFavoritesOnly(true) }, label = { Text(stringResource(R.string.documents_favorites)) })
        }
        if (items.isEmpty()) {
            Text(
                stringResource(if (favoritesOnly || query.isNotBlank()) R.string.documents_none_found else R.string.documents_empty),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items, key = { it.id }) { notebook ->
                    val updated = Instant.ofEpochMilli(notebook.updatedAt).atZone(ZoneId.systemDefault()).format(AppFormats.dateTime())
                    Card(Modifier.fillMaxWidth().clickable { onOpen(notebook.id) }) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(notebook.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val folder = notebook.folder?.takeIf { it.isNotBlank() }
                                Text(
                                    stringResource(R.string.documents_updated, updated) + (folder?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { viewModel.toggleFavorite(notebook) }) {
                                Icon(
                                    if (notebook.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = stringResource(R.string.documents_favorite),
                                )
                            }
                            IconButton(onClick = { exporting = notebook }) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.export_notebook_pdf))
                            }
                        }
                    }
                }
            }
        }
    }

    exporting?.let { nb ->
        PdfExportDialog(
            exporter = exporter, notebookId = nb.id, pageIds = null,
            suggestedName = nb.name, onDismiss = { exporting = null },
        )
    }
}
