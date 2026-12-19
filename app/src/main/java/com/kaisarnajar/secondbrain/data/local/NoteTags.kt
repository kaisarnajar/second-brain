package com.kaisarnajar.secondbrain.data.local

/**
 * Tags are stored in one text column as ",work,ideas," so a single tag can be matched
 * with LIKE '%,work,%'. Tags are trimmed, lower-cased, de-duplicated and may not contain commas.
 */
object NoteTags {

    fun normalize(tag: String): String =
        tag.trim().trimStart('#').replace(",", " ").replace(Regex("\\s+"), "-").lowercase()

    fun encode(tags: Collection<String>): String {
        val clean = tags.map(::normalize).filter { it.isNotEmpty() }.distinct()
        return if (clean.isEmpty()) "" else clean.joinToString(separator = ",", prefix = ",", postfix = ",")
    }

    fun decode(encoded: String): List<String> =
        encoded.split(',').filter { it.isNotBlank() }
}

val NoteEntity.tagList: List<String> get() = NoteTags.decode(tags)
