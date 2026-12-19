package com.nextdesk.app.ui.tasks

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.data.repository.CategoryRepository
import com.nextdesk.app.data.repository.TaskRepository
import com.nextdesk.app.database.entity.Category
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.domain.TaskFilter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TasksViewModel(
    private val tasks: TaskRepository,
    categoryRepository: CategoryRepository,
) : ViewModel() {
    var filter by mutableStateOf(TaskFilter.PENDING)

    val all: StateFlow<List<Task>> = tasks.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val categories: StateFlow<List<Category>> =
        categoryRepository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { categoryRepository.ensureDefaults() }
    }

    fun save(task: Task) {
        viewModelScope.launch {
            if (task.id == 0L) tasks.create(task) else tasks.update(task)
        }
    }

    fun setDone(task: Task, done: Boolean) {
        viewModelScope.launch { tasks.setDone(task, done) }
    }

    fun delete(task: Task) {
        viewModelScope.launch { tasks.delete(task) }
    }
}
