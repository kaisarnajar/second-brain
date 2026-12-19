package com.kaisarnajar.secondbrain.util.docs

import java.io.InputStream

/** Document formats read as text (not by OCR), by MIME type or file extension. */
enum class OfficeKind(
    /** Shown as the note's source, e.g. "report.docx · Word". */
    val label: String,
    val mimeTypes: List<String>,
    val extensions: List<String>,
    private val reader: (InputStream) -> String
) {
    WORD(
        "Word",
        listOf("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
        listOf("docx"),
        DocxReader::read
    ),
    OPEN_DOCUMENT(
        "OpenDocument",
        listOf("application/vnd.oasis.opendocument.text"),
        listOf("odt"),
        OdtReader::read
    ),
    WEB_PAGE(
        "Web page",
        listOf("text/html", "application/xhtml+xml"),
        listOf("html", "htm", "xhtml"),
        HtmlReader::read
    ),
    RICH_TEXT(
        "Rich Text",
        listOf("application/rtf", "text/rtf"),
        listOf("rtf"),
        RtfReader::read
    ),
    E_BOOK(
        "E-book",
        listOf("application/epub+zip"),
        listOf("epub"),
        EpubReader::read
    );

    fun read(input: InputStream): String = reader(input)

    companion object {
        fun of(mimeType: String, extension: String): OfficeKind? =
            entries.firstOrNull { mimeType in it.mimeTypes } ?: entries.firstOrNull { extension in it.extensions }

        /** Every MIME type above, for the file picker and the share sheet. */
        val allMimeTypes: List<String> get() = entries.flatMap { it.mimeTypes }
    }
}
