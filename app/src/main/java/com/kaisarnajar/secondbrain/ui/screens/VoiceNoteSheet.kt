package com.kaisarnajar.secondbrain.ui.screens

import android.Manifest
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kaisarnajar.secondbrain.ui.components.AiLabel
import com.kaisarnajar.secondbrain.ui.components.AppSheet
import com.kaisarnajar.secondbrain.ui.components.InkButton
import com.kaisarnajar.secondbrain.ui.theme.Motion
import com.kaisarnajar.secondbrain.ui.theme.Spacing
import com.kaisarnajar.secondbrain.voice.Transcriber
import com.kaisarnajar.secondbrain.voice.VoiceRecorder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Records a voice note: the words appear as you speak (on the phone, no internet), and
 * Stop and save keeps both the words, as a note, and the recording, with the note.
 * Open only with the microphone permission. Android 13+.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@RequiresPermission(Manifest.permission.RECORD_AUDIO)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceNoteSheet(
    language: String,
    onSave: suspend (text: String, pcm: File, recordedAt: Long) -> Long,
    onSaved: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var problem by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        // A swipe mustn't throw away a recording; Cancel does that.
        confirmValueChange = { it != SheetValue.Hidden }
    )

    val session = remember {
        val (read, write) = ParcelFileDescriptor.createPipe()
        val pcm = File(context.cacheDir, "voice-note-${System.currentTimeMillis()}.pcm")
        Session(
            pcm = pcm,
            recorder = VoiceRecorder(pcm, ParcelFileDescriptor.AutoCloseOutputStream(write)),
            transcriber = Transcriber(context),
            read = read,
            startedAt = System.currentTimeMillis()
        )
    }
    val millis by session.recorder.millis.collectAsState()

    DisposableEffect(session) {
        session.transcriber.start(
            session.read, language,
            onText = { text = it },
            onDone = { session.finalText.complete(it) },
            onError = { problem = "$it The recording is still being kept."; session.finalText.complete("") }
        )
        runCatching { session.recorder.start() }.onFailure {
            problem = "Couldn't use the microphone."
        }
        onDispose {
            if (!session.saved) {
                session.transcriber.cancel()
                Thread { session.recorder.stop(); session.pcm.delete() }.start()
            }
        }
    }

    fun stopAndSave() {
        if (saving) return
        saving = true
        scope.launch {
            withContext(Dispatchers.IO) { session.recorder.stop() }
            // The last words arrive once the recognizer hears the sound end.
            val words = withTimeoutOrNull(10_000) { session.finalText.await() } ?: text
            session.saved = true
            val id = onSave(words.ifBlank { text }, session.pcm, session.startedAt)
            onSaved(id)
        }
    }

    AppSheet(onDismiss = onDismiss, sheetState = sheetState) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen)
                .padding(bottom = Spacing.xl)
        ) {
            AiLabel(if (saving) "Saving · on device" else "Recording · ${clock(millis)}")
            Spacer(Modifier.size(Spacing.lg))
            LevelMic(level = session.recorder.level, active = !saving)
            Spacer(Modifier.size(Spacing.lg))
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 220.dp)
                    .verticalScroll(rememberScrollState(), reverseScrolling = true)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            ) {
                Text(
                    text.ifBlank { "Start speaking. Your words appear here." },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (text.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
            }
            problem?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm)
                )
            }
            Spacer(Modifier.size(Spacing.lg))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") }
                Spacer(Modifier.width(Spacing.sm))
                InkButton(onClick = ::stopAndSave, enabled = !saving) {
                    if (saving) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onSecondary)
                    } else {
                        Text("Stop and save")
                    }
                }
            }
        }
    }
}

private class Session(
    val pcm: File,
    val recorder: VoiceRecorder,
    val transcriber: Transcriber,
    val read: ParcelFileDescriptor,
    val startedAt: Long
) {
    val finalText = CompletableDeferred<String>()
    @Volatile var saved = false
}

/** A mic with rings that grow with the voice; the level is read only when drawing. */
@Composable
private fun LevelMic(level: kotlinx.coroutines.flow.StateFlow<Float>, active: Boolean) {
    val smooth = remember { Animatable(0f) }
    LaunchedEffect(level) { level.collect { smooth.animateTo(it, tween(Motion.SHORT)) } }
    val ring = MaterialTheme.colorScheme.primary
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .size(84.dp)
            .drawBehind {
                val v = if (active) smooth.value else 0f
                val base = size.minDimension / 2
                drawCircle(ring.copy(alpha = 0.18f), radius = base * (1f + 0.35f * v))
                drawCircle(ring.copy(alpha = 0.09f), radius = base * (1f + 0.7f * v))
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(36.dp))
        }
    }
}

/** 75 000 ms → "1:15". */
private fun clock(millis: Long): String {
    val s = millis / 1000
    return "%d:%02d".format(s / 60, s % 60)
}
