package br.com.comercio.presentation.ui.features.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.RecurringTransactionRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecurringListViewModel(
    private val repository: RecurringTransactionRepository
) : ViewModel() {

    val items: StateFlow<List<RecurringTransactionEntity>> =
        repository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggleActive(id: String, active: Boolean) {
        viewModelScope.launch { repository.setActive(id, active) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.deleteById(id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                RecurringListViewModel(RepositoryProvider.provideRecurringTransactionRepository(context))
            }
        }
    }
}
