package br.com.comercio.presentation.ui.features.history

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.comercio.presentation.ui.common.UiState

@Composable
fun HistoryRoute(
    snackbarHostState: SnackbarHostState,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        (uiState as? UiState.Error)?.let { snackbarHostState.showSnackbar(it.message) }
    }

    HistoryScreen(
        uiState = uiState,
        selectedPeriod = selectedPeriod,
        onPeriodSelected = viewModel::onPeriodSelected
    )
}