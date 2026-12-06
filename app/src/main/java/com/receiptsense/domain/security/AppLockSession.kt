package com.receiptsense.domain.security

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether this run of the app has already been unlocked. Kept in memory on purpose: the
 * app is locked again whenever it goes to the background and on every new launch, so the
 * device's own credential check is what protects the vault, not this flag.
 *
 * Two things must never make the app lose work. The device's credential prompt runs in its
 * own task, so the app stops behind it while the user is confirming it is them; that stop
 * must not lock the vault again. And an action pressed while the vault is locked is kept and
 * run the moment it unlocks, so a save is never dropped by the lock screen.
 */
@Singleton
class AppLockSession @Inject constructor() {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    /** Whether the app lock is turned on at all; with it off nothing ever waits. */
    private val _enabled = MutableStateFlow(false)

    /** True from the moment the credential prompt opens until its answer arrives. */
    private val _authenticating = MutableStateFlow(false)
    val authenticating: StateFlow<Boolean> = _authenticating.asStateFlow()

    private var pending: (() -> Unit)? = null

    /**
     * Follows the setting. Turning the lock off counts as unlocked, so an action pressed while
     * the lock is off runs at once instead of waiting for a prompt that never comes.
     */
    fun setEnabled(enabled: Boolean) {
        _enabled.value = enabled
        if (!enabled) _unlocked.value = true
    }

    fun beginAuthentication() {
        _authenticating.value = true
    }

    fun endAuthentication() {
        _authenticating.value = false
    }

    fun unlock() {
        _unlocked.value = true
        val action = pending ?: return
        pending = null
        action()
    }

    fun lock() {
        // The credential prompt is part of this app's own flow: locking behind it would
        // ask for the same credential twice and throw away what the user was doing.
        if (!_enabled.value || _authenticating.value) return
        _unlocked.value = false
    }

    /**
     * Runs an action now, or after the vault is unlocked when the lock is on and waiting.
     * The action is kept once, so pressing the same thing again cannot run it twice.
     */
    fun runWhenUnlocked(action: () -> Unit) {
        if (!_enabled.value || _unlocked.value) {
            action()
        } else {
            pending = action
        }
    }
}
