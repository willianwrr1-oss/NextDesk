package com.nextdesk.app.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.domain.RecurrenceRule
import com.nextdesk.app.domain.TaskFilter
import com.nextdesk.app.domain.filterTasks
import com.nextdesk.app.domain.isOverdue
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val dueFormat get() = AppFormats.dateTime()

private fun priorityColor(priority: Int) = when (priority) {
    0 -> Color(0xFF94A3B8)
    1 -> Color(0xFF2F4BD0)
    2 -> Color(0xFFF59E0B)
    else -> Color(0xFFDC2626)
}

@Composable
fun TasksScreen(viewModel: TasksViewModel) {
    val tasks by viewModel.all.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Task?>(null) }
    var creating by remember { mutableStateOf(false) }

    val now = System.currentTimeMillis()
    val visible = filterTasks(tasks, viewModel.filter, now)
    val categoryNames = categories.associate { it.id to it.name }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TaskFilter.PENDING to R.string.tasks_pending, TaskFilter.TODAY to R.string.tasks_today,
                    TaskFilter.OVERDUE to R.string.tasks_overdue, TaskFilter.DONE to R.string.tasks_done, TaskFilter.ALL to R.string.tasks_all,
                ).forEach { (filter, label) ->
                    val count = filterTasks(tasks, filter, now).size
                    FilterChip(
                        selected = viewModel.filter == filter, onClick = { viewModel.filter = filter },
                        label = { Text(stringResource(label) + if (filter != TaskFilter.ALL) " ($count)" else "") },
                    )
                }
            }
            if (visible.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.tasks_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 88.dp)) {
                    items(visible, key = { it.id }) { task ->
                        TaskRow(
                            task = task, now = now, category = task.categoryId?.let { categoryNames[it] },
                            onToggle = { viewModel.setDone(task, it) }, onClick = { editing = task },
                        )
                    }
                }
            }
        }
        FloatingActionButton(onClick = { creating = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)) {
            Icon(Icons.Filled.Add, stringResource(R.string.task_new))
        }
    }

    if (creating) {
        TaskDialog(
            initial = null, categories = categories,
            onSave = { viewModel.save(it); creating = false }, onDelete = null, onDismiss = { creating = false },
        )
    }
    editing?.let { task ->
        TaskDialog(
            initial = task, categories = categories,
            onSave = { viewModel.save(it); editing = null },
            onDelete = { viewModel.delete(task); editing = null },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun TaskRow(task: Task, now: Long, category: String?, onToggle: (Boolean) -> Unit, onClick: () -> Unit) {
    val done = task.status == "DONE"
    val overdue = task.isOverdue(now)
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.width(5.dp).height(64.dp)
                    .background(priorityColor(task.priority), RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp)),
            )
            Checkbox(checked = done, onCheckedChange = onToggle)
            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    task.title, style = MaterialTheme.typography.titleSmall,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                val parts = buildList {
                    task.dueAt?.let { add(dueFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()))) }
                    if (task.status == "DOING") add(stringResource(R.string.status_doing))
                    category?.let { add(it) }
                }
                if (parts.isNotEmpty()) {
                    Text(
                        parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (task.reminderAt != null && !done) {
                Icon(Icons.Filled.Notifications, stringResource(R.string.field_reminder), Modifier.padding(end = 4.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (RecurrenceRule.parse(task.recurrenceRule) != null) {
                Icon(Icons.Filled.Repeat, stringResource(R.string.field_recurrence), Modifier.padding(end = 12.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
