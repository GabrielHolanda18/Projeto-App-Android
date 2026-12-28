package br.com.comercio.presentation.ui.features.history

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun HistoryRoute(
    snackbarHostState: SnackbarHostState,
    navController: NavHostController,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val availableCategories by viewModel.availableCategories.collectAsStateWithLifecycle()
    val selectedDateRange by viewModel.selectedDateRange.collectAsStateWithLifecycle()
    val canLoadMore by viewModel.canLoadMore.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState) {
        (uiState as? UiState.Error)?.let { snackbarHostState.showSnackbar(it.message) }
    }

    HistoryScreen(
        uiState = uiState,
        selectedPeriod = selectedPeriod,
        searchQuery = searchQuery,
        selectedFilter = selectedFilter,
        canLoadMore = canLoadMore,
        onPeriodSelected = { viewModel.selectPeriod(it) },
        onSearchQueryChanged = viewModel::onSearchQueryChanged,
        onFilterSelected = viewModel::selectFilter,
        onClearFilters = viewModel::clearFilters,
        onLoadMore = viewModel::loadMore,
        onEditTransaction = { id -> navController.navigate("add?editId=$id") },
        onDeleteTransaction = { item ->
            scope.launch {
                try {
                    viewModel.deleteItem(item)
                    snackbarHostState.showSnackbar(
                        if (item.isProjected) "Previsão removida deste mês"
                        else "Lançamento excluído"
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (cause: Exception) {
                    snackbarHostState.showSnackbar(
                        UserErrorMessage.from(
                            cause,
                            "Não foi possível excluir o lançamento."
                        )
                    )
                }
            }
        },
        onConfirmProjection = { item ->
            scope.launch {
                try {
                    viewModel.confirmProjection(item)
                    snackbarHostState.showSnackbar("Pagamento confirmado")
                } catch (e: CancellationException) {
                    throw e
                } catch (cause: Exception) {
                    snackbarHostState.showSnackbar(
                        UserErrorMessage.from(
                            cause,
                            "Não foi possível confirmar o pagamento."
                        )
                    )
                }
            }
        },
        selectedCategory = selectedCategory,
        availableCategories = availableCategories,
        selectedDateRange = selectedDateRange,
        onCategorySelected = viewModel::selectCategory,
        onDateRangeSelected = viewModel::selectDateRange
    )
}
