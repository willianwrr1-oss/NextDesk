package com.nextdesk.app.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nextdesk.app.BuildConfig
import com.nextdesk.app.R

private enum class AboutDialog { LICENSES, HISTORY, PRIVACY }

@Composable
fun AboutSection() {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<AboutDialog?>(null) }
    val contact = stringResource(R.string.about_contact)

    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
    Hint(stringResource(R.string.about_tagline))
    InfoRow(R.string.about_developer, stringResource(R.string.about_developer_name))
    InfoRow(R.string.about_version, BuildConfig.VERSION_NAME)
    InfoRow(R.string.about_build, BuildConfig.VERSION_CODE.toString())
    InfoRow(R.string.about_copyright, stringResource(R.string.about_copyright_text))
    if (contact.isNotBlank()) {
        InfoRow(R.string.about_contact_label, contact)
        if ('@' in contact) {
            OutlinedButton(onClick = {
                context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$contact")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text(stringResource(R.string.about_send_email)) }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { dialog = AboutDialog.HISTORY }) { Text(stringResource(R.string.about_history)) }
        OutlinedButton(onClick = { dialog = AboutDialog.LICENSES }) { Text(stringResource(R.string.about_licenses)) }
        OutlinedButton(onClick = { dialog = AboutDialog.PRIVACY }) { Text(stringResource(R.string.about_privacy)) }
    }

    dialog?.let { which ->
        val title = when (which) {
            AboutDialog.LICENSES -> R.string.about_licenses
            AboutDialog.HISTORY -> R.string.about_history
            AboutDialog.PRIVACY -> R.string.about_privacy
        }
        AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text(stringResource(title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (which) {
                        AboutDialog.LICENSES -> {
                            Text(stringResource(R.string.about_licenses_intro))
                            stringArrayResource(R.array.about_license_list).forEach { Text(it) }
                        }
                        AboutDialog.HISTORY -> stringArrayResource(R.array.about_changelog).forEach { Text(it) }
                        AboutDialog.PRIVACY -> stringResource(R.string.about_privacy_text).split("\n\n").forEach { Text(it) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
private fun InfoRow(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(label), Modifier.weight(0.4f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(0.6f))
    }
}
