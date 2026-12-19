package com.kaisarnajar.secondbrain.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File

class ModelImporterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val device = object : DeviceInfo {
        override val totalRamBytes: Long = (8 * GIB).toLong()
        override fun freeBytes(dir: File): Long = Long.MAX_VALUE
    }

    private fun importer() = ModelImporter(ModelManager(tmp.root, device))

    @Test
    fun matchesByNameIgnoringCase() {
        val (model, file) = importer().match("Gemma3-1B-IT-int4.litertlm", null)!!
        assertEquals(ModelCatalog.GEMMA_3_1B, model)
        assertEquals("gemma3-1b-it-int4.litertlm", file.fileName)
    }

    @Test
    fun matchesRenamedFileBySize() {
        val (model, _) = importer().match("download (3).bin", 584_417_280)!!
        assertEquals(ModelCatalog.GEMMA_3_1B, model)
    }

    @Test
    fun unknownFileIsRejected() = runBlocking {
        assertNull(importer().match("holiday.jpg", 12_345))
        val outcome = importer().import("holiday.jpg", 12_345, { ByteArrayInputStream(ByteArray(10)) })
        assertEquals(ModelImporter.Outcome.NotAModelFile, outcome)
    }

    @Test
    fun wrongContentIsRejectedAndNothingIsLeftBehind() = runBlocking {
        val manager = ModelManager(tmp.root, device)
        val outcome = ModelImporter(manager).import(
            "gemma3-1b-it-int4.litertlm", null, { ByteArrayInputStream(ByteArray(100)) }
        )
        assertTrue(outcome is ModelImporter.Outcome.Damaged)
        val model = ModelCatalog.GEMMA_3_1B
        assertFalse(manager.fileFor(model, model.files[0]).exists())
        assertFalse(manager.partFileFor(model, model.files[0]).exists())
    }
}
