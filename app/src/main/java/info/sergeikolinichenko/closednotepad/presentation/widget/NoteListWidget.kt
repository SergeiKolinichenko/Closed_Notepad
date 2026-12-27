package info.sergeikolinichenko.closednotepad.presentation.widget

import android.content.Context
import android.content.Intent
import android.appwidget.AppWidgetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.CheckboxDefaults
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import info.sergeikolinichenko.closednotepad.R
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.models.NoteType
import info.sergeikolinichenko.closednotepad.presentation.NotesApp
import info.sergeikolinichenko.closednotepad.presentation.shortcuts.NewNoteIntents
import info.sergeikolinichenko.closednotepad.presentation.ui.theme.NoteColors
import info.sergeikolinichenko.closednotepad.usecases.InlineMarkdown
import info.sergeikolinichenko.closednotepad.usecases.ListChecks
import info.sergeikolinichenko.closednotepad.usecases.NoteText
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

// A list on the home screen: items are checked right there. A locked note never shows
// its content here, only its title and the seal.
class NoteListWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = (context.applicationContext as NotesApp).component.notesRepository()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val noteId = currentState<Preferences>()[NOTE_ID]
            val flow = remember(noteId) {
                if (noteId == null) flowOf(WidgetNote.NotChosen)
                else repository.observeNote(noteId).map { note ->
                    when {
                        note == null || note.isInTrash -> WidgetNote.Missing
                        note.isLocked -> WidgetNote.Locked(note)
                        else -> WidgetNote.Ready(note)
                    }
                }
            }
            val state by flow.collectAsState(initial = WidgetNote.Loading)
            Content(context, state, appWidgetId)
        }
    }

    companion object {
        val NOTE_ID = longPreferencesKey("noteId")
        val ITEM_ID = ActionParameters.Key<String>("itemId")

        // Redraws every list widget, after a change made in the app
        suspend fun refresh(context: Context) {
            if (GlanceAppWidgetManager(context).getGlanceIds(NoteListWidget::class.java).isNotEmpty()) {
                NoteListWidget().updateAll(context)
            }
        }
    }
}

private sealed interface WidgetNote {
    data object Loading : WidgetNote
    data object NotChosen : WidgetNote
    data object Missing : WidgetNote
    data class Locked(val note: Note) : WidgetNote
    data class Ready(val note: Note) : WidgetNote
}

