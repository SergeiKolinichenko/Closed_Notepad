package info.sergeikolinichenko.closednotepad.presentation.reminders

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.edit

// Xiaomi phones (MIUI, HyperOS) do not start an app after a reboot or an update unless the user
// allows "Autostart". Its alarms are then not set again until the app is opened, so reminders are missed.
// The system does not tell whether it is allowed, so the user is told about it once.
object AutoStart {

    private const val PREFS = "autostart_hint"
    private const val SHOWN = "shown"

    private val brands = setOf("xiaomi", "redmi", "poco")

    fun isRestricted(): Boolean = Build.MANUFACTURER.lowercase() in brands

    fun shouldExplain(context: Context): Boolean =
        isRestricted() && !context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SHOWN, false)

    fun explained(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(SHOWN, true) }
    }

    // The "Autostart" list of the phone, or the app's own settings page where there is no such screen
    fun openSettings(context: Context) {
        val autoStart = Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        )
        try {
            context.startActivity(autoStart)
        } catch (_: ActivityNotFoundException) {
            openAppSettings(context)
        } catch (_: SecurityException) {
            openAppSettings(context)
        }
    }

    private fun openAppSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
            )
        }
    }
}
