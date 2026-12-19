package com.nextdesk.app.ui.agenda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.AgendaRepository
import com.nextdesk.app.data.repository.CategoryRepository
import com.nextdesk.app.data.repository.NotebookRepository
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Notebook
import com.nextdesk.app.domain.AgendaMode
import com.nextdesk.app.domain.visibleRange
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AgendaViewModel(
    private val agenda: AgendaRepository,
    categoryRepository: CategoryRepository,
    notebookRepository: NotebookRepository,
) : ViewModel() {

    private val _date = MutableStateFlow(LocalDate.now())
    val date: StateFlow<LocalDate> = _date

    private val _mode = MutableStateFlow(AgendaMode.MONTH)
    val mode: StateFlow<AgendaMode> = _mode

    val events: StateFlow<List<AgendaEvent>> = combine(_mode, _date) { mode, date -> visibleRange(mode, date) }
        .flatMapLatest { (start, end) ->
            val zone = ZoneId.systemDefault()
            agenda.observeBetween(
                start.atStartOfDay(zone).toInstant().toEpochMilli(),
                end.atStartOfDay(zone).toInstant().toEpochMilli(),
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> =
        categoryRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val notebooks: StateFlow<List<Notebook>> =
        notebookRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { categoryRepository.ensureDefaults() }
    }

    fun setMode(mode: AgendaMode) { _mode.value = mode }
    fun select(date: LocalDate) { _date.value = date }
    fun today() { _date.value = LocalDate.now() }

    fun shift(delta: Long) {
        _date.value = when (_mode.value) {
            AgendaMode.MONTH -> _date.value.plusMonths(delta)
            AgendaMode.WEEK -> _date.value.plusWeeks(delta)
            AgendaMode.DAY -> _date.value.plusDays(delta)
        }
    }

    fun save(event: AgendaEvent) {
        viewModelScope.launch {
            if (event.id == 0L) agenda.create(event) else agenda.update(event)
        }
    }

    fun delete(event: AgendaEvent) {
        viewModelScope.launch { agenda.delete(event) }
    }
}
