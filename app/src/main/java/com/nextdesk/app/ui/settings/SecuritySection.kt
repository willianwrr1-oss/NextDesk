package com.nextdesk.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.core.security.Biometrics
import com.nextdesk.app.core.security.PinHasher
import com.nextdesk.app.core.settings.AppPrefs
import kotlinx.coroutines.launch

private enum class PinAction { SET, CHANGE, REMOVE }

@Composable
fun SecuritySection(vm: SettingsViewModel, prefs: AppPrefs) {
    val context = LocalContext.current
    var action by remember { mutableStateOf<PinAction?>(null) }

    Hint(stringResource(R.string.security_intro))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!prefs.lockEnabled) {
            Button(onClick = { action = PinAction.SET }) { Text(stringResource(R.string.security_set)) }
        } else {
            Button(onClick = { action = PinAction.CHANGE }) { Text(stringResource(R.string.security_change)) }
            OutlinedButton(onClick = { action = PinAction.REMOVE }) { Text(stringResource(R.string.security_remove)) }
        }
    }

    if (prefs.lockEnabled) {
        val canBio = Biometrics.available(context)
        SwitchRow(
            stringResource(R.string.security_biometric), prefs.biometric && canBio, { v -> vm.update { it.copy(biometric = v) } },
            hint = stringResource(if (canBio) R.string.security_biometric_hint else R.string.security_biometric_missing),
            enabled = canBio,
        )
        GroupLabel(stringResource(R.string.security_relock))
        ChoiceChips(
            listOf(15 to stringResource(R.string.relock_15s), 60 to stringResource(R.string.relock_1m), 300 to stringResource(R.string.relock_5m)),
            selected = prefs.relockSeconds, onSelect = { v -> vm.update { it.copy(relockSeconds = v) } },
        )
    }

    SwitchRow(
        stringResource(R.string.security_secure_screen), prefs.secureScreen, { v -> vm.update { it.copy(secureScreen = v) } },
        hint = stringResource(R.string.security_secure_screen_hint),
    )
    GroupLabel(stringResource(R.string.security_delete_title))
    Hint(stringResource(R.string.security_delete_text))

    action?.let { PinDialog(it, vm) { action = null } }
}

@Composable
private fun PinDialog(action: PinAction, vm: SettingsViewModel, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var current by remember { mutableStateOf("") }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    val needsCurrent = action != PinAction.SET
    val needsNew = action != PinAction.REMOVE

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(when (action) {
            PinAction.SET -> R.string.security_set
            PinAction.CHANGE -> R.string.security_change
            PinAction.REMOVE -> R.string.security_remove
        })) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsNew) Text(stringResource(R.string.security_warning))
                if (needsCurrent) PinField(current, R.string.security_current) { current = it; error = null }
                if (needsNew) {
                    PinField(first, R.string.security_new) { first = it; error = null }
                    PinField(second, R.string.security_confirm) { second = it; error = null }
                }
                error?.let { Text(stringResource(it), color = androidx.compose.material3.MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    if (needsCurrent && !vm.checkPin(current)) { error = R.string.security_err_current; return@launch }
                    if (needsNew) {
                        if (!PinHasher.isValidNewPin(first)) { error = R.string.security_err_length; return@launch }
                        if (first != second) { error = R.string.security_err_match; return@launch }
                        vm.setPin(first)
                    } else vm.removePin()
                    onClose()
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun PinField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.take(PinHasher.MAX_LENGTH)) },
        label = { Text(stringResource(label)) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}
