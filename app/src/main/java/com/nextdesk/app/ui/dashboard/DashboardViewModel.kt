package com.nextdesk.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.AgendaRepository
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.data.repository.TaskRepository
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.database.entity.Task
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DashboardState(
    val todayEvents: List<AgendaEvent> = emptyList(),
    val pendingTasks: List<Task> = emptyList(),
    val recentNotebooks: List<Notebook> = emptyList(),
)

class DashboardViewModel(
    notebooks: NotebookRepository,
    agenda: AgendaRepository,
    tasks: TaskRepository,
) : ViewModel() {

    val state: StateFlow<DashboardState> = combine(
        agenda.observeToday(),
        tasks.observePending(6),
        notebooks.observeRecent(6),
    ) { events, pending, recent ->
        DashboardState(events, pending, recent)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())
}
