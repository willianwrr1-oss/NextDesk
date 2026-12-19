package com.nextdesk.app.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nextdesk.app.R
import com.nextdesk.app.core.settings.AccentColor
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.settings.DateFormatOption
import com.nextdesk.app.core.settings.MenuStyle
import com.nextdesk.app.core.settings.ThemeMode
import com.nextdesk.app.core.storage.formatBytes
import com.nextdesk.app.core.theme.accentPreview
import com.nextdesk.app.notifications.Notifications
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSection(prefs: AppPrefs, update: ((AppPrefs) -> AppPrefs) -> Unit) {
    GroupLabel(stringResource(R.string.settings_theme))
    listOf(
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.SYSTEM to R.string.theme_system,
    ).forEach { (option, label) ->
        Row(
            Modifier.fillMaxWidth()
                .selectable(selected = prefs.theme == option, role = Role.RadioButton, onClick = { update { it.copy(theme = option) } })
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = prefs.theme == option, onClick = null)
            Text(stringResource(label), Modifier.padding(start = 12.dp))
        }
    }

    GroupLabel(stringResource(R.string.settings_accent))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AccentColor.entries.forEach { accent ->
            val chosen = accent == prefs.accent
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(accentPreview(accent))
                    .border(
                        if (chosen) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        CircleShape,
                    )
                    .clickable(role = Role.RadioButton) { update { it.copy(accent = accent) } },
            )
        }
    }
    Hint(stringResource(R.string.settings_accent_names))

    GroupLabel(stringResource(R.string.settings_menu_style))
    listOf(
        MenuStyle.RAIL to R.string.menu_style_rail,
        MenuStyle.DRAWER to R.string.menu_style_drawer,
        MenuStyle.BOTTOM to R.string.menu_style_bottom,
    ).forEach { (option, label) ->
        Row(
            Modifier.fillMaxWidth()
                .selectable(selected = prefs.menuStyle == option, role = Role.RadioButton, onClick = { update { it.copy(menuStyle = option) } })
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = prefs.menuStyle == option, onClick = null)
            Text(stringResource(label), Modifier.padding(start = 12.dp))
        }
    }
    Hint(stringResource(R.string.settings_menu_style_hint))

    GroupLabel(stringResource(R.string.settings_font_size))
    ChoiceChips(
        listOf(
            0.9f to stringResource(R.string.font_small), 1f to stringResource(R.string.font_normal),
            1.15f to stringResource(R.string.font_large), 1.3f to stringResource(R.string.font_xlarge),
        ),
        selected = prefs.fontScale, onSelect = { v -> update { it.copy(fontScale = v) } },
    )
    Text(stringResource(R.string.font_sample), style = MaterialTheme.typography.bodyLarge)
}

@Composable
fun AgendaSection(prefs: AppPrefs, update: ((AppPrefs) -> AppPrefs) -> Unit) {
    val context = LocalContext.current
    GroupLabel(stringResource(R.string.settings_first_day))
    ChoiceChips(
        listOf(7 to stringResource(R.string.day_sunday), 1 to stringResource(R.string.day_monday)),
        selected = prefs.firstDay, onSelect = { v -> update { it.copy(firstDay = v) } },
    )

    GroupLabel(stringResource(R.string.settings_date_format))
    val today = LocalDate.now()
    ChoiceChips(
        DateFormatOption.entries.map { it to DateTimeFormatter.ofPattern(it.pattern).format(today) },
        selected = prefs.dateFormat, onSelect = { v -> update { it.copy(dateFormat = v) } },
    )

    GroupLabel(stringResource(R.string.settings_notifications))
    val allowed = Notifications.hasPermission(context)
    Hint(stringResource(if (allowed) R.string.notif_status_on else R.string.notif_status_off))
    OutlinedButton(onClick = {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }) { Text(stringResource(R.string.notif_open_settings)) }

    if (Build.VERSION.SDK_INT >= 31 && Build.VERSION.SDK_INT <= 32) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (!alarms.canScheduleExactAlarms()) {
            Hint(stringResource(R.string.notif_exact_off))
            OutlinedButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }) { Text(stringResource(R.string.notif_exact_open)) }
        }
    }
}

@Composable
fun EditorSection(prefs: AppPrefs, update: ((AppPrefs) -> AppPrefs) -> Unit) {
    GroupLabel(stringResource(R.string.settings_pen_width))
    ChoiceChips(
        listOf(
            1.5f to stringResource(R.string.pen_thin), 2.5f to stringResource(R.string.pen_medium), 4f to stringResource(R.string.pen_thick),
        ),
        selected = prefs.penWidth, onSelect = { v -> update { it.copy(penWidth = v) } },
    )
    SwitchRow(
        stringResource(R.string.settings_pen_only), prefs.penOnly, { v -> update { it.copy(penOnly = v) } },
        hint = stringResource(R.string.settings_pen_only_hint),
    )
    Hint(stringResource(R.string.settings_editor_note))
}

@Composable
fun StorageSection(vm: SettingsViewModel) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.refreshUsage() }
    val usage = vm.usage
    if (usage == null) {
        Hint(stringResource(R.string.storage_loading))
        return
    }
    StorageRow(R.string.storage_database, formatBytes(usage.database))
    StorageRow(R.string.storage_images, stringResource(R.string.storage_count, formatBytes(usage.images), usage.imageCount))
    StorageRow(R.string.storage_backups, stringResource(R.string.storage_count, formatBytes(usage.backups), usage.backupCount))
    StorageRow(R.string.storage_temp, formatBytes(usage.temporary))
    StorageRow(R.string.storage_total, formatBytes(usage.total))
    Hint(stringResource(R.string.storage_attachments_note))
    Button(onClick = {
        vm.clearTemporary { freed ->
            Toast.makeText(context, context.getString(R.string.storage_cleared, formatBytes(freed)), Toast.LENGTH_LONG).show()
        }
    }) { Text(stringResource(R.string.storage_clear)) }
}

@Composable
private fun StorageRow(label: Int, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(label))
        Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
