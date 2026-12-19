package com.nextdesk.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.domain.Frequency
import com.nextdesk.app.domain.ReminderPlanner

@Composable
fun frequencyLabel(f: Frequency?): String = stringResource(
    when (f) {
        null -> R.string.recurrence_none
        Frequency.DAILY -> R.string.recurrence_daily
        Frequency.WEEKLY -> R.string.recurrence_weekly
        Frequency.MONTHLY -> R.string.recurrence_monthly
        Frequency.YEARLY -> R.string.recurrence_yearly
    },
)

@Composable
fun leadLabel(minutes: Int?): String = when (minutes) {
    null -> stringResource(R.string.reminder_none)
    0 -> stringResource(R.string.reminder_at_time)
    60 -> stringResource(R.string.reminder_hour)
    1440 -> stringResource(R.string.reminder_day)
    else -> stringResource(R.string.reminder_minutes, minutes)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurrenceChips(selected: Frequency?, onSelect: (Frequency?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf<Frequency?>(null) .plus(Frequency.entries).forEach { f ->
            FilterChip(selected = selected == f, onClick = { onSelect(f) }, label = { Text(frequencyLabel(f)) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderChips(selected: Int?, onSelect: (Int?) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf<Int?>(null).plus(ReminderPlanner.leadOptions).forEach { m ->
            FilterChip(selected = selected == m, onClick = { onSelect(m) }, label = { Text(leadLabel(m)) })
        }
    }
}
