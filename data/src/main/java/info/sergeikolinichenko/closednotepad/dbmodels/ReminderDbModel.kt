package info.sergeikolinichenko.closednotepad.dbmodels

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// A note deleted for good takes its reminder with it
@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = NoteDbModel::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ReminderDbModel(
    @PrimaryKey
    val noteId: Long,
    val time: Long,
    val repeat: String,
    val resetChecks: Boolean,
    val snoozedUntil: Long?
)
