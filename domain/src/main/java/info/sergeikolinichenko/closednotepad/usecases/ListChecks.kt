package info.sergeikolinichenko.closednotepad.usecases

import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType

// Checking items the same way in the editor and on the home screen widget
object ListChecks {

    fun toggle(type: NoteType, items: List<NoteItem>, id: String): List<NoteItem> {
        if (type == NoteType.PLAN) return PlanMarkdown.toggle(items, id)
        val item = items.firstOrNull { it.id == id } ?: return items
        val toggled = item.copy(isChecked = !item.isChecked)
        val rest = items.filter { it.id != id }.toMutableList()
        // A checked item goes to the end; an unchecked one back to the end of the open items
        if (toggled.isChecked) rest.add(toggled) else rest.add(firstCheckedIndex(rest), toggled)
        return rest
    }

    // New items go after the open ones, above the checked ones
    fun firstCheckedIndex(items: List<NoteItem>): Int = items.indexOfLast { !it.isChecked } + 1

    fun uncheckAll(items: List<NoteItem>): List<NoteItem> =
        items.map { if (it.isChecked) it.copy(isChecked = false) else it }
}
