package com.kaisarnajar.secondbrain.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceNotesTest {

    @Test
    fun titleIsTheFirstWords() {
        assertEquals("My garden needs water", VoiceNotes.title("my garden needs water.", 0))
        assertEquals("One two three four five six seven…", VoiceNotes.title("one two three four five six seven eight", 0))
    }

    @Test
    fun silentNoteIsNamedByTime() {
        assertTrue(VoiceNotes.title("  ", 0).startsWith("Voice note, "))
    }

    @Test
    fun levelOfSilenceIsZeroAndLoudIsHigh() {
        assertEquals(0f, VoiceRecorder.levelOf(ByteArray(200), 200), 0f)
        val loud = ByteArray(200) { i -> if (i % 2 == 1) 0x40 else 0 } // 16384 in every sample.
        assertTrue(VoiceRecorder.levelOf(loud, 200) > 0.9f)
    }
}
