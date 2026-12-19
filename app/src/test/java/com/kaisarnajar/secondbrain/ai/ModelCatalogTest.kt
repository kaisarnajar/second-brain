package com.kaisarnajar.secondbrain.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelCatalogTest {

    @Test
    fun idsAreUnique() {
        assertEquals(ModelCatalog.all.size, ModelCatalog.all.map { it.id }.toSet().size)
    }

    @Test
    fun everyFileHasAChecksumAndSize() {
        ModelCatalog.all.flatMap { it.files }.forEach {
            assertEquals(it.fileName, 64, it.sha256.length)
            assertTrue(it.fileName, it.sizeBytes > 0)
            assertTrue(it.fileName, it.url.endsWith("/" + it.fileName))
        }
    }

    @Test
    fun eightGigPhoneGetsE2B() {
        // Samsung reports a little under the label, e.g. 7.4 GB for an 8 GB phone.
        assertEquals(ModelCatalog.GEMMA_4_E2B, ModelCatalog.defaultChatModel(7.4))
        assertEquals(ModelCatalog.GEMMA_4_E2B, ModelCatalog.recommendedChatModel(7.4))
    }

    @Test
    fun smallPhonesGetTheOneBModel() {
        assertEquals(ModelCatalog.GEMMA_3_1B, ModelCatalog.defaultChatModel(3.6))
        assertEquals(ModelCatalog.GEMMA_3_1B, ModelCatalog.recommendedChatModel(2.0))
    }

    @Test
    fun bigPhonesCanUseE4B() {
        assertEquals(ModelCatalog.GEMMA_4_E4B, ModelCatalog.recommendedChatModel(11.6))
    }
}
