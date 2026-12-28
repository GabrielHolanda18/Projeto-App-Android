package br.com.comercio.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.comercio.R
import br.com.comercio.data.local.preferences.AppSecurityPreferences
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.presentation.navigation.ADD_ROUTE
import br.com.comercio.presentation.navigation.Destination
import br.com.comercio.presentation.navigation.ESTABLISHMENT_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_EDIT_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_FORM_ROUTE
import br.com.comercio.presentation.navigation.RECURRING_ROUTE
import br.com.comercio.presentation.theme.LocalPrivacyMode
import br.com.comercio.presentation.theme.comercioColors
import br.com.comercio.presentation.ui.features.add.AddTransactionRoute
import br.com.comercio.presentation.ui.features.dashboard.DashboardRoute
import br.com.comercio.presentation.ui.features.establishment.EstablishmentRoute
import br.com.comercio.presentation.ui.features.history.HistoryRoute
import br.com.comercio.presentation.ui.features.metrics.MetricsRoute
import br.com.comercio.presentation.ui.features.recurring.RecurringFormRoute
import br.com.comercio.presentation.ui.features.recurring.RecurringRoute
import br.com.comercio.presentation.widget.WidgetSummaryStore
import br.com.comercio.presentation.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

@Composable
fun ComercioApp(
    isDarkTheme: Boolean = true,
    onDarkThemeChanged: (Boolean) -> Unit = {},
    openAddOnStart: Boolean = false,
    onOpenAddConsumed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val currentRoute = currentDestination?.route?.substringBefore("?")
    val isEstablishment = currentRoute == ESTABLISHMENT_ROUTE
    var privacyMode by rememberSaveable {
        mutableStateOf(WidgetSummaryStore.isPrivacyEnabled(context))
    }

    LaunchedEffect(openAddOnStart) {
        if (openAddOnStart) {
            navController.navigate(Destination.ADD.route) {
                launchSingleTop = true
            }
            onOpenAddConsumed()
        }
    }

    LaunchedEffect(context, privacyMode, isEstablishment) {
        try {
            val (monthStart, monthEnd) = WidgetUpdater.currentMonthBounds()
            RepositoryProvider.provideTransactionRepository(context)
                .observeTotals(monthStart, monthEnd)
                .flowOn(Dispatchers.IO)
                .collect { totals ->
                    withContext(Dispatchers.IO) {
                        val protectionEnabled = AppSecurityPreferences.isProtectionEnabled(context)
                        WidgetUpdater.updateSummary(
                            context = context,
                            balance = totals.net,
                            income = totals.totalIncome,
                            expense = totals.totalExpense,
                            protectionEnabled = protectionEnabled
                        )
                    }
                }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Keep UI unaffected if widget snapshot sync fails
        }
    }
    val establishmentName = remember(currentDestination?.route) {
        mutableStateOf(RepositoryProvider.provideEstablishmentRepository(context).read())
    }
    val currentLabel = Destination.entries
        .firstOrNull { it.route == currentRoute }
        ?.labelRes
        ?: if (currentRoute == RECURRING_FORM_ROUTE || currentRoute == "recurring/edit") {
            R.string.nav_recurring
        } else null
    val bottomDestinations = remember {
        Destination.entries.filter { it.showInBottomBar }
    }
    val isDashboard = currentRoute == Destination.DASHBOARD.route
    val isAdd = currentRoute == Destination.ADD.route
    val isNewRecurring = currentRoute == RECURRING_FORM_ROUTE
    val isRecurringForm = isNewRecurring || currentRoute == "recurring/edit"
    val showBackButton = isEstablishment || isAdd || isRecurringForm
    val showBottomBar = bottomDestinations.any { it.route == currentRoute }

    val semanticColors = MaterialTheme.comercioColors
    val backgroundBrush = Brush.verticalGradient(
        colorStops = arrayOf(
            0f to semanticColors.headerGradientTop,
            0.34f to MaterialTheme.colorScheme.background,
            1f to MaterialTheme.colorScheme.background
        )
    )

    CompositionLocalProvider(LocalPrivacyMode provides privacyMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    currentLabel?.let { label ->
                        ComercioTopBar(
                            currentLabel = label,
                            isDashboard = isDashboard,
                            showBackButton = showBackButton,
                            isNewRecurring = isNewRecurring,
                            establishmentName = establishmentName.value,
                            privacyMode = privacyMode,
                            onTogglePrivacy = {
                                val nextPrivacy = !privacyMode
                                privacyMode = nextPrivacy
                                WidgetUpdater.updatePrivacy(context, nextPrivacy)
                            },
                            onNavigateBack = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate(ESTABLISHMENT_ROUTE) }
                        )
                    }
                },
                bottomBar = {
                    if (showBottomBar) {
                        FloatingPillDock(
                            destinations = bottomDestinations,
                            currentRoute = currentRoute,
                            onSelectDestination = { destination ->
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
                            onAddClick = {
                                navController.navigate(Destination.ADD.route) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Destination.DASHBOARD.route,
                    modifier = Modifier
                        .fillMaxSize()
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
                        MetricsRoute(snackbarHostState = snackbarHostState)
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
    }
}

@Composable
private fun FloatingPillDock(
    destinations: List<Destination>,
    currentRoute: String?,
    onSelectDestination: (Destination) -> Unit,
    onAddClick: () -> Unit
) {
    val leftDestinations = destinations.take(2)
    val rightDestinations = destinations.drop(2)
    val semanticColors = MaterialTheme.comercioColors

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semanticColors.cardBorder),
            shadowElevation = 12.dp,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                leftDestinations.forEach { destination ->
                    DockTabItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
                        onClick = { onSelectDestination(destination) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Box(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        onClick = onAddClick,
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = semanticColors.accentIndigo,
                        contentColor = Color.White,
                        shadowElevation = 6.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.nav_add),
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                rightDestinations.forEach { destination ->
                    DockTabItem(
                        destination = destination,
                        selected = currentRoute == destination.route,
                        onClick = { onSelectDestination(destination) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    destination: Destination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(destination.labelRes)
    val iconColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = label,
                tint = iconColor,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            letterSpacing = (-0.1).sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
