package com.kaisarnajar.secondbrain.ai.download

import java.io.Closeable
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** An HTTP response body that may start part-way through the file. */
class RangeResponse(
    val code: Int,
    val body: InputStream,
    private val onClose: () -> Unit = {}
) : Closeable {
    override fun close() {
        runCatching { body.close() }
        onClose()
    }
}

/** Opens [url] starting at byte [start]. An interface so tests can serve bytes from memory. */
fun interface RangeSource {
    fun open(url: String, start: Long): RangeResponse
}

/** Plain HttpURLConnection; follows Hugging Face's redirect to its CDN. */
class HttpRangeSource(
    private val connectTimeoutMs: Int = 20_000,
    private val readTimeoutMs: Int = 30_000
) : RangeSource {
    override fun open(url: String, start: Long): RangeResponse {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = connectTimeoutMs
        conn.readTimeout = readTimeoutMs
        conn.setRequestProperty("User-Agent", "SecondBrain-Android")
        if (start > 0) conn.setRequestProperty("Range", "bytes=$start-")
        val code = conn.responseCode
        val body = if (code in 200..299) conn.inputStream else (conn.errorStream ?: InputStream.nullInputStream())
        return RangeResponse(code, body) { conn.disconnect() }
    }
}
