package com.nextdesk.app.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.nextdesk.app.core.theme.LocalAccent
import com.nextdesk.app.core.theme.LocalDarkTheme
import com.nextdesk.app.core.theme.accentGradientEnd
import com.nextdesk.app.core.theme.pastelCards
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

        OutlinedCard(onClick = { onNavigate(Destination.Search) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp)) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Filled.Search, contentDescription = null)
                Text(stringResource(R.string.dashboard_search_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        val accent = LocalAccent.current
        val first = state.todayEvents.firstOrNull()
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, accentGradientEnd(accent))))
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.dashboard_next), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                Text(
                    first?.title ?: stringResource(R.string.dashboard_free_day),
                    color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                )
                if (first != null && !first.allDay) {
                    Text(
                        java.time.Instant.ofEpochMilli(first.startAt).atZone(ZoneId.systemDefault()).format(timeFormat),
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(state.todayEvents.size.toString(), color = Color.White, style = MaterialTheme.typography.displaySmall)
                Text(stringResource(R.string.dashboard_events_today), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium)
            }
        }

        val pastel = pastelCards(LocalDarkTheme.current)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuickCard(stringResource(R.string.quick_new_notebook), "📓", pastel[0], Modifier.weight(1f)) { onNavigate(Destination.Notebooks) }
            QuickCard(stringResource(R.string.quick_new_event), "📅", pastel[1], Modifier.weight(1f)) { onNavigate(Destination.Agenda) }
            QuickCard(stringResource(R.string.quick_new_task), "✓", pastel[2], Modifier.weight(1f)) { onNavigate(Destination.Tasks) }
            QuickCard(stringResource(R.string.quick_templates), "🧩", pastel[3], Modifier.weight(1f)) { onNavigate(Destination.Templates) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SectionCard(R.string.dashboard_today, Modifier.weight(1f), state.todayEvents.map {
                val time = java.time.Instant.ofEpochMilli(it.startAt).atZone(ZoneId.systemDefault()).format(timeFormat)
                if (it.allDay) it.title else "$time  ${it.title}"
            })
            SectionCard(R.string.dashboard_tasks, Modifier.weight(1f), state.pendingTasks.map { it.title })
        }
        Text(stringResource(R.string.dashboard_recent_notebooks), style = MaterialTheme.typography.titleMedium)
        if (state.recentNotebooks.isEmpty()) {
            Text(stringResource(R.string.empty_section), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                state.recentNotebooks.forEachIndexed { i, nb ->
                    Column(
                        Modifier.width(150.dp).height(118.dp).clip(RoundedCornerShape(22.dp))
                            .background(pastel[i % pastel.size]).clickable { onNavigate(Destination.Notebooks) }.padding(14.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Box(Modifier.size(28.dp).clip(CircleShape).background(Color(nb.coverColor)))
                        Text(nb.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickCard(label: String, emoji: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(22.dp)).background(color).clickable(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(emoji, style = MaterialTheme.typography.headlineSmall)
        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
