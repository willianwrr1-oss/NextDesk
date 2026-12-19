package com.nextdesk.app.ui.settings

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.nextdesk.app.R
import com.nextdesk.app.backup.BackupInfo
import com.nextdesk.app.backup.LocalBackup
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.storage.formatBytes
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm")
private val SHOWN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

/** Backup manual, backup automático local, histórico, importação e restauração com conferência de integridade. */
@Composable
fun BackupSection(vm: SettingsViewModel, prefs: AppPrefs) {
    val manager = vm.backups
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Pair<Uri, BackupInfo>?>(null) }
    var deleting by remember { mutableStateOf<LocalBackup?>(null) }
    val fileName = "NextDesk-backup-" + STAMP.format(Instant.now().atZone(ZoneId.systemDefault())) + ".zip"

    LaunchedEffect(Unit) { vm.refreshHistory() }
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            manager.createBackup(uri)
                .onSuccess { toast(context.getString(R.string.backup_created, it.imageCount)) }
                .onFailure { toast(context.getString(R.string.backup_failed)) }
            busy = false
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            manager.validate(uri)
                .onSuccess { pending = uri to it }
                .onFailure { toast(it.message ?: context.getString(R.string.backup_invalid)) }
            busy = false
        }
    }

    fun shareFile(file: File, mime: String = "application/zip") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.backup_share)))
    }

    fun shareNew() {
        busy = true
        scope.launch {
            val file = File(File(context.cacheDir, "shared"), fileName)
            manager.createBackupFile(file)
                .onSuccess { shareFile(file) }
                .onFailure { toast(context.getString(R.string.backup_failed)) }
            busy = false
        }
    }

    fun checkLocal(file: File) {
        busy = true
        scope.launch {
            val uri = Uri.fromFile(file)
            manager.validate(uri)
                .onSuccess { pending = uri to it }
                .onFailure { toast(it.message ?: context.getString(R.string.backup_invalid)) }
            busy = false
        }
    }

    Hint(stringResource(R.string.backup_explain))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Button(enabled = !busy, onClick = { create.launch(fileName) }) { Text(stringResource(R.string.backup_create)) }
        OutlinedButton(enabled = !busy, onClick = ::shareNew) { Text(stringResource(R.string.backup_share)) }
        OutlinedButton(enabled = !busy, onClick = { pick.launch(arrayOf("application/zip", "application/octet-stream")) }) {
            Text(stringResource(R.string.backup_restore))
        }
        if (busy) CircularProgressIndicator(Modifier.padding(start = 4.dp))
    }

    GroupLabel(stringResource(R.string.backup_auto_title))
    SwitchRow(
        stringResource(R.string.backup_auto), prefs.autoBackup, { v -> vm.update { it.copy(autoBackup = v) } },
        hint = stringResource(R.string.backup_auto_hint),
    )
    if (prefs.autoBackup) {
        ChoiceChips(
            listOf(1 to stringResource(R.string.backup_daily), 7 to stringResource(R.string.backup_weekly)),
            selected = prefs.autoBackupDays, onSelect = { v -> vm.update { it.copy(autoBackupDays = v) } },
        )
        Hint(stringResource(R.string.backup_keep_label))
        ChoiceChips(
            listOf(3, 5, 10).map { it to it.toString() },
            selected = prefs.autoBackupKeep, onSelect = { v -> vm.update { it.copy(autoBackupKeep = v) } },
        )
        Hint(
            if (prefs.lastAutoBackupAt > 0)
                stringResource(R.string.backup_last_auto, SHOWN.format(Instant.ofEpochMilli(prefs.lastAutoBackupAt).atZone(ZoneId.systemDefault())))
            else stringResource(R.string.backup_never_auto),
        )
    }

    GroupLabel(stringResource(R.string.backup_history))
    if (vm.history.isEmpty()) Hint(stringResource(R.string.backup_history_empty))
    vm.history.forEach { item ->
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (item.automatic) R.string.backup_item_auto else R.string.backup_item_safety),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        SHOWN.format(Instant.ofEpochMilli(item.modifiedAt).atZone(ZoneId.systemDefault())) + " · " + formatBytes(item.sizeBytes),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(enabled = !busy, onClick = { checkLocal(item.file) }) { Text(stringResource(R.string.backup_restore_confirm)) }
                TextButton(enabled = !busy, onClick = { shareFile(item.file) }) { Text(stringResource(R.string.backup_share)) }
                TextButton(enabled = !busy, onClick = { deleting = item }) { Text(stringResource(R.string.action_delete)) }
            }
        }
    }

    deleting?.let { item ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.backup_delete_title)) },
            text = { Text(stringResource(R.string.backup_delete_text)) },
            confirmButton = { TextButton(onClick = { vm.deleteBackup(item.file); deleting = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    pending?.let { (uri, info) ->
        AlertDialog(
            onDismissRequest = { if (!busy) pending = null },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.backup_restore_text,
                        SHOWN.format(Instant.ofEpochMilli(info.createdAt).atZone(ZoneId.systemDefault())),
                        info.appVersion, info.imageCount,
                    ),
                )
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        manager.restore(uri)
                            .onSuccess { manager.relaunch() }
                            .onFailure {
                                busy = false
                                pending = null
                                toast(it.message ?: context.getString(R.string.backup_failed))
                            }
                    }
                }) { Text(stringResource(R.string.backup_restore_confirm)) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { pending = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
