package com.nextdesk.app.notifications

/** Fase 6: lembretes locais (AlarmManager + notificações) para compromissos e tarefas. */
interface ReminderScheduler {
    fun schedule(requestId: Long, triggerAtMillis: Long, title: String, text: String)
    fun cancel(requestId: Long)
}
