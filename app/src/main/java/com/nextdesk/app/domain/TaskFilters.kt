package com.nextdesk.app.domain

import com.nextdesk.app.database.entity.Task
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskFilter { PENDING, TODAY, OVERDUE, DONE, ALL }

fun filterTasks(tasks: List<Task>, filter: TaskFilter, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<Task> {
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    fun dueDay(t: Task): LocalDate? = t.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
    return when (filter) {
        TaskFilter.ALL -> tasks
        TaskFilter.DONE -> tasks.filter { it.status == "DONE" }.sortedByDescending { it.completedAt ?: 0L }
        TaskFilter.PENDING -> tasks.filter { it.status != "DONE" }
        TaskFilter.TODAY -> tasks.filter { it.status != "DONE" && dueDay(it) == today }
        TaskFilter.OVERDUE -> tasks.filter { it.status != "DONE" && (it.dueAt ?: Long.MAX_VALUE) < now }
    }
}

/** Atrasada: pendente e com prazo já vencido. */
fun Task.isOverdue(now: Long): Boolean = status != "DONE" && (dueAt ?: Long.MAX_VALUE) < now
