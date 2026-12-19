package com.kaisarnajar.secondbrain.util.docs

import java.io.InputStream

/**
 * Takes the text out of a Rich Text file (.rtf): paragraphs and line breaks are kept,
 * formatting, fonts, pictures and hidden parts are left out.
 */
object RtfReader {

    /** Groups that hold settings or pictures rather than text. */
    private val SKIP = setOf(
        "fonttbl", "colortbl", "stylesheet", "info", "pict", "object", "header", "footer",
        "headerl", "headerr", "footerl", "footerr", "listtable", "listoverridetable", "themedata",
        "colorschememapping", "datastore", "latentstyles", "rsidtbl", "generator", "xmlnstbl", "mmathPr"
    )

    fun read(input: InputStream): String = toText(input.readBytes().toString(Charsets.ISO_8859_1))

    fun toText(rtf: String): String {
        if (!rtf.trimStart().startsWith("{\\rtf")) throw IllegalArgumentException("Not a Rich Text file")
        val out = StringBuilder()
        // For each open group: is it skipped, and how many characters to drop after \uN.
        val skipped = ArrayDeque<Boolean>().apply { addLast(false) }
        var unicodeSkip = 1
        var dropNext = 0
        var i = 0
        fun skipping() = skipped.last()
        while (i < rtf.length) {
            val c = rtf[i]
            when (c) {
                '{' -> { skipped.addLast(skipping()); i++ }
                '}' -> { if (skipped.size > 1) skipped.removeLast(); i++ }
                '\\' -> {
                    i++
                    if (i >= rtf.length) break
                    val next = rtf[i]
                    when {
                        next == '*' -> { // An optional part a reader may ignore.
                            skipped.removeLast(); skipped.addLast(true); i++
                        }
                        next == '\'' -> { // A character by its hex code.
                            val hex = rtf.substring(i + 1, minOf(i + 3, rtf.length))
                            if (dropNext > 0) dropNext-- else if (!skipping()) hex.toIntOrNull(16)?.let { out.append(cp1252(it)) }
                            i += 3
                        }
                        next.isLetter() -> {
                            val start = i
                            while (i < rtf.length && rtf[i].isLetter()) i++
                            val word = rtf.substring(start, i)
                            val numStart = i
                            if (i < rtf.length && (rtf[i] == '-' || rtf[i].isDigit())) {
                                i++
                                while (i < rtf.length && rtf[i].isDigit()) i++
                            }
                            val number = rtf.substring(numStart, i).toIntOrNull()
                            if (i < rtf.length && rtf[i] == ' ') i++ // The space ending a control word.
                            when {
                                word in SKIP -> { skipped.removeLast(); skipped.addLast(true) }
                                skipping() -> Unit
                                word == "par" || word == "line" || word == "sect" || word == "page" -> out.append('\n')
                                word == "tab" || word == "cell" -> out.append('\t')
                                word == "row" -> out.append('\n')
                                word == "uc" -> unicodeSkip = number ?: 1
                                word == "u" && number != null -> {
                                    out.append((if (number < 0) number + 65536 else number).toChar())
                                    dropNext = unicodeSkip
                                }
                                word == "emdash" -> out.append('—')
                                word == "endash" -> out.append('–')
                                word == "bullet" -> out.append('•')
                                word == "lquote" -> out.append('‘')
                                word == "rquote" -> out.append('’')
                                word == "ldblquote" -> out.append('“')
                                word == "rdblquote" -> out.append('”')
                            }
                        }
                        else -> { // An escaped character: \\ \{ \} or \~ (non-breaking space).
                            if (!skipping()) out.append(if (next == '~') ' ' else next)
                            i++
                        }
                    }
                }
                '\r', '\n' -> i++
                else -> {
                    if (dropNext > 0) dropNext-- else if (!skipping()) out.append(c)
                    i++
                }
            }
        }
        return out.toString().lines().joinToString("\n") { it.trimEnd() }
            .replace(Regex("\n{3,}"), "\n\n").trim()
    }

    /** Windows-1252, the code page almost every RTF file uses. */
    private fun cp1252(code: Int): Char =
        String(byteArrayOf(code.toByte()), charset("windows-1252")).single()
}
