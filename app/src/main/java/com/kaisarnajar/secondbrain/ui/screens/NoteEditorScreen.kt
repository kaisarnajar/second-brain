package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import com.kaisarnajar.secondbrain.ai.llm.TitleAndTags
import com.kaisarnajar.secondbrain.data.local.NoteTags
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.foundation.layout.width
import kotlinx.coroutines.flow.Flow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.outlined.AutoAwesome
import com.kaisarnajar.secondbrain.ui.components.SectionHeader
import com.kaisarnajar.secondbrain.util.Markdown
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.tagList
import com.kaisarnajar.secondbrain.ui.components.MarkdownText
import com.kaisarnajar.secondbrain.ui.components.TagChip
import com.kaisarnajar.secondbrain.ui.components.TagEditor
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.DateLabels
import com.kaisarnajar.secondbrain.util.EditState
import com.kaisarnajar.secondbrain.util.MarkdownEditing
import com.kaisarnajar.secondbrain.util.shareNote
import com.kaisarnajar.secondbrain.viewmodel.NotesViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    noteId: Long?,
    initialIsEditing: Boolean = false,
    viewModel: NotesViewModel,
    onNavigateBack: () -> Unit,
    onOpenNote: (Long) -> Unit = {}
) {
    val isNewNote = noteId == null || noteId <= 0L
    var isEditing by remember { mutableStateOf(isNewNote || initialIsEditing) }
    // Opened straight into editing (new note or "Edit" from the list): saving goes back.
    val returnAfterSave = remember { isNewNote || initialIsEditing }

    var note by remember { mutableStateOf<NoteEntity?>(null) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(TextFieldValue("")) }
    var tags by remember { mutableStateOf(emptyList<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var summarizing by remember { mutableStateOf(false) }
    var suggesting by remember { mutableStateOf(false) }
    var suggestion by remember { mutableStateOf<TitleAndTags?>(null) }
    val aiAvailable by viewModel.aiAvailable.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    suspend fun reload() {
        if (isNewNote) return
        viewModel.getNoteById(noteId!!)?.let {
            note = it
            title = it.title
            content = TextFieldValue(it.content)
            tags = it.tagList
        }
    }
    LaunchedEffect(noteId) { reload() }

    var related by remember { mutableStateOf(emptyList<NoteEntity>()) }
    LaunchedEffect(noteId, note?.timestamp) {
        if (!isNewNote) related = viewModel.relatedNotes(noteId!!)
    }

    val save: () -> Unit = {
        viewModel.saveNote(
            id = noteId ?: 0L,
            title = title,
            content = content.text,
            tags = tags,
            onComplete = {
                if (returnAfterSave) onNavigateBack()
                else scope.launch { reload(); isEditing = false }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (isEditing) Text(if (isNewNote) "New note" else "Edit note", style = MaterialTheme.typography.titleMedium)
                },
                navigationIcon = {
                    IconButton(onClick = { if (isEditing) save() else onNavigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isEditing && aiAvailable && content.text.isNotBlank()) {
                        if (suggesting) {
                            CircularProgressIndicator(Modifier.padding(horizontal = 14.dp).size(20.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = {
                                suggesting = true
                                scope.launch {
                                    suggestion = runCatching { viewModel.suggestTitleAndTags(title, content.text) }
                                        .getOrDefault(TitleAndTags(null, emptyList()))
                                    suggesting = false
                                }
                            }) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = "Suggest a title and tags",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (isEditing) {
                        TextButton(onClick = save) { Text("Save") }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            if (!isEditing && note != null) {
                ReadingBar(
                    pinned = note!!.pinned,
                    onTogglePin = {
                        viewModel.togglePinned(note!!)
                        note = note!!.copy(pinned = !note!!.pinned)
                    },
                    onShare = { shareNote(context, note!!) },
                    onDelete = { confirmDelete = true },
                    onEdit = { isEditing = true },
                    onSummarize = if (aiAvailable && note!!.content.isNotBlank()) ({ summarizing = true }) else null
                )
            }
        },
    ) { innerPadding ->
        if (isEditing) {
            EditorBody(
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding(),
                title = title,
                onTitleChange = { title = it },
                tags = tags,
                onTagsChange = { tags = it },
                content = content,
                onContentChange = { content = it }
            )
        } else {
            note?.let { ReadingBody(it, related, onOpenNote, Modifier.padding(innerPadding)) }
        }
    }

    suggestion?.let { suggested ->
        SuggestionDialog(
            suggestion = suggested,
            currentTags = tags,
            onApply = { newTitle, newTags ->
                if (newTitle != null) title = newTitle
                tags = (tags + newTags).map(NoteTags::normalize).distinct()
                suggestion = null
            },
            onDismiss = { suggestion = null }
        )
    }

    if (summarizing && note != null) {
        SummarySheet(
            summarize = { viewModel.summarize(note!!) },
            onAdd = { summary ->
                viewModel.addSummary(note!!, summary) { scope.launch { reload() } }
                summarizing = false
            },
            onDismiss = { summarizing = false }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this note?") },
            text = { Text("\"${note?.title?.ifBlank { "Untitled" }}\" will be removed from this phone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    note?.let { viewModel.deleteNote(it.id) }
                    onNavigateBack()
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingBody(
    note: NoteEntity,
    related: List<NoteEntity>,
    onOpenNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    SelectionContainer(modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(bottom = 120.dp)
        ) {
            Text(
                note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(Spacing.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Edited " + remember(note.timestamp) { DateLabels.relative(note.timestamp) }.replaceFirstChar { it.lowercase() },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (note.source.isNotBlank()) {
                    Text("  ·  ", color = MaterialTheme.colorScheme.outline)
                    Icon(
                        Icons.Outlined.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(note.source, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            val tags = note.tagList
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.md))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { TagChip(it) }
                }
            }
            HorizontalDivider(
                Modifier.padding(vertical = Spacing.lg),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            if (note.content.isBlank()) {
                Text("This note is empty.", color = MaterialTheme.colorScheme.outline)
            } else {
                MarkdownText(note.content)
            }
            if (related.isNotEmpty()) {
                RelatedNotes(related, onOpenNote)
            }
        }
    }
}

/** Notes about similar things, found by meaning. Tapping one opens it. */
@Composable
private fun RelatedNotes(notes: List<NoteEntity>, onOpen: (Long) -> Unit) {
    Column(Modifier.padding(top = Spacing.xxl)) {
        SectionHeader("Related notes", icon = Icons.Outlined.AutoAwesome)
        Spacer(Modifier.height(Spacing.sm))
        notes.forEach { other ->
            Surface(
                onClick = { onOpen(other.id) },
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Spacing.sm)
            ) {
                Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
                    Text(
                        other.title.ifBlank { "Untitled" },
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val preview = remember(other.content) { Markdown.toPlainText(other.content).replace('\n', ' ') }
                    if (preview.isNotBlank()) {
                        Text(
                            preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingBar(
    pinned: Boolean,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onSummarize: (() -> Unit)?
) {
    BottomAppBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onEdit,
                icon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                text = { Text("Edit") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.bottomAppBarFabElevation(),
                modifier = Modifier.semantics { contentDescription = "Edit note" }
            )
        },
        actions = {
        IconButton(onClick = onTogglePin) {
            Icon(
                if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                contentDescription = if (pinned) "Unpin" else "Pin",
                tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = "Share") }
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete") }
        if (onSummarize != null) {
            IconButton(onClick = onSummarize) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = "Summarize", tint = MaterialTheme.colorScheme.primary)
            }
        }
        }
    )
}

@Composable
private fun EditorBody(
    title: String,
    onTitleChange: (String) -> Unit,
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit,
    content: TextFieldValue,
    onContentChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    val plain = TextFieldDefaults.colors(
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )
    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.sm)
        ) {
            TextField(
                value = title,
                onValueChange = onTitleChange,
                placeholder = { Text("Title", style = MaterialTheme.typography.headlineMedium) },
                textStyle = MaterialTheme.typography.headlineMedium,
                colors = plain,
                modifier = Modifier.fillMaxWidth()
            )
            TagEditor(
                tags = tags,
                editable = true,
                onTagsChange = onTagsChange,
                modifier = Modifier.padding(horizontal = Spacing.lg)
            )
            TextField(
                value = content,
                onValueChange = onContentChange,
                placeholder = {
                    Text("Start writing… Markdown works: # heading, - list, **bold**", style = MaterialTheme.typography.bodyLarge)
                },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = plain,
                modifier = Modifier.fillMaxWidth()
            )
        }
        FormattingToolbar(
            onAction = { transform ->
                val sel = content.selection
                val result = transform(EditState(content.text, sel.min, sel.max))
                onContentChange(TextFieldValue(result.text, TextRange(result.start, result.end)))
            }
        )
    }
}

@Composable
private fun FormattingToolbar(onAction: ((EditState) -> EditState) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = Spacing.sm),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ToolButton(Icons.Filled.Title, "Heading") { onAction { MarkdownEditing.toggleLinePrefix(it, "## ") } }
            ToolButton(Icons.Filled.FormatBold, "Bold") { onAction { MarkdownEditing.toggleWrap(it, "**") } }
            ToolButton(Icons.Filled.FormatItalic, "Italic") { onAction { MarkdownEditing.toggleWrap(it, "*") } }
            ToolButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bulleted list") { onAction { MarkdownEditing.toggleLinePrefix(it, "- ") } }
            ToolButton(Icons.Filled.FormatListNumbered, "Numbered list") { onAction { MarkdownEditing.toggleLinePrefix(it, "1. ") } }
            ToolButton(Icons.Filled.FormatQuote, "Quote") { onAction { MarkdownEditing.toggleLinePrefix(it, "> ") } }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label) }
}

/** Writes a summary of the note on the phone; it can be copied or added to the note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SummarySheet(
    summarize: () -> Flow<String>,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var summary by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    // Collecting stops when the sheet closes, which stops the model too.
    LaunchedEffect(Unit) {
        try {
            summarize().collect { summary = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = true
        }
        done = true
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xxl)
                .verticalScroll(rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(Spacing.sm))
                Text("Summary", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(Spacing.md))
            when {
                failed -> Text("Couldn't summarize this note. Please try again.", color = MaterialTheme.colorScheme.error)
                summary.isEmpty() -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(Spacing.sm))
                    Text("Reading your note…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> MarkdownText(summary)
            }
            Spacer(Modifier.height(Spacing.lg))
            Text(
                "Written on this phone by Gemma. Check it before relying on it.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline
            )
            if (done && !failed && summary.isNotBlank()) {
                Spacer(Modifier.height(Spacing.lg))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Button(onClick = { onAdd(summary) }) { Text("Add to note") }
                    OutlinedButton(onClick = { clipboard.setText(AnnotatedString(summary)) }) { Text("Copy") }
                }
            }
        }
    }
}

/** Shows Gemma's title and tags; the user picks which to use. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuggestionDialog(
    suggestion: TitleAndTags,
    currentTags: List<String>,
    onApply: (title: String?, tags: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val newTags = suggestion.tags.filter { it !in currentTags }
    var useTitle by remember { mutableStateOf(suggestion.title != null) }
    var chosen by remember { mutableStateOf(newTags.toSet()) }
    val empty = suggestion.title == null && newTags.isEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
        title = { Text(if (empty) "No suggestions" else "Suggestions") },
        text = {
            if (empty) {
                Text("Gemma had nothing new to suggest for this note.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    suggestion.title?.let { suggested ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = useTitle, onCheckedChange = { useTitle = it })
                            Column {
                                Text("Title", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(suggested, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                    if (newTags.isNotEmpty()) {
                        Text("Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            newTags.forEach { tag ->
                                FilterChip(
                                    selected = tag in chosen,
                                    onClick = { chosen = if (tag in chosen) chosen - tag else chosen + tag },
                                    label = { Text("#$tag") }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (empty) {
                TextButton(onClick = onDismiss) { Text("OK") }
            } else {
                TextButton(
                    onClick = { onApply(suggestion.title.takeIf { useTitle }, newTags.filter { it in chosen }) },
                    enabled = useTitle || chosen.isNotEmpty()
                ) { Text("Use") }
            }
        },
        dismissButton = { if (!empty) TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
