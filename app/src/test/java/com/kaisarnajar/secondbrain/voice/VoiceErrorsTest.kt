package com.kaisarnajar.secondbrain.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceErrorsTest {

    @Test
    fun cancelShowsNothing() {
        assertNull(VoiceErrors.message(5))
    }

    @Test
    fun silenceAsksToTryAgain() {
        assertEquals(VoiceErrors.message(7), VoiceErrors.message(6))
        assertTrue(VoiceErrors.message(7)!!.startsWith("Didn't catch that"))
    }

    @Test
    fun missingLanguageIsRecognised() {
        assertTrue(VoiceErrors.isLanguageMissing(12))
        assertTrue(VoiceErrors.isLanguageMissing(13))
        assertTrue(!VoiceErrors.isLanguageMissing(7))
    }

    @Test
    fun unknownErrorStillHasAMessage() {
        assertEquals("Voice input stopped. Try again.", VoiceErrors.message(99))
    }

    @Test
    fun spokenWordsFollowTypedText() {
        assertEquals("hello", VoiceErrors.join("", "hello"))
        assertEquals("what did I write about focus", VoiceErrors.join("what did I write ", "about focus"))
        assertEquals("typed", VoiceErrors.join("typed", ""))
    }

    @Test
    fun levelIsZeroToOne() {
        assertEquals(0f, VoiceErrors.level(-5f), 0f)
        assertEquals(0.5f, VoiceErrors.level(4f), 0.001f)
        assertEquals(1f, VoiceErrors.level(20f), 0f)
    }
}
