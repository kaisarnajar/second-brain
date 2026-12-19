package com.kaisarnajar.secondbrain.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.ai.InstallState
import com.kaisarnajar.secondbrain.ai.ModelCatalog
import com.kaisarnajar.secondbrain.ai.ModelInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhoneCheck(
    val ramGb: Double,
    val freeBytes: Long,
    val model: ModelInfo,
    val installed: Boolean,
    val enoughSpace: Boolean
)

@HiltViewModel
class WelcomeViewModel @Inject constructor(
    private val models: ModelManager,
    private val settings: SettingsRepository
) : ViewModel() {

    private val recommended = ModelCatalog.defaultChatModel(models.totalRamGb)

    val phone: StateFlow<PhoneCheck> = models.statuses
        .map { check(it[recommended.id]?.state == InstallState.INSTALLED) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, check(models.isInstalled(recommended)))

    private fun check(installed: Boolean) = PhoneCheck(
        ramGb = models.totalRamGb,
        freeBytes = models.freeBytes(),
        model = recommended,
        installed = installed,
        enoughSpace = installed || models.hasSpaceFor(recommended)
    )

    fun finish(then: () -> Unit) {
        viewModelScope.launch {
            settings.setWelcomeDone()
            then()
        }
    }
}
