package com.kaisarnajar.secondbrain.search

/** A note section to embed: its note's title and the section text. */
data class DocText(val title: String, val text: String)

/** Turns text into vectors whose closeness reflects closeness in meaning. */
interface Embedder {
    /** Stored with each vector, so changing models re-indexes everything. */
    val modelId: String

    /** False until the embedding model is on the phone. */
    fun isAvailable(): Boolean

    suspend fun embedDocuments(docs: List<DocText>): List<FloatArray>

    suspend fun embedQuery(query: String): FloatArray

    /** Frees the model's memory; it loads again on next use. */
    suspend fun release() {}
}

/** EmbeddingGemma's input formats: documents and queries get different prefixes. */
object EmbeddingPrompts {
    fun document(doc: DocText): String =
        "title: ${doc.title.ifBlank { "none" }} | text: ${doc.text}"

    fun query(query: String): String = "task: search result | query: $query"
}
