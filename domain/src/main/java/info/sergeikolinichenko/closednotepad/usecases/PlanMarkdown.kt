package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.NoteItem

// A plan is a checklist read from a structured Markdown file, such as a study plan:
//   ## Section            -> a heading without a check box (level 0)
//   ### Item              -> an item (level 1)
//   - point, 1. point     -> sub-items under it (level 2, deeper with indentation)
//   paragraphs and quotes -> sub-items too, so every part of the plan can be checked
// Text before the first heading is the plan's description. Each item keeps the user's
// own comment; in a file written by the app it is a quote right under the item.
object PlanMarkdown {

    data class Plan(val body: String, val items: List<NoteItem>)

    private val heading = Regex("""^\s{0,3}(#{1,6})\s+(.*?)(\s+#+)?\s*$""")
    private val listItem = Regex("""^(\s*)([-*+]|\d{1,9}[.)])\s+(.*)$""")
    private val taskMark = Regex("""^\[([ xX])]\s*(.*)$""")
    private val quote = Regex("""^\s*>\s?(.*)$""")
    private val rule = Regex("""^\s{0,3}([-*_])(\s*\1){2,}\s*$""")
    private val fence = Regex("""^\s*(```|~~~)""")
    private val lineBreak = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)

    private const val BREAK = "<br>"
    private const val INDENT = "  "

    // A file with sections and either list items or sub-headings in them; a plain article stays a text note
    fun looksLikePlan(lines: List<String>): Boolean {
        var sections = 0
        var subHeadings = 0
        var listItems = 0
        var inFence = false
        lines.forEach { line ->
            if (fence.containsMatchIn(line)) inFence = !inFence
            if (inFence) return@forEach
            val match = heading.matchEntire(line)
            when {
                match != null && match.groupValues[1].length == 2 -> sections++
                match != null && match.groupValues[1].length > 2 -> subHeadings++
                listItem.matches(line) && !rule.matches(line) -> listItems++
            }
        }
        return (sections > 0 || subHeadings > 0) && (listItems > 0 || subHeadings > 0)
    }

    // lines: the file without its header and title. commentsInQuotes: the file was written by
    // the app, so a quote right under an item is that item's comment
    fun read(lines: List<String>, commentsInQuotes: Boolean, newItemId: () -> String): Plan {
        val body = mutableListOf<String>()
        val drafts = mutableListOf<Draft>()
        var beforeHeading = true
        var base = 1                     // level of items under the current heading
        val listIndents = ArrayDeque<Int>()
        var listDraft: Draft? = null     // the last list item, for lines that continue it
        var listIndent = 0
        var paragraph: Draft? = null     // an open paragraph or quote
        var paragraphIsQuote = false
        var afterBlank = false
        var fenced: Draft? = null
        var inFence = false

        fun closeBlocks() {
            listIndents.clear()
            listDraft = null
            paragraph = null
        }

        fun add(draft: Draft): Draft {
            drafts += draft
            return draft
        }

        lines.forEach { raw ->
            val line = raw.replace("\t", "    ").trimEnd()

            if (inFence) {
                if (fence.containsMatchIn(line)) {
                    inFence = false
                } else if (beforeHeading) {
                    body += raw
                } else {
                    fenced?.let { it.text = if (it.text.isEmpty()) line else it.text + "\n" + line }
                }
                return@forEach
            }
            if (fence.containsMatchIn(line)) {
                inFence = true
                closeBlocks()
                if (beforeHeading) body += raw else fenced = add(Draft(level = base, text = ""))
                return@forEach
            }

            if (line.isBlank()) {
                if (beforeHeading) body += ""
                paragraph = null
                afterBlank = true
                return@forEach
            }
            val wasBlank = afterBlank
            afterBlank = false

            heading.matchEntire(line)?.let { match ->
                beforeHeading = false
                closeBlocks()
                val depth = match.groupValues[1].length
                val (checked, text) = splitTaskMark(match.groupValues[2])
                if (depth <= 2) {
                    add(Draft(level = 0, text = text))
                    base = 1
                } else {
                    add(Draft(level = depth - 2, text = text, checked = checked))
                    base = depth - 1
                }
                return@forEach
            }

            if (rule.matches(line)) {
                if (beforeHeading) body += raw
                closeBlocks()
                return@forEach
            }

            quote.matchEntire(line)?.let { match ->
                val content = match.groupValues[1].trim()
                val target = drafts.lastOrNull()
                when {
                    beforeHeading && !(commentsInQuotes && target != null) -> body += raw
                    commentsInQuotes && target != null && (paragraph == null || paragraphIsQuote.not()) -> {
                        target.comment = if (target.comment.isEmpty()) content else target.comment + "\n" + content
                        paragraph = null
                    }
                    paragraph != null && paragraphIsQuote -> paragraph!!.text += "\n" + content
                    else -> {
                        listDraft = null
                        listIndents.clear()
                        paragraph = add(Draft(level = base, text = content))
                        paragraphIsQuote = true
                    }
                }
                return@forEach
            }

            listItem.matchEntire(line)?.let { match ->
                val indent = match.groupValues[1].length
                while (listIndents.isNotEmpty() && listIndents.last() > indent) listIndents.removeLast()
                if (listIndents.isEmpty() || listIndents.last() < indent) listIndents.addLast(indent)
                val (checked, text) = splitTaskMark(match.groupValues[3])
                beforeHeading = false
                paragraph = null
                listDraft = add(Draft(level = base + listIndents.size - 1, text = text, checked = checked))
                listIndent = indent
                return@forEach
            }

            val indent = line.length - line.trimStart().length
            val text = line.trim()
            val continued = listDraft
            when {
                beforeHeading -> body += raw
                // A line right under a list item, or an indented paragraph after it, belongs to that item
                continued != null && (!wasBlank || indent > listIndent) ->
                    continued.text += if (wasBlank) "\n" + text else " " + text
                paragraph != null && !paragraphIsQuote ->
                    paragraph!!.text += if (text.startsWith("|")) "\n" + text else " " + text
                else -> {
                    listDraft = null
                    listIndents.clear()
                    paragraph = add(Draft(level = base, text = text))
                    paragraphIsQuote = false
                }
            }
        }

        return Plan(
            body = body.joinToString("\n").trim('\n').trimEnd(),
            items = drafts
                .filter { it.text.isNotBlank() || it.comment.isNotBlank() }
                .map { draft ->
                    NoteItem(
                        id = newItemId(),
                        text = draft.text.replace(lineBreak, "\n").lines().joinToString("\n") { it.trim() }.trim(),
                        isChecked = draft.checked && draft.level > 0,
                        level = draft.level,
                        comment = draft.comment.trim()
                    )
                }
        )
    }

    // The content of a plan for a file: the app reads it back with read(commentsInQuotes = true)
    fun write(body: String, items: List<NoteItem>): String = buildString {
        if (body.isNotBlank()) {
            appendLine(body.trimEnd())
        }
        items.filter { it.text.isNotBlank() || it.comment.isNotBlank() }.forEach { item ->
            val text = item.text.trim().lines().joinToString(BREAK) { it.trim() }
            val pad: String
            if (item.level == 0) {
                if (isNotEmpty()) appendLine()
                appendLine("## $text")
                pad = ""
            } else {
                val indent = INDENT.repeat(item.level - 1)
                appendLine(indent + (if (item.isChecked) "- [x] " else "- [ ] ") + text)
                pad = indent + INDENT
            }
            if (item.comment.isNotBlank()) {
                item.comment.trim().lines().forEach { appendLine("$pad> ${it.trimEnd()}".trimEnd()) }
            }
        }
    }.trimEnd()

    // Checking an item checks everything under it; an item is checked when all under it are
    fun toggle(items: List<NoteItem>, id: String): List<NoteItem> {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0 || items[index].level == 0) return items
        val list = items.toMutableList()
        val value = !list[index].isChecked
        val end = subtreeEnd(list, index)
        for (i in index until end) list[i] = list[i].copy(isChecked = value)
        var child = index
        while (true) {
            val parent = (child - 1 downTo 0).firstOrNull { list[it].level < list[child].level } ?: break
            if (list[parent].level == 0) break
            val all = (parent + 1 until subtreeEnd(list, parent)).all { list[it].isChecked }
            list[parent] = list[parent].copy(isChecked = all)
            child = parent
        }
        return list
    }

    // Index just past the items nested under items[index]
    fun subtreeEnd(items: List<NoteItem>, index: Int): Int {
        var end = index + 1
        while (end < items.size && items[end].level > items[index].level) end++
        return end
    }

    private fun splitTaskMark(text: String): Pair<Boolean, String> {
        val match = taskMark.matchEntire(text.trim()) ?: return false to text.trim()
        return (match.groupValues[1] != " ") to match.groupValues[2].trim()
    }

    private class Draft(
        val level: Int,
        var text: String,
        val checked: Boolean = false,
        var comment: String = ""
    )
}
