package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.models.ReminderRepeat
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

object ReminderSchedule {

    // An alarm may come a little early or late; a ring this close to now counts as due
    const val DUE_SLACK_MILLIS = 60_000L

    // What a ring at `now` does to the reminder
    data class Ring(
        // Show the notification
        val notify: Boolean,
        // A new repeat has started: a list with resetChecks gets its items unchecked
        val newPeriod: Boolean,
        // The reminder that is left, or null when it is used up
        val next: Reminder?
    )

    // The first time after `now` on the reminder's repeat. Repeats keep the wall clock time:
    // 9:00 stays 9:00 across a daylight saving change; the 31st falls on the last day of a short month.
    fun nextAfter(time: Long, repeat: ReminderRepeat, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (repeat == ReminderRepeat.NONE) return null
        val start = ZonedDateTime.ofInstant(Instant.ofEpochMilli(time), zone)
        val unit = when (repeat) {
            ReminderRepeat.DAILY -> ChronoUnit.DAYS
            ReminderRepeat.WEEKLY -> ChronoUnit.WEEKS
            ReminderRepeat.MONTHLY -> ChronoUnit.MONTHS
            ReminderRepeat.NONE -> return null
        }
        // A phone that was off for long starts right at the period it missed
        val passed = unit.between(start, ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone))
        var step = maxOf(1L, passed)
        while (true) {
            // Counted from the set time, so a repeat keeps its hour and minute
            val candidate = start.plus(step, unit).toInstant().toEpochMilli()
            if (candidate > now) return candidate
            step++
        }
    }

    fun ring(reminder: Reminder, now: Long, zone: ZoneId = ZoneId.systemDefault()): Ring {
        val due = now + DUE_SLACK_MILLIS
        val snoozeDue = reminder.snoozedUntil?.let { it <= due } == true
        val timeDue = reminder.time <= due
        if (!snoozeDue && !timeDue) return Ring(notify = false, newPeriod = false, next = reminder)
        val snooze = if (snoozeDue) null else reminder.snoozedUntil
        val next = when {
            !timeDue -> reminder.copy(snoozedUntil = snooze)
            reminder.repeat == ReminderRepeat.NONE -> snooze?.let { reminder.copy(time = it, snoozedUntil = null) }
            else -> reminder.copy(time = nextAfter(reminder.time, reminder.repeat, now, zone)!!, snoozedUntil = snooze)
        }
        return Ring(notify = true, newPeriod = timeDue && reminder.repeat != ReminderRepeat.NONE, next = next)
    }

    // "Later" on the notification. A one-off reminder simply moves; a repeating one
    // rings once more and keeps its schedule.
    fun snooze(reminder: Reminder?, noteId: Long, now: Long, delayMillis: Long): Reminder {
        val at = now + delayMillis
        return when {
            reminder == null -> Reminder(noteId = noteId, time = at)
            reminder.repeat == ReminderRepeat.NONE -> reminder.copy(time = at, snoozedUntil = null)
            else -> reminder.copy(snoozedUntil = at)
        }
    }
}
