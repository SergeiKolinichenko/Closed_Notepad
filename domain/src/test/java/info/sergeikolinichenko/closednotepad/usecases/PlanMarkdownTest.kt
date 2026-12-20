package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanMarkdownTest {

    private var counter = 0
    private fun newId() = "id${counter++}"

    private val studyPlan = """
        # Garden plan

        **Goal** — a garden that feeds the family. See [the guide](https://example.com/guide).

        Order of work: soil → beds → seeds.

        ## 1. Spring — prepare

        ### 1.1. Test the soil

        - **What to learn.** Which plants like acid soil. [Notes](<Docs/Soil notes.doc>)
        - **What to check.** Take three samples
          from different corners.
        - **Done when** the pH of each bed is written down.

        ### 1.2. Build the beds

        1. **North bed.** Shade plants.
        2. **South bed.** Tomatoes.
           - Stakes
           - Twine

        ## 2. Summer — keep

        ### 2.1. Keep a log

        Before each harvest, write down:

        > **Date · bed**
        > **Weight · notes**

        **Done when** the log has a month of entries.
    """.trimIndent()

    private fun read(text: String) =
        NoteMarkdown.fromMarkdown(text, defaultColorIndex = 2, now = 0, newItemId = ::newId)

    @Test
    fun studyPlanBecomesPlan() {
        val note = read(studyPlan)
        assertEquals(NoteType.PLAN, note.type)
        assertEquals("Garden plan", note.title)
        assertTrue(note.body.startsWith("**Goal** — a garden"))
        assertTrue(note.body.endsWith("soil → beds → seeds."))

        val outline = note.items.map { it.level to InlineMarkdown.strip(it.text).take(20) }
        assertEquals(
            listOf(
                0 to "1. Spring — prepare",
                1 to "1.1. Test the soil",
                2 to "What to learn. Which",
                2 to "What to check. Take ",
                2 to "Done when the pH of ",
                1 to "1.2. Build the beds",
                2 to "North bed. Shade pla",
                2 to "South bed. Tomatoes.",
                3 to "Stakes",
                3 to "Twine",
                0 to "2. Summer — keep",
                1 to "2.1. Keep a log",
                2 to "Before each harvest,",
                2 to "Date · bed\nWeight · ",
                2 to "Done when the log ha"
            ),
            outline
        )
        // A line that continues a list item joins it
        assertEquals("**What to check.** Take three samples from different corners.", note.items[3].text)
        assertTrue(note.items.none { it.isChecked })
    }

    @Test
    fun simpleChecklistStaysChecklistAndArticleStaysText() {
        assertEquals(NoteType.CHECKLIST, read("- [ ] milk\n- [x] bread").type)
        assertEquals(NoteType.TEXT, read("# Letter\n\nDear friend,\n\nall is well.").type)
        assertEquals(NoteType.TEXT, read("Just a line\n- and a dash").type)
    }

    @Test
    fun planComesBackWithChecksAndComments() {
        val imported = read(studyPlan)
        val edited = imported.copy(
            items = PlanMarkdown.toggle(imported.items, imported.items[1].id).map {
                when (it.id) {
                    imported.items[1].id -> it.copy(comment = "Lab on Main street\nopen at 9")
                    imported.items[0].id -> it.copy(comment = "Start in March")
                    else -> it
                }
            }
        )
        val back = read(NoteMarkdown.toMarkdown(edited))
        assertEquals(NoteType.PLAN, back.type)
        assertEquals(edited.title, back.title)
        assertEquals(edited.body, back.body)
        assertEquals(
            edited.items.map { listOf(it.level, it.text, it.isChecked, it.comment) },
            back.items.map { listOf(it.level, it.text, it.isChecked, it.comment) }
        )
    }

    @Test
    fun checkingAPointChecksItsSubPointsAndBack() {
        val items = listOf(
            item("s", 0), item("a", 1), item("a1", 2), item("a2", 2), item("a2x", 3), item("b", 1)
        )
        val all = PlanMarkdown.toggle(items, "a")
        assertEquals(listOf(false, true, true, true, true, false), all.map { it.isChecked })

        // One sub-point unchecked: its parents are no longer done
        val one = PlanMarkdown.toggle(all, "a2x")
        assertEquals(listOf(false, false, true, false, false, false), one.map { it.isChecked })

        // The last sub-point checked: the parents are done again
        val again = PlanMarkdown.toggle(one, "a2x")
        assertEquals(all.map { it.isChecked }, again.map { it.isChecked })

        // A section heading has no check box
        assertEquals(items, PlanMarkdown.toggle(items, "s"))
    }

    @Test
    fun tasksLeaveOutSections() {
        val note = read(studyPlan)
        assertEquals(note.items.count { it.level > 0 }, note.tasks.size)
        assertFalse(note.tasks.any { it.level == 0 })
    }

    @Test
    fun planAsPlainText() {
        val note = Note(
            type = NoteType.PLAN, title = "T", colorIndex = 0, createdAt = 0, updatedAt = 0,
            items = listOf(item("s", 0, "Section"), item("a", 1, "Point", checked = true, comment = "mine"), item("b", 2, "Sub"))
        )
        assertEquals("T\n\nSection\n☑ Point\n    » mine\n    ☐ Sub", NoteText.toPlainText(note))
    }

    private fun item(id: String, level: Int, text: String = id, checked: Boolean = false, comment: String = "") =
        NoteItem(id = id, text = text, level = level, isChecked = checked, comment = comment)
}
