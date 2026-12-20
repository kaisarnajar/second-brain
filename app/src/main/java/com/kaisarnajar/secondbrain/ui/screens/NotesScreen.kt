package com.kaisarnajar.secondbrain.ui.screens

import com.kaisarnajar.secondbrain.voice.VoiceInput
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.outlined.Mic
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest
import com.kaisarnajar.secondbrain.util.docs.OfficeKind
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kaisarnajar.secondbrain.data.local.NoteEntity
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.FolderWithCount
import com.kaisarnajar.secondbrain.ui.components.FoldersSheet
import com.kaisarnajar.secondbrain.ui.components.MoveToFolderSheet
import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import com.kaisarnajar.secondbrain.search.IndexStatus
import com.kaisarnajar.secondbrain.viewmodel.SearchMode
import com.kaisarnajar.secondbrain.ui.components.AiLabel
import com.kaisarnajar.secondbrain.ui.components.EmptyState
import com.kaisarnajar.secondbrain.ui.components.InkButton
import com.kaisarnajar.secondbrain.ui.components.LocalDockInset
import com.kaisarnajar.secondbrain.ui.components.NoteActionsSheet
import com.kaisarnajar.secondbrain.ui.components.NoteRow
import com.kaisarnajar.secondbrain.ui.components.ScreenHeader
import com.kaisarnajar.secondbrain.ui.components.SearchField
import com.kaisarnajar.secondbrain.ui.components.SectionHeader
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.util.DateLabels
import com.kaisarnajar.secondbrain.util.shareNote
import com.kaisarnajar.secondbrain.viewmodel.ImportProgress
import com.kaisarnajar.secondbrain.viewmodel.LargePdfChoice
import com.kaisarnajar.secondbrain.viewmodel.LargePdfQuestion
import com.kaisarnajar.secondbrain.util.DocumentParser
import com.kaisarnajar.secondbrain.ui.components.AppDialog
import com.kaisarnajar.secondbrain.viewmodel.NotesViewModel
import kotlinx.coroutines.launch

private val IMPORT_MIME_TYPES = (listOf("text/*", "application/pdf", "image/*") + OfficeKind.allMimeTypes).toTypedArray()

