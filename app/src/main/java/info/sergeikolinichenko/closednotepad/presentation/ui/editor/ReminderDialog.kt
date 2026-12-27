package info.sergeikolinichenko.closednotepad.presentation.ui.editor

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import info.sergeikolinichenko.closednotepad.R
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.models.ReminderRepeat
import info.sergeikolinichenko.closednotepad.usecases.ReminderSchedule
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

// Picks the time and the repeat of a note's reminder. Saving a time in the past
// with a repeat moves it to the next time on that repeat.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderDialog(
    note: Note,
    current: Reminder?,
    canRingExactly: Boolean,
    onAllowExact: () -> Unit,
    onSave: (Reminder) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val initial = remember(current) {
        current?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.time), zone) } ?: defaultTime()
    }
    var date by rememberSaveable { mutableStateOf(initial.toLocalDate().toEpochDay()) }
    var minuteOfDay by rememberSaveable { mutableStateOf(initial.hour * 60 + initial.minute) }
    var repeat by rememberSaveable { mutableStateOf(current?.repeat ?: ReminderRepeat.NONE) }
    var resetChecks by rememberSaveable { mutableStateOf(current?.resetChecks ?: true) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    var pickTime by rememberSaveable { mutableStateOf(false) }

    val chosen = LocalDate.ofEpochDay(date).atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
    val chosenMillis = chosen.atZone(zone).toInstant().toEpochMilli()
    val now = System.currentTimeMillis()
    val inPast = chosenMillis <= now
    val canReset = note.type != NoteType.TEXT && !note.isLocked && repeat != ReminderRepeat.NONE

    fun setTo(time: LocalDateTime) {
        date = time.toLocalDate().toEpochDay()
        minuteOfDay = time.hour * 60 + time.minute
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Quick times: the chosen one stays highlighted, and the date and time below follow it
                val presets = remember {
                    val nowTime = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
                    buildList {
                        add(R.string.in_one_hour to nowTime.plusHours(1))
                        if (nowTime.hour < EVENING_HOUR) add(R.string.this_evening to nowTime.toLocalDate().atTime(EVENING_HOUR, 0))
                        add(R.string.tomorrow_morning to nowTime.toLocalDate().plusDays(1).atTime(MORNING_HOUR, 0))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { (label, time) ->
                        FilterChip(
                            selected = chosen == time,
                            onClick = { setTo(time) },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1.3f)) {
                        Icon(Icons.Outlined.CalendarToday, null)
                        Spacer(Modifier.width(6.dp))
                        Text(chosen.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)), maxLines = 1)
                    }
                    OutlinedButton(onClick = { pickTime = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Schedule, null)
                        Spacer(Modifier.width(6.dp))
                        Text(chosen.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)), maxLines = 1)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderRepeat.entries.forEach { option ->
                        FilterChip(
                            selected = repeat == option,
                            onClick = { repeat = option },
                            label = { Text(stringResource(option.label)) }
                        )
                    }
                }
                if (canReset) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { resetChecks = !resetChecks }
                    ) {
                        Checkbox(checked = resetChecks, onCheckedChange = { resetChecks = it })
                        Text(stringResource(R.string.reset_checks_on_repeat), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (inPast && repeat == ReminderRepeat.NONE) {
                    Text(
                        stringResource(R.string.reminder_in_past),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (!canRingExactly) {
                    Text(
                        stringResource(R.string.reminder_not_exact),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.clickable(onClick = onAllowExact).padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !(inPast && repeat == ReminderRepeat.NONE),
                onClick = {
                    val time = if (inPast) ReminderSchedule.nextAfter(chosenMillis, repeat, now) ?: chosenMillis else chosenMillis
                    onSave(Reminder(noteId = note.id, time = time, repeat = repeat, resetChecks = canReset && resetChecks))
                }
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = onRemove) { Text(stringResource(R.string.remove_reminder)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        }
    )

    if (pickDate) {
        val today = LocalDate.now().toEpochDay()
        // The date picker counts days in UTC
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date * DAY_MILLIS,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / DAY_MILLIS >= today
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atOffset(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    pickDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel)) } }
        ) { DatePicker(state = state) }
    }

    if (pickTime) {
        val context = LocalContext.current
        val state = rememberTimePickerState(
            initialHour = minuteOfDay / 60,
            initialMinute = minuteOfDay % 60,
            is24Hour = DateFormat.is24HourFormat(context)
        )
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    minuteOfDay = state.hour * 60 + state.minute
                    pickTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

private const val DAY_MILLIS = 24 * 3600 * 1000L
private const val MORNING_HOUR = 9
private const val EVENING_HOUR = 19

// The next full hour, at least a quarter of an hour away
private fun defaultTime(): LocalDateTime {
    val now = LocalDateTime.now()
    val hour = now.truncatedTo(ChronoUnit.HOURS).plusHours(1)
    return if (ChronoUnit.MINUTES.between(now, hour) < 15) hour.plusHours(1) else hour
}

val ReminderRepeat.label: Int
    get() = when (this) {
        ReminderRepeat.NONE -> R.string.repeat_none
        ReminderRepeat.DAILY -> R.string.repeat_daily
        ReminderRepeat.WEEKLY -> R.string.repeat_weekly
        ReminderRepeat.MONTHLY -> R.string.repeat_monthly
    }
