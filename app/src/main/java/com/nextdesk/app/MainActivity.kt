package com.nextdesk.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.nextdesk.app.core.AppFormats
import com.nextdesk.app.core.security.Biometrics
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.theme.NextDeskTheme
import com.nextdesk.app.navigation.NextDeskShell
import com.nextdesk.app.notifications.Notifications
import com.nextdesk.app.ui.lock.LockScreen
import com.nextdesk.app.ui.splash.AnimatedSplash
import kotlinx.coroutines.launch
import java.time.DayOfWeek

class MainActivity : FragmentActivity() {
    private var latest = AppPrefs()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        askNotificationPermissionOnce()
        val container = (application as NextDeskApp).container
        container.updateManager.cleanup()
        lifecycleScope.launch {
            container.settingsRepository.prefs.collect {
                latest = it
                applySecureFlag(it.secureScreen)
            }
        }
        setContent {
            val loaded by container.settingsRepository.prefs.collectAsStateWithLifecycle(initialValue = null)
            var showSplash by rememberSaveable { mutableStateOf(true) }
            // Enquanto as preferências não chegam não se sabe se há senha: não mostra nada do app.
            val prefs = loaded
            if (prefs != null) {
                AppFormats.datePattern = prefs.dateFormat.pattern
                AppFormats.firstDay = DayOfWeek.of(prefs.firstDay)

                val lock = container.appLock
                val locked = prefs.lockEnabled && lock.locked
                val canUseBiometric = prefs.biometric && Biometrics.available(this)
                val askBiometric: () -> Unit = {
                    Biometrics.prompt(this, getString(R.string.lock_title), getString(R.string.action_cancel)) { lock.unlock() }
                }

                NextDeskTheme(prefs.theme, prefs.accent, prefs.fontScale) {
                    Box(Modifier) {
                        Box(if (locked) Modifier.clearAndSetSemantics { } else Modifier) { NextDeskShell(container) }
                        if (locked) {
                            LockScreen(
                                secondsBlocked = { lock.secondsBlocked(System.currentTimeMillis()) },
                                onSubmit = { lock.attempt(it, prefs, System.currentTimeMillis()) },
                                biometricAvailable = canUseBiometric,
                                onBiometric = askBiometric,
                            )
                        }
                        if (showSplash && prefs.splash) AnimatedSplash(onFinished = { showSplash = false })
                    }
                }
                // Sem senha o app nasce destravado; assim, ao ativar a senha, a tela não bloqueia na hora.
                LaunchedEffect(prefs.lockEnabled) { if (!prefs.lockEnabled) lock.unlock() }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        (application as NextDeskApp).container.appLock.onBackgrounded(System.currentTimeMillis())
    }

    override fun onStart() {
        super.onStart()
        (application as NextDeskApp).container.appLock.onForegrounded(System.currentTimeMillis(), latest)
    }

    private fun applySecureFlag(secure: Boolean) {
        if (secure) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Pede a permissão de notificação (Android 13+) na primeira abertura; sem ela os lembretes não aparecem. */
    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < 33 || Notifications.hasPermission(this)) return
        val prefs = getSharedPreferences("nextdesk", MODE_PRIVATE)
        if (prefs.getBoolean("asked_notifications", false)) return
        prefs.edit().putBoolean("asked_notifications", true).apply()
        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }
}
