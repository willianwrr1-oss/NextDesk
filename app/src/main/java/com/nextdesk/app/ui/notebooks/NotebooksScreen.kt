package com.nextdesk.app.ui.notebooks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook

private val coverColors = listOf(
    0xFF14215A, 0xFF2F4BD0, 0xFF0E7490, 0xFF15803D, 0xFFB45309, 0xFF9F1239, 0xFF6D28D9, 0xFF475569,
).map { it.toInt() }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotebooksScreen(viewModel: NotebooksViewModel, onOpen: (Long) -> Unit) {
    val items by viewModel.items.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val query by viewModel.queryText.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Notebook?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Notebook?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                label = { Text(stringResource(R.string.notebooks_search)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (items.isEmpty()) {
                Text(
                    stringResource(R.string.notebooks_empty),
                    modifier = Modifier.padding(top = 32.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val grouped = items.groupBy { it.folder?.takeIf { f -> f.isNotBlank() } }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(220.dp),
                    modifier = Modifier.fillMaxSize().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp),
                ) {
                    grouped.forEach { (folder, list) ->
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                folder ?: stringResource(R.string.notebooks_no_folder),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        items(list, key = { it.id }) { notebook ->
                            NotebookCard(
                                notebook,
                                onOpen = { onOpen(notebook.id) },
                                onFavorite = { viewModel.toggleFavorite(notebook) },
                                onEdit = { editing = notebook },
                                onDelete = { deleting = notebook },
                            )
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { creating = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notebooks_new)) }
    }

    if (creating || editing != null) {
        NotebookDialog(
            initial = editing,
            categories = categories,
            onDismiss = { creating = false; editing = null },
            onSave = { draft ->
                viewModel.save(editing, draft)
                creating = false
                editing = null
            },
        )
    }
    deleting?.let { notebook ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.notebooks_delete_title)) },
            text = { Text(stringResource(R.string.notebooks_delete_text, notebook.name)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(notebook); deleting = null }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
fun NotebookCard(
    notebook: Notebook,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    Card(onClick = onOpen, shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp)) {
        Box(
            Modifier.fillMaxWidth().height(96.dp).background(
                androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(notebook.coverColor), Color(notebook.coverColor).copy(alpha = 0.65f))),
            ),
        ) {
            Text(
                notebook.name.take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp),
            )
            IconButton(onClick = onFavorite, modifier = Modifier.align(Alignment.TopEnd)) {
                Icon(
                    if (notebook.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = Color.White,
                )
            }
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(notebook.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (notebook.description.isNotBlank()) {
                Text(
                    notebook.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onEdit != null || onDelete != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    onEdit?.let {
                        IconButton(onClick = it) { Icon(Icons.Filled.Edit, stringResource(R.string.action_edit)) }
                    }
                    onDelete?.let {
                        IconButton(onClick = it) { Icon(Icons.Filled.Delete, stringResource(R.string.action_delete)) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotebookDialog(
    initial: Notebook?,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Notebook) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var folder by remember { mutableStateOf(initial?.folder ?: "") }
    var color by remember { mutableStateOf(initial?.coverColor ?: coverColors.first()) }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.notebooks_new else R.string.notebooks_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.field_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(folder, { folder = it }, label = { Text(stringResource(R.string.field_folder)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.field_cover), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    coverColors.forEach { c ->
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                                .clickable(role = Role.RadioButton, onClickLabel = stringResource(R.string.field_cover)) { color = c },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (c == color) Icon(Icons.Filled.Star, contentDescription = null, tint = Color.White)
                        }
                    }
                }
                Text(stringResource(R.string.field_category), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = categoryId == null, onClick = { categoryId = null }, label = { Text(stringResource(R.string.none)) })
                    categories.forEach { c ->
                        FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.name) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        (initial ?: Notebook(name = "")).copy(
                            name = name.trim(),
                            description = description.trim(),
                            folder = folder.trim().ifEmpty { null },
                            coverColor = color,
                            categoryId = categoryId,
                        ),
                    )
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
