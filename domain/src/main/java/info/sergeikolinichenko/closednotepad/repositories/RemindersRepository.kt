package info.sergeikolinichenko.closednotepad.repositories

import info.sergeikolinichenko.closednotepad.models.Reminder
import kotlinx.coroutines.flow.Flow

interface RemindersRepository {

    // Reminders by note id
    fun observeReminders(): Flow<Map<Long, Reminder>>

    fun observeReminder(noteId: Long): Flow<Reminder?>

    suspend fun getReminder(noteId: Long): Reminder?

    suspend fun allReminders(): List<Reminder>

    suspend fun saveReminder(reminder: Reminder)

    suspend fun deleteReminder(noteId: Long)
}
