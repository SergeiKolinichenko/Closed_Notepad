package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType

object NoteConverter {

    const val UNCHECKED_MARK = "☐ "
    const val CHECKED_MARK = "☑ "

    private val bulletPrefixes = listOf("- [ ] ", "- [x] ", "- [X] ", "☐ ", "☑ ", "• ", "- ", "* ")

    // Every non-empty line of the text becomes a list item
    fun textToList(note: Note, newId: () -> String): Note {
        val items = note.body.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val prefix = bulletPrefixes.firstOrNull { line.startsWith(it) }
                val checked = prefix == CHECKED_MARK || prefix == "- [x] " || prefix == "- [X] "
                NoteItem(
                    id = newId(),
                    text = if (prefix != null) line.removePrefix(prefix).trim() else line,
                    isChecked = checked
                )
            }
        return note.copy(type = NoteType.CHECKLIST, body = "", items = items)
    }

    // Every item becomes a line with a check mark
    fun listToText(note: Note): Note {
        if (note.type == NoteType.PLAN) return note.copy(type = NoteType.TEXT, body = planToText(note), items = emptyList())
        val body = note.items
            .filter { it.text.isNotBlank() }
            .joinToString("\n") { item ->
                val mark = if (item.isChecked) CHECKED_MARK else UNCHECKED_MARK
                val quantity = if (item.quantity.isNotBlank()) " — ${item.quantity.trim()}" else ""
                mark + item.text.trim() + quantity
            }
        return note.copy(type = NoteType.TEXT, body = body, items = emptyList())
    }

    // Sections as plain lines, items with check marks indented by level, comments under them
    fun planToText(note: Note): String = buildString {
        if (note.body.isNotBlank()) appendLine(note.body.trim())
        note.items.filter { it.text.isNotBlank() || it.comment.isNotBlank() }.forEach { item ->
            val text = item.text.trim().replace(Regex("\\s*\n\\s*"), " ")
            if (item.level == 0) {
                if (isNotEmpty()) appendLine()
                appendLine(text)
            } else {
                val indent = "    ".repeat(item.level - 1)
                appendLine(indent + (if (item.isChecked) CHECKED_MARK else UNCHECKED_MARK) + text)
            }
            if (item.comment.isNotBlank()) {
                val indent = "    ".repeat(item.level)
                item.comment.trim().lines().forEach { appendLine("$indent» ${it.trim()}") }
            }
        }
    }.trimEnd()
}
