package info.sergeikolinichenko.closednotepad.database

import androidx.room.Dao
import androidx.room.Query
import info.sergeikolinichenko.closednotepad.dbmodels.ReminderDbModel
import kotlinx.coroutines.flow.Flow

@Dao
interface RemindersDao {

    @Query("SELECT * FROM reminders")
    fun observeAll(): Flow<List<ReminderDbModel>>

    @Query("SELECT * FROM reminders WHERE noteId = :noteId")
    fun observe(noteId: Long): Flow<ReminderDbModel?>

    @Query("SELECT * FROM reminders WHERE noteId = :noteId")
    suspend fun get(noteId: Long): ReminderDbModel?

    @Query("SELECT * FROM reminders")
    suspend fun getAll(): List<ReminderDbModel>

    // Only for a note that still exists, so a reminder can't outlive its note
    @Query(
        """INSERT OR REPLACE INTO reminders (noteId, time, `repeat`, resetChecks, snoozedUntil)
        SELECT :noteId, :time, :repeat, :resetChecks, :snoozedUntil WHERE EXISTS (SELECT 1 FROM notes WHERE id = :noteId)"""
    )
    suspend fun save(noteId: Long, time: Long, repeat: String, resetChecks: Boolean, snoozedUntil: Long?)

    @Query("DELETE FROM reminders WHERE noteId = :noteId")
    suspend fun delete(noteId: Long)
}
