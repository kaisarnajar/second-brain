package com.kaisarnajar.secondbrain.search

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** EmbeddingGemma 2 on LiteRT-LM, loaded on first use. */
@Singleton
class GemmaEmbedder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelManager
) : Embedder {

    private val model = ModelCatalog.EMBEDDING_GEMMA
    override val modelId: String = "${model.id}/$DIMENSIONS"

    private val lock = Mutex()
    private var engine: EmbeddingEngine? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var idleUnload: Job? = null

    override fun isAvailable(): Boolean = models.isInstalled(model)

    override suspend fun embedDocuments(docs: List<DocText>): List<FloatArray> =
        docs.map { embed(EmbeddingPrompts.document(it)) }

    override suspend fun embedQuery(query: String): FloatArray = embed(EmbeddingPrompts.query(query))

    private suspend fun embed(text: String): FloatArray = withContext(Dispatchers.Default) {
        lock.withLock {
            val response = engine().computeEmbedding(
                listOf(InputData.Text(text)),
                EmbeddingOptions(normalize = true, outputSize = DIMENSIONS)
            )
            response.embedding
        }.also { unloadWhenIdle() }
    }

    /** The model takes ~300 MB: let it go a minute after the last search. */
    private fun unloadWhenIdle() {
        idleUnload?.cancel()
        idleUnload = scope.launch {
            delay(IDLE_UNLOAD_MS)
            release()
        }
    }

    private fun engine(): EmbeddingEngine {
        engine?.let { return it }
        check(isAvailable()) { "${model.name} isn't on this phone yet" }
        val path = models.fileFor(model, model.files.single()).path
        val started = System.currentTimeMillis()
        val created = EmbeddingEngine(
            EmbeddingEngineConfig(
                modelPath = path,
                backend = Backend.CPU(),
                cacheDir = context.cacheDir.path,
                maxInputLength = MAX_TOKENS
            )
        )
        created.initialize()
        Log.i(TAG, "Loaded ${model.name} in ${System.currentTimeMillis() - started} ms")
        engine = created
        return created
    }

    override suspend fun release() {
        lock.withLock {
            engine?.close()
            engine = null
        }
    }

    companion object {
        private const val TAG = "GemmaEmbedder"
        /** 256 values keep each section's vector at 1 KB with little loss in quality. */
        const val DIMENSIONS = 256
        /** Sections are ~300 tokens; 512 leaves room for the title and prefix. */
        const val MAX_TOKENS = 512
        private const val IDLE_UNLOAD_MS = 60_000L
    }
}
