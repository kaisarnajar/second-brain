package com.kaisarnajar.secondbrain.data

import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.llm.LlmEngine
import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.ConversationDao
import com.kaisarnajar.secondbrain.data.local.NoteDao
import com.kaisarnajar.secondbrain.search.Embedder
import javax.inject.Inject

/** Erases the user's data from the phone. Settings like the theme are kept. */
class DataEraser @Inject constructor(
    private val notes: NoteDao,
    private val chunks: ChunkDao,
    private val chats: ConversationDao,
    private val models: ModelManager,
    private val llm: LlmEngine,
    private val embedder: Embedder,
    private val attachments: AttachmentStore,
    private val folders: com.kaisarnajar.secondbrain.data.local.FolderDao
) {
    fun modelBytes(): Long = models.bytesUsed()

    suspend fun eraseAll(includingModels: Boolean) {
        chats.deleteAll()
        chunks.deleteAll()
        attachments.deleteAll()
        notes.deleteAll()
        folders.deleteAll()
        if (includingModels) {
            // Let go of loaded models before deleting their files.
            llm.release()
            embedder.release()
            ModelCatalog.all.forEach { models.delete(it) }
        }
    }
}
