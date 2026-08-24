package br.com.comercio.presentation.ui.features.dashboard

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.comercio.presentation.ui.common.UiState

@Composable
fun DashboardRoute(
    snackbarHostState: SnackbarHostState,
    onIncomeClick: () -> Unit,
    onExpenseClick: () -> Unit,
    viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        (uiState as? UiState.Error)?.let { snackbarHostState.showSnackbar(it.message) }
    }

    DashboardScreen(
        uiState = uiState,
        selectedIndex = selectedPeriod.ordinal,
        onPeriodSelected = viewModel::selectPeriod,
        onIncomeClick = onIncomeClick,
        onExpenseClick = onExpenseClick
    )
}
