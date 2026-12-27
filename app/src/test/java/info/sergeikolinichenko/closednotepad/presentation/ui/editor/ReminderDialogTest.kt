package info.sergeikolinichenko.closednotepad.presentation.ui.editor

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.models.Reminder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-rUS-w411dp-h891dp")
class ReminderDialogTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun quickTime_isHighlightedAndSaved() {
        var saved: Reminder? = null
        val note = Note(id = 5, type = NoteType.CHECKLIST, colorIndex = 0, createdAt = 0, updatedAt = 0)
        compose.setContent {
            ReminderDialog(note, null, true, {}, { saved = it }, {}, {})
        }
        compose.onNodeWithText("Tomorrow morning").assertIsNotSelected()
        compose.onNodeWithText("Tomorrow morning").performClick()
        compose.onNodeWithText("Tomorrow morning").assertIsSelected()
        compose.onNodeWithText("Save").performClick()
        val expected = LocalDate.now().plusDays(1).atTime(LocalTime.of(9, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertEquals(expected, saved?.time)
    }
}
