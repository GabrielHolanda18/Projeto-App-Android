package br.com.comercio.presentation.ui.features.establishment

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun EstablishmentRoute(
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit,
    viewModel: EstablishmentViewModel = viewModel(factory = EstablishmentViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val errorMessage = uiState.error

    LaunchedEffect(uiState) {
        when {
            errorMessage != null -> snackbarHostState.showSnackbar(errorMessage)
            uiState.saved -> {
                snackbarHostState.showSnackbar("Nome salvo")
                viewModel.onSavedHandled()
                onNavigateBack()
            }
        }
    }

    EstablishmentScreen(
        uiState = uiState,
        onNameChange = viewModel::onNameChange,
        onSave = viewModel::onSave,
        onProtectionChanged = viewModel::onProtectionChanged
    )
}
