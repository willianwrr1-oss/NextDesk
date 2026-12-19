package com.nextdesk.app.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.core.security.UnlockResult
import kotlinx.coroutines.delay

/** Tela de bloqueio: cobre o app inteiro (e engole os toques) até a senha ou a biometria. */
@Composable
fun LockScreen(
    secondsBlocked: () -> Int,
    onSubmit: (String) -> UnlockResult,
    biometricAvailable: Boolean,
    onBiometric: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<Int?>(null) }
    var wait by remember { mutableStateOf(secondsBlocked()) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (biometricAvailable) onBiometric()
        runCatching { focus.requestFocus() }
    }
    LaunchedEffect(wait) {
        if (wait > 0) { delay(1000); wait = secondsBlocked() }
    }

    fun submit() {
        if (pin.isEmpty() || wait > 0) return
        when (val result = onSubmit(pin)) {
            is UnlockResult.Ok -> Unit
            is UnlockResult.Wrong -> { message = R.string.lock_wrong; pin = ""; wait = secondsBlocked() }
            is UnlockResult.Blocked -> { message = R.string.lock_blocked; wait = result.seconds }
        }
    }

    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.lock_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = pin, onValueChange = { pin = it.take(32); message = null },
                label = { Text(stringResource(R.string.lock_password)) },
                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                isError = message != null,
                supportingText = {
                    val text = when {
                        wait > 0 -> stringResource(R.string.lock_wait, wait)
                        message != null -> stringResource(message!!)
                        else -> ""
                    }
                    if (text.isNotEmpty()) Text(text)
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = wait == 0 && pin.isNotEmpty(), onClick = ::submit) { Text(stringResource(R.string.lock_enter)) }
                if (biometricAvailable) OutlinedButton(onClick = onBiometric) { Text(stringResource(R.string.lock_biometric)) }
            }
        }
    }
}

private fun Modifier.padding(16.dp): Modifier = this.then(Modifier.padding(16.dp))
