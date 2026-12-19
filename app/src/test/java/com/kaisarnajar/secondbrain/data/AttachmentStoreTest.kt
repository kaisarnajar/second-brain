package com.kaisarnajar.secondbrain.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AttachmentStoreTest {

    @Test
    fun keepsOrdinaryNames() {
        assertEquals("trip-notes.pdf", AttachmentStore.safeName("trip-notes.pdf"))
        assertEquals("Résumé_2026.docx", AttachmentStore.safeName("Résumé 2026.docx"))
    }

    @Test
    fun namesCannotLeaveTheFolder() {
        assertEquals("etc_passwd", AttachmentStore.safeName("../../etc/passwd"))
        assertEquals("file", AttachmentStore.safeName("../"))
    }
}
