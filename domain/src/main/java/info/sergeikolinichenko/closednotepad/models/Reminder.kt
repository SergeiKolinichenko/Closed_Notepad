package info.sergeikolinichenko.closednotepad.models

enum class ReminderRepeat { NONE, DAILY, WEEKLY, MONTHLY }

// One reminder per note. time is the next time it rings; snoozedUntil is a one-off ring
// set from the notification of a repeating reminder, so the repeat keeps its own time.
data class Reminder(
    val noteId: Long,
    val time: Long,
    val repeat: ReminderRepeat = ReminderRepeat.NONE,
    // Lists only: every new repeat starts with all items unchecked
    val resetChecks: Boolean = false,
    val snoozedUntil: Long? = null
) {
    // When the alarm has to ring next
    val nextRing: Long
        get() = snoozedUntil?.let { minOf(it, time) } ?: time
}
