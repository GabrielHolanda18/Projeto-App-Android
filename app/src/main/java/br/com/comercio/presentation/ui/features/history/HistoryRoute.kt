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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun HistoryRoute(
    snackbarHostState: SnackbarHostState,
    navController: NavHostController,
    viewModel: HistoryViewModel = viewModel(factory = HistoryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState) {
        (uiState as? UiState.Error)?.let { snackbarHostState.showSnackbar(it.message) }
    }

    HistoryScreen(
        uiState = uiState,
        onEditTransaction = { id -> navController.navigate("add?editId=$id") },
        onDeleteTransaction = { transaction ->
            scope.launch {
                try {
                    viewModel.deleteById(transaction.id)
                    snackbarHostState.showSnackbar("Lançamento excluído")
                } catch (e: CancellationException) {
                    throw e
                } catch (cause: Exception) {
                    snackbarHostState.showSnackbar(
                        cause.message ?: "Falha ao excluir o lançamento."
                    )
                }
            }
        }
    )
}
