package com.nextdesk.app.update

import android.content.Context
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.settings.SettingsRepository
import com.nextdesk.app.domain.UpdateAuto
import com.nextdesk.app.domain.UpdateCheck
import com.nextdesk.app.domain.UpdateSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Estado passageiro da tela Update; o que precisa sobreviver fica nas preferências. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val done: Long, val total: Long) : UpdateState {
        /** 0..1, ou -1 quando o tamanho total é desconhecido. */
        val progress: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else -1f
    }
    data object NeedPermission : UpdateState
    data class Failed(val reason: String) : UpdateState
}

class UpdateManager(
    private val context: Context,
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    val installedCode: Long get() = AppUpdater.installedCode(context)

    /** true quando há versão nova que o usuário ainda não mandou ignorar (alimenta o selo do menu). */
    val hasBadge: Flow<Boolean> = settings.prefs.map { UpdateCheck.shouldBadge(it.updateFoundCode, installedCode, it.updateIgnoredCode) }

    fun check() {
        if (_state.value is UpdateState.Checking || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Checking
        scope.launch {
            when (val r = AppUpdater.fetchLatest()) {
                is AppUpdater.CheckResult.Failed -> _state.value = UpdateState.Failed(r.reason)
                is AppUpdater.CheckResult.Ok -> {
                    val rel = r.release
                    val newer = UpdateCheck.isNewer(rel, installedCode)
                    settings.update {
                        it.copy(
                            updateLastCheck = System.currentTimeMillis(),
                            updateFoundCode = if (newer) rel.versionCode ?: 0 else 0,
                            updateFoundName = if (newer) rel.versionName ?: rel.tag else "",
                            updateFoundAt = rel.publishedAt,
                            updateFoundSize = rel.apkSize,
                            updateFoundNotes = rel.notes,
                            updateFoundUrl = rel.apkUrl ?: "",
                        )
                    }
                    _state.value = if (newer) UpdateState.Idle else UpdateState.UpToDate
                }
            }
        }
    }

    /** Chamado ao abrir o app e ao voltar ao primeiro plano. */
    fun maybeAutoCheck() {
        scope.launch {
            val p = settings.current()
            val mode = runCatching { UpdateAuto.valueOf(p.updateAuto) }.getOrDefault(UpdateAuto.MANUAL)
            if (UpdateSchedule.shouldCheck(mode, p.updateHour, p.updateMinute, p.updateLastCheck, System.currentTimeMillis())) check()
        }
    }

    fun installNow(prefs: AppPrefs) {
        val url = prefs.updateFoundUrl
        if (url.isBlank() || _state.value is UpdateState.Downloading) return
        _state.value = UpdateState.Downloading(0L, prefs.updateFoundSize)
        scope.launch {
            _state.value = try {
                val apk = AppUpdater.download(context, url) { d, t -> _state.value = UpdateState.Downloading(d, if (t > 0) t else prefs.updateFoundSize) }
                if (AppUpdater.install(context, apk)) UpdateState.Idle else UpdateState.NeedPermission
            } catch (e: Exception) {
                UpdateState.Failed(e.message ?: "falha no download")
            }
        }
    }

    /** Apaga o APK baixado, se não houver download em andamento. Chamado toda vez que o app abre. */
    fun cleanup() {
        if (_state.value is UpdateState.Downloading) return
        scope.launch(kotlinx.coroutines.Dispatchers.IO) { AppUpdater.cleanup(context) }
    }

    fun openInBrowser(url: String) = AppUpdater.openInBrowser(context, url)

    fun ignore(code: Long) { scope.launch { settings.update { it.copy(updateIgnoredCode = code) } } }
    fun unignore() { scope.launch { settings.update { it.copy(updateIgnoredCode = 0) } } }
    fun setAuto(mode: UpdateAuto, hour: Int, minute: Int) {
        scope.launch { settings.update { it.copy(updateAuto = mode.name, updateHour = hour, updateMinute = minute) } }
    }
}
