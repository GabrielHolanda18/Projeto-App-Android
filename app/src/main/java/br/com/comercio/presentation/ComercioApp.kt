package br.com.comercio.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.presentation.navigation.Destination
import br.com.comercio.presentation.navigation.ESTABLISHMENT_ROUTE
import br.com.comercio.presentation.ui.features.add.AddTransactionRoute
import br.com.comercio.presentation.ui.features.dashboard.DashboardRoute
import br.com.comercio.presentation.ui.features.establishment.EstablishmentRoute
import br.com.comercio.presentation.ui.features.history.HistoryRoute

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComercioApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val establishmentName = remember(currentDestination?.route) {
        mutableStateOf(RepositoryProvider.provideEstablishmentRepository(context).read())
    }
    val currentLabel = Destination.entries
        .firstOrNull { it.route == currentDestination?.route }
        ?.labelRes
    val isDashboard = currentDestination?.route == Destination.DASHBOARD.route
    val isEstablishment = currentDestination?.route == ESTABLISHMENT_ROUTE

    Scaffold(
        topBar = {
            if (currentLabel != null) {
                Column {
                    CenterAlignedTopAppBar(
                        title = {
                            if (isDashboard) {
                                Text(
                                    establishmentName.value?.takeIf { it.isNotBlank() }
                                        ?: "Fluxo de Caixa",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            } else {
                                Text(stringResource(currentLabel))
                            }
                        },
                        navigationIcon = {
                            if (isEstablishment) {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Voltar"
                                    )
                                }
                            }
                        },
                        actions = {
                            if (isDashboard) {
                                IconButton(onClick = { navController.navigate(ESTABLISHMENT_ROUTE) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = "Configurações"
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        thickness = 1.dp
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 8.dp
            ) {
                Destination.entries
                    .filter { it.showInBottomBar }
                    .forEach { destination ->
                        val selected = currentDestination?.route == destination.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(destination.icon, contentDescription = stringResource(destination.labelRes))
                            },
                            label = { Text(stringResource(destination.labelRes)) }
                        )
                    }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.DASHBOARD.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Destination.DASHBOARD.route) {
                DashboardRoute(snackbarHostState)
            }
            composable(Destination.ADD.route) {
                AddTransactionRoute(snackbarHostState)
            }
            composable(Destination.HISTORY.route) {
                HistoryRoute(snackbarHostState)
            }
            composable(ESTABLISHMENT_ROUTE) {
                EstablishmentRoute(
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}