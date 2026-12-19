package com.kaisarnajar.secondbrain.ai.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Downloads every file of one model in the background, showing a progress notification. */
class ModelDownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun modelManager(): ModelManager
    }

    private val manager: ModelManager by lazy {
        EntryPointAccessors.fromApplication(applicationContext, Deps::class.java).modelManager()
    }

    override suspend fun doWork(): Result {
        val model = ModelCatalog.byId(inputData.getString(KEY_MODEL_ID).orEmpty())
            ?: return fail("Unknown model")
        if (model.gated) return fail("${model.name} has to be downloaded from Hugging Face and imported")
        if (!manager.hasSpaceFor(model)) return fail("Not enough free space on this phone")

        val downloader = FileDownloader(HttpRangeSource())
        val total = model.sizeBytes
        var lastReport = 0L
        return try {
            // Report what's already on the phone first, so the progress bar starts in the right place.
            val onDisk = manager.status(model).bytesOnDisk
            setProgress(workDataOf(KEY_BYTES to onDisk, KEY_TOTAL to total, KEY_VERIFYING to false))
            tryForeground(foregroundInfo(model, onDisk, total, verifying = false))
            var finishedBefore = 0L
            for (file in model.files) {
                downloader.download(
                    file = file,
                    part = manager.partFileFor(model, file),
                    dest = manager.fileFor(model, file),
                    onProgress = { bytes ->
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastReport >= REPORT_EVERY_MS) {
                            lastReport = now
                            report(model, finishedBefore + bytes, total, verifying = false)
                        }
                    },
                    onVerify = { report(model, finishedBefore + file.sizeBytes, total, verifying = true) }
                )
                finishedBefore += file.sizeBytes
            }
            manager.refresh()
            Result.success()
        } catch (e: CancellationException) {
            manager.refresh() // Paused: the .part file stays for next time.
            throw e
        } catch (e: DownloadException) {
            manager.refresh()
            if (e.retryable && runAttemptCount < MAX_ATTEMPTS) Result.retry() else fail(e.message)
        } catch (e: IOException) {
            manager.refresh()
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else fail("Network problem: ${e.message}")
        }
    }

    /** Needed for expedited work on Android 11 and older. */
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val model = ModelCatalog.byId(inputData.getString(KEY_MODEL_ID).orEmpty()) ?: ModelCatalog.GEMMA_4_E2B
        return foregroundInfo(model, 0, model.sizeBytes, verifying = false)
    }

    private suspend fun report(model: ModelInfo, bytes: Long, total: Long, verifying: Boolean) {
        setProgress(workDataOf(KEY_BYTES to bytes, KEY_TOTAL to total, KEY_VERIFYING to verifying))
        tryForeground(foregroundInfo(model, bytes, total, verifying))
    }

    /**
     * Android 12+ won't start a foreground service while the app is in the background (for
     * example when a retry starts later). Then the download carries on as a normal background
     * job; if the system stops it, the next try resumes from the .part file.
     */
    private suspend fun tryForeground(info: ForegroundInfo) {
        if (!canShowForeground) return
        try {
            setForeground(info)
        } catch (e: IllegalStateException) {
            canShowForeground = false
        }
    }

    private var canShowForeground = true

    private fun fail(message: String?) = Result.failure(workDataOf(KEY_ERROR to (message ?: "Download failed")))

    private fun foregroundInfo(model: ModelInfo, bytes: Long, total: Long, verifying: Boolean): ForegroundInfo {
        ensureChannel(applicationContext)
        val percent = if (total > 0) (bytes * 100 / total).toInt() else 0
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading ${model.name}")
            .setContentText(if (verifying) "Checking the file…" else "$percent%")
            .setProgress(100, percent, verifying)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .build()
        val id = NOTIFICATION_ID_BASE + model.id.hashCode().mod(1000)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(id, notification)
        }
    }

    companion object {
        const val KEY_MODEL_ID = "model_id"
        const val KEY_BYTES = "bytes"
        const val KEY_TOTAL = "total"
        const val KEY_VERIFYING = "verifying"
        const val KEY_ERROR = "error"

        private const val CHANNEL_ID = "model_downloads"
        private const val NOTIFICATION_ID_BASE = 4000
        private const val REPORT_EVERY_MS = 500L
        private const val MAX_ATTEMPTS = 5

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Model downloads", NotificationManager.IMPORTANCE_LOW)
                )
            }
        }
    }
}
