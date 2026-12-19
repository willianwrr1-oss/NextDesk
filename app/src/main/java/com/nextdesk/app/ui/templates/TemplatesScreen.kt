package com.nextdesk.app.ui.templates

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.Template
import com.nextdesk.app.domain.templates.TemplateGroup
import com.nextdesk.app.domain.templates.TemplateJson

@Composable
fun TemplatesScreen(viewModel: TemplatesViewModel, onOpenPage: (Long) -> Unit) {
    val context = LocalContext.current
    val user by viewModel.userTemplates.collectAsStateWithLifecycle()
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    var useItem by remember { mutableStateOf<LibraryItem?>(null) }
    var renameTarget by remember { mutableStateOf<Template?>(null) }
    var deleteTarget by remember { mutableStateOf<Template?>(null) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(context.contentResolver, uri)
    }

    val items = remember(user) { viewModel.builtIn + user.map { LibraryItem(null, it) } }
    val filtered = items.filter { item ->
        (viewModel.group == null || item.group == viewModel.group) &&
            (viewModel.query.isBlank() || item.name.contains(viewModel.query, ignoreCase = true) ||
                item.description.contains(viewModel.query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = viewModel.query, onValueChange = { viewModel.query = it },
                modifier = Modifier.weight(1f), singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text(stringResource(R.string.templates_search)) },
            )
            TextButton(onClick = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                Icon(Icons.Filled.FileOpen, null)
                Text(stringResource(R.string.templates_import), Modifier.padding(start = 6.dp))
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(viewModel.group == null, { viewModel.group = null }, label = { Text(stringResource(R.string.templates_all)) })
            TemplateGroup.entries.forEach { g ->
                FilterChip(viewModel.group == g, { viewModel.group = g }, label = { Text(g.label) })
            }
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.templates_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(220.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    TemplateCard(
                        item = item,
                        onUse = { useItem = item },
                        onDuplicate = { viewModel.duplicate(item) },
                        onShare = {
                            item.structure()?.let { s ->
                                shareTemplateFile(context, item.name, TemplateJson.encodeShared(item.name, item.group.key, s))
                            }
                        },
                        onRename = { renameTarget = item.template },
                        onDelete = { deleteTarget = item.template },
                    )
                }
            }
        }
    }

    useItem?.let { item ->
        UseTemplateDialog(
            item = item, notebooks = notebooks, onDismiss = { useItem = null },
            onConfirm = { target -> viewModel.use(item, target, onOpenPage); useItem = null },
        )
    }
    renameTarget?.let { t ->
        var name by remember(t.id) { mutableStateOf(t.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(stringResource(R.string.templates_rename)) },
            text = { OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { viewModel.rename(t, name); renameTarget = null }) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.templates_delete_title, t.name)) },
            text = { Text(stringResource(R.string.templates_delete_text)) },
            confirmButton = { TextButton(onClick = { viewModel.delete(t); deleteTarget = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    viewModel.message?.let { res ->
        AlertDialog(
            onDismissRequest = { viewModel.message = null },
            text = { Text(stringResource(res)) },
            confirmButton = { TextButton(onClick = { viewModel.message = null }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
private fun TemplateCard(
    item: LibraryItem,
    onUse: () -> Unit, onDuplicate: () -> Unit, onShare: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val structure = remember(item.id, item.template?.updatedAt) { item.structure() }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp),
            ) {
                if (structure != null) TemplatePreview(structure)
            }
            Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(item.group.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            if (item.description.isNotEmpty()) {
                Text(
                    item.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onUse, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.templates_use)) }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, stringResource(R.string.templates_more)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (item.builtIn) R.string.templates_customize else R.string.templates_duplicate)) },
                            onClick = { menu = false; onDuplicate() },
                        )
                        DropdownMenuItem(text = { Text(stringResource(R.string.templates_share)) }, onClick = { menu = false; onShare() })
                        if (!item.builtIn) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.templates_rename)) }, onClick = { menu = false; onRename() })
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_delete)) }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UseTemplateDialog(
    item: LibraryItem, notebooks: List<Notebook>,
    onDismiss: () -> Unit, onConfirm: (UseTarget) -> Unit,
) {
    var newNotebook by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf(item.name) }
    var selected by remember { mutableLongStateOf(notebooks.firstOrNull()?.id ?: -1L) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.templates_use_title, item.name)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.fillMaxWidth().selectable(newNotebook, role = Role.RadioButton) { newNotebook = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(newNotebook, null)
                    Text(stringResource(R.string.templates_new_notebook), Modifier.padding(start = 8.dp))
                }
                if (newNotebook) {
                    OutlinedTextField(
                        name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.field_name)) },
                    )
                }
                if (notebooks.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().selectable(!newNotebook, role = Role.RadioButton) { newNotebook = false },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(!newNotebook, null)
                        Text(stringResource(R.string.templates_existing_notebook), Modifier.padding(start = 8.dp))
                    }
                    if (!newNotebook) {
                        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                            notebooks.forEach { n ->
                                Row(
                                    Modifier.fillMaxWidth().selectable(selected == n.id, role = Role.RadioButton) { selected = n.id },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected == n.id, null, Modifier.padding(start = 16.dp))
                                    Text(n.name, Modifier.padding(start = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = if (newNotebook) name.isNotBlank() else selected > 0,
                onClick = { onConfirm(if (newNotebook) UseTarget.NewNotebook(name) else UseTarget.Existing(selected)) },
            ) { Text(stringResource(R.string.templates_use)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
