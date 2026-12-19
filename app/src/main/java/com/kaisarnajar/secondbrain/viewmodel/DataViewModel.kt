package com.kaisarnajar.secondbrain.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.data.backup.NoteBackup
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.DataEraser
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** Backing up, restoring and erasing the user's notes. */
@HiltViewModel
class DataViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val notes: NoteDao,
    private val eraser: DataEraser
) : ViewModel() {

    val modelBytes: Long get() = eraser.modelBytes()

    /** Deletes every note and chat; with [models], the AI models too. */
    fun eraseAll(models: Boolean) = run {
        eraser.eraseAll(models)
        if (models) "Erased all notes, chats and AI models" else "Erased all notes and chats"
    }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun suggestedBackupName(): String =
        "second-brain-backup-" + SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) + ".zip"

    fun backUp(uri: Uri) = run {
        val all = notes.allNotesOnce()
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { NoteBackup.write(all, it) }
        }
        if (all.size == 1) "Backed up 1 note" else "Backed up ${all.size} notes"
    }

    /** Adds the backup's notes; notes already here (same title and text) are skipped. */
    fun restore(uri: Uri) = run {
        val found = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)!!.use { NoteBackup.read(it) }
        }
        if (found.isEmpty()) return@run "No notes found in that file"
        val existing = notes.allNotesOnce().map { it.title to it.content }.toSet()
        val fresh = found.filter { (it.title to it.content) !in existing }
        fresh.forEach { notes.insertNote(it) }
        val skipped = found.size - fresh.size
        buildString {
            append(if (fresh.size == 1) "Restored 1 note" else "Restored ${fresh.size} notes")
            if (skipped > 0) append(" · $skipped already here")
        }
    }

    private fun run(block: suspend () -> String) {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            val message = try {
                block()
            } catch (e: Exception) {
                "That didn't work: ${e.message ?: "unknown error"}"
            }
            _busy.value = false
            _messages.send(message)
        }
    }
}
