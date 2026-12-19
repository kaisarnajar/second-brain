package com.kaisarnajar.secondbrain.ai

/**
 * Whether there's room in memory to load a chat model right now.
 *
 * A loaded model takes about 0.9 times its file size (Gemma 4 E2B: 2.5 GB file, about 2.2 GB in
 * memory on a Galaxy A56). Loading without that much free makes Android close other apps or
 * stop Second Brain mid-answer, so the app asks first instead.
 */
object MemoryCheck {
    private const val MODEL_SHARE = 0.9

    fun neededBytes(model: ModelInfo): Long = (model.sizeBytes * MODEL_SHARE).toLong()

    fun hasRoom(model: ModelInfo, availableBytes: Long): Boolean = availableBytes >= neededBytes(model)
}
