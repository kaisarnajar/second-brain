package com.kaisarnajar.secondbrain.ai

import com.kaisarnajar.secondbrain.ai.download.FileDownloader
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copies a model file the user downloaded themselves (for example a license-gated one from
 * Hugging Face) into the app. The file is recognised by its name, or by its exact size if it
 * was renamed, and must match the published checksum.
 */
@Singleton
class ModelImporter @Inject constructor(private val manager: ModelManager) {

    sealed interface Outcome {
        data class Imported(val model: ModelInfo, val file: ModelFile) : Outcome
        data object NotAModelFile : Outcome
        data class Damaged(val model: ModelInfo, val file: ModelFile) : Outcome
    }

    fun match(name: String?, size: Long?): Pair<ModelInfo, ModelFile>? {
        val all = ModelCatalog.all.flatMap { m -> m.files.map { m to it } }
        return all.firstOrNull { (_, f) -> name != null && f.fileName.equals(name, ignoreCase = true) }
            ?: all.firstOrNull { (_, f) -> size != null && f.sizeBytes == size }
    }

    /**
     * @param open opens the picked file; called once.
     * @param onProgress bytes copied so far.
     */
    suspend fun import(
        name: String?,
        size: Long?,
        open: () -> InputStream,
        onProgress: (Long) -> Unit = {}
    ): Outcome {
        val (model, file) = match(name, size) ?: return Outcome.NotAModelFile
        val part = manager.partFileFor(model, file)
        val dest = manager.fileFor(model, file)
        part.parentFile?.mkdirs()
        try {
            open().use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(1024 * 1024)
                    var copied = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        copied += n
                        onProgress(copied)
                    }
                }
            }
            if (part.length() != file.sizeBytes ||
                !FileDownloader.sha256(part).equals(file.sha256, ignoreCase = true)
            ) {
                part.delete()
                return Outcome.Damaged(model, file)
            }
            dest.delete()
            part.renameTo(dest)
            return Outcome.Imported(model, file)
        } catch (e: Exception) {
            part.delete()
            throw e
        } finally {
            manager.refresh()
        }
    }
}
