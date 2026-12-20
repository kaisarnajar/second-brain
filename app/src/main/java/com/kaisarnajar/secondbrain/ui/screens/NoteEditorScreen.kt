package com.kaisarnajar.secondbrain.ui.screens

import androidx.compose.ui.platform.LocalDensity
import com.kaisarnajar.secondbrain.ui.components.AppSheet
import com.kaisarnajar.secondbrain.ui.components.AppDialog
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
import androidx.compose.material.icons.automirrored.outlined.Chat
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
import androidx.compose.foundation.border
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import com.kaisarnajar.secondbrain.data.local.AttachmentEntity
import com.kaisarnajar.secondbrain.ui.theme.Hairline
import com.kaisarnajar.secondbrain.util.AttachmentPreview
import com.kaisarnajar.secondbrain.util.Sizes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import com.kaisarnajar.secondbrain.ui.components.InkButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.sp
import com.kaisarnajar.secondbrain.ui.components.AiLabel
import com.kaisarnajar.secondbrain.ui.components.RowDivider
import com.kaisarnajar.secondbrain.ui.components.isDarkTheme
import com.kaisarnajar.secondbrain.ui.theme.AppType
import com.kaisarnajar.secondbrain.ui.theme.pressScale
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
import com.kaisarnajar.secondbrain.util.NoteLinks
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.SuggestionChip
import androidx.compose.foundation.horizontalScroll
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
    onOpenNote: (Long) -> Unit = {},
    onAskAbout: (NoteEntity) -> Unit = {}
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
        val found = viewModel.getNoteById(noteId!!)
        if (found == null) {
            // Deleted meanwhile, e.g. a note further back after following links: leave.
            onNavigateBack()
            return
        }
        note = found
        title = found.title
        content = TextFieldValue(found.content)
        tags = found.tagList
    }
    LaunchedEffect(noteId) { reload() }

    var missingLink by remember { mutableStateOf<String?>(null) }
    val openLink: (String) -> Unit = { linked ->
        scope.launch {
            val target = viewModel.noteTitled(linked)
            if (target != null) onOpenNote(target.id) else missingLink = linked
        }
    }

    var related by remember { mutableStateOf(emptyList<Pair<NoteEntity, Float>>()) }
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
                    if (isEditing) AiLabel(if (isNewNote) "New note" else "Editing")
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
                        InkButton(
                            onClick = save,
                            modifier = Modifier.padding(end = Spacing.md).heightIn(max = 40.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp)
                        ) { Text("Save", style = MaterialTheme.typography.labelLarge) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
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
                onContentChange = { content = it },
                linkSuggestions = { typed -> viewModel.linkSuggestions(typed, title) }
            )
        } else note?.let { current ->
            Box(Modifier.fillMaxSize()) {
                val attachments by remember(current.id) { viewModel.attachments(current.id) }.collectAsState(emptyList())
                val folderNames by viewModel.folderNames.collectAsState()
                val backlinks by remember(current.id, current.title) { viewModel.backlinks(current) }.collectAsState(emptyList())
                ReadingBody(
                    current, related, onOpenNote, Modifier.padding(innerPadding),
                    folder = current.folderId?.let { folderNames[it] },
                    backlinks = backlinks,
                    onNoteLink = openLink,
                    originals = { attachments.forEach { OriginalCard(it) { viewModel.plainCopy(it) } } }
                )
                ReadingBar(
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
                    pinned = note!!.pinned,
                    onTogglePin = {
                        viewModel.togglePinned(note!!)
                        note = note!!.copy(pinned = !note!!.pinned)
                    },
                    onShare = { shareNote(context, note!!) },
                    onDelete = { confirmDelete = true },
                    onEdit = { isEditing = true },
                    onSummarize = if (aiAvailable && note!!.content.isNotBlank()) ({ summarizing = true }) else null,
                    onAsk = if (aiAvailable && note!!.content.isNotBlank()) ({ onAskAbout(note!!) }) else null
                )
            }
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
        AppDialog(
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
    missingLink?.let { linked ->
        AppDialog(
            onDismissRequest = { missingLink = null },
            title = { Text("No note called “$linked”") },
            text = { Text("Make one now? It starts empty, and this link leads to it.") },
            confirmButton = {
                TextButton(onClick = {
                    missingLink = null
                    scope.launch { onOpenNote(viewModel.createLinkedNote(linked)) }
                }) { Text("Make the note") }
            },
            dismissButton = { TextButton(onClick = { missingLink = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadingBody(
    note: NoteEntity,
    related: List<Pair<NoteEntity, Float>>,
    onOpenNote: (Long) -> Unit,
    modifier: Modifier = Modifier,
    folder: String? = null,
    backlinks: List<NoteEntity> = emptyList(),
    onNoteLink: ((String) -> Unit)? = null,
    originals: @Composable () -> Unit = {}
) {
    SelectionContainer(modifier.fillMaxSize()) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screen)
                .padding(top = Spacing.sm, bottom = 128.dp)
        ) {
            val edited = remember(note.timestamp) { DateLabels.relative(note.timestamp) }
            AiLabel(listOf("Edited $edited", folder?.let { "In $it" }.orEmpty(), note.source).filter { it.isNotBlank() }.joinToString("  ·  "))
            Spacer(Modifier.height(Spacing.md))
            Text(
                note.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.displaySmall.copy(hyphens = Hyphens.Auto),
                modifier = Modifier.semantics { heading() }
            )
            val tags = note.tagList
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(Spacing.lg))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { TagChip(it) }
                }
            }
            RowDivider(Modifier.padding(vertical = Spacing.xl))
            originals()
            if (note.content.isBlank()) {
                Text("This note is empty.", style = AppType.reading, color = MaterialTheme.colorScheme.outline)
            } else {
                MarkdownText(note.content, bodyStyle = AppType.reading, onNoteLink = onNoteLink)
            }
            if (backlinks.isNotEmpty()) {
                NoteList("Linked from", Icons.Outlined.Link, backlinks.map { it to null }, onOpenNote)
            }
            // Notes already linked from here aren't repeated as related.
            val shown = backlinks.map { it.id }.toSet()
            val relatedOnly = related.filter { it.first.id !in shown }
            if (relatedOnly.isNotEmpty()) {
                NoteList("Related notes", Icons.Outlined.AutoAwesome, relatedOnly, onOpenNote)
            }
        }
    }
}

/** The original file kept with the note: a picture of it, its name and size, and Open original. */
@Composable
private fun OriginalCard(attachment: AttachmentEntity, plainCopy: suspend () -> java.io.File?) {
    val context = LocalContext.current
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { 340.dp.roundToPx() }
    // The original is stored encrypted: a plain copy is made in the cache to show and open it.
    val file by produceState<java.io.File?>(null, attachment.id) { value = plainCopy() }
    val thumbnail by produceState<android.graphics.Bitmap?>(null, file) {
        value = file?.let { AttachmentPreview.thumbnail(it, attachment.mimeType, widthPx) }
    }
    var cantOpen by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.xl)
            .border(Hairline, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, MaterialTheme.shapes.medium)
            .clip(MaterialTheme.shapes.medium)
    ) {
        thumbnail?.let { bitmap ->
            androidx.compose.foundation.Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Preview of ${attachment.fileName}",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .background(Color.White)
            )
            RowDivider()
        }
        Row(
            Modifier.padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                AiLabel("Original · ${Sizes.format(attachment.sizeBytes)}")
                Text(
                    attachment.fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(enabled = file != null, onClick = { cantOpen = file?.let { AttachmentPreview.open(context, it, attachment.mimeType) } != true }) {
                Text("Open original")
            }
        }
        if (cantOpen) {
            Text(
                "No app on this phone can open this kind of file.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = Spacing.lg, bottom = Spacing.sm)
            )
        }
    }
}

