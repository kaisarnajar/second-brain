package com.kaisarnajar.secondbrain.util

import java.util.Locale

object Sizes {
    /**
     * "2.5 GB", "203 GB", "179 MB", "12 KB": one decimal only under 10 GB.
     * Uses 1000-based units like Android's storage settings and Hugging Face.
     */
    fun format(bytes: Long, locale: Locale = Locale.getDefault()): String {
        val kb = 1000.0
        val mb = kb * 1000
        val gb = mb * 1000
        return when {
            bytes >= 10 * gb -> String.format(locale, "%d GB", Math.round(bytes / gb))
            bytes >= gb -> String.format(locale, "%.1f GB", bytes / gb)
            bytes >= mb -> String.format(locale, "%d MB", Math.round(bytes / mb))
            bytes >= kb -> String.format(locale, "%d KB", Math.round(bytes / kb))
            else -> "$bytes B"
        }
    }

    /** Phone memory as sold: 7.4 GB reported → "8 GB". */
    fun ramLabel(totalGb: Double): String {
        val sizes = listOf(2, 3, 4, 6, 8, 10, 12, 16, 18, 24)
        val label = sizes.firstOrNull { it >= totalGb } ?: kotlin.math.ceil(totalGb).toInt()
        return "$label GB"
    }
}
