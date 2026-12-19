package com.nextdesk.app.domain

import com.nextdesk.app.database.entity.AgendaEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** O compromisso acontece em [day]? Considera repetição (diária, semanal, mensal, anual). */
fun AgendaEvent.occursOn(day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean =
    Recurrence.occursOn(startAt, endAt, recurrenceRule, day, zone)

fun AgendaEvent.startDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate()

/** Minuto do dia em que o compromisso começa; serve para ordenar o dia mesmo quando a série começou há meses. */
fun AgendaEvent.minuteOfDay(zone: ZoneId = ZoneId.systemDefault()): Int {
    val t = Instant.ofEpochMilli(startAt).atZone(zone).toLocalTime()
    return t.hour * 60 + t.minute
}