/** Notes about similar things, found by meaning, with how close each is. Tapping one opens it. */
@Composable
private fun NoteList(heading: String, icon: ImageVector, notes: List<Pair<NoteEntity, Float?>>, onOpen: (Long) -> Unit) {
    Column(Modifier.padding(top = 48.dp)) {
        SectionHeader(heading, icon = icon, count = notes.size)
        notes.forEach { (other, score) ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "Open note") { onOpen(other.id) }
            ) {
                Row(
                    Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.md),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            other.title.ifBlank { "Untitled" },
                            style = AppType.listTitle.copy(fontSize = 18.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val preview = remember(other.content) { Markdown.toPlainText(other.content).replace('\n', ' ') }
                        if (preview.isNotBlank()) {
                            Text(
                                preview,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (score != null) {
                        AiLabel(
                            "%.2f".format(score),
                            Modifier.padding(start = Spacing.md, top = 4.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                RowDivider()
            }
        }
    }
}

/** Floating bar over the note: quiet actions in a pill, and Edit beside it. */
@Composable
private fun ReadingBar(
    modifier: Modifier = Modifier,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onSummarize: (() -> Unit)?,
    onAsk: (() -> Unit)?
) {
    val dark = isDarkTheme()
    val barColor = if (dark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.inverseSurface
    val onBar = if (dark) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.inverseOnSurface
    Row(modifier.padding(bottom = Spacing.lg), verticalAlignment = Alignment.CenterVertically) {
        Surface(color = barColor, contentColor = onBar, shape = CircleShape, shadowElevation = 10.dp) {
            Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp)) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (pinned) "Unpin" else "Pin",
                        tint = if (pinned) MaterialTheme.colorScheme.inversePrimary.takeUnless { dark } ?: MaterialTheme.colorScheme.primary else onBar
                    )
                }
                IconButton(onClick = onShare) { Icon(Icons.Outlined.Share, contentDescription = "Share") }
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Delete") }
                if (onSummarize != null) {
                    IconButton(onClick = onSummarize) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = "Summarize")
                    }
                }
                if (onAsk != null) {
                    IconButton(onClick = onAsk) {
                        Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = "Ask about this note")
                    }
                }
            }
        }
        Spacer(Modifier.width(Spacing.md))
        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick = onEdit,
            interactionSource = interaction,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 10.dp,
            modifier = Modifier
                .height(56.dp)
                .pressScale(interaction)
                .semantics { contentDescription = "Edit note" }
        ) {
            // With very large text the word no longer fits beside the actions: show the pencil alone.
            val roomForLabel = LocalDensity.current.fontScale <= LABEL_MAX_FONT_SCALE
            Row(
                Modifier.padding(horizontal = if (roomForLabel) 22.dp else 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                if (roomForLabel) {
                    Spacer(Modifier.width(Spacing.sm))
                    Text("Edit", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

/** Above this text size the Edit button shows only its pencil. */
private const val LABEL_MAX_FONT_SCALE = 1.3f

@Composable
private fun EditorBody(
    title: String,
    onTitleChange: (String) -> Unit,
    tags: List<String>,
    onTagsChange: (List<String>) -> Unit,
    content: TextFieldValue,
    onContentChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    linkSuggestions: suspend (String) -> List<String> = { emptyList() }
) {
    val typingLink = NoteLinks.typing(EditState(content.text, content.selection.min, content.selection.max))
    val suggestions by produceState(emptyList<String>(), typingLink) {
        value = if (typingLink == null) emptyList() else linkSuggestions(typingLink)
    }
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
                placeholder = { Text("Title", style = MaterialTheme.typography.headlineLarge) },
                textStyle = MaterialTheme.typography.headlineLarge,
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
                    Text("Start writing… Markdown works: # heading, - list, **bold**", style = AppType.reading)
                },
                textStyle = AppType.reading,
                colors = plain,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (typingLink != null) {
            LinkSuggestions(
                typed = typingLink,
                titles = suggestions,
                onPick = { picked ->
                    val result = NoteLinks.complete(EditState(content.text, content.selection.min), picked)
                    onContentChange(TextFieldValue(result.text, TextRange(result.start, result.end)))
                }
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
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        RowDivider()
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Spacing.sm, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ToolButton(Icons.Filled.Title, "Heading") { onAction { MarkdownEditing.toggleLinePrefix(it, "## ") } }
            ToolButton(Icons.Filled.FormatBold, "Bold") { onAction { MarkdownEditing.toggleWrap(it, "**") } }
            ToolButton(Icons.Filled.FormatItalic, "Italic") { onAction { MarkdownEditing.toggleWrap(it, "*") } }
            ToolButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bulleted list") { onAction { MarkdownEditing.toggleLinePrefix(it, "- ") } }
            ToolButton(Icons.Filled.FormatListNumbered, "Numbered list") { onAction { MarkdownEditing.toggleLinePrefix(it, "1. ") } }
            ToolButton(Icons.Filled.FormatQuote, "Quote") { onAction { MarkdownEditing.toggleLinePrefix(it, "> ") } }
            ToolButton(Icons.Outlined.Link, "Link to a note") { onAction { NoteLinks.start(it) } }
        }
    }
}

/** Notes to link to while `[[` is being typed; the typed words can become a new title too. */
@Composable
private fun LinkSuggestions(typed: String, titles: List<String>, onPick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        RowDivider()
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AiLabel("Link to")
            titles.forEach { title ->
                SuggestionChip(onClick = { onPick(title) }, label = { Text(title, maxLines = 1) }, shape = CircleShape)
            }
            val clean = typed.trim()
            if (clean.isNotEmpty() && titles.none { it.equals(clean, ignoreCase = true) }) {
                SuggestionChip(
                    onClick = { onPick(clean) },
                    label = { Text("New: $clean", maxLines = 1, color = MaterialTheme.colorScheme.primary) },
                    shape = CircleShape
                )
            }
            if (titles.isEmpty() && clean.isEmpty()) {
                Text("Type a note's title", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) { Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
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
    AppSheet(onDismiss) {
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
    AppDialog(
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
