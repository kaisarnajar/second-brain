package com.kaisarnajar.secondbrain.search

import com.kaisarnajar.secondbrain.data.local.FtsHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class KeywordIndexTest {

    @Test
    fun questionsBecomePrefixQueriesWithoutFillerWords() {
        assertEquals("brake* pads* cost*", KeywordIndex.words("What did the brake pads cost?").joinToString(" ") { "$it*" })
        assertEquals("brake* OR pads* OR cost*", KeywordIndex.matchQuery("What did the brake pads cost?"))
        assertEquals("गाड़ी* OR सर्विस*", KeywordIndex.matchQuery("गाड़ी सर्विस"))
        assertNull(KeywordIndex.matchQuery("what is it?"))
    }

    /** matchinfo 'pcnalx' for one phrase over two columns (title, content). */
    private fun info(rows: Int, avgTitle: Int, avgText: Int, titleLen: Int, textLen: Int, titleHits: Int, textHits: Int, df: Int): ByteArray {
        val v = intArrayOf(
            1, 2, rows, avgTitle, avgText, titleLen, textLen,
            titleHits, titleHits, df, textHits, textHits, df
        )
        val b = ByteBuffer.allocate(v.size * 4).order(ByteOrder.nativeOrder())
        v.forEach { b.putInt(it) }
        return b.array()
    }

    @Test
    fun titleBeatsTextAndRareBeatsCommon() {
        val inTitle = KeywordIndex.bm25(info(100, 4, 200, 4, 200, 1, 0, 5))
        val inText = KeywordIndex.bm25(info(100, 4, 200, 4, 200, 0, 1, 5))
        assertTrue("title counts more", inTitle > inText)
        val rare = KeywordIndex.bm25(info(100, 4, 200, 4, 200, 0, 1, 2))
        val common = KeywordIndex.bm25(info(100, 4, 200, 4, 200, 0, 1, 90))
        assertTrue("rare words count more", rare > common)
        val ranked = KeywordIndex.rank(listOf(FtsHit(1, info(100, 4, 200, 4, 200, 0, 1, 5)), FtsHit(2, info(100, 4, 200, 4, 200, 1, 0, 5))))
        assertEquals(listOf(2L, 1L), ranked.map { it.noteId })
    }
}
