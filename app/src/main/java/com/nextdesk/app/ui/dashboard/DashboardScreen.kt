package com.nextdesk.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R
import com.nextdesk.app.domain.greetingFor
import com.nextdesk.app.navigation.Destination
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", Locale("pt", "BR"))
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(viewModel: DashboardViewModel, onNavigate: (Destination) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val greeting = remember { greetingFor(LocalDateTime.now().hour) }
    val dateText = remember {
        LocalDate.now().format(dateFormat).replaceFirstChar { it.titlecase(Locale("pt", "BR")) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column {
            Text(greeting, style = MaterialTheme.typography.headlineLarge)
            Text(dateText, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        OutlinedCard(onClick = { onNavigate(Destination.Search) }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Search, contentDescription = null)
                Text(stringResource(R.string.dashboard_search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { onNavigate(Destination.Notebooks) }, label = { Text(stringResource(R.string.quick_new_notebook)) })
            AssistChip(onClick = { onNavigate(Destination.Agenda) }, label = { Text(stringResource(R.string.quick_new_event)) })
            AssistChip(onClick = { onNavigate(Destination.Tasks) }, label = { Text(stringResource(R.string.quick_new_task)) })
            AssistChip(onClick = { onNavigate(Destination.Templates) }, label = { Text(stringResource(R.string.quick_templates)) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(R.string.dashboard_today, Modifier.weight(1f), state.todayEvents.map {
                val time = java.time.Instant.ofEpochMilli(it.startAt).atZone(ZoneId.systemDefault()).format(timeFormat)
                if (it.allDay) it.title else "$time  ${it.title}"
            })
            SectionCard(R.string.dashboard_tasks, Modifier.weight(1f), state.pendingTasks.map { it.title })
        }
        SectionCard(R.string.dashboard_recent_notebooks, Modifier.fillMaxWidth(), state.recentNotebooks.map { it.name })
    }
}

@Composable
private fun SectionCard(title: Int, modifier: Modifier, items: List<String>) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            if (items.isEmpty()) {
                Text(stringResource(R.string.empty_section), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                items.forEach { Text(it) }
            }
        }
    }
}
