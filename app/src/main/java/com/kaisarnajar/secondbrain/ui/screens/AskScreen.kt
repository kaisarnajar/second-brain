package com.kaisarnajar.secondbrain.ui.screens

import com.kaisarnajar.secondbrain.ask.AskScope
import com.kaisarnajar.secondbrain.ui.components.AskScopeBar
import com.kaisarnajar.secondbrain.ui.components.AskScopeSheet
import com.kaisarnajar.secondbrain.ui.components.AppSheet
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.kaisarnajar.secondbrain.voice.VoiceErrors
import com.kaisarnajar.secondbrain.voice.VoiceInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import com.kaisarnajar.secondbrain.ui.theme.Motion
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import com.kaisarnajar.secondbrain.data.local.ConversationSummary
import com.kaisarnajar.secondbrain.util.DateLabels
import com.kaisarnajar.secondbrain.util.Markdown
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import com.kaisarnajar.secondbrain.util.Citations
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kaisarnajar.secondbrain.ui.components.AiLabel
import com.kaisarnajar.secondbrain.ui.components.EmptyState
import com.kaisarnajar.secondbrain.ui.components.InkButton
import com.kaisarnajar.secondbrain.ui.components.RowDivider
import com.kaisarnajar.secondbrain.ui.theme.AppType
import com.kaisarnajar.secondbrain.ui.theme.Hairline
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import com.kaisarnajar.secondbrain.ui.components.LocalDockInset
import com.kaisarnajar.secondbrain.ui.components.MarkdownText
import com.kaisarnajar.secondbrain.ui.components.ScreenHeader
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.viewmodel.AnswerPhase
import com.kaisarnajar.secondbrain.viewmodel.AskUiState
import com.kaisarnajar.secondbrain.viewmodel.AskViewModel
import com.kaisarnajar.secondbrain.viewmodel.ChatMessage

@Composable
fun AskScreen(
    onOpenModelSetup: () -> Unit,
    onOpenNote: (Long) -> Unit,
    viewModel: AskViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val modelReady by viewModel.modelReady.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val history by viewModel.history.collectAsState()
    val suggestions by viewModel.suggestions.collectAsState()
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val scope by viewModel.scope.collectAsState()
    var choosingScope by remember { mutableStateOf(false) }
    val scopeRequested by viewModel.scopeRequested.collectAsState()
    LaunchedEffect(scopeRequested) { if (scopeRequested != null) viewModel.takeScopeRequest() }

    // Voice questions: words appear in the box as you speak; you check them, then send.
    val context = LocalContext.current
    val voice = remember { VoiceInput(context) }
    val listening by voice.listening.collectAsState()
    val voiceLevel by voice.level.collectAsState()
    var voiceMessage by remember { mutableStateOf<String?>(null) }
    DisposableEffect(voice) { onDispose { voice.cancel() } }
    val startVoice = {
        val typed = input
        voice.start(
            onText = { spoken -> input = VoiceErrors.join(typed, spoken) },
            onError = { voiceMessage = it },
            language = viewModel.voiceLanguage.value,
            onDone = {
                // With auto-send on, the question goes as soon as you stop speaking.
                if (viewModel.voiceAutoSend.value && !viewModel.state.value.answering && input.isNotBlank()) {
                    viewModel.send(input)
                    input = ""
                }
            }
        )
    }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoice() else voiceMessage = "Voice input needs the microphone permission."
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .padding(bottom = LocalDockInset.current)
    ) {
        ScreenHeader(title = "Ask", eyebrow = "Answers from your notes") {
            if (history.isNotEmpty()) {
                IconButton(onClick = { showHistory = true }) {
                    Icon(Icons.Outlined.History, contentDescription = "Past chats")
                }
            }
            if (state.messages.isNotEmpty()) {
                IconButton(onClick = viewModel::newChat) {
                    Icon(Icons.Outlined.AddComment, contentDescription = "New chat")
                }
            }
        }

        Box(Modifier.weight(1f)) {
            when {
                !modelReady -> EmptyState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Set up AI to ask your notes",
                    message = "Ask runs Gemma right on this phone, so your notes never leave it. It's a one-time download.",
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    InkButton(onClick = onOpenModelSetup) { Text("Set up AI") }
                }
                state.messages.isEmpty() && scope != AskScope.All -> EmptyState(
                    icon = Icons.AutoMirrored.Outlined.Chat,
                    title = "Ask about ${scope.label}",
                    message = if (scope is AskScope.Note) "Answers come only from this note. Try “Sum this up” or “What should I do next?”"
                    else "Answers come only from the notes in ${scope.label}.",
                    modifier = Modifier.align(Alignment.Center)
                )
                state.messages.isEmpty() -> EmptyState(
                    icon = Icons.AutoMirrored.Outlined.Chat,
                    title = "Ask anything about your notes",
                    message = "Answers come only from what you've written, and point to the notes they used.",
                    // Scrolls on small screens, where the suggestions may not fit.
                    modifier = Modifier
                        .align(Alignment.Center)
                        .verticalScroll(rememberScrollState())
                ) {
                    Suggestions(suggestions) { question ->
                        viewModel.send(question)
                        keyboard?.hide()
                    }
                }
                else -> Messages(state, onOpenNote, viewModel::retryDespiteLowMemory)
            }
        }

        if (showHistory) {
            HistorySheet(
                chats = history,
                currentId = state.conversationId,
                onOpen = { viewModel.open(it); showHistory = false },
                onDelete = viewModel::delete,
                onDismiss = { showHistory = false }
            )
        }

        if (choosingScope) {
            val folders by viewModel.folders.collectAsState()
            val tags by viewModel.tags.collectAsState()
            AskScopeSheet(
                current = scope,
                folders = folders,
                tags = tags,
                onChoose = viewModel::setScope,
                onDismiss = { choosingScope = false }
            )
        }

        if (modelReady) {
            AskScopeBar(
                scope = scope,
                onChoose = { choosingScope = true },
                onClear = { viewModel.setScope(AskScope.All) },
                modifier = Modifier.padding(top = Spacing.xs)
            )
            voiceMessage?.let { VoiceMessage(it) }
            InputBar(
                text = input,
                onTextChange = { input = it; voiceMessage = null },
                answering = state.answering,
                onSend = {
                    voice.cancel()
                    viewModel.send(input)
                    input = ""
                    keyboard?.hide()
                },
                onStop = viewModel::stop,
                voiceAvailable = voice.available,
                listening = listening,
                voiceLevel = { voiceLevel },
                onMic = {
                    voiceMessage = null
                    if (hasMicPermission(context)) startVoice() else askMic.launch(Manifest.permission.RECORD_AUDIO)
                },
                onStopListening = voice::stop,
                placeholder = when (scope) {
                    AskScope.All -> "Ask about your notes"
                    is AskScope.Note -> "Ask about this note"
                    else -> "Ask about ${scope.label}"
                }
            )
        }
    }
}

