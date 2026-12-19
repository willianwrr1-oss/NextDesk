package com.nextdesk.app.ui.agenda

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import com.nextdesk.app.domain.Frequency
import com.nextdesk.app.domain.RecurrenceRule
import com.nextdesk.app.ui.common.RecurrenceChips
import com.nextdesk.app.ui.common.ReminderChips
import com.nextdesk.app.domain.occursOn
import com.nextdesk.app.domain.startDate
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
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
fun EventDialog(
    initial: AgendaEvent?,
    defaultDate: LocalDate,
    categories: List<Category>,
    notebooks: List<Notebook>,
    onSave: (AgendaEvent) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmDeleteDialog(what = title.ifBlank { initial?.title.orEmpty() }, onConfirm = { onDelete?.invoke() }, onDismiss = { confirmDelete = false })
    }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(initial?.startDate(zone) ?: defaultDate) }
    var allDay by remember { mutableStateOf(initial?.allDay ?: false) }
    var startText by remember {
        mutableStateOf(initial?.let { Instant.ofEpochMilli(it.startAt).atZone(zone).format(timeFormat) } ?: "09:00")
    }
    var endText by remember {
        mutableStateOf(initial?.let { Instant.ofEpochMilli(it.endAt).atZone(zone).format(timeFormat) } ?: "10:00")
    }
    var categoryId by remember { mutableStateOf(initial?.categoryId) }
    var notebookId by remember { mutableStateOf(initial?.notebookId) }
    var recurrence by remember { mutableStateOf(RecurrenceRule.parse(initial?.recurrenceRule)?.frequency) }
    var reminder by remember { mutableStateOf(initial?.reminderMinutes) }
    var showPicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }

    fun trySave() {
        val start = runCatching { LocalTime.parse(startText.trim()) }.getOrNull()
        val end = runCatching { LocalTime.parse(endText.trim()) }.getOrNull()
        val startMillis: Long
        val endMillis: Long
        if (allDay) {
            startMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
            endMillis = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        } else {
            if (start == null || end == null) { error = R.string.event_error_time; return }
            if (!end.isAfter(start)) { error = R.string.event_error_order; return }
            startMillis = LocalDateTime.of(date, start).atZone(zone).toInstant().toEpochMilli()
            endMillis = LocalDateTime.of(date, end).atZone(zone).toInstant().toEpochMilli()
        }
        onSave(
            (initial ?: AgendaEvent(title = "", startAt = 0, endAt = 0)).copy(
                title = title.trim(),
                description = description.trim(),
                startAt = startMillis,
                endAt = endMillis,
                allDay = allDay,
                categoryId = categoryId,
                notebookId = notebookId,
                recurrenceRule = recurrence?.let { f ->
                    val old = RecurrenceRule.parse(initial?.recurrenceRule)
                    (if (old != null && old.frequency == f) old else RecurrenceRule(f)).encode()
                },
                reminderMinutes = reminder,
            ),
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.event_new else R.string.event_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.field_title)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(date.format(dateFormat))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = allDay, onCheckedChange = { allDay = it })
                    Text(stringResource(R.string.event_all_day))
                }
                if (!allDay) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(startText, { startText = it; error = null }, label = { Text(stringResource(R.string.event_start)) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(endText, { endText = it; error = null }, label = { Text(stringResource(R.string.event_end)) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                Text(stringResource(R.string.field_recurrence), style = MaterialTheme.typography.labelLarge)
                RecurrenceChips(recurrence) { recurrence = it }
                Text(stringResource(R.string.field_reminder), style = MaterialTheme.typography.labelLarge)
                ReminderChips(reminder) { reminder = it }
                Text(stringResource(R.string.field_category), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = categoryId == null, onClick = { categoryId = null }, label = { Text(stringResource(R.string.none)) })
                    categories.forEach { c ->
                        FilterChip(selected = categoryId == c.id, onClick = { categoryId = c.id }, label = { Text(c.name) })
                    }
                }
                Text(stringResource(R.string.event_notebook), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = notebookId == null, onClick = { notebookId = null }, label = { Text(stringResource(R.string.none)) })
                    notebooks.forEach { n ->
                        FilterChip(selected = notebookId == n.id, onClick = { notebookId = n.id }, label = { Text(n.name) })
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
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = state) }
    }
}
