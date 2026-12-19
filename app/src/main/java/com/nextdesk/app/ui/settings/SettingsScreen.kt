package com.nextdesk.app.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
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

/**
 * Configurações. Em tablet deitado: categorias à esquerda e conteúdo à direita.
 * Em retrato: uma lista de categorias em tela cheia e, ao tocar, o conteúdo em tela cheia com seta de voltar.
 */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val config = LocalConfiguration.current
    val stacked = config.screenWidthDp <= config.screenHeightDp
    // -1 = lista de categorias (só no modo empilhado)
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val last = Category.entries.lastIndex

    if (stacked) {
        BackHandler(enabled = selected >= 0) { selected = -1 }
        if (selected < 0) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                Category.entries.forEachIndexed { index, c ->
                    ListItem(
                        headlineContent = { Text(stringResource(c.title), style = MaterialTheme.typography.titleMedium) },
                        leadingContent = { Icon(c.icon, contentDescription = null) },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        modifier = Modifier.clickable { selected = index },
                    )
                    if (index < last) HorizontalDivider()
                }
            }
        } else {
            val category = Category.entries[selected.coerceIn(0, last)]
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = -1 }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back_to_list))
                    }
                    SectionTitle(stringResource(category.title))
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) { CategoryContent(category, viewModel, prefs) }
            }
        }
    } else {
        val index = selected.coerceIn(0, last)
        val category = Category.entries[index]
        Row(Modifier.fillMaxSize()) {
            Column(
                Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Category.entries.forEachIndexed { i, c ->
                    NavigationDrawerItem(
                        label = { Text(stringResource(c.title)) },
                        icon = { Icon(c.icon, contentDescription = null) },
                        selected = i == index,
                        onClick = { selected = i },
                    )
                }
            }
            VerticalDivider()
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SectionTitle(stringResource(category.title))
                CategoryContent(category, viewModel, prefs)
            }
        }
    }
}

@Composable
private fun CategoryContent(category: Category, viewModel: SettingsViewModel, prefs: com.nextdesk.app.core.settings.AppPrefs) {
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