@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    onNavigateToEditor: (Long?, Boolean) -> Unit
) {
    val notes by viewModel.notes.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val importProgress by viewModel.importProgress.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val selectedTag by viewModel.selectedTag.collectAsState()
    val indexStatus by viewModel.indexStatus.collectAsState()
    val smartAvailable by viewModel.smartAvailable.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val smartSearch by viewModel.smartSearch.collectAsState()
    val folders by viewModel.folders.collectAsState()
    val looseCount by viewModel.looseCount.collectAsState()
    val selectedFolder by viewModel.selectedFolder.collectAsState()
    val folderNames by viewModel.folderNames.collectAsState()
    var foldersOpen by remember { mutableStateOf(false) }
    val folderTitle = when (selectedFolder) {
        NoteDao.FOLDER_ANY -> null
        NoteDao.FOLDER_NONE -> "Not in a folder"
        else -> folderNames[selectedFolder]
    }
    // Each row names its folder only when the list mixes folders.
    val showFolders = selectedFolder == NoteDao.FOLDER_ANY
    val folderActions = FolderActions(
        folders = folders,
        names = if (showFolders) folderNames else emptyMap(),
        onMove = viewModel::moveNote,
        onCreate = viewModel::createFolder
    )

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> viewModel.importFiles(uris) }

    LaunchedEffect(Unit) {
        viewModel.importResults.collect { snackbarHostState.showSnackbar(it.message) }
    }
    val openImport = { filePickerLauncher.launch(IMPORT_MIME_TYPES) }

    // Voice notes need the on-device recognizer that can take recorded sound (Android 13+).
    val context = LocalContext.current
    val voiceNotesAvailable = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && VoiceInput.isOnDeviceAvailable(context)
    }
    var recording by remember { mutableStateOf(false) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) recording = true
        else scope.launch { snackbarHostState.showSnackbar("Voice notes need the microphone permission.") }
    }
    val openVoiceNote: (() -> Unit)? = if (!voiceNotesAvailable) null else {
        {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (granted) recording = true else askMic.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    if (recording && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    ) {
        VoiceNoteSheet(
            language = viewModel.voiceLanguage.value,
            onSave = viewModel::saveVoiceNote,
            onSaved = { id -> recording = false; onNavigateToEditor(id, false) },
            onDismiss = { recording = false }
        )
    }

    // Asked for from the widget or a long-press shortcut.
    val voiceNoteRequested by viewModel.voiceNoteRequested.collectAsState()
    LaunchedEffect(voiceNoteRequested) {
        if (!voiceNoteRequested) return@LaunchedEffect
        viewModel.voiceNoteRequestHandled()
        if (openVoiceNote != null) openVoiceNote()
        else snackbarHostState.showSnackbar("Voice notes need Android 13 or newer with on-device speech recognition.")
    }

    val deleteWithUndo: (NoteEntity) -> Unit = { note ->
        viewModel.deleteNote(note.id)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Deleted \"${note.title.ifBlank { "Untitled" }}\"",
                actionLabel = "Undo",
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreNote(note)
        }
    }

    // A new or edited note moves to the top; keep it in view.
    val firstNoteId = notes.firstOrNull()?.id
    LaunchedEffect(firstNoteId) {
        if (firstNoteId != null) listState.animateScrollToItem(0)
    }

    val isFiltering = searchQuery.isNotBlank() || selectedTag != null || selectedFolder != NoteDao.FOLDER_ANY
    val dockInset = LocalDockInset.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.padding(bottom = dockInset)) }
    ) { innerPadding ->
        if (notes.isEmpty() && !isFiltering) {
            Column(Modifier.fillMaxSize().padding(innerPadding)) {
                HomeHeader(onImport = openImport, onAddSamples = viewModel::addMockData, onVoiceNote = openVoiceNote)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.AutoMirrored.Outlined.NoteAdd,
                        title = "Your second brain is empty",
                        message = "Write a note or import a text file, PDF or photo. Everything stays on this phone."
                    ) {
                        InkButton(onClick = { onNavigateToEditor(null, true) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(Spacing.sm))
                            Text("Write a note")
                        }
                        Spacer(Modifier.height(Spacing.sm))
                        OutlinedButton(onClick = openImport, shape = CircleShape) {
                            Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(Spacing.sm))
                            Text("Import a file")
                        }
                        TextButton(onClick = viewModel::addMockData) { Text("Try with sample notes") }
                    }
                }
            }
            return@Scaffold
        }

        val (pinnedNotes, otherNotes) = notes.partition { it.pinned }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = Spacing.screen, end = Spacing.screen, bottom = dockInset + Spacing.lg)
        ) {
            item(key = "header") {
                Column {
                    HomeHeader(
                        onImport = openImport,
                        onAddSamples = viewModel::addMockData,
                        onVoiceNote = openVoiceNote,
                        startPadding = 0.dp,
                        title = folderTitle ?: "Your notes"
                    )
                    SearchField(
                        query = searchQuery,
                        onQueryChange = viewModel::onSearchQueryChange,
                        placeholder = if (smartAvailable) "Search by words or meaning" else "Search your notes"
                    )
                    AnimatedVisibility(visible = smartAvailable && searchQuery.isNotBlank()) {
                        SearchModeRow(searchMode, smartSearch?.loading == true, viewModel::onSearchModeChange)
                    }
                    Spacer(Modifier.height(Spacing.md))
                    FilterRow(
                        folderLabel = folderTitle ?: "All notes",
                        folderChosen = folderTitle != null,
                        onOpenFolders = { foldersOpen = true },
                        tags = allTags,
                        selectedTag = selectedTag,
                        onSelectTag = viewModel::onTagSelected
                    )
                    IndexingLine(indexStatus)
                }
            }

            smartSearch?.let { smart ->
                if (smart.notes.isEmpty() && !smart.loading) {
                    item(key = "no_smart_results") {
                        EmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = "Nothing close to that",
                            message = "No note is about “${smart.query}”. Try other words, or switch to Exact words."
                        )
                    }
                } else if (smart.notes.isNotEmpty()) {
                    item(key = "header_best") {
                        SectionHeader("Best matches", icon = Icons.Outlined.AutoAwesome, count = smart.notes.size)
                    }
                    items(smart.notes, key = { it.id }) { note ->
                        NoteGridItem(
                            Modifier.animateItem(), note, onNavigateToEditor, viewModel::togglePinned, deleteWithUndo,
                            folderActions, score = smart.scores[note.id]
                        )
                    }
                }
                return@LazyColumn
            }

            if (notes.isEmpty()) {
                item(key = "no_results") {
                    if (folderTitle != null && searchQuery.isBlank() && selectedTag == null) {
                        EmptyState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "Nothing in here yet",
                            message = if (selectedFolder == NoteDao.FOLDER_NONE) "Every note is in a folder."
                            else "Write a note while this folder is open, or long-press a note and choose Move to folder."
                        )
                    } else {
                        EmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = "No matching notes",
                            message = "Try a different word or tag."
                        )
                    }
                }
            }

            if (pinnedNotes.isNotEmpty()) {
                item(key = "header_pinned") {
                    SectionHeader("Pinned", icon = Icons.Filled.PushPin, count = pinnedNotes.size)
                }
                items(pinnedNotes, key = { it.id }) { note ->
                    NoteGridItem(Modifier.animateItem(), note, onNavigateToEditor, viewModel::togglePinned, deleteWithUndo, folderActions)
                }
            }
            if (otherNotes.isNotEmpty()) {
                item(key = "header_others") {
                    SectionHeader(if (pinnedNotes.isNotEmpty()) "Others" else if (folderTitle != null) "Notes" else "All notes", count = otherNotes.size)
                }
                items(otherNotes, key = { it.id }) { note ->
                    NoteGridItem(Modifier.animateItem(), note, onNavigateToEditor, viewModel::togglePinned, deleteWithUndo, folderActions)
                }
            }
        }
    }

    if (foldersOpen) {
        FoldersSheet(
            folders = folders,
            totalCount = folders.sumOf { it.count } + looseCount,
            looseCount = looseCount,
            selected = selectedFolder,
            onSelect = viewModel::onFolderSelected,
            onCreate = viewModel::createFolder,
            onRename = viewModel::renameFolder,
            onDelete = { viewModel.deleteFolder(it.id) },
            onDismiss = { foldersOpen = false }
        )
    }

    importProgress?.let { ImportingDialog(it) }
    val largePdf by viewModel.largePdfQuestion.collectAsState()
    largePdf?.let { LargePdfDialog(it, viewModel::answerLargePdf) }
}

