package com.kaisarnajar.secondbrain.search

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.data.local.ChunkDao
import com.kaisarnajar.secondbrain.data.local.NoteDao
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class IndexStatus(
    /** EmbeddingGemma is on the phone. Without it there's no smart search. */
    val modelReady: Boolean,
    val running: Boolean,
    val done: Int,
    val total: Int,
    val indexedNotes: Int,
    val allNotes: Int
)

/** Keeps the search index up to date and reports how far along it is. */
@Singleton
class SearchIndex @Inject constructor(
    @ApplicationContext context: Context,
    private val notes: NoteDao,
    private val chunks: ChunkDao,
    private val embedder: Embedder,
    private val models: ModelManager
) {
    private val work = WorkManager.getInstance(context)

    /** Re-index whenever notes change or the embedding model arrives. Call once at app start. */
    @OptIn(FlowPreview::class)
    fun start(scope: CoroutineScope) {
        notes.getAllNotes()
            .map { list -> list.map { it.id to it.timestamp }.toSet() }
            .distinctUntilChanged()
            .drop(1) // The first value is the current state; checked below.
            .debounce(1_500)
            .onEach { requestIndexing() }
            .launchIn(scope)
        models.statuses
            .map { it[ModelCatalog.EMBEDDING_GEMMA.id]?.state == InstallState.INSTALLED }
            .distinctUntilChanged()
            .onEach { ready -> if (ready) requestIndexing() }
            .launchIn(scope)
    }

    fun requestIndexing() {
        val request = OneTimeWorkRequestBuilder<IndexingWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        // If indexing is running, run again after it so the latest edits are included.
        work.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Throws the index away and builds it again. */
    fun rebuild(scope: CoroutineScope) {
        scope.launch {
            chunks.deleteAll()
            requestIndexing()
        }
    }

    val status: Flow<IndexStatus> = combine(
        work.getWorkInfosForUniqueWorkFlow(WORK_NAME),
        chunks.observeIndexedNoteCount(embedder.modelId),
        notes.getAllNotes().map { it.size },
        models.statuses.map { it[ModelCatalog.EMBEDDING_GEMMA.id]?.state == InstallState.INSTALLED }
    ) { infos, indexed, all, ready ->
        val running = infos.firstOrNull { it.state == WorkInfo.State.RUNNING }
        IndexStatus(
            modelReady = ready,
            running = running != null,
            done = running?.progress?.getInt(IndexingWorker.KEY_DONE, 0) ?: 0,
            total = running?.progress?.getInt(IndexingWorker.KEY_TOTAL, 0) ?: 0,
            indexedNotes = indexed.coerceAtMost(all),
            allNotes = all
        )
    }

    private companion object {
        const val WORK_NAME = "index-notes"
    }
}
