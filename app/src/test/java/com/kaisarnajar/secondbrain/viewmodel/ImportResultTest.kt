package com.kaisarnajar.secondbrain.viewmodel

import com.kaisarnajar.secondbrain.data.repository.ImportRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportResultTest {

    @Test
    fun messages() {
        assertEquals("Imported 1 note", ImportResult(1, 0).message)
        assertEquals("Imported 3 notes", ImportResult(3, 0).message)
        assertEquals("Couldn't read that file", ImportResult(0, 1).message)
        assertEquals("Couldn't read those 2 files", ImportResult(0, 2).message)
        assertEquals("Imported 2, couldn't read 1", ImportResult(2, 1).message)
    }

    @Test
    fun sourceLabel() {
        assertEquals("trip.pdf · PDF", ImportRepository.sourceLabel("trip.pdf", "PDF"))
        assertEquals("Image", ImportRepository.sourceLabel("", "Image"))
    }
}
