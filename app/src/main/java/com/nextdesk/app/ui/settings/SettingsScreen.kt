package com.nextdesk.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nextdesk.app.R

private enum class Category(val title: Int, val icon: ImageVector) {
    APPEARANCE(R.string.settings_appearance, Icons.Filled.Palette),
    AGENDA(R.string.settings_agenda, Icons.Filled.CalendarMonth),
    EDITOR(R.string.settings_editor, Icons.Filled.Edit),
    STORAGE(R.string.settings_storage, Icons.Filled.Storage),
    BACKUP(R.string.settings_backup, Icons.Filled.Backup),
    SECURITY(R.string.settings_security, Icons.Filled.Lock),
    ABOUT(R.string.settings_about, Icons.Filled.Info),
}

/** Configurações: lista de categorias à esquerda e o conteúdo da categoria à direita. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val category = Category.entries[selected.coerceIn(0, Category.entries.lastIndex)]

    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Category.entries.forEachIndexed { index, c ->
                NavigationDrawerItem(
                    label = { Text(stringResource(c.title)) },
                    icon = { Icon(c.icon, contentDescription = null) },
                    selected = index == selected,
                    onClick = { selected = index },
                )
            }
        }
        VerticalDivider()
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle(stringResource(category.title))
            when (category) {
                Category.APPEARANCE -> AppearanceSection(prefs, viewModel::update)
                Category.AGENDA -> AgendaSection(prefs, viewModel::update)
                Category.EDITOR -> EditorSection(prefs, viewModel::update)
                Category.STORAGE -> StorageSection(viewModel)
                Category.BACKUP -> BackupSection(viewModel, prefs)
                Category.SECURITY -> SecuritySection(viewModel, prefs)
                Category.ABOUT -> AboutSection()
            }
        }
    }
}
