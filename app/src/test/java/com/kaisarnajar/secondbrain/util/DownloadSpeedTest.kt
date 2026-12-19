package com.kaisarnajar.secondbrain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadSpeedTest {

    @Test
    fun needsTwoSamples() {
        val speed = DownloadSpeed()
        speed.add(0, 0)
        assertNull(speed.bytesPerSecond)
        speed.add(1000, 10_000_000)
        assertEquals(10_000_000.0, speed.bytesPerSecond!!, 0.1)
    }

    @Test
    fun smoothsSuddenChanges() {
        val speed = DownloadSpeed(smoothing = 0.5)
        speed.add(0, 0)
        speed.add(1000, 10_000_000)
        speed.add(2000, 10_000_000) // stalled for a second
        assertEquals(5_000_000.0, speed.bytesPerSecond!!, 0.1)
    }

    @Test
    fun estimatesTimeLeft() {
        val speed = DownloadSpeed()
        speed.add(0, 0)
        speed.add(1000, 20_000_000)
        assertEquals(60L, speed.secondsLeft(1_200_000_000))
    }

    @Test
    fun labels() {
        assertEquals("less than a minute left", DownloadSpeed.timeLeftLabel(42))
        assertEquals("about 2 min left", DownloadSpeed.timeLeftLabel(100))
        assertEquals("about 1 h 5 min left", DownloadSpeed.timeLeftLabel(3900))
        assertEquals("about 2 h left", DownloadSpeed.timeLeftLabel(7200))
    }
}
