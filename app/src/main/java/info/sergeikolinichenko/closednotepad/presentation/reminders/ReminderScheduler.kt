package info.sergeikolinichenko.closednotepad.presentation.reminders

import android.app.AlarmManager
import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import info.sergeikolinichenko.closednotepad.models.Reminder
import info.sergeikolinichenko.closednotepad.presentation.di.ApplicationScope
import javax.inject.Inject

// Sets the system alarm of each reminder. Without the "Alarms and reminders" permission
// (Android 14+ asks for it) the alarm still rings, only up to a few minutes late.
@ApplicationScope
class ReminderScheduler @Inject constructor(private val application: Application) {

    private val alarms = application.getSystemService(AlarmManager::class.java)

    fun canRingExactly(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()

    // The settings page where the user allows exact alarms, or null where it is not needed
    fun exactAlarmSettings(): Intent? =
        if (canRingExactly()) null
        else Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${application.packageName}"))

    fun schedule(reminder: Reminder) {
        val intent = ringIntent(reminder.noteId)
        if (canRingExactly()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.nextRing, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminder.nextRing, intent)
        }
    }

    fun cancel(noteId: Long) {
        alarms.cancel(ringIntent(noteId))
    }

    private fun ringIntent(noteId: Long): PendingIntent = PendingIntent.getBroadcast(
        application,
        0,
        ReminderReceiver.intent(application, ReminderReceiver.ACTION_RING, noteId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )
}