@Composable
private fun Content(context: Context, state: WidgetNote, appWidgetId: Int) {
    val note = (state as? WidgetNote.Ready)?.note ?: (state as? WidgetNote.Locked)?.note
    val color = NoteColors.get(note?.colorIndex ?: DEFAULT_COLOR)
    val container = ColorProvider(day = color.light, night = color.dark)
    val ink = ColorProvider(day = color.dark, night = color.light)
    val faded = ColorProvider(day = color.dark.copy(alpha = 0.6f), night = color.light.copy(alpha = 0.6f))
    val chooseNote = actionStartActivity(
        Intent(context, NoteListWidgetConfigActivity::class.java)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    Column(
        GlanceModifier.fillMaxSize().background(container).cornerRadius(24.dp).padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        when (state) {
            WidgetNote.Loading -> Unit
            WidgetNote.NotChosen, WidgetNote.Missing -> Box(
                GlanceModifier.fillMaxSize().clickable(chooseNote),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    context.getString(if (state == WidgetNote.Missing) R.string.widget_note_missing else R.string.widget_choose_note),
                    style = TextStyle(color = ink, fontSize = 15.sp)
                )
            }
            is WidgetNote.Locked -> {
                Header(context, state.note, ink, showReset = false)
                Spacer(GlanceModifier.height(8.dp))
                Text(
                    context.getString(R.string.widget_note_locked),
                    style = TextStyle(color = faded, fontSize = 14.sp),
                    modifier = GlanceModifier.clickable(actionStartActivity(NewNoteIntents.openNoteIntent(context, state.note.id)))
                )
            }
            is WidgetNote.Ready -> {
                val note = state.note
                Header(context, note, ink, showReset = note.type != NoteType.TEXT && note.items.any { it.isChecked })
                Spacer(GlanceModifier.height(4.dp))
                if (note.type == NoteType.TEXT) {
                    LazyColumn {
                        item {
                            Text(
                                note.body.trim(),
                                style = TextStyle(color = ink, fontSize = 14.sp),
                                modifier = GlanceModifier.clickable(actionStartActivity(NewNoteIntents.openNoteIntent(context, note.id)))
                            )
                        }
                    }
                } else {
                    val items = note.items.filter { it.text.isNotBlank() }
                    if (items.isEmpty()) {
                        Text(context.getString(R.string.list_is_empty), style = TextStyle(color = faded, fontSize = 14.sp))
                    } else {
                        LazyColumn {
                            items(items, itemId = { it.id.hashCode().toLong() }) { item -> ItemRow(note, item, ink, faded) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(context: Context, note: Note, ink: androidx.glance.unit.ColorProvider, showReset: Boolean) {
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            NoteText.displayTitle(note).ifEmpty { context.getString(R.string.untitled) },
            style = TextStyle(color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(NewNoteIntents.openNoteIntent(context, note.id)))
        )
        if (showReset) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_uncheck_all),
                contentDescription = context.getString(R.string.uncheck_all),
                colorFilter = androidx.glance.ColorFilter.tint(ink),
                modifier = GlanceModifier.size(36.dp).padding(6.dp).clickable(actionRunCallback<UncheckAllAction>())
            )
        }
    }
}

@Composable
private fun ItemRow(note: Note, item: NoteItem, ink: androidx.glance.unit.ColorProvider, faded: androidx.glance.unit.ColorProvider) {
    val text = InlineMarkdown.strip(item.text).lineSequence().first().trim() +
        if (item.quantity.isNotBlank()) " · ${item.quantity.trim()}" else ""
    // A plan section is a heading without a check box
    if (note.type == NoteType.PLAN && item.level == 0) {
        Text(
            text,
            style = TextStyle(color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
            modifier = GlanceModifier.padding(top = 6.dp)
        )
        return
    }
    val indent = if (note.type == NoteType.PLAN) ((item.level - 1).coerceAtLeast(0) * 16).dp else 0.dp
    CheckBox(
        checked = item.isChecked,
        onCheckedChange = actionRunCallback<ToggleItemAction>(actionParametersOf(NoteListWidget.ITEM_ID to item.id)),
        text = text,
        style = TextStyle(
            color = if (item.isChecked) faded else ink,
            fontSize = 14.sp,
            textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None
        ),
        colors = CheckboxDefaults.colors(checkedColor = faded, uncheckedColor = ink),
        maxLines = 2,
        modifier = GlanceModifier.fillMaxWidth().padding(start = indent)
    )
}

private const val DEFAULT_COLOR = 6

// Checks are written straight to the note. A locked note is never changed from here.
private suspend fun editNote(context: Context, glanceId: GlanceId, edit: (Note) -> List<NoteItem>) {
    val noteId = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)[NoteListWidget.NOTE_ID] ?: return
    val repository = (context.applicationContext as NotesApp).component.notesRepository()
    val note = repository.getNote(noteId) ?: return
    if (note.isLocked || note.isSealed || note.isInTrash) return
    val items = edit(note)
    if (items != note.items) repository.saveNote(note.copy(items = items, updatedAt = System.currentTimeMillis()))
}

class ToggleItemAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val itemId = parameters[NoteListWidget.ITEM_ID] ?: return
        editNote(context, glanceId) { ListChecks.toggle(it.type, it.items, itemId) }
    }
}

class UncheckAllAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        editNote(context, glanceId) { ListChecks.uncheckAll(it.items) }
    }
}

class NoteListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NoteListWidget()
}
