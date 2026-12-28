package br.com.comercio.presentation.ui.features.metrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun MetricsRoute(
    viewModel: MetricsViewModel = viewModel(factory = MetricsViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    MetricsScreen(
        uiState = uiState,
        onPeriodSelected = viewModel::selectPeriod,
        onTabSelected = viewModel::selectTab,
        onSaveBudget = viewModel::saveBudget,
        onDeleteBudget = viewModel::deleteBudget
    )
}
