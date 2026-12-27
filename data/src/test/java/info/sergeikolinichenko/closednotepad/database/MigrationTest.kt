package info.sergeikolinichenko.closednotepad.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.models.ReminderRepeat
import info.sergeikolinichenko.closednotepad.repositories.NotesRepositoryImpl
import info.sergeikolinichenko.closednotepad.repositories.RemindersRepositoryImpl
import info.sergeikolinichenko.closednotepad.security.TestVaults
import info.sergeikolinichenko.closednotepad.utils.NoteMapper
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrate1To2_keepsNotesAndTrash() = runTest {
        helper.createDatabase(TEST_DB, 1).apply {
            execSQL(
                "INSERT INTO notes (timeStamp, titleNote, itselfNote, colorIndex, isLocked) " +
                    "VALUES (1000, 'Shopping', 'Milk and bread', 3, 0)"
            )
            execSQL(
                "INSERT INTO notes (timeStamp, titleNote, itselfNote, colorIndex, isLocked) " +
                    "VALUES (2000, 'Wi-Fi', 'secret', 6, 1)"
            )
            execSQL(
                "INSERT INTO removed_notes (timeStamp, timeRemove, titleEntry, itselfEntry, colorIndex, isLocked) " +
                    "VALUES (500, 3000, 'Old', 'Old text', 1, 0)"
            )
            close()
        }

        helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2).close()

        val db = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            TEST_DB
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).allowMainThreadQueries().build()
        val repository = NotesRepositoryImpl(NoteMapper(), db.notesDao(), TestVaults.vault())

        val notes = repository.observeNotes().first().sortedBy { it.createdAt }
        assertEquals(listOf("Shopping", "Wi-Fi"), notes.map { it.title })
        assertEquals("Milk and bread", notes[0].body)
        assertEquals(NoteType.TEXT, notes[0].type)
        assertEquals(3, notes[0].colorIndex)
        assertEquals(true, notes[1].isLocked)
        assertNull(notes[0].removedAt)

        val trash = repository.observeTrash().first()
        assertEquals(1, trash.size)
        assertEquals("Old", trash[0].title)
        assertEquals(3000L, trash[0].removedAt)
        assertEquals(500L, trash[0].createdAt)
        db.close()
    }

    @Test
    fun migrate2To3_keepsItemsAndStoresPlans() = runTest {
        helper.createDatabase(TEST_DB, 2).apply {
            execSQL(
                "INSERT INTO notes (id, type, title, body, colorIndex, isLocked, isPinned, createdAt, updatedAt, removedAt) " +
                    "VALUES (1, 'CHECKLIST', 'To do', '', 2, 0, 0, 1000, 1000, NULL)"
            )
            execSQL(
                "INSERT INTO note_items (id, noteId, position, text, isChecked, quantity, section, price) " +
                    "VALUES ('a', 1, 0, 'Call', 1, '', '', NULL)"
            )
            close()
        }

        helper.runMigrationsAndValidate(TEST_DB, 3, true, MIGRATION_2_3).close()

        val db = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            TEST_DB
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).allowMainThreadQueries().build()
        val repository = NotesRepositoryImpl(NoteMapper(), db.notesDao(), TestVaults.vault())

        val old = repository.observeNotes().first().single()
        assertEquals(listOf(NoteItem(id = "a", text = "Call", isChecked = true)), old.items)

        val plan = Note(
            type = NoteType.PLAN, title = "Plan", colorIndex = 0, createdAt = 2000, updatedAt = 2000,
            items = listOf(
                NoteItem(id = "s", text = "Section", level = 0),
                NoteItem(id = "p", text = "Point", level = 1, isChecked = true, comment = "my note"),
                NoteItem(id = "q", text = "Sub-point", level = 2)
            )
        )
        val id = repository.createNote(plan)
        assertEquals(plan.items, repository.getNote(id)?.items)
        db.close()
    }

    @Test
    fun migrate3To4_keepsNotesAndAddsReminders() = runTest {
        helper.createDatabase(TEST_DB, 3).apply {
            execSQL(
                "INSERT INTO notes (id, type, title, body, colorIndex, isLocked, isPinned, createdAt, updatedAt, removedAt) " +
                    "VALUES (1, 'SHOPPING', 'Weekly', '', 2, 0, 0, 1000, 1000, NULL)"
            )
            close()
        }

        helper.runMigrationsAndValidate(TEST_DB, 4, true, MIGRATION_3_4).close()

        val db = Room.databaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java,
            TEST_DB
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).allowMainThreadQueries().build()
        val reminders = RemindersRepositoryImpl(db.remindersDao())
        val reminder = Reminder(noteId = 1, time = 5000, repeat = ReminderRepeat.WEEKLY, resetChecks = true)
        reminders.saveReminder(reminder)
        assertEquals(reminder, reminders.getReminder(1))
        // No reminder for a note that does not exist
        reminders.saveReminder(Reminder(noteId = 99, time = 5000))
        assertNull(reminders.getReminder(99))
        // Deleting the note deletes its reminder
        db.notesDao().delete(listOf(1L))
        assertNull(reminders.getReminder(1))
        db.close()
    }

    companion object {
        private const val TEST_DB = "migration-test"
    }
}
