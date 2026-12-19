package com.nextdesk.app.core.security

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nextdesk.app.core.settings.AppPrefs

sealed interface UnlockResult {
    data object Ok : UnlockResult
    data class Wrong(val failures: Int) : UnlockResult
    data class Blocked(val seconds: Int) : UnlockResult
}

/**
 * Estado do bloqueio por senha. Vive junto com o processo (AppContainer): girar a tela não bloqueia,
 * abrir o app do zero bloqueia, e voltar depois do tempo escolhido também.
 */
class AppLock {
    var locked by mutableStateOf(true)
        private set
    private var failures = 0
    private var blockedUntil = 0L
    private var leftAt = 0L

    fun unlock() { locked = false; failures = 0; blockedUntil = 0 }

    fun onBackgrounded(now: Long) { leftAt = now }

    fun onForegrounded(now: Long, prefs: AppPrefs) {
        if (prefs.lockEnabled && leftAt != 0L && now - leftAt >= prefs.relockSeconds * 1000L) locked = true
        leftAt = 0L
    }

    fun secondsBlocked(now: Long): Int = if (now < blockedUntil) ((blockedUntil - now + 999) / 1000).toInt() else 0

    fun attempt(pin: String, prefs: AppPrefs, now: Long): UnlockResult {
        val wait = secondsBlocked(now)
        if (wait > 0) return UnlockResult.Blocked(wait)
        if (PinHasher.verify(pin, prefs.pinSalt, prefs.pinHash)) { unlock(); return UnlockResult.Ok }
        failures++
        val delay = LockoutPolicy.delaySeconds(failures)
        if (delay > 0) blockedUntil = now + delay * 1000L
        return UnlockResult.Wrong(failures)
    }
}