@Composable
private fun Messages(state: AskUiState, onOpenNote: (Long) -> Unit, onTryAnyway: () -> Unit) {
    val listState = rememberLazyListState()
    val last = state.messages.lastOrNull()
    // Follow the answer as it's written.
    LaunchedEffect(state.messages.size, last?.text?.length, state.phase) {
        // A huge offset means "to the very end", so a long answer's newest line stays in view.
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex, Int.MAX_VALUE)
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = Spacing.screen, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        modifier = Modifier.fillMaxSize()
    ) {
        items(state.messages, key = { it.id }) { message ->
            if (message.fromUser) Question(message.text)
            else Answer(
                message, if (message.live) state.phase else null, state.readingNotes, onOpenNote,
                onTryAnyway = if (message.id == state.messages.last().id && !state.answering) onTryAnyway else null
            )
        }
    }
}

/** The question, set like a heading in a notebook. */
@Composable
private fun Question(text: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = Spacing.md)
            .semantics(mergeDescendants = true) { contentDescription = "You asked: $text" }
    ) {
        AiLabel("You asked")
        Spacer(Modifier.height(6.dp))
        Text(text, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun Answer(
    message: ChatMessage,
    phase: AnswerPhase?,
    readingNotes: Int,
    onOpenNote: (Long) -> Unit,
    onTryAnyway: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(6.dp))
            AiLabel(
                listOfNotNull("Gemma", "on device", message.seconds?.let { "%.1f s".format(it) }).joinToString(" · "),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.size(Spacing.sm))
        AnimatedContent(targetState = message.text.isEmpty() && phase != null, label = "answer") { waiting ->
            if (waiting) {
                PhaseLine(phase, readingNotes)
            } else {
                Column {
                    if (message.failed) {
                        Text(message.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                        if (message.lowMemory && onTryAnyway != null) {
                            OutlinedButton(
                                onClick = onTryAnyway,
                                shape = CircleShape,
                                modifier = Modifier.padding(top = Spacing.md)
                            ) { Text("Try anyway") }
                        }
                    } else {
                        val byNumber = remember(message.sources) { message.sources.associateBy { it.number } }
                        MarkdownText(
                            message.text,
                            citable = byNumber.keys,
                            onCitation = { n -> byNumber[n]?.let { onOpenNote(it.noteId) } },
                            bodyStyle = AppType.reading.copy(fontSize = 17.sp, lineHeight = 27.sp)
                        )
                        if (!message.live) SourceChips(message, onOpenNote)
                    }
                    if (message.stopped) {
                        Text(
                            "Stopped",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(top = Spacing.xs)
                        )
                    }
                }
            }
        }
    }
}

/** Starter questions; tapping one asks it. */
@Composable
private fun Suggestions(questions: List<String>, onAsk: (String) -> Unit) {
    if (questions.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = Spacing.md)) {
        Text("TRY ASKING", style = AppType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.sm))
        RowDivider()
        questions.forEach { question ->
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Ask") { onAsk(question) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.md)
                ) {
                    Text(
                        question,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp, lineHeight = 24.sp),
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = Spacing.md).size(18.dp)
                    )
                }
                RowDivider()
            }
        }
    }
}

