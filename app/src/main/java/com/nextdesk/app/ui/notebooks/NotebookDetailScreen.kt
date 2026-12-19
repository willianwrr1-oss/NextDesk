package com.nextdesk.app.ui.notebooks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.database.entity.NotebookPage
import com.nextdesk.app.export.PdfExporter
import com.nextdesk.app.ui.export.PdfExportDialog

@Composable
fun NotebookDetailScreen(viewModel: NotebookDetailViewModel, exporter: PdfExporter, onBack: () -> Unit, onOpenPage: (Long) -> Unit) {
    val notebook by viewModel.notebook.collectAsStateWithLifecycle()
    val pages by viewModel.pageList.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<NotebookPage?>(null) }
    var exporting by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Column(Modifier.weight(1f)) {
                Text(notebook?.name ?: "", style = MaterialTheme.typography.headlineSmall)
                notebook?.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(enabled = notebook != null && pages.isNotEmpty(), onClick = { exporting = true }) {
                Icon(Icons.Filled.PictureAsPdf, contentDescription = stringResource(R.string.export_notebook_pdf))
            }
            notebook?.let { nb ->
                IconButton(onClick = { viewModel.toggleFavorite(nb) }) {
                    Icon(
                        if (nb.favorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                        contentDescription = stringResource(R.string.action_favorite),
                    )
                }
            }
            Button(onClick = viewModel::addPage) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Text(stringResource(R.string.pages_add), Modifier.padding(start = 8.dp))
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(pages, key = { _, p -> p.id }) { index, page ->
                Card(onClick = { onOpenPage(page.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.pages_item, index + 1), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${page.paperSize} · " + stringResource(
                                    if (page.orientation == "LANDSCAPE") R.string.orientation_landscape else R.string.orientation_portrait,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(enabled = index > 0, onClick = { viewModel.move(page, -1) }) {
                            Icon(Icons.Filled.ArrowUpward, stringResource(R.string.pages_move_up))
                        }
                        IconButton(enabled = index < pages.lastIndex, onClick = { viewModel.move(page, 1) }) {
                            Icon(Icons.Filled.ArrowDownward, stringResource(R.string.pages_move_down))
                        }
                        IconButton(onClick = { viewModel.duplicate(page) }) {
                            Icon(Icons.Filled.ContentCopy, stringResource(R.string.pages_duplicate))
                        }
                        IconButton(enabled = pages.size > 1, onClick = { deleting = page }) {
                            Icon(Icons.Filled.Delete, stringResource(R.string.action_delete))
                        }
                    }
                }
            }
        }
    }

    if (exporting) {
        notebook?.let { nb ->
            PdfExportDialog(
                exporter = exporter, notebookId = nb.id, pageIds = null,
                suggestedName = nb.name, onDismiss = { exporting = false },
            )
        }
    }

    deleting?.let { page ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.pages_delete_title)) },
            text = { Text(stringResource(R.string.pages_delete_text)) },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(page); deleting = null }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
