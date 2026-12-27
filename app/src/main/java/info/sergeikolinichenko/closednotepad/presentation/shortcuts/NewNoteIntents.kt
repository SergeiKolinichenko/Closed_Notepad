package info.sergeikolinichenko.closednotepad.presentation.shortcuts

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.presentation.MainActivity

// "New note" from outside the app: the home screen widget, the quick settings tile
// and the launcher shortcuts (res/xml/shortcuts.xml uses the same action and extra).
// Also "open this note" from reminders and the list widget.
object NewNoteIntents {

    const val ACTION_NEW_NOTE = "info.sergeikolinichenko.closednotepad.action.NEW_NOTE"
    private const val EXTRA_TYPE = "type"

    fun intent(context: Context, type: NoteType): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_NEW_NOTE)
            .putExtra(EXTRA_TYPE, type.name)
            // Opens over whatever the app was showing instead of a second copy of it
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pendingIntent(context: Context, type: NoteType): PendingIntent =
        PendingIntent.getActivity(
            context,
            type.ordinal,
            intent(context, type),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    // Opens an existing note: from a reminder or from the list widget
    const val ACTION_OPEN_NOTE = "info.sergeikolinichenko.closednotepad.action.OPEN_NOTE"
    private const val EXTRA_NOTE_ID = "noteId"

    fun openNoteIntent(context: Context, noteId: Long): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_NOTE)
            .setData(android.net.Uri.parse("closednotepad://note/$noteId"))
            .putExtra(EXTRA_NOTE_ID, noteId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun openNotePendingIntent(context: Context, noteId: Long): PendingIntent =
        PendingIntent.getActivity(
            context,
            0,
            openNoteIntent(context, noteId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    // The note to open, or null when the intent is not an "open note" request
    fun noteIdOf(intent: Intent?): Long? {
        if (intent?.action != ACTION_OPEN_NOTE) return null
        return intent.getLongExtra(EXTRA_NOTE_ID, 0L).takeIf { it > 0 }
    }

    // The note type asked for, or null when the intent is not a "new note" request
    fun typeOf(intent: Intent?): NoteType? {
        if (intent?.action != ACTION_NEW_NOTE) return null
        val name = intent.getStringExtra(EXTRA_TYPE)
        return NoteType.entries.firstOrNull { it.name == name } ?: NoteType.TEXT
    }
}
