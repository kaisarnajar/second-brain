package com.kaisarnajar.secondbrain.ai.download

import com.kaisarnajar.secondbrain.ai.ModelFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest

class FileDownloaderTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val content = ByteArray(1000) { (it % 251).toByte() }
    private val sha = MessageDigest.getInstance("SHA-256").digest(content).joinToString("") { "%02x".format(it) }
    private val file = ModelFile("m.bin", "https://example.com/m.bin", content.size.toLong(), sha)

    /** Serves [bytes]; honours ranges unless [ignoreRange]. Records each start offset asked for. */
    private class FakeSource(
        val bytes: ByteArray,
        val ignoreRange: Boolean = false,
        val code: Int? = null
    ) : RangeSource {
        val starts = mutableListOf<Long>()
        override fun open(url: String, start: Long): RangeResponse {
            starts += start
            code?.let { return RangeResponse(it, ByteArrayInputStream(ByteArray(0))) }
            return if (start > 0 && !ignoreRange) {
                RangeResponse(206, ByteArrayInputStream(bytes, start.toInt(), bytes.size - start.toInt()))
            } else {
                RangeResponse(200, ByteArrayInputStream(bytes))
            }
        }
    }

    private val part get() = File(tmp.root, "m.bin.part")
    private val dest get() = File(tmp.root, "m.bin")

    @Test
    fun freshDownloadEndsWithVerifiedFile() = runBlocking {
        val source = FakeSource(content)
        FileDownloader(source, bufferSize = 64).download(file, part, dest)
        assertArrayEquals(content, dest.readBytes())
        assertFalse(part.exists())
        assertEquals(listOf(0L), source.starts)
    }

    @Test
    fun resumesFromPartFile() = runBlocking {
        part.writeBytes(content.copyOfRange(0, 400))
        val source = FakeSource(content)
        val progress = mutableListOf<Long>()
        FileDownloader(source, bufferSize = 100).download(file, part, dest, onProgress = { progress += it })
        assertEquals(listOf(400L), source.starts)
        assertEquals(500L, progress.first())
        assertArrayEquals(content, dest.readBytes())
    }

    @Test
    fun startsOverWhenServerIgnoresRange() = runBlocking {
        part.writeBytes(content.copyOfRange(0, 400))
        FileDownloader(FakeSource(content, ignoreRange = true)).download(file, part, dest)
        assertArrayEquals(content, dest.readBytes())
    }

    @Test
    fun badChecksumDeletesPartAndIsNotRetryable() = runBlocking {
        val corrupt = content.copyOf().also { it[10] = 99 }
        try {
            FileDownloader(FakeSource(corrupt)).download(file, part, dest)
            fail("expected DownloadException")
        } catch (e: DownloadException) {
            assertFalse(e.retryable)
        }
        assertFalse(part.exists())
        assertFalse(dest.exists())
    }

    @Test
    fun shortDownloadKeepsPartAndIsRetryable() = runBlocking {
        try {
            FileDownloader(FakeSource(content.copyOfRange(0, 600))).download(file, part, dest)
            fail("expected DownloadException")
        } catch (e: DownloadException) {
            assertTrue(e.retryable)
        }
        assertEquals(600L, part.length())
    }

    @Test
    fun missingFileIsNotRetryable() = runBlocking {
        try {
            FileDownloader(FakeSource(content, code = 404)).download(file, part, dest)
            fail("expected DownloadException")
        } catch (e: DownloadException) {
            assertFalse(e.retryable)
        }
    }

    @Test
    fun finishedFileIsNotDownloadedAgain() = runBlocking {
        dest.writeBytes(content)
        val source = FakeSource(content)
        FileDownloader(source).download(file, part, dest)
        assertTrue(source.starts.isEmpty())
    }
}