/** Past chats: open one to read or continue it, or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    chats: List<ConversationSummary>,
    currentId: Long?,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    AppSheet(onDismiss) {
        Text(
            "Past chats",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.sm)
        )
        if (chats.isEmpty()) {
            Text(
                "No chats yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.xl)
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = Spacing.xxl)) {
            items(chats, key = { it.id }) { chat ->
                ListItem(
                    headlineContent = { Text(chat.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = {
                        val preview = chat.preview?.let { text ->
                            Citations.strip(Markdown.toPlainText(text)).lines()
                                .joinToString(" ") { it.trim().removePrefix("•").removePrefix("*").trim() }
                        }
                        Text(
                            listOfNotNull(DateLabels.relative(chat.updatedAt), preview?.takeIf { it.isNotBlank() }).joinToString(" · "),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = { onDelete(chat.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chat: ${chat.title}")
                        }
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = if (chat.id == currentId) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
                    ),
                    modifier = Modifier
                        .animateItem()
                        .clickable { onOpen(chat.id) }
                )
            }
        }
    }
}

/** The notes an answer cited, as numbered rows; tap one to open it. */
@Composable
private fun SourceChips(message: ChatMessage, onOpenNote: (Long) -> Unit) {
    val cited = remember(message.text, message.sources) {
        val used = Citations.used(message.text)
        message.sources.filter { it.number in used }.sortedBy { it.number }
    }
    if (cited.isEmpty()) return
    Column(Modifier.padding(top = Spacing.lg)) {
        Text("FROM YOUR NOTES", style = AppType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.xs))
        RowDivider()
        cited.forEach { source ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenNote(source.noteId) }
                    .semantics(mergeDescendants = true) { contentDescription = "Open note ${source.number}: ${source.title}" }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.md)
                ) {
                    AiLabel("[${source.number}]", Modifier.width(36.dp), color = MaterialTheme.colorScheme.primary)
                    Text(
                        source.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
                RowDivider()
            }
        }
    }
}

@Composable
private fun PhaseLine(phase: AnswerPhase?, readingNotes: Int) {
    val label = when (phase) {
        AnswerPhase.SEARCHING, null -> "Searching your notes…"
        AnswerPhase.READING -> if (readingNotes == 1) "Reading 1 note…" else "Reading $readingNotes notes…"
        AnswerPhase.WRITING -> "Writing…"
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 1.5.dp)
        Spacer(Modifier.width(Spacing.sm))
        AiLabel(label)
    }
}

/**
 * The stop button while listening, with rings that grow with the voice, so you can see
 * it hears you. The level is read only when drawing, so speaking doesn't recompose.
 */
@Composable
private fun ListeningButton(level: () -> Float, onClick: () -> Unit) {
    val smooth = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow(level).collect {
            smooth.animateTo(it, androidx.compose.animation.core.tween(Motion.SHORT))
        }
    }
    val ring = MaterialTheme.colorScheme.error
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(56.dp)
            .drawBehind {
                val v = smooth.value
                val base = size.minDimension / 2
                drawCircle(ring.copy(alpha = 0.16f), radius = base * (1f + 0.45f * v))
                drawCircle(ring.copy(alpha = 0.10f), radius = base * (1f + 0.9f * v))
            }
    ) {
        FilledIconButton(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            )
        ) {
            Icon(Icons.Filled.Mic, contentDescription = "Stop listening")
        }
    }
}

@Composable
private fun InputBar(
    text: String,
    onTextChange: (String) -> Unit,
    answering: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit,
    voiceAvailable: Boolean,
    listening: Boolean,
    voiceLevel: () -> Float,
    onMic: () -> Unit,
    onStopListening: () -> Unit,
    placeholder: String = "Ask about your notes"
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.md, vertical = Spacing.sm)
    ) {
        TextField(
            value = text,
            onValueChange = onTextChange,
            placeholder = { Text(if (listening) "Listening…" else placeholder) },
            maxLines = 5,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 56.dp)
                .border(Hairline, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(28.dp))
        )
        Spacer(Modifier.width(Spacing.sm))
        if (answering) {
            FilledIconButton(
                onClick = onStop,
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop answering")
            }
        } else if (listening) {
            ListeningButton(level = voiceLevel, onClick = onStopListening)
        } else if (text.isBlank() && voiceAvailable) {
            FilledIconButton(
                onClick = onMic,
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(Icons.Outlined.Mic, contentDescription = "Ask by voice")
            }
        } else {
            FilledIconButton(
                onClick = onSend,
                enabled = text.isNotBlank(),
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(Icons.Filled.ArrowUpward, contentDescription = "Ask")
            }
        }
    }
}

@Composable
private fun VoiceMessage(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg)
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

private fun hasMicPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
