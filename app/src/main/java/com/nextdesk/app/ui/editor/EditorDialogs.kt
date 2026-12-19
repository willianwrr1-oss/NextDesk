package com.nextdesk.app.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.domain.ChecklistElement
import com.nextdesk.app.domain.ChecklistItem
import com.nextdesk.app.domain.HeaderFooterElement
import com.nextdesk.app.domain.HeaderFooterKind
import com.nextdesk.app.domain.TableElement
import java.time.LocalDate
import java.time.ZoneOffset

internal val inkColors = listOf(0xFF111827, 0xFF2F4BD0, 0xFFDC2626, 0xFF16A34A, 0xFFF59E0B, 0xFF7C3AED, 0xFFFACC15)
    .map { it.toInt() }

data class TextDialogState(val id: Long?, val text: String, val size: Float, val color: Int, val x: Float, val y: Float)

data class DateDialogState(val id: Long?, val millis: Long, val label: String)

@Composable
internal fun ColorDot(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape).background(Color(color))
            .clickable(role = Role.RadioButton, onClickLabel = stringResource(R.string.editor_color), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorRow(selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        inkColors.forEach { c -> ColorDot(c, c == selected) { onSelect(c) } }
    }
}

@Composable
internal fun TextEditDialog(state: TextDialogState, onDismiss: () -> Unit, onConfirm: (String, Float, Int) -> Unit) {
    var text by remember { mutableStateOf(state.text) }
    var size by remember { mutableFloatStateOf(state.size) }
    var color by remember { mutableIntStateOf(state.color) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (state.id == null) R.string.editor_new_text else R.string.editor_edit_text)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 3)
                Text(stringResource(R.string.editor_font_size, size.toInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = size, onValueChange = { size = it }, valueRange = 8f..72f)
                ColorRow(color) { color = it }
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onConfirm(text, size, color) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun TableEditDialog(table: TableElement, onDismiss: () -> Unit, onConfirm: (TableElement) -> Unit) {
    val grid = remember {
        mutableStateListOf<SnapshotStateList<String>>().apply {
            for (r in 0 until table.rows) {
                add(mutableStateListOf<String>().apply { for (c in 0 until table.columns) add(table.cell(r, c)) })
            }
        }
    }
    val colWidths = remember { mutableStateListOf<Float>().apply { addAll(table.colWidths) } }
    val rowHeights = remember { mutableStateListOf<Float>().apply { addAll(table.rowHeights) } }
    var header by remember { mutableStateOf(table.headerRow) }
    var fontSize by remember { mutableFloatStateOf(table.fontSize) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.table_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        grid.add(mutableStateListOf<String>().apply { repeat(colWidths.size) { add("") } })
                        rowHeights.add(rowHeights.lastOrNull() ?: 28f)
                    }) { Text(stringResource(R.string.table_add_row)) }
                    OutlinedButton(enabled = grid.size > 1, onClick = {
                        grid.removeAt(grid.lastIndex); rowHeights.removeAt(rowHeights.lastIndex)
                    }) { Text(stringResource(R.string.table_del_row)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        grid.forEach { it.add("") }
                        colWidths.add(colWidths.lastOrNull() ?: 100f)
                    }) { Text(stringResource(R.string.table_add_col)) }
                    OutlinedButton(enabled = colWidths.size > 1, onClick = {
                        grid.forEach { it.removeAt(it.lastIndex) }; colWidths.removeAt(colWidths.lastIndex)
                    }) { Text(stringResource(R.string.table_del_col)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = header, onCheckedChange = { header = it })
                    Text(stringResource(R.string.table_header_row), style = MaterialTheme.typography.bodyMedium)
                }
                Text(stringResource(R.string.editor_font_size, fontSize.toInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = fontSize, onValueChange = { fontSize = it }, valueRange = 8f..24f)
                Box(Modifier.horizontalScroll(rememberScrollState())) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        grid.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEachIndexed { c, value ->
                                    OutlinedTextField(
                                        value = value, onValueChange = { row[c] = it },
                                        modifier = Modifier.width(120.dp), maxLines = 3,
                                        textStyle = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(
                    table.copy(
                        colWidths = colWidths.toList(), rowHeights = rowHeights.toList(),
                        cells = grid.flatMap { it.toList() }, headerRow = header, fontSize = fontSize,
                    ),
                )
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun ChecklistEditDialog(list: ChecklistElement, onDismiss: () -> Unit, onConfirm: (ChecklistElement) -> Unit) {
    var text by remember { mutableStateOf(list.items.joinToString("\n") { it.text }) }
    var size by remember { mutableFloatStateOf(list.fontSize) }
    var color by remember { mutableIntStateOf(list.color) }
    val lines = text.split("\n").filter { it.isNotBlank() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.checklist_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    text, { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 4,
                    label = { Text(stringResource(R.string.checklist_hint)) },
                )
                Text(stringResource(R.string.editor_font_size, size.toInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = size, onValueChange = { size = it }, valueRange = 8f..36f)
                ColorRow(color) { color = it }
            }
        },
        confirmButton = {
            TextButton(enabled = lines.isNotEmpty(), onClick = {
                // Os marcados continuam marcados quando o texto do item na mesma posição é mantido.
                val old = list.items
                val items = text.split("\n").filter { it.isNotBlank() }.mapIndexed { i, t ->
                    ChecklistItem(t.trim(), old.getOrNull(i)?.done ?: false)
                }
                onConfirm(list.copy(items = items, fontSize = size, color = color))
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Meia-noite UTC do dia de hoje (o seletor de datas do Material trabalha em UTC). */
fun todayPickerMillis(): Long = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateEditDialog(state: DateDialogState, onDismiss: () -> Unit, onConfirm: (Long, String) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = state.millis)
    var label by remember { mutableStateOf(state.label) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.date_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(label, { label = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(stringResource(R.string.date_label)) })
                DatePicker(state = picker, showModeToggle = false)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(picker.selectedDateMillis ?: state.millis, label.trim()) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun HeaderFooterDialog(
    kind: HeaderFooterKind, current: HeaderFooterElement?,
    onDismiss: () -> Unit, onConfirm: (String, Float, Int) -> Unit,
) {
    var text by remember { mutableStateOf(current?.text ?: "") }
    var size by remember { mutableFloatStateOf(current?.fontSize ?: 11f) }
    var color by remember { mutableIntStateOf(current?.color ?: 0xFF475569.toInt()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (kind == HeaderFooterKind.HEADER) R.string.header_title else R.string.footer_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    text, { text = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    supportingText = { Text(stringResource(R.string.header_hint)) },
                )
                Text(stringResource(R.string.editor_font_size, size.toInt()), style = MaterialTheme.typography.labelLarge)
                Slider(value = size, onValueChange = { size = it }, valueRange = 8f..24f)
                ColorRow(color) { color = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(text, size, color) }) { Text(stringResource(R.string.action_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
internal fun SignatureDialog(onDismiss: () -> Unit, onConfirm: (List<FloatArray>, Float) -> Unit) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    val current = remember { mutableStateListOf<Offset>() }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val outline = MaterialTheme.colorScheme.outline

    fun finishStroke() {
        if (current.isNotEmpty()) strokes.add(current.toList())
        current.clear()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.signature_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.signature_hint), style = MaterialTheme.typography.bodyMedium)
                Canvas(
                    Modifier.fillMaxWidth().height(150.dp)
                        .background(Color.White).border(1.dp, outline)
                        .onSizeChanged { area = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { current.clear(); current.add(it) },
                                onDrag = { change, _ -> current.add(change.position); change.consume() },
                                onDragEnd = { finishStroke() },
                                onDragCancel = { finishStroke() },
                            )
                        },
                ) {
                    (strokes.toList() + listOf(current.toList())).forEach { s ->
                        if (s.size >= 2) {
                            val path = Path()
                            path.moveTo(s[0].x, s[0].y)
                            for (i in 1 until s.size) path.lineTo(s[i].x, s[i].y)
                            drawPath(path, Color(0xFF111827), style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                }
                TextButton(onClick = { strokes.clear(); current.clear() }) { Text(stringResource(R.string.signature_clear)) }
            }
        },
        confirmButton = {
            TextButton(enabled = strokes.isNotEmpty() && area.width > 0 && area.height > 0, onClick = {
                val w = area.width.toFloat()
                val h = area.height.toFloat()
                val normalized = strokes.filter { it.size >= 2 }.map { s ->
                    FloatArray(s.size * 2) { i -> if (i % 2 == 0) (s[i / 2].x / w).coerceIn(0f, 1f) else (s[i / 2].y / h).coerceIn(0f, 1f) }
                }
                onConfirm(normalized, w / h)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
