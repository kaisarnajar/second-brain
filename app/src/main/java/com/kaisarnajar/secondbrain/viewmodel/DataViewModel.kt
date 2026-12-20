package com.kaisarnajar.secondbrain.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.data.AttachmentStore
import com.kaisarnajar.secondbrain.data.backup.NoteBackup
import com.kaisarnajar.secondbrain.data.repository.ImportRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.io.File
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.data.local.FolderDao
import com.kaisarnajar.secondbrain.data.local.FolderEntity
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
    private val eraser: DataEraser,
    private val attachments: AttachmentStore,
    private val folders: FolderDao
) : ViewModel() {

    /** Space the originals kept with notes take, to show when choosing what to back up. */
    val originalsBytes: StateFlow<Long> = attachments.observeTotalBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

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

    /** Writes every note to [uri]; with [withOriginals], the files kept with them too. */
    fun backUp(uri: Uri, withOriginals: Boolean) = run {
        val all = notes.allNotesOnce()
        val byNote = if (withOriginals) attachments.all().groupBy { it.noteId } else emptyMap()
        val folderNames = folders.all().associate { it.id to it.name }
        withContext(Dispatchers.IO) {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { out ->
                NoteBackup.write(all, out, folderOf = { folderNames[it.folderId] }) { note ->
                    byNote[note.id].orEmpty().map { NoteBackup.Original(it.fileName, attachments.fileOf(it)) { attachments.openStream(it) } }
                        .filter { it.file.exists() }
                }
            }
        }
        val files = byNote.values.sumOf { it.size }
        buildString {
            append(if (all.size == 1) "Backed up 1 note" else "Backed up ${all.size} notes")
            if (files > 0) append(if (files == 1) " and 1 original" else " and $files originals")
        }
    }

    /** Adds the backup's notes; notes already here (same title and text) are skipped. */
    fun restore(uri: Uri) = run {
        val temp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            restoreFrom(uri, temp)
        } finally {
            withContext(Dispatchers.IO) { temp.deleteRecursively() }
        }
    }

    private suspend fun restoreFrom(uri: Uri, temp: File): String {
        val found = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)!!.use { NoteBackup.readWithOriginals(it, temp) }
        }
        if (found.isEmpty()) return "No notes found in that file"
        val existing = notes.allNotesOnce().map { it.title to it.content }.toSet()
        val fresh = found.filter { (it.note.title to it.note.content) !in existing }
        fresh.forEach { restored ->
            val folderId = restored.folder?.let { name ->
                (folders.byName(name) ?: FolderEntity(name = name).let { it.copy(id = folders.insert(it)) }).id
            }
            val id = notes.insertNote(restored.note.copy(folderId = folderId))
            restored.originals.forEach { attachments.addFile(id, it.file, it.name, ImportRepository.mimeFor(it.name)) }
        }
        val skipped = found.size - fresh.size
        return buildString {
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
