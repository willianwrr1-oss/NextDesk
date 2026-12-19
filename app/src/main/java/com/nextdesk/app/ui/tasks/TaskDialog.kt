package com.nextdesk.app.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.ui.common.ConfirmDeleteDialog
import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.domain.Frequency
import com.nextdesk.app.domain.RecurrenceRule
import com.nextdesk.app.domain.ReminderPlanner
import com.nextdesk.app.ui.common.RecurrenceChips
import com.nextdesk.app.ui.common.ReminderChips
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val dateFormat get() = AppFormats.date()
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskDialog(
    initial: Task?,
    categories: List<Category>,
    onSave: (Task) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initialDue = initial?.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone) }

    var title by remember { mutableStateOf(initial?.title ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmDeleteDialog(what = title.ifBlank { initial?.title.orEmpty() }, onConfirm = { onDelete?.invoke() }, onDismiss = { confirmDelete = false })
    }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: 1) }
    var status by remember { mutableStateOf(initial?.status ?: "TODO") }
    var date by remember { mutableStateOf<LocalDate?>(initialDue?.toLocalDate()) }
    var timeText by remember { mutableStateOf(initialDue?.format(timeFormat) ?: "09:00") }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    var recurrence by remember { mutableStateOf(RecurrenceRule.parse(initial?.recurrenceRule)?.frequency) }
    var reminder by remember {
        mutableStateOf(
            if (initial?.dueAt != null && initial.reminderAt != null) {
                ((initial.dueAt - initial.reminderAt) / 60_000L).toInt().takeIf { it in ReminderPlanner.leadOptions }
            } else null,
        )
    }
    var showPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    fun trySave() {
        var dueAt: Long? = null
        val d = date
        if (d != null) {
            val time = runCatching { LocalTime.parse(timeText.trim()) }.getOrNull()
            if (time == null) { error = R.string.event_error_time; return }
            dueAt = LocalDateTime.of(d, time).atZone(zone).toInstant().toEpochMilli()
        }
        val reminderAt = if (dueAt != null && reminder != null) dueAt - reminder!! * 60_000L else null
        val rule = if (dueAt != null) recurrence?.let { f ->
            val old = RecurrenceRule.parse(initial?.recurrenceRule)
            (if (old != null && old.frequency == f) old else RecurrenceRule(f)).encode()
        } else null
        val now = System.currentTimeMillis()
        onSave(
            (initial ?: Task(title = "")).copy(
                title = title.trim(), description = description.trim(), priority = priority,
                status = status, dueAt = dueAt, categoryId = categoryId,
                recurrenceRule = rule, reminderAt = reminderAt,
                completedAt = if (status == "DONE") (initial?.completedAt ?: now) else null,
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.task_new else R.string.task_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.field_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, modifier = Modifier.fillMaxWidth())

                Text(stringResource(R.string.task_priority), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to R.string.priority_low, 1 to R.string.priority_medium, 2 to R.string.priority_high, 3 to R.string.priority_urgent)
                        .forEach { (value, label) ->
                            FilterChip(selected = priority == value, onClick = { priority = value }, label = { Text(stringResource(label)) })
                        }
                }

                Text(stringResource(R.string.task_status), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("TODO" to R.string.status_todo, "DOING" to R.string.status_doing, "DONE" to R.string.status_done)
                        .forEach { (value, label) ->
                            FilterChip(selected = status == value, onClick = { status = value }, label = { Text(stringResource(label)) })
                        }
                }

                Text(stringResource(R.string.task_due), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.weight(1f)) {
                        Text(date?.format(dateFormat) ?: stringResource(R.string.task_no_due))
                    }
                    if (date != null) {
                        OutlinedTextField(
                            timeText, { timeText = it; error = null }, singleLine = true, modifier = Modifier.weight(0.6f),
                            label = { Text(stringResource(R.string.task_time)) },
                        )
                        TextButton(onClick = { date = null; reminder = null; recurrence = null }) { Text(stringResource(R.string.task_clear_due)) }
                    }
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }

                if (date != null) {
                    Text(stringResource(R.string.field_reminder), style = MaterialTheme.typography.labelLarge)
                    ReminderChips(reminder) { reminder = it }
                    Text(stringResource(R.string.field_recurrence), style = MaterialTheme.typography.labelLarge)
                    RecurrenceChips(recurrence) { recurrence = it }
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
            TextButton(enabled = title.isNotBlank(), onClick = { trySave() }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.action_delete)) } }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )

    if (showPicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    showPicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = state) }
    }
}
