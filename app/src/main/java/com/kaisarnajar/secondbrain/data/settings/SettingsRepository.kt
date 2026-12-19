package com.kaisarnajar.secondbrain.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val WALLPAPER_COLORS = booleanPreferencesKey("wallpaper_colors")
        val WELCOME_DONE = booleanPreferencesKey("welcome_done")
        val CHAT_MODEL_ID = stringPreferencesKey("chat_model_id")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val VOICE_AUTO_SEND = booleanPreferencesKey("voice_auto_send")
        val APP_LOCK = booleanPreferencesKey("app_lock")
        val LOCK_AFTER = stringPreferencesKey("lock_after")
    }

    val themeMode: Flow<ThemeMode> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
    }

    val wallpaperColors: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.WALLPAPER_COLORS] ?: false }

    /** False until the first-launch welcome has been seen. */
    val welcomeDone: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.WELCOME_DONE] ?: false }

    suspend fun setWelcomeDone() {
        context.settingsDataStore.edit { it[Keys.WELCOME_DONE] = true }
    }

    /** The chat model picked in Settings, or null to use the best one for this phone. */
    val chatModelId: Flow<String?> = context.settingsDataStore.data.map { it[Keys.CHAT_MODEL_ID] }

    suspend fun setChatModelId(id: String) {
        context.settingsDataStore.edit { it[Keys.CHAT_MODEL_ID] = id }
    }

    /** The language voice input listens for, as a tag like "hi-IN"; empty follows the phone. */
    val voiceLanguage: Flow<String> = context.settingsDataStore.data.map { it[Keys.VOICE_LANGUAGE].orEmpty() }

    suspend fun setVoiceLanguage(tag: String) {
        context.settingsDataStore.edit { it[Keys.VOICE_LANGUAGE] = tag }
    }

    /** Send a voice question as soon as you stop speaking, without checking it first. */
    val voiceAutoSend: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.VOICE_AUTO_SEND] ?: false }

    suspend fun setVoiceAutoSend(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.VOICE_AUTO_SEND] = enabled }
    }

    /** Ask for fingerprint, face or the screen lock to open the app. */
    val appLock: Flow<Boolean> = context.settingsDataStore.data.map { it[Keys.APP_LOCK] ?: false }

    suspend fun setAppLock(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.APP_LOCK] = enabled }
    }

    /** How long you can be away before the app locks again. */
    val lockAfter: Flow<LockAfter> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.LOCK_AFTER]?.let { runCatching { LockAfter.valueOf(it) }.getOrNull() } ?: LockAfter.ONE_MINUTE
    }

    suspend fun setLockAfter(after: LockAfter) {
        context.settingsDataStore.edit { it[Keys.LOCK_AFTER] = after.name }
    }

    suspend fun setWallpaperColors(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WALLPAPER_COLORS] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}

enum class LockAfter(val millis: Long, val label: String) {
    IMMEDIATELY(0, "Right away"),
    ONE_MINUTE(60_000, "1 min"),
    FIVE_MINUTES(5 * 60_000, "5 min")
}
