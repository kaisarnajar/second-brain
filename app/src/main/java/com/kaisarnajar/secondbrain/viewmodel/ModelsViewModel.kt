package com.kaisarnajar.secondbrain.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelImporter
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.ModelRole
import com.kaisarnajar.secondbrain.ai.ModelStatus
import com.kaisarnajar.secondbrain.ai.download.DownloadState
import com.kaisarnajar.secondbrain.ai.download.ModelDownloads
import com.kaisarnajar.secondbrain.data.AttachmentStore
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.kaisarnajar.secondbrain.search.IndexStatus
import com.kaisarnajar.secondbrain.search.SearchIndex
import javax.inject.Inject

data class ModelRow(
    val model: ModelInfo,
    val status: ModelStatus,
    val download: DownloadState,
    val inUse: Boolean,
    val recommended: Boolean,
    val fitsInRam: Boolean
) {
    val installed: Boolean get() = status.state == InstallState.INSTALLED
}

data class ModelsState(
    val chat: List<ModelRow>,
    val embedding: List<ModelRow>,
    val bytesUsed: Long,
    val freeBytes: Long,
    /** Space taken by originals kept with notes. */
    val originalsBytes: Long = 0
)

/** A file being copied in, as a share of its size. */
data class ModelImportProgress(val name: String, val fraction: Float, val checking: Boolean)

@HiltViewModel
class ModelsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelManager,
    private val downloads: ModelDownloads,
    private val importer: ModelImporter,
    private val settings: SettingsRepository,
    private val searchIndex: SearchIndex,
    attachments: AttachmentStore
) : ViewModel() {

    val indexStatus: StateFlow<IndexStatus?> = searchIndex.status
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun rebuildIndex() {
        searchIndex.rebuild(viewModelScope)
        viewModelScope.launch { _messages.send("Rebuilding the search index") }
    }

    private val recommendedId = ModelCatalog.defaultChatModel(models.totalRamGb).id

    private val downloadStates = combine(ModelCatalog.all.map { downloads.state(it) }) { it.toList() }

    val state: StateFlow<ModelsState> = combine(
        models.statuses, downloadStates, settings.chatModelId, attachments.observeTotalBytes()
    ) { statuses, downloadList, chatId, originals ->
        val active = models.activeChatModel(chatId, statuses)
        val rows = ModelCatalog.all.mapIndexed { i, m ->
            ModelRow(
                model = m,
                status = statuses.getValue(m.id),
                download = downloadList[i],
                inUse = m == active,
                recommended = m.id == recommendedId,
                fitsInRam = models.fitsInRam(m)
            )
        }
        ModelsState(
            chat = rows.filter { it.model.role == ModelRole.CHAT },
            embedding = rows.filter { it.model.role == ModelRole.EMBEDDING },
            bytesUsed = statuses.values.sumOf { it.bytesOnDisk },
            freeBytes = models.freeBytes(),
            originalsBytes = originals
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), snapshot())

    private fun snapshot(): ModelsState {
        val rows = ModelCatalog.all.map {
            ModelRow(it, models.status(it), DownloadState.Idle, false, it.id == recommendedId, models.fitsInRam(it))
        }
        return ModelsState(
            rows.filter { it.model.role == ModelRole.CHAT },
            rows.filter { it.model.role == ModelRole.EMBEDDING },
            models.bytesUsed(),
            models.freeBytes()
        )
    }

    private val _importProgress = MutableStateFlow<ModelImportProgress?>(null)
    val importProgress: StateFlow<ModelImportProgress?> = _importProgress.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun use(model: ModelInfo) {
        viewModelScope.launch { settings.setChatModelId(model.id) }
    }

    fun delete(model: ModelInfo) {
        downloads.pause(model)
        viewModelScope.launch {
            withContext(Dispatchers.IO) { models.delete(model) }
            _messages.send("Deleted ${model.name}")
        }
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val touched = mutableSetOf<ModelInfo>()
            for (uri in uris) {
                val (name, size) = describe(uri)
                val label = name ?: "File"
                _importProgress.value = ModelImportProgress(label, 0f, checking = false)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        importer.import(
                            name = name,
                            size = size,
                            open = { context.contentResolver.openInputStream(uri) ?: error("Can't open $label") },
                            onProgress = { copied ->
                                val total = size ?: importer.match(name, null)?.second?.sizeBytes ?: 0L
                                val fraction = if (total > 0) (copied.toDouble() / total).toFloat() else 0f
                                _importProgress.value = ModelImportProgress(label, fraction, checking = fraction >= 1f)
                            }
                        )
                    }
                }
                val message = outcome.fold(
                    onSuccess = { result ->
                        when (result) {
                            is ModelImporter.Outcome.Imported -> { touched += result.model; null }
                            ModelImporter.Outcome.NotAModelFile -> "$label isn't a model file Second Brain knows"
                            is ModelImporter.Outcome.Damaged ->
                                "$label didn't match the file published on Hugging Face. Download it again."
                        }
                    },
                    onFailure = { "Couldn't import $label: ${it.message}" }
                )
                message?.let { _messages.send(it) }
            }
            _importProgress.value = null
            for (model in touched) {
                val missing = model.files.filter { !models.fileFor(model, it).isFile }
                _messages.send(
                    if (missing.isEmpty()) "${model.name} is ready"
                    else "${model.name} still needs ${missing.joinToString { it.fileName }}"
                )
            }
        }
    }

    private fun describe(uri: Uri): Pair<String?, Long?> =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { c ->
                if (!c.moveToFirst()) return@use null
                val name = c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { c.getString(it) }
                val size = c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { c.getLong(it) }
                name to size
            } ?: (uri.lastPathSegment to null)
}
