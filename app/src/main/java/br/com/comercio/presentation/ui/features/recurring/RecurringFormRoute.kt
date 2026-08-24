package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch

@Composable
fun RecurringFormRoute(
    snackbarHostState: SnackbarHostState,
    onNavigateBack: () -> Unit = {},
    editId: String? = null,
    viewModel: RecurringFormViewModel = viewModel(factory = RecurringFormViewModel.Factory)
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val categories by viewModel.categories.collectAsStateWithLifecycle()

    LaunchedEffect(editId) {
        editId?.let { viewModel.loadForEdit(it) }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is RecurringUiState.SaveError -> snackbarHostState.showSnackbar(state.message)
            RecurringUiState.Saved -> {
                onNavigateBack()
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (formState.editingId == null) "Recorrência criada"
                        else "Recorrência atualizada"
                    )
                }
            }
            else -> Unit
        }
    }

    RecurringFormScreen(
        formState = formState,
        uiState = uiState,
        categories = categories,
        onAddCategory = viewModel::addCategory,
        onNameChanged = viewModel::onNameChanged,
        onAmountChanged = viewModel::onAmountChanged,
        onCategoryChanged = viewModel::onCategoryChanged,
        onTypeChanged = viewModel::onTypeChanged,
        onFrequencyChanged = viewModel::onFrequencyChanged,
        onDueDayChanged = viewModel::onDueDayChanged,
        onDueMonthChanged = viewModel::onDueMonthChanged,
        onCreateInitialOccurrenceChanged = viewModel::onCreateInitialOccurrenceChanged,
        onPresetSelected = viewModel::onPresetSelected,
        onCustomPresetSelected = viewModel::onCustomPresetSelected,
        onSubmit = viewModel::submit,
        onEditStartSelected = viewModel::chooseEditStart
    )
}
