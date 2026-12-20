package com.nextdesk.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.ui.graphics.vector.ImageVector
import com.nextdesk.app.R

const val EDITOR_ROUTE = "editor/{pageId}"
const val NOTEBOOK_DETAIL_ROUTE = "cadernos/{notebookId}"

/** Os dez itens do menu principal, na ordem do projeto. */
enum class Destination(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    Home("inicio", R.string.nav_home, Icons.Filled.Home),
    Agenda("agenda", R.string.nav_agenda, Icons.Filled.CalendarMonth),
    Notebooks("cadernos", R.string.nav_notebooks, Icons.Filled.AutoStories),
    Templates("templates", R.string.nav_templates, Icons.Filled.Dashboard),
    Tasks("tarefas", R.string.nav_tasks, Icons.Filled.TaskAlt),
    Documents("documentos", R.string.nav_documents, Icons.Filled.Description),
    Favorites("favoritos", R.string.nav_favorites, Icons.Filled.Star),
    Search("pesquisa", R.string.nav_search, Icons.Filled.Search),
    Settings("configuracoes", R.string.nav_settings, Icons.Filled.Settings),
    Update("update", R.string.nav_update, Icons.Filled.Download),
}
