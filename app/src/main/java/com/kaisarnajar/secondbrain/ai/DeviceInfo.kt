package com.kaisarnajar.secondbrain.ai

import android.app.ActivityManager
import android.content.Context
import android.os.StatFs
import java.io.File

/** Phone facts the model screens need. An interface so tests can pretend to be any phone. */
interface DeviceInfo {
    val totalRamBytes: Long
    fun freeBytes(dir: File): Long

    /** Memory free for apps right now, read fresh each time. */
    fun availableRamBytes(): Long = totalRamBytes
}

class AndroidDeviceInfo(private val context: Context) : DeviceInfo {
    override val totalRamBytes: Long by lazy {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        info.totalMem
    }

    override fun availableRamBytes(): Long {
        val info = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java).getMemoryInfo(info)
        return info.availMem
    }

    override fun freeBytes(dir: File): Long {
        dir.mkdirs()
        return StatFs(dir.path).availableBytes
    }
}

const val GIB: Double = 1024.0 * 1024.0 * 1024.0

val DeviceInfo.totalRamGb: Double get() = totalRamBytes / GIB
