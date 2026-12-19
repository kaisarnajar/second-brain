package com.kaisarnajar.secondbrain.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

enum class InstallState { MISSING, PARTIAL, INSTALLED }

data class ModelStatus(
    val model: ModelInfo,
    val state: InstallState,
    /** Bytes already on the phone, finished files and partial downloads together. */
    val bytesOnDisk: Long
) {
    val bytesRemaining: Long get() = (model.sizeBytes - bytesOnDisk).coerceAtLeast(0)
}

/**
 * Knows where model files live and which models are ready.
 *
 * Every model gets its own folder under [modelsRoot] (app-private storage, removed with the app).
 * A file still downloading or being imported is kept as `name.part` and renamed when complete,
 * so a finished file name always means a complete file.
 */
class ModelManager(
    private val modelsRoot: File,
    private val device: DeviceInfo,
    private val catalog: List<ModelInfo> = ModelCatalog.all
) {
    private val _statuses = MutableStateFlow(scan())
    val statuses: StateFlow<Map<String, ModelStatus>> = _statuses.asStateFlow()

    fun dirFor(model: ModelInfo): File = File(modelsRoot, model.id)
    fun fileFor(model: ModelInfo, file: ModelFile): File = File(dirFor(model), file.fileName)
    fun partFileFor(model: ModelInfo, file: ModelFile): File = File(dirFor(model), file.fileName + PART_SUFFIX)

    fun status(model: ModelInfo): ModelStatus {
        var onDisk = 0L
        var complete = 0
        model.files.forEach { f ->
            val done = fileFor(model, f)
            val part = partFileFor(model, f)
            when {
                done.isFile && done.length() == f.sizeBytes -> { complete++; onDisk += f.sizeBytes }
                part.isFile -> onDisk += part.length()
            }
        }
        val state = when {
            complete == model.files.size -> InstallState.INSTALLED
            onDisk > 0 -> InstallState.PARTIAL
            else -> InstallState.MISSING
        }
        return ModelStatus(model, state, onDisk)
    }

    fun isInstalled(model: ModelInfo): Boolean = status(model).state == InstallState.INSTALLED

    /** Re-reads the disk; call after a download, import or delete. */
    fun refresh() {
        _statuses.value = scan()
    }

    val totalRamGb: Double get() = device.totalRamGb
    fun freeBytes(): Long = device.freeBytes(modelsRoot)

    /** Room for the rest of [model], keeping [SPACE_MARGIN_BYTES] free for the phone. */
    fun hasSpaceFor(model: ModelInfo): Boolean =
        freeBytes() - status(model).bytesRemaining >= SPACE_MARGIN_BYTES

    fun fitsInRam(model: ModelInfo): Boolean = totalRamGb + 0.5 >= model.minRamGb

    /** Removes the model's files, finished or partial. */
    fun delete(model: ModelInfo) {
        dirFor(model).deleteRecursively()
        refresh()
    }

    /**
     * The chat model to answer with: the one picked in Settings if it's on the phone,
     * else this phone's default if it's there, else any installed chat model.
     */
    fun activeChatModel(preferredId: String?, statuses: Map<String, ModelStatus> = _statuses.value): ModelInfo? {
        fun ready(m: ModelInfo?) = m?.takeIf { statuses[it.id]?.state == InstallState.INSTALLED }
        val chat = catalog.filter { it.role == ModelRole.CHAT }
        return ready(chat.firstOrNull { it.id == preferredId })
            ?: ready(chat.firstOrNull { it.id == ModelCatalog.defaultChatModel(totalRamGb).id })
            ?: chat.firstOrNull { statuses[it.id]?.state == InstallState.INSTALLED }
    }

    /** Bytes used by all models together. */
    fun bytesUsed(): Long = _statuses.value.values.sumOf { it.bytesOnDisk }

    private fun scan(): Map<String, ModelStatus> = catalog.associate { it.id to status(it) }

    companion object {
        const val PART_SUFFIX = ".part"
        const val SPACE_MARGIN_BYTES: Long = 500L * 1024 * 1024
    }
}
