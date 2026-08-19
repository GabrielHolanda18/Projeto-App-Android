package br.com.comercio.presentation.ui.features.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.repository.TransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AddTransactionViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val _formState: MutableStateFlow<AddTransactionFormState> =
        MutableStateFlow(AddTransactionFormState())
    val formState: StateFlow<AddTransactionFormState> = _formState.asStateFlow()

    private val _uiState: MutableStateFlow<AddTransactionUiState> =
        MutableStateFlow(AddTransactionUiState.Idle)
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()

    private val writeMutex = Mutex()

    fun onTypeSelected(type: TransactionType) {
        _formState.update { it.copy(type = type) }
    }

    fun onAmountChanged(value: String) {
        _formState.update { it.copy(amountText = value) }
    }

    fun onCategoryChanged(value: String) {
        _formState.update { it.copy(categoryText = value) }
    }

    fun onDescriptionChanged(value: String) {
        _formState.update { it.copy(descriptionText = value) }
    }

    fun submit() {
        if (_uiState.value is AddTransactionUiState.Saving) return

        val validation = TransactionValidator.validate(_formState.value)
        if (validation is TransactionValidationResult.Invalid) {
            _uiState.value = AddTransactionUiState.ValidationError(validation.errors)
            return
        }

        val validated = (validation as TransactionValidationResult.Valid).transaction

        _uiState.value = AddTransactionUiState.Saving
        viewModelScope.launch {
            writeMutex.withLock {
                try {
                    repository.insert(
                        TransactionEntity.create(
                            type = validated.type,
                            amount = validated.amount,
                            category = validated.category,
                            description = validated.description
                        )
                    )
                    _uiState.value = AddTransactionUiState.Saved
                } catch (e: CancellationException) {
                    throw e
                } catch (cause: Exception) {
                    _uiState.value = AddTransactionUiState.SaveError(
                        message = cause.message ?: "Falha ao salvar a transação.",
                        cause = cause
                    )
                }
            }
        }
    }

    fun reset() {
        _uiState.value = AddTransactionUiState.Idle
        _formState.value = AddTransactionFormState()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                AddTransactionViewModel(RepositoryProvider.provideTransactionRepository(context))
            }
        }
    }
}