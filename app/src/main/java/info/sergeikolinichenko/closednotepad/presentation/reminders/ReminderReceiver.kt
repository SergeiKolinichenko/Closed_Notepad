package info.sergeikolinichenko.closednotepad.presentation.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import info.sergeikolinichenko.closednotepad.presentation.NotesApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Alarms and notification buttons of reminders. Not exported: only the app's own
// pending intents reach it.
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val noteId = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        val ringer = (context.applicationContext as NotesApp).component.reminderRinger()
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_RING -> ringer.ring(noteId)
                    ACTION_SNOOZE -> ringer.snooze(noteId, intent.getLongExtra(EXTRA_DELAY, DEFAULT_SNOOZE_MILLIS))
                    ACTION_DONE -> ringer.dismiss(noteId)
                }
            } catch (error: Exception) {
                Log.e(TAG, "Reminder action failed", error)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderReceiver"
        const val ACTION_RING = "info.sergeikolinichenko.closednotepad.action.REMINDER_RING"
        const val ACTION_SNOOZE = "info.sergeikolinichenko.closednotepad.action.REMINDER_SNOOZE"
        const val ACTION_DONE = "info.sergeikolinichenko.closednotepad.action.REMINDER_DONE"
        const val EXTRA_DELAY = "delay"
        const val DEFAULT_SNOOZE_MILLIS = 10 * 60_000L

        // The note id goes in the data, so each note gets its own pending intent
        fun intent(context: Context, action: String, noteId: Long): Intent =
            Intent(context, ReminderReceiver::class.java)
                .setAction(action)
                .setData(Uri.parse("closednotepad://reminder/$noteId"))
    }
}

// The system clears alarms on reboot and after an update, and a new time or time zone
// moves them; every reminder is set again. It only reschedules, so it is safe to export.
class ReminderRestoreReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val ringer = (context.applicationContext as NotesApp).component.reminderRinger()
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                ringer.rescheduleAll()
            } catch (error: Exception) {
                Log.e("ReminderRestore", "Reminders were not set again", error)
            } finally {
                pending.finish()
            }
        }
    }
}
