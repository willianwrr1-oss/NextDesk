package com.nextdesk.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nextdesk.app.R
import com.nextdesk.app.core.AppContainer
import com.nextdesk.app.core.settings.AppPrefs
import com.nextdesk.app.core.settings.MenuStyle
import kotlinx.coroutines.launch

/** Destinos que aparecem direto na barra inferior; os demais ficam em "Mais". */
private val bottomMain = listOf(Destination.Home, Destination.Agenda, Destination.Notebooks, Destination.Tasks)

/**
 * Casca do app. Menu fixo e largo só em tablet deitado; em retrato vale o estilo escolhido em
 * Configurações > Aparência: trilho de ícones, menu que abre e fecha ou barra inferior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextDeskShell(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Destination.Home.route
    val current = Destination.entries.firstOrNull { currentRoute.startsWith(it.route) } ?: Destination.Home
    val config = LocalConfiguration.current
    val permanent = config.screenWidthDp >= 840 && config.screenWidthDp > config.screenHeightDp
    val prefs by container.settingsRepository.prefs.collectAsStateWithLifecycle(initialValue = AppPrefs())

    val hasUpdate by container.updateManager.hasBadge.collectAsStateWithLifecycle(initialValue = false)
    // Busca automática: ao abrir o app e sempre que ele volta ao primeiro plano.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_START) container.updateManager.maybeAutoCheck() }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val navigate: (Destination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(Destination.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val content: @Composable (PaddingValues) -> Unit = { padding ->
        NextDeskNavHost(navController, container, navigate, Modifier.padding(padding).fillMaxSize())
    }
    val title: @Composable () -> Unit = { Text(stringResource(current.label)) }

    if (currentRoute.startsWith("editor")) {
        // O editor usa a tela inteira: sem barra superior nem menu.
        Box(Modifier.fillMaxSize()) {
            NextDeskNavHost(navController, container, navigate, Modifier.fillMaxSize())
        }
    } else if (permanent) {
        PermanentNavigationDrawer(
            drawerContent = { PermanentDrawerSheet(Modifier.padding(0.dp)) { DrawerItems(current, hasUpdate, navigate) } },
        ) {
            Scaffold(topBar = { TopAppBar(title = title) }, content = content)
        }
    } else when (prefs.menuStyle) {
        MenuStyle.RAIL -> Row(Modifier.fillMaxSize()) {
            NavigationRail {
                Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
                    Destination.entries.forEach { destination ->
                        NavigationRailItem(
                            selected = destination == current,
                            onClick = { navigate(destination) },
                            icon = { NavIcon(destination, hasUpdate, stringResource(destination.label)) },
                            label = { Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            alwaysShowLabel = false,
                        )
                    }
                }
            }
            Scaffold(Modifier.weight(1f), topBar = { TopAppBar(title = title) }, content = content)
        }

        MenuStyle.DRAWER -> {
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        DrawerItems(current, hasUpdate) { destination ->
                            scope.launch { drawerState.close() }
                            navigate(destination)
                        }
                    }
                },
            ) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = title,
                            navigationIcon = {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu_open))
                                }
                            },
                        )
                    },
                    content = content,
                )
            }
        }

        MenuStyle.BOTTOM -> {
            var showMore by remember { mutableStateOf(false) }
            Scaffold(
                topBar = { TopAppBar(title = title) },
                bottomBar = {
                    NavigationBar {
                        bottomMain.forEach { destination ->
                            NavigationBarItem(
                                selected = destination == current,
                                onClick = { navigate(destination) },
                                icon = { Icon(destination.icon, contentDescription = null) },
                                label = { Text(stringResource(destination.label), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                        NavigationBarItem(
                            selected = current !in bottomMain,
                            onClick = { showMore = true },
                            icon = { if (hasUpdate) androidx.compose.material3.BadgedBox(badge = { com.nextdesk.app.ui.update.UpdateBadge() }) { Icon(Icons.Filled.MoreHoriz, contentDescription = null) } else Icon(Icons.Filled.MoreHoriz, contentDescription = null) },
                            label = { Text(stringResource(R.string.menu_more)) },
                        )
                    }
                },
                content = content,
            )
            if (showMore) {
                ModalBottomSheet(onDismissRequest = { showMore = false }) {
                    Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
                        Destination.entries.filter { it !in bottomMain }.forEach { destination ->
                            NavigationDrawerItem(
                                label = { Text(stringResource(destination.label)) },
                                icon = { NavIcon(destination, hasUpdate, null) },
                                selected = destination == current,
                                onClick = { showMore = false; navigate(destination) },
                                modifier = Modifier.padding(horizontal = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerItems(current: Destination, hasUpdate: Boolean, onSelect: (Destination) -> Unit) {
    Text(
        text = stringResource(R.string.app_name),
        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
    )
    Destination.entries.forEach { destination ->
        NavigationDrawerItem(
            label = { Text(stringResource(destination.label)) },
            icon = { NavIcon(destination, hasUpdate, null) },
            selected = destination == current,
            onClick = { onSelect(destination) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}


/** Ícone do menu; o item Update ganha o selo quando há versão nova. */
@Composable
private fun NavIcon(destination: Destination, hasUpdate: Boolean, description: String?) {
    if (destination == Destination.Update && hasUpdate) {
        androidx.compose.material3.BadgedBox(badge = { com.nextdesk.app.ui.update.UpdateBadge() }) {
            Icon(destination.icon, contentDescription = description)
        }
    } else Icon(destination.icon, contentDescription = description)
}
