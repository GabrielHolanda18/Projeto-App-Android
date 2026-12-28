package br.com.comercio.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.comercio.R
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.presentation.navigation.ADD_ROUTE
import br.com.comercio.presentation.navigation.Destination
import br.com.comercio.presentation.navigation.ESTABLISHMENT_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_EDIT_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_FORM_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_ROUTE
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.features.add.AddTransactionRoute
import br.com.comercio.presentation.ui.features.dashboard.DashboardRoute
import br.com.comercio.presentation.ui.features.establishment.EstablishmentRoute
import br.com.comercio.presentation.ui.features.history.HistoryRoute
import br.com.comercio.presentation.ui.features.metrics.MetricsRoute
import br.com.comercio.presentation.ui.features.recurring.RecurringFormRoute
import br.com.comercio.presentation.ui.features.recurring.RecurringRoute

@Composable
fun ComercioApp(
    isDarkTheme: Boolean = true,
    onDarkThemeChanged: (Boolean) -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val establishmentName = remember(currentDestination?.route) {
        mutableStateOf(RepositoryProvider.provideEstablishmentRepository(context).read())
    }
    val currentRoute = currentDestination?.route?.substringBefore("?")
    val currentLabel = Destination.entries
        .firstOrNull { it.route == currentRoute }
        ?.labelRes
        ?: if (currentRoute == RECURRING_FORM_ROUTE || currentRoute == "recurring/edit") {
            R.string.nav_recurring
        } else null
    val isDashboard = currentRoute == Destination.DASHBOARD.route
    val isEstablishment = currentRoute == ESTABLISHMENT_ROUTE
    val isRecurring = currentRoute == RECURRING_ROUTE ||
        currentRoute == RECURRING_FORM_ROUTE ||
        currentRoute == "recurring/edit"
    val isNewRecurring = currentRoute == RECURRING_FORM_ROUTE

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            currentLabel?.let { label ->
                ComercioTopBar(
                    currentLabel = label,
                    isDashboard = isDashboard,
                    isEstablishment = isEstablishment,
                    isRecurring = isRecurring,
                    isNewRecurring = isNewRecurring,
                    establishmentName = establishmentName.value,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate(ESTABLISHMENT_ROUTE) },
                    onOpenRecurring = { navController.navigate(RECURRING_ROUTE) }
                )
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(
                    color = MaterialTheme.comercioColors.cardBorder,
                    thickness = 1.dp
                )
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    Destination.entries
                        .filter { it.showInBottomBar }
                        .forEach { destination ->
                            val selected = currentRoute == destination.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (destination == Destination.DASHBOARD) {
                                        navController.popBackStack(
                                            Destination.DASHBOARD.route,
                                            inclusive = false
                                        )
                                    } else {
                                        navController.navigate(destination.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        destination.icon,
                                        contentDescription = stringResource(destination.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        stringResource(destination.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Destination.DASHBOARD.route,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            composable(Destination.DASHBOARD.route) {
                DashboardRoute(
                    snackbarHostState = snackbarHostState,
                    onIncomeClick = {
                        navController.navigate("add?type=income")
                    },
                    onExpenseClick = {
                        navController.navigate("add?type=expense")
                    }
                )
            }
            composable(
                ADD_ROUTE,
                listOf(
                    navArgument("editId") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("type") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                AddTransactionRoute(
                    snackbarHostState = snackbarHostState,
                    editId = entry.arguments?.getString("editId"),
                    initialType = entry.arguments?.getString("type"),
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(Destination.HISTORY.route) {
                HistoryRoute(snackbarHostState, navController)
            }
            composable(Destination.METRICS.route) {
                MetricsRoute()
            }
            composable(ESTABLISHMENT_ROUTE) {
                EstablishmentRoute(
                    snackbarHostState = snackbarHostState,
                    isDarkTheme = isDarkTheme,
                    onDarkThemeChanged = onDarkThemeChanged
                )
            }
            composable(RECURRING_ROUTE) {
                RecurringRoute(
                    snackbarHostState = snackbarHostState,
                    onCreate = { navController.navigate(RECURRING_FORM_ROUTE) },
                    onEdit = { id ->
                        navController.navigate(RECURRING_EDIT_ROUTE.replace("{editId}", id))
                    }
                )
            }
            composable(
                RECURRING_EDIT_ROUTE,
                listOf(navArgument("editId") { type = NavType.StringType })
            ) { entry ->
                RecurringFormRoute(
                    snackbarHostState = snackbarHostState,
                    editId = entry.arguments?.getString("editId"),
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable(RECURRING_FORM_ROUTE) {
                RecurringFormRoute(
                    snackbarHostState = snackbarHostState,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
