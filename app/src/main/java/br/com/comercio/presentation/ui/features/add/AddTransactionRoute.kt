package br.com.comercio.presentation.ui.features.add

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AddTransactionRoute(
    snackbarHostState: SnackbarHostState,
    viewModel: AddTransactionViewModel = viewModel(factory = AddTransactionViewModel.Factory)
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is AddTransactionUiState.SaveError -> snackbarHostState.showSnackbar(state.message)
            AddTransactionUiState.Saved -> {
                snackbarHostState.showSnackbar("Transação salva")
                viewModel.reset()
            }
            else -> Unit
        }
    }

    AddTransactionScreen(
        formState = formState,
        uiState = uiState,
        onTypeSelected = viewModel::onTypeSelected,
        onAmountChanged = viewModel::onAmountChanged,
        onCategoryChanged = viewModel::onCategoryChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onSubmit = viewModel::submit
    )
}