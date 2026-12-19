package com.nextdesk.app.domain

import com.nextdesk.app.database.entity.AgendaEvent
import com.nextdesk.app.database.entity.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class RecurrenceTest {
    private val utc = ZoneId.of("UTC")
    private fun ms(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0) =
        LocalDateTime.of(y, m, d, h, min).atZone(utc).toInstant().toEpochMilli()

    @Test fun ruleRoundTrip() {
        val rule = RecurrenceRule(Frequency.WEEKLY, 2, LocalDate.of(2027, 12, 31))
        assertEquals("FREQ=WEEKLY;INTERVAL=2;UNTIL=20271231", rule.encode())
        assertEquals(rule, RecurrenceRule.parse(rule.encode()))
        assertEquals(RecurrenceRule(Frequency.DAILY), RecurrenceRule.parse("FREQ=DAILY"))
    }

    @Test fun invalidRulesAreIgnored() {
        assertNull(RecurrenceRule.parse(null))
        assertNull(RecurrenceRule.parse(""))
        assertNull(RecurrenceRule.parse("lixo"))
        assertNull(RecurrenceRule.parse("FREQ=HOURLY"))
    }

    @Test fun dailyNextStart() {
        val start = ms(2027, 1, 1, 9)
        assertEquals(ms(2027, 1, 6, 9), Recurrence.nextStartAfter(start, "FREQ=DAILY", ms(2027, 1, 5, 10), utc))
        assertEquals(start, Recurrence.nextStartAfter(start, "FREQ=DAILY", ms(2026, 12, 1), utc))
    }

    @Test fun weeklyWithInterval() {
        val start = ms(2027, 1, 4, 9)
        assertEquals(ms(2027, 1, 18, 9), Recurrence.nextStartAfter(start, "FREQ=WEEKLY;INTERVAL=2", ms(2027, 1, 5), utc))
    }

    @Test fun monthlyKeepsOriginalDayAfterShortMonth() {
        val start = ms(2027, 1, 31, 9)
        assertEquals(ms(2027, 2, 28, 9), Recurrence.nextStartAfter(start, "FREQ=MONTHLY", ms(2027, 2, 1), utc))
        assertEquals(ms(2027, 3, 31, 9), Recurrence.nextStartAfter(start, "FREQ=MONTHLY", ms(2027, 3, 1), utc))
    }

    @Test fun yearlyOnLeapDay() {
        val start = ms(2028, 2, 29, 9)
        assertEquals(ms(2029, 2, 28, 9), Recurrence.nextStartAfter(start, "FREQ=YEARLY", ms(2028, 3, 1), utc))
    }

    @Test fun untilEndsTheSeries() {
        val start = ms(2027, 1, 1, 9)
        assertNull(Recurrence.nextStartAfter(start, "FREQ=DAILY;UNTIL=20270110", ms(2027, 1, 10, 9), utc))
        assertEquals(ms(2027, 1, 10, 9), Recurrence.nextStartAfter(start, "FREQ=DAILY;UNTIL=20270110", ms(2027, 1, 9, 9), utc))
    }

    @Test fun withoutRuleOnlyTheOriginalExists() {
        val start = ms(2027, 1, 1, 9)
        assertEquals(start, Recurrence.nextStartAfter(start, null, start - 1, utc))
        assertNull(Recurrence.nextStartAfter(start, null, start, utc))
    }

    @Test fun farInTheFutureIsFast() {
        val start = ms(2020, 1, 1, 9)
        assertEquals(ms(2026, 12, 19, 9), Recurrence.nextStartAfter(start, "FREQ=DAILY", ms(2026, 12, 18, 10), utc))
    }

    @Test fun occursOnWeeklyEvent() {
        val start = ms(2026, 12, 14, 10)
        val end = ms(2026, 12, 14, 11)
        assertTrue(Recurrence.occursOn(start, end, "FREQ=WEEKLY", LocalDate.of(2026, 12, 21), utc))
        assertFalse(Recurrence.occursOn(start, end, "FREQ=WEEKLY", LocalDate.of(2026, 12, 22), utc))
        assertFalse(Recurrence.occursOn(start, end, "FREQ=WEEKLY", LocalDate.of(2026, 12, 7), utc))
    }

    @Test fun occursOnSingleAndMultiDayEvents() {
        val start = ms(2026, 12, 30, 20)
        val end = ms(2027, 1, 2, 8)
        assertTrue(Recurrence.occursOn(start, end, null, LocalDate.of(2026, 12, 31), utc))
        assertTrue(Recurrence.occursOn(start, end, null, LocalDate.of(2027, 1, 2), utc))
        assertFalse(Recurrence.occursOn(start, end, null, LocalDate.of(2027, 1, 3), utc))
        assertFalse(Recurrence.occursOn(start, end, null, LocalDate.of(2026, 12, 29), utc))
    }

    @Test fun eventReminderUsesNextOccurrence() {
        val event = AgendaEvent(
            title = "Reunião", startAt = ms(2026, 12, 14, 10), endAt = ms(2026, 12, 14, 11),
            recurrenceRule = "FREQ=WEEKLY", reminderMinutes = 30,
        )
        val (trigger, start) = ReminderPlanner.nextForEvent(event, ms(2026, 12, 18, 12), utc)!!
        assertEquals(ms(2026, 12, 21, 10), start)
        assertEquals(ms(2026, 12, 21, 9, 30), trigger)
    }

    @Test fun eventWithoutReminderHasNoTrigger() {
        val event = AgendaEvent(title = "x", startAt = ms(2027, 1, 1), endAt = ms(2027, 1, 1, 1))
        assertNull(ReminderPlanner.nextForEvent(event, 0, utc))
    }

    @Test fun taskReminderOnlyWhenPendingAndInTheFuture() {
        val now = ms(2026, 12, 18, 9)
        assertEquals(ms(2026, 12, 18, 10), ReminderPlanner.nextForTask(Task(title = "a", reminderAt = ms(2026, 12, 18, 10)), now))
        assertNull(ReminderPlanner.nextForTask(Task(title = "a", reminderAt = ms(2026, 12, 18, 8)), now))
        assertNull(ReminderPlanner.nextForTask(Task(title = "a", status = "DONE", reminderAt = ms(2026, 12, 18, 10)), now))
    }

    @Test fun completingRecurringTaskCreatesTheNext() {
        val task = Task(
            id = 5, title = "Relatório", dueAt = ms(2026, 12, 18, 9), reminderAt = ms(2026, 12, 18, 8),
            recurrenceRule = "FREQ=WEEKLY", status = "DONE", completedAt = 1,
        )
        val next = nextTaskOccurrence(task, ms(2026, 12, 20, 12), utc)!!
        assertEquals(0L, next.id)
        assertEquals("TODO", next.status)
        assertEquals(ms(2026, 12, 25, 9), next.dueAt)
        assertEquals(ms(2026, 12, 25, 8), next.reminderAt)
        assertNull(next.completedAt)
    }

    @Test fun plainTaskHasNoNextOccurrence() {
        assertNull(nextTaskOccurrence(Task(title = "a", dueAt = ms(2026, 12, 18)), 0, utc))
        assertNull(nextTaskOccurrence(Task(title = "a", recurrenceRule = "FREQ=DAILY"), 0, utc))
    }

    @Test fun taskFilters() {
        val now = ms(2026, 12, 18, 12)
        val late = Task(id = 1, title = "atrasada", dueAt = ms(2026, 12, 17, 9))
        val today = Task(id = 2, title = "hoje", dueAt = ms(2026, 12, 18, 18))
        val later = Task(id = 3, title = "depois", dueAt = ms(2026, 12, 25, 9))
        val done = Task(id = 4, title = "feita", status = "DONE", dueAt = ms(2026, 12, 17, 9), completedAt = now)
        val all = listOf(late, today, later, done)
        assertEquals(listOf(1L, 2L, 3L), filterTasks(all, TaskFilter.PENDING, now, utc).map { it.id })
        assertEquals(listOf(2L), filterTasks(all, TaskFilter.TODAY, now, utc).map { it.id })
        assertEquals(listOf(1L), filterTasks(all, TaskFilter.OVERDUE, now, utc).map { it.id })
        assertEquals(listOf(4L), filterTasks(all, TaskFilter.DONE, now, utc).map { it.id })
        assertTrue(late.isOverdue(now))
        assertFalse(done.isOverdue(now))
    }
}
