package com.nextdesk.app.ui.agenda

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.domain.minuteOfDay
import com.nextdesk.app.domain.occursOn
import com.nextdesk.app.domain.startDate
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.domain.AgendaMode
import com.nextdesk.app.domain.monthGridStart
import com.nextdesk.app.domain.weekNumber
import com.nextdesk.app.domain.weekStart
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBR = Locale("pt", "BR")
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private val monthTitle = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", ptBR)
private val dayTitle = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR)
private val sundayFirst = listOf("D", "S", "T", "Q", "Q", "S", "S")

/** Letras dos dias na ordem da semana escolhida nas Configurações. */
private fun weekdayShort(): List<String> {
    val shift = AppFormats.firstDay.value % 7
    return sundayFirst.drop(shift) + sundayFirst.take(shift)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgendaScreen(viewModel: AgendaViewModel) {
    val date by viewModel.date.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val notebooks by viewModel.notebooks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<AgendaEvent?>(null) }
    var creating by remember { mutableStateOf(false) }
    val colors = remember(categories) { categories.associate { it.id to Color(it.color) } }
    val fallback = MaterialTheme.colorScheme.primary
    val colorOf: (AgendaEvent) -> Color = { e -> e.categoryId?.let { colors[it] } ?: fallback }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { viewModel.shift(-1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.agenda_previous))
                }
                Text(
                    text = when (mode) {
                        AgendaMode.MONTH, AgendaMode.WEEK -> date.format(monthTitle)
                        AgendaMode.DAY -> date.format(dayTitle)
                    }.replaceFirstChar { it.titlecase(ptBR) },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.shift(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.agenda_next))
                }
                TextButton(onClick = viewModel::today) { Text(stringResource(R.string.agenda_today)) }
            }
            val modes = listOf(
                AgendaMode.MONTH to R.string.agenda_month,
                AgendaMode.WEEK to R.string.agenda_week,
                AgendaMode.DAY to R.string.agenda_day,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                modes.forEachIndexed { index, (m, label) ->
                    SegmentedButton(
                        selected = mode == m,
                        onClick = { viewModel.setMode(m) },
                        shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                    ) { Text(stringResource(label)) }
                }
            }

            when (mode) {
                AgendaMode.MONTH -> {
                    MonthGrid(date, events, colorOf, onSelect = viewModel::select)
                    DayList(date, events, colorOf, categories) { editing = it }
                }
                AgendaMode.WEEK -> WeekList(date, events, colorOf, onSelect = viewModel::select, onEdit = { editing = it })
                AgendaMode.DAY -> DayList(date, events, colorOf, categories) { editing = it }
            }
        }
        FloatingActionButton(
            onClick = { creating = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
        ) { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.event_new)) }
    }

    if (creating || editing != null) {
        val current = editing
        EventDialog(
            initial = current,
            defaultDate = date,
            categories = categories,
            notebooks = notebooks,
            onSave = { viewModel.save(it); creating = false; editing = null },
            onDelete = current?.let { { viewModel.delete(it); editing = null } },
            onDismiss = { creating = false; editing = null },
        )
    }
}

@Composable
private fun MonthGrid(
    selected: LocalDate,
    events: List<AgendaEvent>,
    colorOf: (AgendaEvent) -> Color,
    onSelect: (LocalDate) -> Unit,
) {
    val month = YearMonth.from(selected)
    val start = monthGridStart(month)
    val today = LocalDate.now()
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.agenda_week_short), Modifier.width(32.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary)
            weekdayShort().forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.width(28.dp).height(64.dp), contentAlignment = Alignment.Center) {
                    Text(
                        weekNumber(start.plusDays((week * 7).toLong())).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                for (d in 0 until 7) {
                    val day = start.plusDays((week * 7 + d).toLong())
                    val dayEvents = events.filter { it.occursOn(day) }
                    val inMonth = YearMonth.from(day) == month
                    val isSelected = day == selected
                    Column(
                        Modifier.weight(1f).height(64.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .then(if (day == today) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable { onSelect(day) }
                            .padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            day.dayOfMonth.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (inMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            dayEvents.take(4).forEach { e -> Box(Modifier.size(8.dp).clip(CircleShape).background(colorOf(e))) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekList(
    date: LocalDate,
    events: List<AgendaEvent>,
    colorOf: (AgendaEvent) -> Color,
    onSelect: (LocalDate) -> Unit,
    onEdit: (AgendaEvent) -> Unit,
) {
    val start = weekStart(date)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (i in 0 until 7) {
            val day = start.plusDays(i.toLong())
            val dayEvents = events.filter { it.occursOn(day) }.sortedBy { it.minuteOfDay() }
            Card(onClick = { onSelect(day) }, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.width(72.dp)) {
                        Text(day.format(DateTimeFormatter.ofPattern("EEE", ptBR)).replaceFirstChar { it.titlecase(ptBR) },
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall,
                            color = if (day == LocalDate.now()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (dayEvents.isEmpty()) {
                            Text(stringResource(R.string.agenda_no_events), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        dayEvents.forEach { EventRow(it, colorOf(it), null) { onEdit(it) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayList(
    date: LocalDate,
    events: List<AgendaEvent>,
    colorOf: (AgendaEvent) -> Color,
    categories: List<Category>,
    onEdit: (AgendaEvent) -> Unit,
) {
    val dayEvents = events.filter { it.occursOn(date) }.sortedBy { it.minuteOfDay() }
    val names = remember(categories) { categories.associate { it.id to it.name } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(date.format(dayTitle).replaceFirstChar { it.titlecase(ptBR) }, style = MaterialTheme.typography.titleMedium)
        if (dayEvents.isEmpty()) {
            Text(stringResource(R.string.agenda_no_events), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        dayEvents.forEach { e -> EventRow(e, colorOf(e), e.categoryId?.let { names[it] }) { onEdit(e) } }
    }
}

@Composable
private fun EventRow(event: AgendaEvent, color: Color, categoryName: String?, onClick: () -> Unit) {
    val zone = ZoneId.systemDefault()
    val time = if (event.allDay) stringResource(R.string.event_all_day)
    else Instant.ofEpochMilli(event.startAt).atZone(zone).format(timeFormat) + " – " +
        Instant.ofEpochMilli(event.endAt).atZone(zone).format(timeFormat)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(6.dp).height(40.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Column {
            Text(event.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(time, categoryName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
