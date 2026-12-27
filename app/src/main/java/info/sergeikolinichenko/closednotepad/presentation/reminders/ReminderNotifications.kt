package info.sergeikolinichenko.closednotepad.presentation.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.media.RingtoneManager
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import info.sergeikolinichenko.closednotepad.R
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.presentation.di.ApplicationScope
import info.sergeikolinichenko.closednotepad.presentation.shortcuts.NewNoteIntents
import info.sergeikolinichenko.closednotepad.usecases.InlineMarkdown
import info.sergeikolinichenko.closednotepad.usecases.NoteText
import info.sergeikolinichenko.closednotepad.usecases.SoundName
import javax.inject.Inject

// The notification of a reminder. A locked note shows its title only, never its content,
// and on the lock screen not even the title.
@ApplicationScope
class ReminderNotifications @Inject constructor(private val application: Application) {

    private val manager = NotificationManagerCompat.from(application)

    fun canNotify(): Boolean = manager.areNotificationsEnabled() &&
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(application, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED)

    // Since Android 8 the system keeps the sound of a channel and only its own screen can change it.
    // Null on older versions, where a channel has no settings.
    fun soundSettings(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        // With notifications off the channel screen is of no use, the user has to turn them on first
        if (!canNotify()) {
            return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, application.packageName)
        }
        createChannel()
        return Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, application.packageName)
            .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
    }

    // What the user hears now, for the settings screen. Reads the media store, not for the main thread.
    fun soundTitle(): String {
        if (!canNotify()) return application.getString(R.string.notifications_off)
        createChannel()
        val channel = manager.getNotificationChannelCompat(CHANNEL_ID)
        val sound = channel?.sound
        if (sound == null || channel.importance < NotificationManagerCompat.IMPORTANCE_DEFAULT) {
            return application.getString(R.string.sound_none)
        }
        return runCatching { RingtoneManager.getRingtone(application, sound)?.getTitle(application) }.getOrNull()
            ?.let(SoundName::readable)
            ?: application.getString(R.string.sound_custom)
    }

    @SuppressLint("MissingPermission")
    fun show(note: Note) {
        if (!canNotify()) return
        createChannel()
        val title = NoteText.displayTitle(note).ifEmpty { application.getString(R.string.untitled) }
        val text = summary(note)
        val publicVersion = NotificationCompat.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(application.getString(R.string.reminder))
            .build()
        val builder = NotificationCompat.Builder(application, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            // Sound and vibration before Android 8; later the channel decides
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .setContentIntent(NewNoteIntents.openNotePendingIntent(application, note.id))
            .addAction(0, application.getString(R.string.snooze_10_min), action(ReminderReceiver.ACTION_SNOOZE, note.id, SNOOZE_SHORT))
            .addAction(0, application.getString(R.string.snooze_1_hour), action(ReminderReceiver.ACTION_SNOOZE, note.id, SNOOZE_LONG))
            .addAction(0, application.getString(R.string.reminder_done), action(ReminderReceiver.ACTION_DONE, note.id, 0))
        if (!note.isLocked && text.isNotEmpty()) builder.setStyle(NotificationCompat.BigTextStyle().bigText(text))
        manager.notify(TAG, note.id.toInt(), builder.build())
    }

    fun cancel(noteId: Long) {
        manager.cancel(TAG, noteId.toInt())
    }

    private fun summary(note: Note): String = when {
        note.isLocked -> application.getString(R.string.sealed)
        note.type == NoteType.TEXT -> note.body.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
            .take(BODY_LINES).joinToString("\n")
        else -> {
            val open = note.tasks.filter { !it.isChecked && it.text.isNotBlank() }
            if (open.isEmpty()) application.getString(R.string.all_done)
            else open.joinToString(", ") { InlineMarkdown.strip(it.text).lineSequence().first().trim() }
        }
    }

    private fun action(action: String, noteId: Long, delay: Long): PendingIntent = PendingIntent.getBroadcast(
        application,
        // One pending intent per button: the data holds the note, the request code the button
        delay.toInt(),
        ReminderReceiver.intent(application, action, noteId).putExtra(ReminderReceiver.EXTRA_DELAY, delay),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun createChannel() {
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName(application.getString(R.string.reminders))
                .setDescription(application.getString(R.string.reminders_channel_description))
                .build()
        )
    }

    companion object {
        private const val TAG = "reminder"
        private const val CHANNEL_ID = "reminders"
        private const val BODY_LINES = 6
        const val SNOOZE_SHORT = 10 * 60_000L
        const val SNOOZE_LONG = 60 * 60_000L
    }
}