/** Asks before reading a PDF so long it would take minutes and much battery. */
@Composable
private fun LargePdfDialog(question: LargePdfQuestion, onChoose: (LargePdfChoice) -> Unit) {
    val first = DocumentParser.LARGE_PDF_PAGES
    val single = question.pdfs.singleOrNull()
    AppDialog(
        onDismissRequest = { onChoose(LargePdfChoice.CANCEL) },
        title = { Text(if (single != null) "A long PDF" else "Some long PDFs") },
        text = {
            Text(
                if (single != null) {
                    "“${single.name}” has ${single.pages} pages. Each page is read on this phone, about a second a page, " +
                        "so all of it takes about ${minutes(single.pages)} and uses a lot of battery."
                } else {
                    question.pdfs.joinToString("\n") { "“${it.name}”: ${it.pages} pages" } +
                        "\n\nEach page is read on this phone, about a second a page."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = { onChoose(LargePdfChoice.FIRST_PAGES) }) { Text("First $first pages") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onChoose(LargePdfChoice.CANCEL) }) { Text("Cancel") }
                TextButton(onClick = { onChoose(LargePdfChoice.ALL_PAGES) }) {
                    Text(if (single != null) "All ${single.pages}" else "All pages")
                }
            }
        }
    )
}

/** About a second a page: "4 minutes". */
private fun minutes(pages: Int): String {
    val m = (pages + 59) / 60
    return if (m == 1) "a minute" else "$m minutes"
}

@Composable
private fun HomeHeader(
    onImport: () -> Unit,
    onAddSamples: () -> Unit,
    onVoiceNote: (() -> Unit)?,
    startPadding: androidx.compose.ui.unit.Dp = Spacing.screen,
    title: String = "Your notes"
) {
    var menuOpen by remember { mutableStateOf(false) }
    ScreenHeader(
        title = title,
        eyebrow = remember { DateLabels.greeting() },
        startPadding = startPadding
    ) {
        onVoiceNote?.let {
            IconButton(onClick = it) {
                Icon(Icons.Outlined.Mic, contentDescription = "Record a voice note")
            }
        }
        IconButton(onClick = onImport) {
            Icon(Icons.Outlined.FileOpen, contentDescription = "Import a file")
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More options")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Import a file") },
                    leadingIcon = { Icon(Icons.Outlined.FileOpen, contentDescription = null) },
                    onClick = { menuOpen = false; onImport() }
                )
                DropdownMenuItem(
                    text = { Text("Add sample notes") },
                    leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                    onClick = { menuOpen = false; onAddSamples() }
                )
            }
        }
    }
}

/** Moving notes between folders, handed to each row. */
private class FolderActions(
    val folders: List<FolderWithCount>,
    /** Folder names to show on rows; empty when the list is one folder. */
    val names: Map<Long, String>,
    val onMove: (Long, Long?) -> Unit,
    val onCreate: suspend (String) -> Result<Long>
)

