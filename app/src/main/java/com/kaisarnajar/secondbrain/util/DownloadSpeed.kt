package com.kaisarnajar.secondbrain.util

/**
 * Smooths download speed from progress samples and estimates the time left.
 * Pure Kotlin so it can be unit tested; times are in milliseconds.
 */
class DownloadSpeed(private val smoothing: Double = 0.3) {
    private var lastTime = -1L
    private var lastBytes = 0L

    /** Bytes per second, or null until there are two samples. */
    var bytesPerSecond: Double? = null
        private set

    fun add(timeMs: Long, bytes: Long) {
        if (lastTime >= 0 && timeMs > lastTime && bytes >= lastBytes) {
            val rate = (bytes - lastBytes) * 1000.0 / (timeMs - lastTime)
            bytesPerSecond = bytesPerSecond?.let { it + smoothing * (rate - it) } ?: rate
        }
        if (bytes < lastBytes) bytesPerSecond = null // A new download started.
        lastTime = timeMs
        lastBytes = bytes
    }

    fun reset() {
        lastTime = -1L
        lastBytes = 0L
        bytesPerSecond = null
    }

    fun secondsLeft(remainingBytes: Long): Long? =
        bytesPerSecond?.takeIf { it > 0 }?.let { (remainingBytes / it).toLong() }

    companion object {
        /** "about 2 min left", "less than a minute left", "about 1 h 5 min left". */
        fun timeLeftLabel(seconds: Long): String = when {
            seconds < 60 -> "less than a minute left"
            seconds < 3600 -> "about ${(seconds + 30) / 60} min left"
            else -> {
                val h = seconds / 3600
                val m = (seconds % 3600) / 60
                if (m == 0L) "about $h h left" else "about $h h $m min left"
            }
        }
    }
}
