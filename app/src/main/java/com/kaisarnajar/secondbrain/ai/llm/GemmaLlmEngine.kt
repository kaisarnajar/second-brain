package com.kaisarnajar.secondbrain.ai.llm

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.DeviceInfo
import com.kaisarnajar.secondbrain.ai.MemoryCheck
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gemma on LiteRT-LM. Loads the chosen chat model on first use, trying the GPU first and
 * falling back to the CPU, and lets it go after a few idle minutes.
 */
@Singleton
class GemmaLlmEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val models: ModelManager,
    private val settings: SettingsRepository,
    private val device: DeviceInfo
) : LlmEngine {

    private class Loaded(val model: ModelInfo, val engine: Engine, val backend: String)

    /** One answer at a time: the model can't run two. */
    private val lock = Mutex()
    private var loaded: Loaded? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var idleUnload: Job? = null
    @Volatile private var skipMemoryCheck = false

    /** "GPU" or "CPU" once loaded; shown in Settings and logs. */
    @Volatile var backendInUse: String? = null
        private set

    override fun isAvailable(): Boolean = models.activeChatModel(null) != null

    override fun generate(system: String, prompt: String, history: List<ChatTurn>, style: Style): Flow<String> = flow {
        lock.withLock {
            idleUnload?.cancel()
            val engine = engineFor(models.activeChatModel(settings.chatModelId.first()) ?: throw NoChatModelException())
            val conversation = engine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(system),
                    initialMessages = history.map { if (it.fromUser) Message.user(it.text) else Message.model(it.text) },
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = style.temperature, seed = 0)
                )
            )
            try {
                conversation.sendMessageAsync(prompt).collect { message ->
                    val text = message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                    if (text.isNotEmpty()) emit(text)
                }
            } finally {
                // Stops the model if the collector was cancelled mid-answer.
                runCatching { conversation.cancelProcess() }
                conversation.close()
                unloadWhenIdle()
            }
        }
    }.flowOn(Dispatchers.Default)

    override fun allowLowMemoryOnce() {
        skipMemoryCheck = true
    }

    private fun engineFor(model: ModelInfo): Engine {
        loaded?.let { if (it.model == model) return it.engine else it.engine.close() }
        loaded = null
        val free = device.availableRamBytes()
        if (!skipMemoryCheck && !MemoryCheck.hasRoom(model, free)) {
            Log.w(TAG, "Not loading ${model.name}: $free bytes free, ${MemoryCheck.neededBytes(model)} needed")
            throw LowMemoryException(model.name, free, MemoryCheck.neededBytes(model))
        }
        skipMemoryCheck = false
        val path = models.fileFor(model, model.files.single()).path
        val started = System.currentTimeMillis()
        val (engine, backend) = try {
            start(path, Backend.GPU()) to "GPU"
        } catch (e: Exception) {
            Log.w(TAG, "GPU not available, using the CPU: ${e.message}")
            start(path, Backend.CPU()) to "CPU"
        }
        Log.i(TAG, "Loaded ${model.name} on $backend in ${System.currentTimeMillis() - started} ms")
        loaded = Loaded(model, engine, backend)
        backendInUse = backend
        return engine
    }

    private fun start(path: String, backend: Backend): Engine =
        Engine(EngineConfig(modelPath = path, backend = backend, maxNumTokens = MAX_TOKENS, cacheDir = context.cacheDir.path))
            .also { it.initialize() }

    private fun unloadWhenIdle() {
        idleUnload?.cancel()
        idleUnload = scope.launch {
            delay(IDLE_UNLOAD_MS)
            release()
        }
    }

    override suspend fun release() {
        lock.withLock {
            loaded?.engine?.close()
            loaded = null
        }
    }

    companion object {
        private const val TAG = "GemmaLlmEngine"
        /** Prompt plus answer. Enough for a question, 6 note sections and a full reply. */
        const val MAX_TOKENS = 4096
        /** Loading takes a few seconds, so keep the model around between questions. */
        private const val IDLE_UNLOAD_MS = 3 * 60_000L
    }
}
