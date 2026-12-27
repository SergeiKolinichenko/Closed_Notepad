package info.sergeikolinichenko.closednotepad.presentation.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import info.sergeikolinichenko.closednotepad.R
import info.sergeikolinichenko.closednotepad.models.Settings
import info.sergeikolinichenko.closednotepad.presentation.reminders.AutoStart
import info.sergeikolinichenko.closednotepad.presentation.security.LocalAuthenticator
import info.sergeikolinichenko.closednotepad.presentation.security.VaultWarnings
import info.sergeikolinichenko.closednotepad.presentation.transfer.NotesTransfer
import info.sergeikolinichenko.closednotepad.presentation.ui.common.ColorPicker
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, snackbarHostState: SnackbarHostState, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.settings)) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Text(stringResource(R.string.default_note_color), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            ColorPicker(selected = settings.defaultColorIndex, onSelect = viewModel::setDefaultColor)

            HorizontalDivider(Modifier.padding(vertical = 24.dp))

            Text(stringResource(R.string.trash_auto_delete), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.trash_auto_delete_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Settings.DAYS_BEFORE_DELETION_OPTIONS.forEach { days ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = settings.daysBeforeDeletion == days,
                            role = Role.RadioButton,
                            onClick = { viewModel.setDaysBeforeDeletion(days) }
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = settings.daysBeforeDeletion == days, onClick = null)
                    Text(
                        if (days == 0) stringResource(R.string.never_delete)
                        else pluralStringResource(R.plurals.after_days, days, days),
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }

            HorizontalDivider(Modifier.padding(vertical = 24.dp))

            // Before Android 8 a reminder always rings with the sound of the phone
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ReminderSoundSection(viewModel)
                HorizontalDivider(Modifier.padding(vertical = 24.dp))
            }

            TransferSection(viewModel)

            HorizontalDivider(Modifier.padding(vertical = 24.dp))

            LockedNotesSection(viewModel, snackbarHostState)
            if (version != null) {
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.version, version),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

// One sound for all reminders, picked on the system screen: the phone's sounds or the user's own file
@Composable
private fun ReminderSoundSection(viewModel: SettingsViewModel) {
    val sound by viewModel.reminderSound.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshReminderSound()
        onPauseOrDispose {}
    }

    Text(stringResource(R.string.reminder_sound), style = MaterialTheme.typography.titleMedium)
    Text(sound, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(12.dp))
    OutlinedButton(
        onClick = { viewModel.reminderSoundSettings()?.let { runCatching { context.startActivity(it) } } }
    ) {
        Icon(Icons.Outlined.MusicNote, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(R.string.choose_sound))
    }
    if (AutoStart.isRestricted()) {
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.autostart_text, stringResource(R.string.app_name)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { AutoStart.openSettings(context) }) { Text(stringResource(R.string.autostart_open)) }
    }
}

// Export to and import from Markdown files; locked notes stay out of the files unless asked for
@Composable
private fun TransferSection(viewModel: SettingsViewModel) {
    val lockedCount by viewModel.lockedCount.collectAsStateWithLifecycle()
    val transferring by viewModel.transferring.collectAsStateWithLifecycle()
    val authenticator = LocalAuthenticator.current
    var includeLocked by rememberSaveable { mutableStateOf(false) }

    // The check comes after the folder is picked: while the picker is open the app is in the
    // background, and locked notes are locked again. It waits for the screen to be back in front,
    // the fingerprint dialog can't be shown before that.
    var pendingExport by remember { mutableStateOf<Uri?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (includeLocked && lockedCount > 0) pendingExport = uri else viewModel.export(uri, false)
    }
    LaunchedEffect(pendingExport) {
        val uri = pendingExport ?: return@LaunchedEffect
        pendingExport = null
        authenticator.authenticate(onSuccess = { viewModel.export(uri, true) }, onError = {})
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.import(uris)
    }

    Text(stringResource(R.string.export_import), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(R.string.export_import_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (lockedCount > 0) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = includeLocked, role = Role.Checkbox, onValueChange = { includeLocked = it })
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = includeLocked, onCheckedChange = null)
            Column(Modifier.padding(start = 12.dp)) {
                Text(pluralStringResource(R.plurals.export_include_locked, lockedCount, lockedCount))
                Text(
                    stringResource(R.string.export_include_locked_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        Spacer(Modifier.height(12.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(
            enabled = !transferring,
            // Writing locked notes out in plain text needs the same check as opening them, see exportLauncher
            onClick = { exportLauncher.launch(null) }
        ) {
            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.export_notes))
        }
        OutlinedButton(
            enabled = !transferring,
            onClick = { importLauncher.launch(NotesTransfer.IMPORT_MIME_TYPES) }
        ) {
            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            Text(stringResource(R.string.import_notes))
        }
    }
    if (transferring) {
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

// How locked notes are protected, and the password that is the spare key to them
@Composable
private fun LockedNotesSection(viewModel: SettingsViewModel, snackbarHostState: SnackbarHostState) {
    val encrypted by viewModel.encrypted.collectAsStateWithLifecycle()
    val authenticator = LocalAuthenticator.current
    val scope = rememberCoroutineScope()
    val showError: (String) -> Unit = { scope.launch { snackbarHostState.showSnackbar(it) } }

    Text(stringResource(R.string.about_locked_notes), style = MaterialTheme.typography.titleMedium)
    Text(
        stringResource(if (encrypted) R.string.about_locked_notes_body else R.string.about_locked_notes_body_plain),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    VaultWarnings()
    Spacer(Modifier.height(12.dp))
    OutlinedButton(
        onClick = {
            if (encrypted) authenticator.changePassword(onError = showError)
            else authenticator.setUp(onDone = {}, onError = showError)
        }
    ) {
        Icon(Icons.Outlined.Password, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(stringResource(if (encrypted) R.string.vault_change_password else R.string.vault_set_password))
    }
}
