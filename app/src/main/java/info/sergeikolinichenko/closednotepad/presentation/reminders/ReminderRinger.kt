package info.sergeikolinichenko.closednotepad.presentation.reminders

import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.presentation.di.ApplicationScope
import info.sergeikolinichenko.closednotepad.repositories.NotesRepository
import info.sergeikolinichenko.closednotepad.repositories.RemindersRepository
import info.sergeikolinichenko.closednotepad.usecases.ListChecks
import info.sergeikolinichenko.closednotepad.usecases.ReminderSchedule
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

// Everything that changes a reminder goes through here, so the stored reminder
// and the system alarm always agree
@ApplicationScope
class ReminderRinger @Inject constructor(
    private val reminders: RemindersRepository,
    private val notes: NotesRepository,
    private val scheduler: ReminderScheduler,
    private val notifications: ReminderNotifications
) {

    private val mutex = Mutex()

    suspend fun set(reminder: Reminder) = mutex.withLock {
        reminders.saveReminder(reminder)
        scheduler.schedule(reminder)
    }

    suspend fun remove(noteId: Long) = mutex.withLock {
        reminders.deleteReminder(noteId)
        scheduler.cancel(noteId)
        notifications.cancel(noteId)
    }

    suspend fun ring(noteId: Long) = mutex.withLock {
        val reminder = reminders.getReminder(noteId) ?: return@withLock
        val now = System.currentTimeMillis()
        val ring = ReminderSchedule.ring(reminder, now)
        val next = ring.next
        if (next == null) reminders.deleteReminder(noteId)
        else {
            reminders.saveReminder(next)
            scheduler.schedule(next)
        }
        var note = notes.getNote(noteId) ?: return@withLock
        // A note in the trash keeps its schedule but stays quiet
        if (note.isInTrash) return@withLock
        // A repeating list starts each period clean. A locked list is reset only while it is open to the app.
        if (ring.newPeriod && reminder.resetChecks && note.type != NoteType.TEXT && !note.isSealed &&
            note.items.any { it.isChecked }
        ) {
            note = note.copy(items = ListChecks.uncheckAll(note.items), updatedAt = now)
            notes.saveNote(note)
        }
        if (ring.notify) notifications.show(note)
    }

    suspend fun snooze(noteId: Long, delayMillis: Long) = mutex.withLock {
        notifications.cancel(noteId)
        if (notes.getNote(noteId) == null) return@withLock
        val snoozed = ReminderSchedule.snooze(reminders.getReminder(noteId), noteId, System.currentTimeMillis(), delayMillis)
        reminders.saveReminder(snoozed)
        scheduler.schedule(snoozed)
    }

    fun dismiss(noteId: Long) {
        notifications.cancel(noteId)
    }

    // Alarms are lost on reboot; a reminder whose time passed meanwhile rings right away
    suspend fun rescheduleAll() = mutex.withLock {
        reminders.allReminders().forEach(scheduler::schedule)
    }

    fun canRingExactly(): Boolean = scheduler.canRingExactly()

    fun exactAlarmSettings() = scheduler.exactAlarmSettings()

    fun canNotify(): Boolean = notifications.canNotify()
}
