package com.nextdesk.app.notifications

import com.nextdesk.app.database.dao.AgendaEventDao
import com.nextdesk.app.database.dao.TaskDao
import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Task
import com.nextdesk.app.domain.ReminderPlanner
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Mantém os alarmes em dia com o banco. Cada compromisso usa o código `id * 2` e cada tarefa `id * 2 + 1`,
 * então um alarme novo substitui o antigo do mesmo item.
 */
class ReminderManager(
    private val events: AgendaEventDao,
    private val tasks: TaskDao,
    private val scheduler: ReminderScheduler,
) {
    private val whenFormat = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm")

    private fun eventCode(id: Long) = id * 2
    private fun taskCode(id: Long) = id * 2 + 1

    fun syncEvent(event: AgendaEvent, now: Long = System.currentTimeMillis()) {
        val next = ReminderPlanner.nextForEvent(event, now)
        if (next == null) { scheduler.cancel(eventCode(event.id)); return }
        val (trigger, start) = next
        val text = if (event.allDay) "Dia inteiro" else "Começa em " + whenFormat.format(Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()))
        scheduler.schedule(eventCode(event.id), trigger, event.title, text)
    }

    fun syncTask(task: Task, now: Long = System.currentTimeMillis()) {
        val trigger = ReminderPlanner.nextForTask(task, now)
        if (trigger == null) { scheduler.cancel(taskCode(task.id)); return }
        val text = task.dueAt?.let { "Prazo: " + whenFormat.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) } ?: "Lembrete de tarefa"
        scheduler.schedule(taskCode(task.id), trigger, task.title, text)
    }

    fun cancelEvent(id: Long) = scheduler.cancel(eventCode(id))
    fun cancelTask(id: Long) = scheduler.cancel(taskCode(id))

    /** Refaz todos os alarmes: ao abrir o app, ao reiniciar o aparelho e depois de cada lembrete que tocou. */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        events.withReminder().forEach { syncEvent(it, now) }
        tasks.withReminder().forEach { syncTask(it, now) }
    }
}
