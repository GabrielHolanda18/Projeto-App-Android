package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun MetricsRoute(
    snackbarHostState: SnackbarHostState? = null,
    viewModel: MetricsViewModel = viewModel(factory = MetricsViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    LaunchedEffect(errorMessage, snackbarHostState) {
        val message = errorMessage ?: return@LaunchedEffect
        if (snackbarHostState != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearError()
        }
    }

    MetricsScreen(
        uiState = uiState,
        onPeriodSelected = viewModel::selectPeriod,
        onTabSelected = viewModel::selectTab,
        onSaveBudget = viewModel::saveBudget,
        onDeleteBudget = viewModel::deleteBudget
    )
}
