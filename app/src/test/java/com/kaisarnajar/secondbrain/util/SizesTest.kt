package com.kaisarnajar.secondbrain.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class SizesTest {

    @Test
    fun formatsBytes() {
        assertEquals("2.5 GB", Sizes.format(2_481_831_936, Locale.US))
        assertEquals("203 GB", Sizes.format(203_200_000_000, Locale.US))
        assertEquals("179 MB", Sizes.format(179_132_472, Locale.US))
        assertEquals("12 KB", Sizes.format(11_995, Locale.US))
        assertEquals("165 MB", Sizes.format(164_626_432, Locale.US))
        assertEquals("177 B", Sizes.format(177, Locale.US))
    }

    @Test
    fun ramLabelRoundsUpToWhatPhonesAreSoldAs() {
        assertEquals("8 GB", Sizes.ramLabel(7.4))
        assertEquals("6 GB", Sizes.ramLabel(5.5))
        assertEquals("12 GB", Sizes.ramLabel(11.2))
    }
}
