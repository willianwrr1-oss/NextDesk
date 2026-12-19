package com.nextdesk.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nextdesk.app.backup.BackupManager
import com.nextdesk.app.backup.LocalBackup
import com.nextdesk.app.core.security.PinHasher
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.settings.SettingsRepository
import com.nextdesk.app.core.storage.StorageManager
import com.nextdesk.app.core.storage.StorageUsage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val storage: StorageManager,
    val backups: BackupManager,
) : ViewModel() {
    val prefs: StateFlow<AppPrefs> =
        repository.prefs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPrefs())

    var usage by mutableStateOf<StorageUsage?>(null)
        private set
    var history by mutableStateOf<List<LocalBackup>>(emptyList())
        private set

    fun update(transform: (AppPrefs) -> AppPrefs) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun refreshUsage() { viewModelScope.launch { usage = storage.usage() } }

    fun clearTemporary(onDone: (Long) -> Unit) {
        viewModelScope.launch {
            val freed = storage.clearTemporary()
            usage = storage.usage()
            onDone(freed)
        }
    }

    fun refreshHistory() { viewModelScope.launch { history = backups.listLocal() } }

    fun deleteBackup(file: File) {
        viewModelScope.launch { backups.deleteLocal(file); history = backups.listLocal() }
    }

    /** Confere a senha digitada contra a guardada (PBKDF2, fora da thread principal). */
    suspend fun checkPin(pin: String): Boolean {
        val p = repository.current()
        return p.lockEnabled && withContext(Dispatchers.Default) { PinHasher.verify(pin, p.pinSalt, p.pinHash) }
    }

    fun setPin(pin: String) {
        viewModelScope.launch {
            val salt = PinHasher.newSalt()
            val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin, salt) }
            repository.update { it.copy(pinHash = hash, pinSalt = salt) }
        }
    }

    fun removePin() {
        update { it.copy(pinHash = "", pinSalt = "", biometric = false) }
    }
}
