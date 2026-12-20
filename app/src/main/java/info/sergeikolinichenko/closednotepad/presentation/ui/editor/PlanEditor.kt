package info.sergeikolinichenko.closednotepad.presentation.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import info.sergeikolinichenko.closednotepad.R
import info.sergeikolinichenko.closednotepad.models.Note
import info.sergeikolinichenko.closednotepad.models.NoteItem
import info.sergeikolinichenko.closednotepad.presentation.ui.common.ProgressLine
import info.sergeikolinichenko.closednotepad.presentation.ui.home.progressText
import info.sergeikolinichenko.closednotepad.presentation.ui.theme.NoteColorScheme
import info.sergeikolinichenko.closednotepad.presentation.ui.theme.SansFamily
import info.sergeikolinichenko.closednotepad.usecases.InlineMarkdown
import info.sergeikolinichenko.closednotepad.usecases.PlanMarkdown

// A plan read from a Markdown file: sections fold, points and sub-points are checked,
// and each of them can carry the user's own note. The text of the plan itself stays as imported.
@Composable
fun PlanEditor(note: Note, colors: NoteColorScheme, viewModel: EditorViewModel) {
    var collapsed by rememberSaveable { mutableStateOf(listOf<String>()) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var bodyExpanded by rememberSaveable { mutableStateOf(false) }
    val items = note.items
    val tasks = note.tasks
    val done = tasks.count { it.isChecked }

    // Items under a folded section or point are left out
    val visible = buildList {
        var i = 0
        while (i < items.size) {
            add(i)
            i = if (items[i].id in collapsed) PlanMarkdown.subtreeEnd(items, i) else i + 1
        }
    }

    fun toggleFolded(id: String) {
        collapsed = if (id in collapsed) collapsed - id else collapsed + id
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, bottom = 48.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(key = HEADER_KEY) {
            Column(Modifier.padding(start = 8.dp, end = 12.dp)) {
                TitleField(note.title, colors, viewModel::setTitle)
                Text(
                    progressText(note.type, done, tasks.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentVariant
                )
                if (tasks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    ProgressLine(done / tasks.size.toFloat(), colors.accent)
                }
                if (note.body.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        markdownText(note.body.trim(), colors),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SansFamily),
                        color = colors.contentVariant,
                        maxLines = if (bodyExpanded) Int.MAX_VALUE else BODY_PREVIEW_LINES,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        stringResource(if (bodyExpanded) R.string.plan_show_less else R.string.plan_show_more),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.content,
                        modifier = Modifier
                            .clickable { bodyExpanded = !bodyExpanded }
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
        items(visible, key = { items[it].id }) { index ->
            val item = items[index]
            val end = PlanMarkdown.subtreeEnd(items, index)
            if (item.level == 0) {
                val inside = (index + 1 until end).map { items[it] }
                SectionRow(
                    item = item,
                    done = inside.count { it.isChecked },
                    total = inside.size,
                    folded = item.id in collapsed,
                    colors = colors,
                    onClick = { toggleFolded(item.id) }
                )
            } else {
                PlanItemRow(
                    item = item,
                    hasChildren = end > index + 1,
                    folded = item.id in collapsed,
                    editing = editing == item.id,
                    colors = colors,
                    onToggle = { viewModel.togglePlanItem(item.id) },
                    onFold = { toggleFolded(item.id) },
                    onEdit = { editing = if (editing == item.id) null else item.id },
                    onComment = { viewModel.setItemComment(item.id, it) }
                )
            }
        }
    }
}

private const val HEADER_KEY = "plan-header"
private const val BODY_PREVIEW_LINES = 4

@Composable
private fun SectionRow(
    item: NoteItem,
    done: Int,
    total: Int,
    folded: Boolean,
    colors: NoteColorScheme,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                markdownText(item.text, colors),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (total > 0 && done == total) colors.contentVariant else colors.content,
                modifier = Modifier.weight(1f)
            )
            if (total > 0) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "$done/$total",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.contentVariant
                )
            }
            Icon(
                if (folded) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                contentDescription = stringResource(if (folded) R.string.plan_unfold else R.string.plan_fold),
                tint = colors.contentVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        if (item.comment.isNotBlank()) {
            Text(
                item.comment,
                style = CommentStyle.copy(color = colors.contentVariant),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun PlanItemRow(
    item: NoteItem,
    hasChildren: Boolean,
    folded: Boolean,
    editing: Boolean,
    colors: NoteColorScheme,
    onToggle: () -> Unit,
    onFold: () -> Unit,
    onEdit: () -> Unit,
    onComment: (String) -> Unit
) {
    val label = InlineMarkdown.strip(item.text)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = (LEVEL_INDENT * (item.level - 1)).dp),
        verticalAlignment = Alignment.Top
    ) {
        Checkbox(
            checked = item.isChecked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = colors.content,
                uncheckedColor = colors.contentVariant,
                checkmarkColor = colors.container
            ),
            modifier = Modifier.semantics { contentDescription = label }
        )
        Column(
            Modifier
                .weight(1f)
                .padding(top = 12.dp, bottom = 8.dp)
        ) {
            Text(
                markdownText(item.text, colors),
                style = TextStyle(
                    fontFamily = SansFamily,
                    fontSize = if (item.level == 1) 17.sp else 15.sp,
                    lineHeight = if (item.level == 1) 23.sp else 21.sp,
                    fontWeight = if (item.level == 1) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (item.isChecked) colors.contentVariant else colors.content,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else null
                ),
                modifier = Modifier.clickable(onClick = onEdit)
            )
            if (editing || item.comment.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                CommentField(item.comment, editing, colors, onComment)
            }
        }
        IconButton(onClick = onEdit) {
            Icon(
                if (item.comment.isBlank()) Icons.Outlined.AddComment else Icons.AutoMirrored.Outlined.Comment,
                contentDescription = stringResource(R.string.plan_add_comment),
                tint = if (item.comment.isBlank()) colors.contentVariant.copy(alpha = 0.6f) else colors.content,
                modifier = Modifier.size(20.dp)
            )
        }
        if (hasChildren) {
            IconButton(onClick = onFold) {
                Icon(
                    if (folded) Icons.Outlined.ExpandMore else Icons.Outlined.ExpandLess,
                    contentDescription = stringResource(if (folded) R.string.plan_unfold else R.string.plan_fold),
                    tint = colors.contentVariant
                )
            }
        }
    }
}

@Composable
private fun CommentField(comment: String, editing: Boolean, colors: NoteColorScheme, onComment: (String) -> Unit) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(editing) {
        if (editing) focusRequester.requestFocus()
    }
    BasicTextField(
        value = comment,
        onValueChange = onComment,
        textStyle = CommentStyle.copy(color = colors.content),
        cursorBrush = SolidColor(colors.content),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.content.copy(alpha = 0.07f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .focusRequester(focusRequester),
        decorationBox = { inner ->
            if (comment.isEmpty()) {
                Text(
                    stringResource(R.string.plan_comment_hint),
                    style = CommentStyle.copy(color = colors.contentVariant.copy(alpha = 0.6f))
                )
            }
            inner()
        }
    )
}

private const val LEVEL_INDENT = 20

private val CommentStyle = TextStyle(fontFamily = SansFamily, fontStyle = FontStyle.Italic, fontSize = 14.sp, lineHeight = 20.sp)

// Bold, italic, code and struck text of the plan; web links open in the browser
private fun markdownText(text: String, colors: NoteColorScheme): AnnotatedString = buildAnnotatedString {
    InlineMarkdown.parse(text).forEach { span ->
        val style = SpanStyle(
            fontWeight = if (span.bold) FontWeight.SemiBold else null,
            fontStyle = if (span.italic) FontStyle.Italic else null,
            fontFamily = if (span.code) FontFamily.Monospace else null,
            background = if (span.code) colors.line else Color.Unspecified,
            textDecoration = if (span.strike) TextDecoration.LineThrough else null
        )
        val url = span.link
        if (url != null) {
            withLink(
                LinkAnnotation.Url(
                    url,
                    TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline, color = colors.content))
                )
            ) { withStyle(style) { append(span.text) } }
        } else {
            withStyle(style) { append(span.text) }
        }
    }
}
