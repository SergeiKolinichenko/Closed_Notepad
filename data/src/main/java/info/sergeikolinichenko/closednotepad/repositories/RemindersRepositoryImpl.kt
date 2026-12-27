package info.sergeikolinichenko.closednotepad.repositories

import info.sergeikolinichenko.closednotepad.database.RemindersDao
import info.sergeikolinichenko.closednotepad.dbmodels.ReminderDbModel
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.models.ReminderRepeat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RemindersRepositoryImpl @Inject constructor(
    private val dao: RemindersDao
) : RemindersRepository {

    override fun observeReminders(): Flow<Map<Long, Reminder>> =
        dao.observeAll().map { list -> list.associate { it.noteId to it.toEntity() } }

    override fun observeReminder(noteId: Long): Flow<Reminder?> = dao.observe(noteId).map { it?.toEntity() }

    override suspend fun getReminder(noteId: Long): Reminder? = dao.get(noteId)?.toEntity()

    override suspend fun allReminders(): List<Reminder> = dao.getAll().map { it.toEntity() }

    override suspend fun saveReminder(reminder: Reminder) {
        dao.save(reminder.noteId, reminder.time, reminder.repeat.name, reminder.resetChecks, reminder.snoozedUntil)
    }

    override suspend fun deleteReminder(noteId: Long) {
        dao.delete(noteId)
    }

    private fun ReminderDbModel.toEntity() = Reminder(
        noteId = noteId,
        time = time,
        repeat = ReminderRepeat.entries.firstOrNull { it.name == repeat } ?: ReminderRepeat.NONE,
        resetChecks = resetChecks,
        snoozedUntil = snoozedUntil
    )
}
