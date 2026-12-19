package com.kaisarnajar.secondbrain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ModelManagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val small = ModelInfo(
        id = "tiny",
        name = "Tiny",
        description = "",
        role = ModelRole.EMBEDDING,
        files = listOf(
            ModelFile("a.bin", "https://example.com/a.bin", 10, "0".repeat(64)),
            ModelFile("b.bin", "https://example.com/b.bin", 5, "0".repeat(64))
        ),
        minRamGb = 6,
        gated = false,
        licenseUrl = "",
        pageUrl = ""
    )

    private class FakeDevice(var ramGb: Double = 8.0, var free: Long = 10L * 1024 * 1024 * 1024) : DeviceInfo {
        override val totalRamBytes: Long get() = (ramGb * GIB).toLong()
        override fun freeBytes(dir: File): Long = free
    }

    private fun manager(device: DeviceInfo = FakeDevice()) = ModelManager(tmp.root, device, listOf(small))

    private fun File.fill(bytes: Int) {
        parentFile.mkdirs()
        writeBytes(ByteArray(bytes))
    }

    @Test
    fun nothingOnDiskIsMissing() {
        val status = manager().status(small)
        assertEquals(InstallState.MISSING, status.state)
        assertEquals(15L, status.bytesRemaining)
    }

    @Test
    fun allFilesWithRightSizeIsInstalled() {
        val m = manager()
        m.fileFor(small, small.files[0]).fill(10)
        m.fileFor(small, small.files[1]).fill(5)
        assertEquals(InstallState.INSTALLED, m.status(small).state)
        assertTrue(m.isInstalled(small))
    }

    @Test
    fun partFilesAndWrongSizesArePartial() {
        val m = manager()
        m.fileFor(small, small.files[0]).fill(10)
        m.partFileFor(small, small.files[1]).fill(2)
        val status = m.status(small)
        assertEquals(InstallState.PARTIAL, status.state)
        assertEquals(12L, status.bytesOnDisk)
        assertEquals(3L, status.bytesRemaining)
    }

    @Test
    fun truncatedFinishedFileDoesNotCountAsInstalled() {
        val m = manager()
        m.fileFor(small, small.files[0]).fill(9)
        m.fileFor(small, small.files[1]).fill(5)
        assertFalse(m.isInstalled(small))
    }

    @Test
    fun deleteRemovesEverythingAndUpdatesStatuses() {
        val m = manager()
        m.fileFor(small, small.files[0]).fill(10)
        m.fileFor(small, small.files[1]).fill(5)
        m.refresh()
        assertEquals(InstallState.INSTALLED, m.statuses.value.getValue("tiny").state)

        m.delete(small)
        assertEquals(InstallState.MISSING, m.statuses.value.getValue("tiny").state)
        assertFalse(m.dirFor(small).exists())
    }

    @Test
    fun spaceCheckKeepsAMargin() {
        val device = FakeDevice(free = ModelManager.SPACE_MARGIN_BYTES + 15)
        assertTrue(manager(device).hasSpaceFor(small))
        device.free = ModelManager.SPACE_MARGIN_BYTES + 14
        assertFalse(manager(device).hasSpaceFor(small))
    }

    @Test
    fun ramCheckAllowsPhonesJustUnderTheLabel() {
        assertTrue(manager(FakeDevice(ramGb = 5.6)).fitsInRam(small))
        assertFalse(manager(FakeDevice(ramGb = 3.8)).fitsInRam(small))
    }
}

class ActiveChatModelTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val device = object : DeviceInfo {
        override val totalRamBytes: Long = (7.4 * GIB).toLong()
        override fun freeBytes(dir: File): Long = Long.MAX_VALUE
    }

    private fun statuses(vararg installed: ModelInfo) = ModelCatalog.all.associate { m ->
        m.id to ModelStatus(m, if (m in installed) InstallState.INSTALLED else InstallState.MISSING, 0)
    }

    @Test
    fun pickedModelWinsWhenInstalled() {
        val m = ModelManager(tmp.root, device)
        val s = statuses(ModelCatalog.GEMMA_4_E2B, ModelCatalog.GEMMA_3_1B)
        assertEquals(ModelCatalog.GEMMA_3_1B, m.activeChatModel("gemma-3-1b", s))
    }

    @Test
    fun fallsBackToPhoneDefaultThenAnyInstalled() {
        val m = ModelManager(tmp.root, device)
        assertEquals(ModelCatalog.GEMMA_4_E2B, m.activeChatModel("gemma-3-1b", statuses(ModelCatalog.GEMMA_4_E2B)))
        assertEquals(ModelCatalog.GEMMA_4_E4B, m.activeChatModel(null, statuses(ModelCatalog.GEMMA_4_E4B)))
        assertEquals(null, m.activeChatModel(null, statuses(ModelCatalog.EMBEDDING_GEMMA)))
    }
}
