package br.com.comercio.presentation.ui.features.recurring

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun RecurringRoute(
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    onAddNew: () -> Unit = {},
    onNavigateBack: () -> Unit = {},
    viewModel: RecurringListViewModel = viewModel(factory = RecurringListViewModel.Factory)
) {
    val items by viewModel.items.collectAsStateWithLifecycle()

    RecurringScreen(
        items = items,
        onAddNew = onAddNew,
        onToggleActive = viewModel::toggleActive,
        onDelete = viewModel::delete
    )
}
