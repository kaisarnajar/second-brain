package com.kaisarnajar.secondbrain.ai.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.kaisarnajar.secondbrain.ai.ModelInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DownloadState {
    data object Idle : DownloadState
    /** Waiting for a network (Wi-Fi unless mobile data was allowed). */
    data object Waiting : DownloadState
    /** Running, but no progress reported yet. */
    data object Starting : DownloadState
    data class Running(val bytes: Long, val total: Long, val verifying: Boolean) : DownloadState {
        val fraction: Float get() = if (total > 0) (bytes.toDouble() / total).toFloat() else 0f
    }
    data class Failed(val message: String) : DownloadState
    data object Done : DownloadState
}

/** Starts, pauses and watches model downloads. Pausing keeps what was downloaded. */
@Singleton
class ModelDownloads @Inject constructor(@ApplicationContext context: Context) {

    private val work = WorkManager.getInstance(context)

    fun start(model: ModelInfo, allowMobileData: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(workDataOf(ModelDownloadWorker.KEY_MODEL_ID to model.id))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(if (allowMobileData) NetworkType.CONNECTED else NetworkType.UNMETERED)
                    .build()
            )
            // Start now rather than when the system next batches network jobs (Samsung waits up to 30 min).
            // The worker checks free space itself.
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        work.enqueueUniqueWork(workName(model), ExistingWorkPolicy.REPLACE, request)
    }

    fun pause(model: ModelInfo) {
        work.cancelUniqueWork(workName(model))
    }

    fun state(model: ModelInfo): Flow<DownloadState> =
        work.getWorkInfosForUniqueWorkFlow(workName(model)).map { infos ->
            val info = infos.lastOrNull() ?: return@map DownloadState.Idle
            when (info.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> DownloadState.Waiting
                WorkInfo.State.RUNNING -> {
                    val p = info.progress
                    if (!p.keyValueMap.containsKey(ModelDownloadWorker.KEY_BYTES)) return@map DownloadState.Starting
                    DownloadState.Running(
                        bytes = p.getLong(ModelDownloadWorker.KEY_BYTES, 0),
                        total = p.getLong(ModelDownloadWorker.KEY_TOTAL, model.sizeBytes),
                        verifying = p.getBoolean(ModelDownloadWorker.KEY_VERIFYING, false)
                    )
                }
                WorkInfo.State.SUCCEEDED -> DownloadState.Done
                WorkInfo.State.FAILED -> DownloadState.Failed(
                    info.outputData.getString(ModelDownloadWorker.KEY_ERROR) ?: "Download failed"
                )
                WorkInfo.State.CANCELLED -> DownloadState.Idle
            }
        }

    private fun workName(model: ModelInfo) = "download-${model.id}"
}
