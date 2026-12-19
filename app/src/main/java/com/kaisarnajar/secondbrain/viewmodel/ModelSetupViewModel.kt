package com.kaisarnajar.secondbrain.viewmodel

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelRole
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.ai.ModelStatus
import com.kaisarnajar.secondbrain.ai.download.DownloadState
import com.kaisarnajar.secondbrain.ai.download.ModelDownloads
import com.kaisarnajar.secondbrain.util.DownloadSpeed
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ModelSetupState(
    val model: ModelInfo,
    val status: ModelStatus,
    val download: DownloadState,
    val bytesPerSecond: Double?,
    val secondsLeft: Long?,
    val enoughSpace: Boolean,
    val fitsInRam: Boolean,
    val allowMobileData: Boolean,
    /** Setting up a chat model also fetches the small search model if it's missing. */
    val withSearchModel: Boolean = false
) {
    val installed: Boolean get() = status.state == InstallState.INSTALLED
    val active: Boolean
        get() = download is DownloadState.Running || download is DownloadState.Waiting || download is DownloadState.Starting
}

@HiltViewModel
class ModelSetupViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val models: ModelManager,
    private val downloads: ModelDownloads
) : ViewModel() {

    val model: ModelInfo = savedState.get<String>(ARG_MODEL_ID)?.let { ModelCatalog.byId(it) }
        ?: ModelCatalog.defaultChatModel(models.totalRamGb)

    /** Smart search needs EmbeddingGemma; it's small, so get it along with the chat model. */
    private val withSearchModel: Boolean
        get() = model.role == ModelRole.CHAT && !models.isInstalled(ModelCatalog.EMBEDDING_GEMMA)

    private val speed = DownloadSpeed()
    private val allowMobileData = MutableStateFlow(false)

    val state: StateFlow<ModelSetupState> = combine(
        downloads.state(model).onEach { d ->
            when (d) {
                is DownloadState.Running -> if (!d.verifying) speed.add(SystemClock.elapsedRealtime(), d.bytes)
                DownloadState.Done -> models.refresh()
                else -> speed.reset()
            }
        },
        models.statuses.map { it.getValue(model.id) },
        allowMobileData
    ) { download, status, mobile ->
        val remaining = when (download) {
            is DownloadState.Running -> download.total - download.bytes
            else -> status.bytesRemaining
        }
        ModelSetupState(
            model = model,
            status = status,
            download = download,
            bytesPerSecond = speed.bytesPerSecond,
            secondsLeft = speed.secondsLeft(remaining),
            enoughSpace = status.state == InstallState.INSTALLED || models.hasSpaceFor(model),
            fitsInRam = models.fitsInRam(model),
            allowMobileData = mobile,
            withSearchModel = withSearchModel
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialState())

    private fun initialState(): ModelSetupState {
        val status = models.status(model)
        return ModelSetupState(
            model, status, DownloadState.Idle, null, null,
            enoughSpace = status.state == InstallState.INSTALLED || models.hasSpaceFor(model),
            fitsInRam = models.fitsInRam(model),
            allowMobileData = false,
            withSearchModel = withSearchModel
        )
    }

    fun setAllowMobileData(allow: Boolean) {
        allowMobileData.value = allow
        // Apply right away to a download that is waiting for Wi-Fi.
        if (state.value.active) start()
    }

    fun start() {
        speed.reset()
        if (withSearchModel) downloads.start(ModelCatalog.EMBEDDING_GEMMA, allowMobileData.value)
        downloads.start(model, allowMobileData.value)
    }

    fun pause() {
        downloads.pause(model)
        models.refresh()
    }

    companion object {
        const val ARG_MODEL_ID = "modelId"
    }
}
