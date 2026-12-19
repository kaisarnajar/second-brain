package com.kaisarnajar.secondbrain.data.local

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class VectorCodecTest {
    @Test
    fun roundTrip() {
        val v = floatArrayOf(0f, 1.5f, -2.25f, Float.MIN_VALUE, 1e9f)
        val bytes = VectorCodec.encode(v)
        assertEquals(20, bytes.size)
        assertArrayEquals(v, VectorCodec.decode(bytes), 0f)
    }

    @Test
    fun emptyVector() {
        assertEquals(0, VectorCodec.decode(VectorCodec.encode(FloatArray(0))).size)
    }
}
