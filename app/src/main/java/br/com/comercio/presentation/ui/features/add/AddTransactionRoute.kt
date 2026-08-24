package br.com.comercio.presentation.ui.features.add

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.comercio.data.model.TransactionType
import kotlinx.coroutines.launch

@Composable
fun AddTransactionRoute(
    snackbarHostState: SnackbarHostState,
    editId: String? = null,
    initialType: String? = null,
    onNavigateBack: () -> Unit = {},
    viewModel: AddTransactionViewModel = viewModel(factory = AddTransactionViewModel.Factory)
) {
    val formState by viewModel.formState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val editing = !editId.isNullOrBlank()
    val scope = rememberCoroutineScope()

    LaunchedEffect(editId, initialType) {
        if (editId != null) {
            viewModel.loadForEdit(editId)
        } else {
            initialType
                ?.let { value -> TransactionType.entries.firstOrNull { it.name.equals(value, ignoreCase = true) } }
                ?.let(viewModel::onTypeSelected)
        }
    }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is AddTransactionUiState.SaveError -> snackbarHostState.showSnackbar(state.message)
            AddTransactionUiState.Saved -> {
                if (editing) onNavigateBack() else viewModel.reset()
                scope.launch { snackbarHostState.showSnackbar(if (editing) "Transação atualizada" else "Transação salva") }
            }
            else -> Unit
        }
    }

    AddTransactionScreen(
        formState = formState,
        uiState = uiState,
        categories = categories,
        onAddCategory = viewModel::addCategory,
        onTypeSelected = viewModel::onTypeSelected,
        onAmountChanged = viewModel::onAmountChanged,
        onCategoryChanged = viewModel::onCategoryChanged,
        onDescriptionChanged = viewModel::onDescriptionChanged,
        onRecurringChanged = viewModel::onRecurringChanged,
        onFrequencyChanged = viewModel::onFrequencyChanged,
        onDueDayChanged = viewModel::onDueDayChanged,
        onDueMonthChanged = viewModel::onDueMonthChanged,
        onPresetSelected = viewModel::onPresetSelected,
        onCustomPresetSelected = viewModel::onCustomPresetSelected,
        onSubmit = viewModel::submit,
        onRecurringEditScopeSelected = viewModel::chooseRecurringEditScope,
        onRecurringEditStartSelected = viewModel::chooseRecurringEditStart,
        isEditing = editing
    )
}
