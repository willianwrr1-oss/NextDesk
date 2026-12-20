package com.nextdesk.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.nextdesk.app.R
import com.nextdesk.app.core.AppContainer
import com.nextdesk.app.ui.agenda.AgendaScreen
import com.nextdesk.app.ui.agenda.AgendaViewModel
import com.nextdesk.app.ui.common.PlaceholderScreen
import com.nextdesk.app.ui.dashboard.DashboardScreen
import com.nextdesk.app.ui.dashboard.DashboardViewModel
import com.nextdesk.app.ui.editor.EditorScreen
import com.nextdesk.app.ui.editor.EditorViewModel
import com.nextdesk.app.ui.documents.DocumentsScreen
import com.nextdesk.app.ui.documents.DocumentsViewModel
import com.nextdesk.app.ui.favorites.FavoritesScreen
import com.nextdesk.app.ui.favorites.FavoritesViewModel
import com.nextdesk.app.ui.notebooks.NotebookDetailScreen
import com.nextdesk.app.ui.notebooks.NotebookDetailViewModel
import com.nextdesk.app.ui.notebooks.NotebooksScreen
import com.nextdesk.app.ui.notebooks.NotebooksViewModel
import com.nextdesk.app.ui.settings.SettingsScreen
import com.nextdesk.app.ui.tasks.TasksScreen
import com.nextdesk.app.ui.tasks.TasksViewModel
import com.nextdesk.app.ui.templates.TemplatesScreen
import com.nextdesk.app.ui.templates.TemplatesViewModel
import com.nextdesk.app.ui.settings.SettingsViewModel

@Composable
fun NextDeskNavHost(
    navController: NavHostController,
    container: AppContainer,
    onNavigate: (Destination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val openNotebook: (Long) -> Unit = { id -> navController.navigate("cadernos/$id") }

    NavHost(navController, startDestination = Destination.Home.route, modifier = modifier) {
        composable(Destination.Home.route) {
            val vm: DashboardViewModel = viewModel(factory = viewModelFactory {
                initializer {
                    DashboardViewModel(
                        container.notebookRepository,
                        container.agendaRepository,
                        container.taskRepository,
                    )
                }
            })
            DashboardScreen(vm, onNavigate)
        }
        composable(Destination.Agenda.route) {
            val vm: AgendaViewModel = viewModel(factory = viewModelFactory {
                initializer {
                    AgendaViewModel(container.agendaRepository, container.categoryRepository, container.notebookRepository)
                }
            })
            AgendaScreen(vm)
        }
        composable(Destination.Notebooks.route) {
            val vm: NotebooksViewModel = viewModel(factory = viewModelFactory {
                initializer {
                    NotebooksViewModel(container.notebookRepository, container.pageRepository, container.categoryRepository)
                }
            })
            NotebooksScreen(vm, openNotebook)
        }
        composable(
            NOTEBOOK_DETAIL_ROUTE,
            arguments = listOf(navArgument("notebookId") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("notebookId") ?: 0L
            val vm: NotebookDetailViewModel = viewModel(key = "notebook-$id", factory = viewModelFactory {
                initializer {
                    NotebookDetailViewModel(id, container.notebookRepository, container.pageRepository)
                }
            })
            NotebookDetailScreen(
                vm,
                container.pdfExporter,
                onBack = { navController.popBackStack() },
                onOpenPage = { pageId -> navController.navigate("editor/$pageId") },
            )
        }
        composable(
            EDITOR_ROUTE,
            arguments = listOf(navArgument("pageId") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("pageId") ?: 0L
            val vm: EditorViewModel = viewModel(key = "editor-$id", factory = viewModelFactory {
                initializer {
                    EditorViewModel(id, container.pageContentRepository, container.pageRepository, container.appScope, container.imageStore, container.templateRepository, container.settingsRepository)
                }
            })
            EditorScreen(
                vm,
                container.pdfExporter,
                onBack = { navController.popBackStack() },
                onOpenPage = { newId ->
                    navController.navigate("editor/$newId") { popUpTo(EDITOR_ROUTE) { inclusive = true } }
                },
            )
        }
        composable(Destination.Templates.route) {
            val vm: TemplatesViewModel = viewModel(factory = viewModelFactory {
                initializer { TemplatesViewModel(container.templateRepository, container.notebookRepository) }
            })
            TemplatesScreen(vm, onOpenPage = { pageId -> navController.navigate("editor/$pageId") })
        }
        composable(Destination.Tasks.route) {
            val vm: TasksViewModel = viewModel(factory = viewModelFactory {
                initializer { TasksViewModel(container.taskRepository, container.categoryRepository) }
            })
            TasksScreen(vm)
        }
        composable(Destination.Documents.route) {
            val vm: DocumentsViewModel = viewModel(factory = viewModelFactory {
                initializer { DocumentsViewModel(container.notebookRepository) }
            })
            DocumentsScreen(vm, container.pdfExporter, openNotebook)
        }
        composable(Destination.Favorites.route) {
            val vm: FavoritesViewModel = viewModel(factory = viewModelFactory {
                initializer { FavoritesViewModel(container.notebookRepository) }
            })
            FavoritesScreen(vm, openNotebook)
        }
        composable(Destination.Search.route) { PlaceholderScreen(R.string.nav_search, 3) }
        composable(Destination.Update.route) { com.nextdesk.app.ui.update.UpdateScreen(container) }
        composable(Destination.Settings.route) {
            val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
                initializer { SettingsViewModel(container.settingsRepository, container.storageManager, container.backupManager) }
            })
            SettingsScreen(vm)
        }
    }
}
