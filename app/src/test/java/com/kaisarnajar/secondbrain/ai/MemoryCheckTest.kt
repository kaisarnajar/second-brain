package com.kaisarnajar.secondbrain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryCheckTest {

    private val gemma = ModelCatalog.GEMMA_4_E2B
    private val gb = 1024L * 1024 * 1024

    @Test
    fun needsAboutNineTenthsOfTheFileSize() {
        assertEquals((gemma.sizeBytes * 0.9).toLong(), MemoryCheck.neededBytes(gemma))
    }

    @Test
    fun loadsWhenThereIsRoom() {
        assertTrue(MemoryCheck.hasRoom(gemma, 4 * gb))
    }

    @Test
    fun holdsBackWhenMemoryIsShort() {
        assertFalse(MemoryCheck.hasRoom(gemma, 1 * gb))
    }
}
