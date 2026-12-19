package com.kaisarnajar.secondbrain.security

import com.kaisarnajar.secondbrain.data.settings.LockAfter
import com.kaisarnajar.secondbrain.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class LockState { LOADING, LOCKED, UNLOCKED }

/**
 * Whether the app is locked. With the lock on, it starts locked and locks again when
 * you come back after being away; unlocking is the phone's biometric prompt.
 */
class AppLockState(
    enabled: Flow<Boolean>,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(LockState.LOADING)
    val state: StateFlow<LockState> = _state.asStateFlow()

    @Volatile private var lockOn = false
    private var awaySince: Long? = null
    /** True while the unlock prompt shows, which may take the user out of the app (to the PIN screen). */
    @Volatile var authenticating = false

    init {
        scope.launch {
            enabled.collect { on ->
                val first = _state.value == LockState.LOADING
                lockOn = on
                _state.value = when {
                    !on -> LockState.UNLOCKED
                    first -> LockState.LOCKED
                    else -> _state.value // Turning it on doesn't lock you out right away.
                }
            }
        }
    }

    fun onLeave() {
        if (!authenticating) awaySince = now()
    }

    fun onReturn() {
        val since = awaySince ?: return
        awaySince = null
        if (lockOn && _state.value == LockState.UNLOCKED && now() - since >= timeoutMillis()) {
            _state.value = LockState.LOCKED
        }
    }

    fun unlocked() {
        authenticating = false
        _state.value = LockState.UNLOCKED
    }

    /** How long you may be away before it locks again. */
    var timeoutMillis: () -> Long = { 0L }
}

@Singleton
class AppLock @Inject constructor(settings: SettingsRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val lock = AppLockState(settings.appLock, scope)

    /** Whether the lock is on, for hiding the app's content in recent apps. */
    val enabled: StateFlow<Boolean> = settings.appLock.stateIn(scope, SharingStarted.Eagerly, false)

    @Volatile private var after = LockAfter.ONE_MINUTE.millis

    init {
        lock.timeoutMillis = { after }
        scope.launch { settings.lockAfter.collect { after = it.millis } }
    }
}
