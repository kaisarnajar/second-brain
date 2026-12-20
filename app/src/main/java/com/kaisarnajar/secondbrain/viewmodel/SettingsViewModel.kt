package com.kaisarnajar.secondbrain.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kaisarnajar.secondbrain.data.settings.LockAfter
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import com.kaisarnajar.secondbrain.data.settings.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import android.content.Context
import com.kaisarnajar.secondbrain.data.local.DatabaseEncryption
import com.kaisarnajar.secondbrain.di.DatabaseModule
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    @ApplicationContext context: Context
) : ViewModel() {

    /** Whether the notes database is encrypted (it stays plain only if moving it over failed). */
    val encrypted: Boolean = DatabaseEncryption.stateOf(context.getDatabasePath(DatabaseModule.DATABASE_NAME)) ==
        DatabaseEncryption.State.ENCRYPTED

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val wallpaperColors: StateFlow<Boolean> = settings.wallpaperColors
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setWallpaperColors(enabled: Boolean) {
        viewModelScope.launch { settings.setWallpaperColors(enabled) }
    }

    val voiceLanguage: StateFlow<String> = settings.voiceLanguage
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val voiceAutoSend: StateFlow<Boolean> = settings.voiceAutoSend
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setVoiceAutoSend(enabled: Boolean) {
        viewModelScope.launch { settings.setVoiceAutoSend(enabled) }
    }

    fun setVoiceLanguage(tag: String) {
        viewModelScope.launch { settings.setVoiceLanguage(tag) }
    }

    val appLock: StateFlow<Boolean> = settings.appLock
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val lockAfter: StateFlow<LockAfter> = settings.lockAfter
        .stateIn(viewModelScope, SharingStarted.Eagerly, LockAfter.ONE_MINUTE)

    fun setLockAfter(after: LockAfter) {
        viewModelScope.launch { settings.setLockAfter(after) }
    }

    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch { settings.setAppLock(enabled) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }
}
