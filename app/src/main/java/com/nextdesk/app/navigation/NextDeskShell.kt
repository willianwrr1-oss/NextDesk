package com.nextdesk.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nextdesk.app.R
import com.nextdesk.app.core.AppContainer
import kotlinx.coroutines.launch

/** Casca do app: menu lateral permanente em tablets largos, retrátil em telas menores. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NextDeskShell(container: AppContainer) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: Destination.Home.route
    val current = Destination.entries.firstOrNull { currentRoute.startsWith(it.route) } ?: Destination.Home
    val expanded = LocalConfiguration.current.screenWidthDp >= 840

    val navigate: (Destination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(Destination.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (currentRoute.startsWith("editor")) {
        // O editor usa a tela inteira: sem barra superior nem menu lateral.
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            NextDeskNavHost(navController, container, navigate, Modifier.fillMaxSize())
        }
    } else if (expanded) {
        PermanentNavigationDrawer(
            drawerContent = {
                PermanentDrawerSheet(Modifier.padding(0.dp)) {
                    DrawerItems(current, navigate)
                }
            },
        ) {
            Scaffold(
                topBar = { TopAppBar(title = { Text(stringResource(current.label)) }) },
            ) { padding ->
                NextDeskNavHost(navController, container, navigate, Modifier.padding(padding).fillMaxSize())
            }
        }
    } else {
        val drawerState = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    DrawerItems(current) { destination ->
                        scope.launch { drawerState.close() }
                        navigate(destination)
                    }
                }
            },
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = { Text(stringResource(current.label)) },
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu_open))
                            }
                        },
                    )
                },
            ) { padding ->
                NextDeskNavHost(navController, container, navigate, Modifier.padding(padding).fillMaxSize())
            }
        }
    }
}

@Composable
private fun DrawerItems(current: Destination, onSelect: (Destination) -> Unit) {
    Text(
        text = stringResource(R.string.app_name),
        style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
    )
    Destination.entries.forEach { destination ->
        NavigationDrawerItem(
            label = { Text(stringResource(destination.label)) },
            icon = { Icon(destination.icon, contentDescription = null) },
            selected = destination == current,
            onClick = { onSelect(destination) },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}
