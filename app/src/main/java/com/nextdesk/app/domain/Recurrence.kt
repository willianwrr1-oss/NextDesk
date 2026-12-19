package com.nextdesk.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class Frequency(val key: String) { DAILY("DAILY"), WEEKLY("WEEKLY"), MONTHLY("MONTHLY"), YEARLY("YEARLY") }

/**
 * Regra de repetição simplificada, gravada como texto: `FREQ=WEEKLY;INTERVAL=2;UNTIL=20271231`.
 * INTERVAL e UNTIL são opcionais.
 */
data class RecurrenceRule(val frequency: Frequency, val interval: Int = 1, val until: LocalDate? = null) {

    fun encode(): String = buildString {
        append("FREQ=").append(frequency.key)
        if (interval > 1) append(";INTERVAL=").append(interval)
        until?.let { append(";UNTIL=").append("%04d%02d%02d".format(it.year, it.monthValue, it.dayOfMonth)) }
    }

    companion object {
        fun parse(text: String?): RecurrenceRule? {
            if (text.isNullOrBlank()) return null
            val parts = text.split(";").mapNotNull { p ->
                val i = p.indexOf('=')
                if (i <= 0) null else p.substring(0, i).trim().uppercase() to p.substring(i + 1).trim()
            }.toMap()
            val freq = Frequency.entries.firstOrNull { it.key == parts["FREQ"] } ?: return null
            val interval = parts["INTERVAL"]?.toIntOrNull()?.coerceIn(1, 365) ?: 1
            val until = parts["UNTIL"]?.takeIf { it.length == 8 }?.let {
                runCatching { LocalDate.of(it.substring(0, 4).toInt(), it.substring(4, 6).toInt(), it.substring(6, 8).toInt()) }.getOrNull()
            }
            return RecurrenceRule(freq, interval, until)
        }
    }
}

object Recurrence {
    private const val MAX_STEPS = 20_000

    /** Data da n-ésima ocorrência (n = 0 é a própria data inicial). Meses curtos usam o último dia do mês. */
    fun occurrenceDate(start: LocalDate, rule: RecurrenceRule, n: Long): LocalDate = when (rule.frequency) {
        Frequency.DAILY -> start.plusDays(n * rule.interval)
        Frequency.WEEKLY -> start.plusWeeks(n * rule.interval)
        Frequency.MONTHLY -> start.plusMonths(n * rule.interval)
        Frequency.YEARLY -> start.plusYears(n * rule.interval)
    }

    /**
     * Primeiro início de ocorrência estritamente depois de [after] (em milissegundos), ou nulo se a regra já terminou.
     * Sem regra, só existe a ocorrência original.
     */
    fun nextStartAfter(startMillis: Long, rawRule: String?, after: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val rule = RecurrenceRule.parse(rawRule)
        if (rule == null) return if (startMillis > after) startMillis else null

        val start = Instant.ofEpochMilli(startMillis).atZone(zone)
        val startDate = start.toLocalDate()
        val time = start.toLocalTime()
        val afterDate = Instant.ofEpochMilli(after).atZone(zone).toLocalDate()

        // Ponto de partida seguro: um passo antes do que a data pede, sem varrer anos de ocorrências.
        val days = ChronoUnit.DAYS.between(startDate, afterDate)
        val maxPeriodDays = when (rule.frequency) {
            Frequency.DAILY -> 1L
            Frequency.WEEKLY -> 7L
            Frequency.MONTHLY -> 31L
            Frequency.YEARLY -> 366L
        } * rule.interval
        var n = if (days > 0) maxOf(0L, days / maxPeriodDays - 1) else 0L

        var steps = 0
        while (steps++ < MAX_STEPS) {
            val date = occurrenceDate(startDate, rule, n)
            if (rule.until != null && date.isAfter(rule.until)) return null
            val millis = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
            if (millis > after) return millis
            n++
        }
        return null
    }

    /** O evento (início, fim e regra) cai em algum momento do dia [day]? */
    fun occursOn(startMillis: Long, endMillis: Long, rule: String?, day: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val dayStart = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val duration = (endMillis - startMillis).coerceAtLeast(0L)
        val first = nextStartAfter(startMillis, rule, dayStart - duration - 1, zone) ?: return false
        return first < dayEnd
    }
}
