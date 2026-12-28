package br.com.comercio.presentation.ui.features.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.model.RecurringFrequency
import br.com.comercio.data.model.RecurringTransactionEntity
import br.com.comercio.data.model.RecurringTransactionVersionEntity
import br.com.comercio.data.model.TransactionEntity
import br.com.comercio.data.model.TransactionType
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.recurring.RecurringPeriodKey
import br.com.comercio.domain.recurring.RecurringDescription
import br.com.comercio.domain.recurring.RecurringEffectivePeriod
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.UserErrorMessage
import br.com.comercio.presentation.ui.features.add.CategorySuggestions
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.util.Calendar

class RecurringFormViewModel(
    private val repository: RecurringTransactionRepository,
    transactionRepository: TransactionRepository
) : ViewModel() {

    private val _formState = MutableStateFlow(RecurringFormState())
    val formState: StateFlow<RecurringFormState> = _formState.asStateFlow()

    private val _uiState = MutableStateFlow<RecurringUiState>(RecurringUiState.Idle)
    val uiState: StateFlow<RecurringUiState> = _uiState.asStateFlow()
    private val categorySuggestions = CategorySuggestions(transactionRepository)
    val categories: StateFlow<List<String>> = categorySuggestions.categories

    init {
        categorySuggestions.observe(viewModelScope)
    }

    fun onNameChanged(value: String) { _formState.update { it.copy(name = value.take(100)) } }
    fun onAmountChanged(value: String) { _formState.update { it.copy(amountText = value.take(24)) } }
    fun onCategoryChanged(value: String) { _formState.update { it.copy(category = value.take(60)) } }
    fun addCategory(value: String) {
        categorySuggestions.add(value)?.let { onCategoryChanged(it) }
    }
    fun onTypeChanged(value: TransactionType) { _formState.update { it.copy(type = value) } }

    fun onFrequencyChanged(value: RecurringFrequency) {
        _formState.update {
            it.copy(
                frequency = value,
                dueDay = 1,
                dueMonth = if (value == RecurringFrequency.ANNUAL) (it.dueMonth ?: 1) else null
            )
        }
    }

    fun onDueDayChanged(value: Int) { _formState.update { it.copy(dueDay = value) } }
    fun onDueMonthChanged(value: Int) { _formState.update { it.copy(dueMonth = value) } }

    fun onPresetSelected(preset: ServicePreset) {
        _formState.update {
            it.copy(
                name = preset.name,
                category = preset.category,
                type = preset.type
            )
        }
    }

    fun onCustomPresetSelected(type: TransactionType) {
        _formState.update {
            it.copy(
                name = "",
                category = "",
                type = type
            )
        }
    }

    fun loadForEdit(id: String) {
        viewModelScope.launch {
            try {
                val template = repository.getById(id)
                    ?: error("Recorrência não encontrada.")
                val current = repository.getVersionAt(id, System.currentTimeMillis())
                    ?.asRecurring(template)
                    ?: template
                _formState.value = RecurringFormState(
                    name = RecurringDescription.withoutAutomaticSuffix(current.name),
                    amountText = current.amount.toPlainString(),
                    category = current.category,
                    type = current.type,
                    frequency = current.frequency,
                    dueDay = current.dueDay,
                    dueMonth = current.dueMonth,
                    editingId = id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                _uiState.value = RecurringUiState.SaveError(
                    UserErrorMessage.from(cause, "Não foi possível carregar a recorrência."),
                    cause
                )
            }
        }
    }

    fun submit() {
        if (_uiState.value is RecurringUiState.Saving) return

        val validation = RecurringValidator.validate(_formState.value)
        if (validation is RecurringValidationResult.Invalid) {
            _uiState.value = RecurringUiState.SaveError("Verifique os campos")
            return
        }

        val state = _formState.value
        if (state.editingId != null) {
            _uiState.value = RecurringUiState.AwaitingEditStartChoice
            return
        }
        _uiState.value = RecurringUiState.AwaitingInitialOccurrenceChoice
    }

    fun chooseInitialOccurrence(createInitialOccurrence: Boolean) {
        if (_uiState.value !is RecurringUiState.AwaitingInitialOccurrenceChoice) return

        val state = _formState.value
        _uiState.value = RecurringUiState.Saving
        viewModelScope.launch {
            try {
                val template = RecurringTransactionEntity.create(
                    name = RecurringDescription.withoutAutomaticSuffix(state.name),
                    amount = state.amountText.replace(",", ".").trim().toBigDecimal(),
                    dueDay = state.dueDay,
                    dueMonth = state.dueMonth,
                    category = state.category.trim(),
                    type = state.type,
                    frequency = state.frequency
                )
                if (createInitialOccurrence) {
                    val transaction = TransactionEntity.create(
                        type = state.type,
                        amount = template.amount,
                        category = template.category,
                        description = RecurringDescription.withoutAutomaticSuffix(template.name)
                    )
                    val (linkedTransaction, linkedTemplate) = linkInitialOccurrence(
                        transaction,
                        template
                    )
                    repository.insertTransactionAndTemplate(linkedTransaction, linkedTemplate)
                } else {
                    val nextMonthStart = RecurringEffectivePeriod.monthStart(
                        System.currentTimeMillis(),
                        monthOffset = 1
                    )
                    repository.insert(template.copy(createdAt = nextMonthStart))
                }
                _uiState.value = RecurringUiState.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                _uiState.value = RecurringUiState.SaveError(
                    message = UserErrorMessage.from(
                        cause,
                        "Não foi possível salvar a recorrência."
                    ),
                    cause = cause
                )
            }
        }
    }

    fun reset() {
        _uiState.value = RecurringUiState.Idle
        _formState.value = RecurringFormState()
    }

    fun chooseEditStart(start: RecurringEditStart) {
        val state = _formState.value
        val editingId = state.editingId ?: return
        if (_uiState.value is RecurringUiState.Saving) return
        _uiState.value = RecurringUiState.Saving
        viewModelScope.launch {
            try {
                val template = repository.getById(editingId)
                    ?: error("Recorrência não encontrada.")
                val edited = template.copy(
                    name = RecurringDescription.withoutAutomaticSuffix(state.name),
                    amount = state.amountText.replace(",", ".").trim().toBigDecimal(),
                    category = state.category.trim(),
                    type = state.type,
                    frequency = state.frequency,
                    dueDay = state.dueDay,
                    dueMonth = state.dueMonth
                )
                val effectiveAt = maxOf(
                    RecurringEffectivePeriod.monthStart(
                        System.currentTimeMillis(),
                        if (start == RecurringEditStart.NEXT_MONTH) 1 else 0
                    ),
                    template.createdAt
                )
                repository.updateVersion(
                    RecurringTransactionVersionEntity.from(edited, effectiveAt)
                )
                _uiState.value = RecurringUiState.Saved
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                _uiState.value = RecurringUiState.SaveError(
                    UserErrorMessage.from(cause, "Não foi possível atualizar a recorrência."),
                    cause
                )
            }
        }
    }

    private fun linkInitialOccurrence(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    ): Pair<TransactionEntity, RecurringTransactionEntity> {
        val calendar = Calendar.getInstance().apply { timeInMillis = transaction.timestamp }
        val periodKey = RecurringPeriodKey.forTimestamp(template.frequency, calendar)
        return transaction.copy(
            recurringTransactionId = template.id,
            recurringPeriodKey = periodKey
        ) to template.copy(
            lastProcessedPeriodKey = periodKey,
            lastProcessedAt = System.currentTimeMillis()
        )
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]) {
                    "Application não disponível"
                }
                RecurringFormViewModel(
                    repository = RepositoryProvider.provideRecurringTransactionRepository(context),
                    transactionRepository = RepositoryProvider.provideTransactionRepository(context)
                )
            }
        }
    }
}
