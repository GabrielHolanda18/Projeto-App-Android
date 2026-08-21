package br.com.comercio.presentation.ui.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UiState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HistoryViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    val uiState: StateFlow<UiState<List<TransactionEntity>>> =
        repository.observeAll()
            .map<List<TransactionEntity>, UiState<List<TransactionEntity>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.message ?: "Falha ao carregar o histórico.", it)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    suspend fun deleteById(id: String) {
        repository.deleteById(id)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                HistoryViewModel(RepositoryProvider.provideTransactionRepository(context))
            }
        }
    }
}