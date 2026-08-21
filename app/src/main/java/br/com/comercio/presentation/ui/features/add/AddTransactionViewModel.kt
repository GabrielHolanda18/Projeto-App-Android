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

    private val _formState = MutableStateFlow(AddTransactionFormState())
    val formState: StateFlow<AddTransactionFormState> = _formState.asStateFlow()
    private val _uiState: MutableStateFlow<AddTransactionUiState> =
        MutableStateFlow(AddTransactionUiState.Idle)
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()
    private val categorySuggestions = CategorySuggestions(repository)
    val categories: StateFlow<List<String>> = categorySuggestions.categories
    private val writeMutex = Mutex()

    init {
        categorySuggestions.observe(viewModelScope)
    }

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
    fun addCategory(category: String) {
        categorySuggestions.add(category)?.let { trimmed ->
            _formState.update { it.copy(categoryText = trimmed) }
        }
    }

    fun loadForEdit(id: String) {
        _formState.update { it.copy(editingId = id) }
        viewModelScope.launch {
            try {
                val existing = repository.getById(id)
                if (existing == null) {
                    _uiState.value = AddTransactionUiState.SaveError(
                        message = "Lançamento não encontrado."
                    )
                    return@launch
                }
                _formState.value = AddTransactionFormState(
                    type = existing.type,
                    amountText = existing.amount.toPlainString(),
                    categoryText = existing.category,
                    descriptionText = existing.description,
                    editingId = existing.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                _uiState.value = AddTransactionUiState.SaveError(
                    message = cause.message ?: "Falha ao carregar o lançamento.",
                    cause = cause
                )
            }
        }
    }
    fun submit() {
        if (_uiState.value is AddTransactionUiState.Saving) return
        val validation = TransactionValidator.validate(_formState.value)
        if (validation is TransactionValidationResult.Invalid) {
            _uiState.value = AddTransactionUiState.ValidationError(validation.errors)
            return
        }

        val validated = (validation as TransactionValidationResult.Valid).transaction
        val editingId = _formState.value.editingId

        _uiState.value = AddTransactionUiState.Saving
        viewModelScope.launch {
            writeMutex.withLock {
                try {
                    if (editingId != null) {
                        val existing = repository.getById(editingId)
                            ?: error("Lançamento não encontrado.")
                        repository.update(
                            existing.copy(
                                type = validated.type,
                                amount = validated.amount,
                                category = validated.category,
                                description = validated.description
                            )
                        )
                    } else {
                        repository.insert(
                            TransactionEntity.create(
                                type = validated.type,
                                amount = validated.amount,
                                category = validated.category,
                                description = validated.description
                            )
                        )
                    }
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
