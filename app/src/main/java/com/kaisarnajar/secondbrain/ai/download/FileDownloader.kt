package com.kaisarnajar.secondbrain.ai.download

import com.kaisarnajar.secondbrain.ai.ModelFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

/** A download that stopped. [retryable] is false when trying again won't help. */
class DownloadException(message: String, val retryable: Boolean) : IOException(message)

/**
 * Downloads one model file into `name.part`, picking up where an earlier try stopped,
 * then checks its size and SHA-256 and renames it to its final name.
 */
class FileDownloader(
    private val source: RangeSource,
    private val bufferSize: Int = 256 * 1024
) {

    /**
     * @param onProgress bytes of this file on disk so far.
     * @param onVerify called once before the checksum, which takes a while for big files.
     */
    suspend fun download(
        file: ModelFile,
        part: File,
        dest: File,
        onProgress: suspend (Long) -> Unit = {},
        onVerify: suspend () -> Unit = {}
    ) {
        if (dest.isFile && dest.length() == file.sizeBytes) return
        part.parentFile?.mkdirs()

        var start = if (part.isFile) part.length() else 0L
        if (start > file.sizeBytes) {
            part.delete()
            start = 0L
        }

        if (start < file.sizeBytes) {
            source.open(file.url, start).use { response ->
                val append = when (response.code) {
                    206 -> true
                    200 -> false // The server ignored our range: start over.
                    416 -> throw DownloadException("Server refused to resume", retryable = true)
                        .also { part.delete() }
                    in 400..499 -> throw DownloadException("Server answered ${response.code}", retryable = false)
                    else -> throw DownloadException("Server answered ${response.code}", retryable = true)
                }
                var written = if (append) start else 0L
                FileOutputStream(part, append).use { out ->
                    val buffer = ByteArray(bufferSize)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val n = response.body.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        written += n
                        onProgress(written)
                    }
                }
            }
        }

        val length = part.length()
        if (length < file.sizeBytes) throw DownloadException("Download stopped early", retryable = true)
        if (length > file.sizeBytes) {
            part.delete()
            throw DownloadException("File is bigger than expected", retryable = true)
        }

        onVerify()
        val actual = sha256(part)
        if (!actual.equals(file.sha256, ignoreCase = true)) {
            part.delete()
            throw DownloadException("File didn't match its checksum", retryable = false)
        }
        dest.delete()
        if (!part.renameTo(dest)) throw DownloadException("Couldn't save the file", retryable = false)
    }

    companion object {
        suspend fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(1024 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
