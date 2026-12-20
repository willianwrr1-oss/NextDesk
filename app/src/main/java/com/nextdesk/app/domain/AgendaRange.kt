package com.nextdesk.app.domain

import com.nextdesk.app.core.AppFormats
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class AgendaMode { MONTH, WEEK, DAY }

/** Primeiro dia da semana, conforme as Configurações (domingo ou segunda). */
fun weekStart(date: LocalDate, first: DayOfWeek = AppFormats.firstDay): LocalDate = date.with(TemporalAdjusters.previousOrSame(first))

fun monthGridStart(month: YearMonth): LocalDate = weekStart(month.atDay(1))

/** Intervalo de datas visível: início incluído, fim excluído. */
fun visibleRange(mode: AgendaMode, date: LocalDate): Pair<LocalDate, LocalDate> = when (mode) {
    AgendaMode.MONTH -> monthGridStart(YearMonth.from(date)).let { it to it.plusDays(42) }
    AgendaMode.WEEK -> weekStart(date).let { it to it.plusDays(7) }
    AgendaMode.DAY -> date to date.plusDays(1)
}

/** Número da semana (ISO 8601) da semana que começa em [weekStart]; usa o meio da semana, então vale para início em domingo ou segunda. */
fun weekNumber(weekStart: LocalDate): Int =
    weekStart.plusDays(3).get(java.time.temporal.IsoFields.WEEK_OF_WEEK_BASED_YEAR)