/** The folder being shown, which opens the folders sheet, then the tags. */
@Composable
private fun FilterRow(
    folderLabel: String,
    folderChosen: Boolean,
    onOpenFolders: () -> Unit,
    tags: List<String>,
    selectedTag: String?,
    onSelectTag: (String?) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        item(key = "folder") {
            FilterChip(
                selected = folderChosen,
                onClick = onOpenFolders,
                label = { Text(folderLabel, maxLines = 1) },
                leadingIcon = {
                    Icon(Icons.Outlined.Folder, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                },
                trailingIcon = {
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                },
                colors = inkChipColors(),
                shape = CircleShape,
                modifier = Modifier.semantics { contentDescription = "Folder: $folderLabel. Choose a folder" }
            )
        }
        if (tags.isNotEmpty()) {
            item(key = "divider") {
                Box(
                    Modifier
                        .padding(horizontal = Spacing.xs)
                        .size(width = 1.dp, height = 20.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
            tagChips(tags, selectedTag, onSelectTag)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.tagChips(tags: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    item(key = "all_tags") {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text("All tags") },
            colors = inkChipColors(),
            shape = CircleShape
        )
    }
    items(tags, key = { "tag:$it" }) { tag ->
        FilterChip(
            selected = selected == tag,
            onClick = { onSelect(tag) },
            label = { Text("#$tag") },
            colors = inkChipColors(),
            shape = CircleShape
        )
    }
}

/** Chips in the notebook style: ink when chosen, a hairline outline otherwise. */
@Composable
private fun inkChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.secondary,
    selectedLabelColor = MaterialTheme.colorScheme.onSecondary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondary,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondary,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** A note row whose long-press opens the note actions sheet. */
@Composable
private fun NoteGridItem(
    modifier: Modifier,
    note: NoteEntity,
    onNavigateToEditor: (Long?, Boolean) -> Unit,
    onTogglePin: (NoteEntity) -> Unit,
    onDelete: (NoteEntity) -> Unit,
    folderActions: FolderActions,
    score: Float? = null
) {
    var sheetOpen by remember { mutableStateOf(false) }
    var moving by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    NoteRow(
        note = note,
        modifier = modifier,
        score = score,
        folder = note.folderId?.let { folderActions.names[it] },
        onClick = { onNavigateToEditor(note.id, false) },
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            sheetOpen = true
        }
    )
    if (sheetOpen) {
        NoteActionsSheet(
            note = note,
            onDismiss = { sheetOpen = false },
            onTogglePin = { onTogglePin(note) },
            onEdit = { onNavigateToEditor(note.id, true) },
            onShare = { shareNote(context, note) },
            onDelete = { onDelete(note) },
            onMove = { moving = true }
        )
    }
    if (moving) {
        MoveToFolderSheet(
            noteTitle = note.title,
            folders = folderActions.folders,
            current = note.folderId,
            onMove = { folderActions.onMove(note.id, it) },
            onCreate = folderActions.onCreate,
            onDismiss = { moving = false }
        )
    }
}

@Composable
private fun ImportingDialog(progress: ImportProgress) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
        ) {
            Row(
                modifier = Modifier.padding(Spacing.xl).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp), strokeWidth = 3.dp)
                Spacer(Modifier.width(Spacing.lg))
                Column {
                    Text(
                        if (progress.total == 1) "Reading your file" else "Reading file ${progress.current} of ${progress.total}",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(Spacing.xs))
                    AiLabel(
                        if (progress.page != null && progress.pages != null) "OCR on device · page ${progress.page} of ${progress.pages}"
                        else "Reading on device"
                    )
                }
            }
        }
    }
}

/** Choose between matching exact words and matching meaning. */
@Composable
private fun SearchModeRow(mode: SearchMode, loading: Boolean, onChange: (SearchMode) -> Unit) {
    Row(
        modifier = Modifier.padding(top = Spacing.md, start = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = mode == SearchMode.SMART,
            onClick = { onChange(SearchMode.SMART) },
            label = { Text("By meaning") },
            leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) },
            colors = inkChipColors(),
            shape = CircleShape
        )
        FilterChip(
            selected = mode == SearchMode.EXACT,
            onClick = { onChange(SearchMode.EXACT) },
            label = { Text("Exact words") },
            colors = inkChipColors(),
            shape = CircleShape
        )
        if (loading && mode == SearchMode.SMART) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        }
    }
}

/** A quiet line under the search box while notes are being prepared for smart search. */
@Composable
private fun IndexingLine(status: IndexStatus?) {
    AnimatedVisibility(visible = status?.running == true && status.total > 0) {
        val s = status ?: return@AnimatedVisibility
        Column(Modifier.padding(top = Spacing.md, start = Spacing.xs, end = Spacing.xs)) {
            AiLabel("Indexing on device · ${s.done} of ${s.total}")
            Spacer(Modifier.height(Spacing.xs))
            LinearProgressIndicator(
                progress = { if (s.total == 0) 0f else s.done.toFloat() / s.total },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
