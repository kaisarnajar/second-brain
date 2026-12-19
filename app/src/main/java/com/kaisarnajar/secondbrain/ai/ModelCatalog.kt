package com.kaisarnajar.secondbrain.ai

/** What a model is used for in the app. */
enum class ModelRole { CHAT, EMBEDDING }

/** One file a model needs, as published on Hugging Face. */
data class ModelFile(
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val sha256: String
)

/**
 * A model the app knows how to run.
 *
 * @param minRamGb smallest phone (total RAM) it runs well on.
 * @param gated true when Hugging Face asks you to accept the license first. Those files
 *   can't be downloaded inside the app; you download them yourself and import them.
 */
data class ModelInfo(
    val id: String,
    val name: String,
    val description: String,
    val role: ModelRole,
    val files: List<ModelFile>,
    val minRamGb: Int,
    val gated: Boolean,
    val licenseUrl: String,
    val pageUrl: String
) {
    val sizeBytes: Long get() = files.sumOf { it.sizeBytes }
}

object ModelCatalog {

    private const val HF = "https://huggingface.co"
    private fun hfFile(repo: String, file: String) = "$HF/$repo/resolve/main/$file"

    val GEMMA_4_E2B = ModelInfo(
        id = "gemma-4-e2b",
        name = "Gemma 4 E2B",
        description = "Recommended. Fast answers on phones with 6 GB of RAM or more.",
        role = ModelRole.CHAT,
        files = listOf(
            ModelFile(
                fileName = "gemma-4-E2B-it.litertlm",
                url = hfFile("litert-community/gemma-4-E2B-it-litert-lm", "gemma-4-E2B-it.litertlm"),
                sizeBytes = 2_481_831_936,
                sha256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
            )
        ),
        minRamGb = 6,
        gated = false,
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        pageUrl = "$HF/litert-community/gemma-4-E2B-it-litert-lm"
    )

    val GEMMA_4_E4B = ModelInfo(
        id = "gemma-4-e4b",
        name = "Gemma 4 E4B",
        description = "Better answers, slower. For phones with 12 GB of RAM.",
        role = ModelRole.CHAT,
        files = listOf(
            ModelFile(
                fileName = "gemma-4-E4B-it.litertlm",
                url = hfFile("litert-community/gemma-4-E4B-it-litert-lm", "gemma-4-E4B-it.litertlm"),
                sizeBytes = 3_486_040_064,
                sha256 = "5fe10535721076d52470ace26f54952b1648fbbaf5e56f707e5432a74dc5bd1d"
            )
        ),
        minRamGb = 12,
        gated = false,
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        pageUrl = "$HF/litert-community/gemma-4-E4B-it-litert-lm"
    )

    val GEMMA_3_1B = ModelInfo(
        id = "gemma-3-1b",
        name = "Gemma 3 1B",
        description = "Small and quick, for phones with 4 GB of RAM. Shorter, simpler answers.",
        role = ModelRole.CHAT,
        files = listOf(
            ModelFile(
                fileName = "gemma3-1b-it-int4.litertlm",
                url = hfFile("litert-community/Gemma3-1B-IT", "gemma3-1b-it-int4.litertlm"),
                sizeBytes = 584_417_280,
                sha256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be"
            )
        ),
        minRamGb = 4,
        gated = true,
        licenseUrl = "https://ai.google.dev/gemma/terms",
        pageUrl = "$HF/litert-community/Gemma3-1B-IT"
    )

    /** Open (Apache 2.0), one file, runs on LiteRT-LM like the chat models. */
    val EMBEDDING_GEMMA = ModelInfo(
        id = "embeddinggemma-2-text-270m",
        name = "EmbeddingGemma 2",
        description = "Understands what your notes mean, so search and Ask find the right ones.",
        role = ModelRole.EMBEDDING,
        files = listOf(
            ModelFile(
                fileName = "embeddinggemma-2-text-270m.litertlm",
                url = hfFile("litert-community/embeddinggemma-2-text-270m-litert-lm", "embeddinggemma-2-text-270m.litertlm"),
                sizeBytes = 164_626_432,
                sha256 = "2d079ee2f6f066b1f368e8d7c819f55214eaef1d0513b312321901f30ab286fb"
            )
        ),
        minRamGb = 3,
        gated = false,
        licenseUrl = "https://www.apache.org/licenses/LICENSE-2.0",
        pageUrl = "$HF/litert-community/embeddinggemma-2-text-270m-litert-lm"
    )

    val all: List<ModelInfo> = listOf(GEMMA_4_E2B, GEMMA_4_E4B, GEMMA_3_1B, EMBEDDING_GEMMA)
    val chatModels: List<ModelInfo> get() = all.filter { it.role == ModelRole.CHAT }

    fun byId(id: String): ModelInfo? = all.firstOrNull { it.id == id }

    /** The best chat model for a phone with [totalRamGb] of memory, largest that fits first. */
    fun recommendedChatModel(totalRamGb: Double): ModelInfo =
        chatModels.filter { it.minRamGb <= totalRamGb + 0.5 }.maxByOrNull { it.minRamGb } ?: GEMMA_3_1B

    /** The everyday pick: E2B unless the phone is too small, even when E4B would fit. */
    fun defaultChatModel(totalRamGb: Double): ModelInfo =
        if (totalRamGb + 0.5 >= GEMMA_4_E2B.minRamGb) GEMMA_4_E2B else GEMMA_3_1B
}
