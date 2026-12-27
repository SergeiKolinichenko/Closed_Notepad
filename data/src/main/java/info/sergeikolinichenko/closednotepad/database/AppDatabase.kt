package info.sergeikolinichenko.closednotepad.database

import androidx.room.Database
import androidx.room.RoomDatabase
import info.sergeikolinichenko.closednotepad.dbmodels.NoteDbModel
import info.sergeikolinichenko.closednotepad.dbmodels.NoteItemDbModel
import info.sergeikolinichenko.closednotepad.dbmodels.ReminderDbModel

@Database(
    entities = [NoteDbModel::class, NoteItemDbModel::class, ReminderDbModel::class],
    version = 4,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun notesDao(): NotesDao

    abstract fun remindersDao(): RemindersDao

    companion object {
        const val DB_NAME = "note_database.db"
    }
}
