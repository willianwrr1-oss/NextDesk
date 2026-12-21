package com.nextdesk.app.ui.update

import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.BuildConfig
import com.nextdesk.app.R
import com.nextdesk.app.core.AppContainer
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.storage.formatBytes
import com.nextdesk.app.domain.UpdateAuto
import com.nextdesk.app.update.UpdateState
import java.text.DateFormat
import java.util.Date

private val BadgeGreen = Color(0xFF1D9E75)
private val BadgeYellow = Color(0xFFFAC775)

/** Selo do menu: círculo verde com "!" amarelo e um halo que pulsa (sem animação se o aparelho reduz animações). */
@Composable
fun UpdateBadge(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val pulse = if (animate) {
        val t = rememberInfiniteTransition(label = "badge")
        val s by t.animateFloat(1f, 2f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "scale")
        s
    } else 1f
    Box(modifier.size(16.dp), contentAlignment = Alignment.Center) {
        if (animate) Box(Modifier.size(12.dp).scale(pulse).alpha((2f - pulse).coerceIn(0f, 0.6f)).clip(CircleShape).background(BadgeGreen))
        Box(Modifier.size(14.dp).clip(CircleShape).background(BadgeGreen), contentAlignment = Alignment.Center) {
            Text("!", color = BadgeYellow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun UpdateScreen(container: AppContainer) {
    val manager = container.updateManager
    val prefs by container.settingsRepository.prefs.collectAsStateWithLifecycle(initialValue = AppPrefs())
    val state by manager.state.collectAsStateWithLifecycle()
    val installed = manager.installedCode
    val hasNew = prefs.updateFoundCode > installed
    val ignored = hasNew && prefs.updateFoundCode == prefs.updateIgnoredCode
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val dateOnly = remember { DateFormat.getDateInstance(DateFormat.SHORT) }
    var timeDialog by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.update_installed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.update_last_check) + ": " +
                        if (prefs.updateLastCheck > 0) fmt.format(Date(prefs.updateLastCheck)) else stringResource(R.string.update_never),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                when (val s = state) {
                    UpdateState.Checking -> Text(stringResource(R.string.update_checking))
                    UpdateState.UpToDate -> Text(stringResource(R.string.update_up_to_date), color = BadgeGreen)
                    UpdateState.NeedPermission -> Text(stringResource(R.string.update_need_permission), color = MaterialTheme.colorScheme.error)
                    is UpdateState.Failed -> Text(stringResource(R.string.update_failed, s.reason), color = MaterialTheme.colorScheme.error)
                    else -> if (!hasNew && prefs.updateLastCheck > 0) Text(stringResource(R.string.update_up_to_date), color = BadgeGreen)
                }
                Button(onClick = { dismissed = false; manager.check() }, enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading) {
                    Text(stringResource(R.string.update_check_now))
                }
            }
        }

        if (hasNew && !dismissed) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!ignored) UpdateBadge()
                        Text(stringResource(R.string.update_new_version, prefs.updateFoundName), style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        stringResource(R.string.update_new_meta, if (prefs.updateFoundAt > 0) dateOnly.format(Date(prefs.updateFoundAt)) else "—", formatBytes(prefs.updateFoundSize)),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (prefs.updateFoundNotes.isNotBlank()) Text(prefs.updateFoundNotes)
                    Text(stringResource(R.string.update_keeps_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.update_notices), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (ignored) Text(stringResource(R.string.update_ignored, prefs.updateFoundName), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val s = state
                    if (s is UpdateState.Downloading) {
                        if (s.progress >= 0f) {
                            Text(stringResource(R.string.update_downloading, (s.progress * 100).toInt()))
                            LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                        } else {
                            Text(stringResource(R.string.update_downloading_size, formatBytes(s.done)))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { manager.installNow(prefs) }) { Text(stringResource(R.string.update_now)) }
                            OutlinedButton(onClick = { dismissed = true }) { Text(stringResource(R.string.update_later)) }
                            if (ignored) OutlinedButton(onClick = manager::unignore) { Text(stringResource(R.string.update_unignore)) }
                            else OutlinedButton(onClick = { manager.ignore(prefs.updateFoundCode) }) { Text(stringResource(R.string.update_ignore)) }
                        }
                    }
                    if (s is UpdateState.Failed && prefs.updateFoundUrl.isNotBlank()) {
                        OutlinedButton(onClick = { manager.openInBrowser(prefs.updateFoundUrl) }) { Text(stringResource(R.string.update_browser)) }
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.update_auto_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.update_auto_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val mode = runCatching { UpdateAuto.valueOf(prefs.updateAuto) }.getOrDefault(UpdateAuto.MANUAL)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        UpdateAuto.MANUAL to R.string.update_auto_manual, UpdateAuto.OPEN to R.string.update_auto_open,
                        UpdateAuto.DAILY to R.string.update_auto_daily, UpdateAuto.WEEKLY to R.string.update_auto_weekly,
                    ).forEach { (m, label) ->
                        FilterChip(selected = mode == m, onClick = { manager.setAuto(m, prefs.updateHour, prefs.updateMinute) }, label = { Text(stringResource(label)) })
                    }
                }
                if (mode == UpdateAuto.DAILY || mode == UpdateAuto.WEEKLY) {
                    OutlinedButton(onClick = { timeDialog = true }) {
                        Text(stringResource(R.string.update_auto_time, "%02d:%02d".format(prefs.updateHour, prefs.updateMinute)))
                    }
                }
            }
        }
    }

    if (timeDialog) {
        val ts = rememberTimePickerState(prefs.updateHour, prefs.updateMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { timeDialog = false },
            text = { TimePicker(ts) },
            confirmButton = {
                TextButton(onClick = {
                    manager.setAuto(runCatching { UpdateAuto.valueOf(prefs.updateAuto) }.getOrDefault(UpdateAuto.DAILY), ts.hour, ts.minute)
                    timeDialog = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
        )
    }
}
