package com.kaisarnajar.secondbrain.ai.download

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kaisarnajar.secondbrain.ai.ModelFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Downloads a tiny real file from Hugging Face (needs internet). It is stored the same way
 * as the model files, so this checks the redirect to the CDN, range requests and the checksum.
 */
@RunWith(AndroidJUnit4::class)
class HttpDownloadTest {

    private val file = ModelFile(
        fileName = "gemma-4-E2B-it_w8a16_Google_Tensor_G5.pb",
        url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/" +
            "gemma-4-E2B-it_w8a16_Google_Tensor_G5.pb",
        sizeBytes = 177,
        sha256 = "99777ca6a06499386a2af43aed95eb7c9cda68f4b06ab049b40eec0e1edace29"
    )

    private val dir = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "download-test")
        .apply { deleteRecursively(); mkdirs() }
    private val part = File(dir, file.fileName + ".part")
    private val dest = File(dir, file.fileName)

    @Test
    fun downloadsAndVerifies() = runBlocking {
        FileDownloader(HttpRangeSource()).download(file, part, dest)
        assertEquals(177L, dest.length())
        assertFalse(part.exists())
    }

    @Test
    fun resumesAfterAPartialDownload() = runBlocking {
        FileDownloader(HttpRangeSource()).download(file, part, dest)
        // Keep the first 80 bytes as if the app had been stopped there.
        part.writeBytes(dest.readBytes().copyOfRange(0, 80))
        dest.delete()

        var firstProgress = -1L
        FileDownloader(HttpRangeSource()).download(file, part, dest, onProgress = {
            if (firstProgress < 0) firstProgress = it
        })
        assertEquals(177L, dest.length())
        // Progress started after the 80 bytes we kept, so the server sent only the rest.
        assert(firstProgress > 80) { "resumed at $firstProgress" }
    }
}
