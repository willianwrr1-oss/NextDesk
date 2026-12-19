package com.nextdesk.app.domain

import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Task
import java.time.ZoneId

/** Calcula quando o próximo lembrete de cada item deve tocar. Sem Android, para poder testar. */
object ReminderPlanner {
    private const val MINUTE = 60_000L

    /** Próximo disparo do lembrete de um compromisso: início da próxima ocorrência menos a antecedência. */
    fun nextForEvent(event: AgendaEvent, now: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long>? {
        val minutes = event.reminderMinutes ?: return null
        val lead = minutes * MINUTE
        val start = Recurrence.nextStartAfter(event.startAt, event.recurrenceRule, now + lead, zone) ?: return null
        return (start - lead) to start
    }

    /** Lembrete de uma tarefa pendente com horário no futuro. */
    fun nextForTask(task: Task, now: Long): Long? {
        val at = task.reminderAt ?: return null
        return if (task.status != "DONE" && at > now) at else null
    }

    /** Antecedências oferecidas na tela, em minutos antes do horário. */
    val leadOptions = listOf(0, 5, 15, 30, 60, 1440)
}

/** Ao concluir uma tarefa que se repete: a próxima, já com prazo e lembrete deslocados. Nulo se não houver. */
fun nextTaskOccurrence(task: Task, now: Long, zone: ZoneId = ZoneId.systemDefault()): Task? {
    val due = task.dueAt ?: return null
    if (RecurrenceRule.parse(task.recurrenceRule) == null) return null
    val nextDue = Recurrence.nextStartAfter(due, task.recurrenceRule, maxOf(due, now), zone) ?: return null
    val reminderOffset = task.reminderAt?.let { due - it }
    return task.copy(
        id = 0, dueAt = nextDue, status = "TODO", completedAt = null,
        reminderAt = reminderOffset?.let { nextDue - it },
        createdAt = now,
    )
}
