package com.kaisarnajar.secondbrain.security

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLockStateTest {

    private var time = 0L
    private val enabled = MutableStateFlow(true)
    private fun lock() = AppLockState(enabled, CoroutineScope(Dispatchers.Unconfined)) { time }

    @Test
    fun startsLockedWhenOn() {
        assertEquals(LockState.LOCKED, lock().state.value)
    }

    @Test
    fun startsUnlockedWhenOff() {
        enabled.value = false
        assertEquals(LockState.UNLOCKED, lock().state.value)
    }

    @Test
    fun locksAgainAfterBeingAwayLongEnough() {
        val lock = lock().apply { timeoutMillis = { 60_000 } }
        lock.unlocked()
        lock.onLeave(); time += 30_000; lock.onReturn()
        assertEquals(LockState.UNLOCKED, lock.state.value)
        lock.onLeave(); time += 60_000; lock.onReturn()
        assertEquals(LockState.LOCKED, lock.state.value)
    }

    @Test
    fun thePinScreenDoesNotCountAsLeaving() {
        val lock = lock()
        lock.unlocked()
        lock.authenticating = true
        lock.onLeave(); time += 120_000; lock.onReturn()
        assertEquals(LockState.UNLOCKED, lock.state.value)
    }

    @Test
    fun turningItOnDoesNotLockYouOutAndOffUnlocks() {
        enabled.value = false
        val lock = lock()
        enabled.value = true
        assertEquals(LockState.UNLOCKED, lock.state.value)
        lock.onLeave(); lock.onReturn()
        assertEquals(LockState.LOCKED, lock.state.value)
        enabled.value = false
        assertEquals(LockState.UNLOCKED, lock.state.value)
    }
}
