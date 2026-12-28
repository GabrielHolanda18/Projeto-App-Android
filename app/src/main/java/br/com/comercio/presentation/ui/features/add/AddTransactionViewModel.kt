package br.com.comercio.presentation.ui.features.add

import android.graphics.Bitmap
import android.net.Uri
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
import br.com.comercio.data.ocr.ReceiptOcrException
import br.com.comercio.data.ocr.ReceiptOcrScanner
import br.com.comercio.data.ocr.ReceiptTextScanner
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.background.RecurringDueDate
import br.com.comercio.domain.ocr.ParsedReceipt
import br.com.comercio.domain.ocr.ReceiptParser
import br.com.comercio.domain.recurring.RecurringDescription
import br.com.comercio.domain.recurring.RecurringPeriodKey
import br.com.comercio.domain.recurring.RecurringEffectivePeriod
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import java.util.Calendar
import br.com.comercio.presentation.ui.features.recurring.components.ServicePreset
import br.com.comercio.presentation.ui.features.recurring.RecurringEditStart
import br.com.comercio.presentation.ui.common.UserErrorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AddTransactionViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository,
    private val ocrScanner: ReceiptTextScanner? = null
) : ViewModel() {

    private val _formState = MutableStateFlow(AddTransactionFormState())
    val formState: StateFlow<AddTransactionFormState> = _formState.asStateFlow()
    private val _uiState: MutableStateFlow<AddTransactionUiState> =
        MutableStateFlow(AddTransactionUiState.Idle)
    val uiState: StateFlow<AddTransactionUiState> = _uiState.asStateFlow()
    private val _ocrState: MutableStateFlow<ReceiptOcrState> =
        MutableStateFlow(ReceiptOcrState.Idle)
    val ocrState: StateFlow<ReceiptOcrState> = _ocrState.asStateFlow()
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
        _formState.update { it.copy(amountText = value.take(24)) }
    }
    fun onCategoryChanged(value: String) {
        _formState.update { it.copy(categoryText = value.take(60)) }
    }

    fun onDescriptionChanged(value: String) {
        _formState.update { it.copy(descriptionText = value.take(500)) }
    }
    fun addCategory(category: String) {
        categorySuggestions.add(category)?.let { trimmed ->
            _formState.update { it.copy(categoryText = trimmed) }
        }
    }

    fun onRecurringChanged(checked: Boolean) {
        _formState.update { it.copy(isRecurring = checked) }
    }

    fun onFrequencyChanged(frequency: RecurringFrequency) {
        _formState.update {
            it.copy(
                frequency = frequency,
                dueDay = 1,
                dueMonth = if (frequency == RecurringFrequency.ANNUAL) (it.dueMonth ?: 1) else null
            )
        }
    }

    fun onDueDayChanged(day: Int) {
        _formState.update { it.copy(dueDay = day) }
    }

    fun onDueMonthChanged(month: Int) {
        _formState.update { it.copy(dueMonth = month) }
    }

    fun onPresetSelected(preset: ServicePreset) {
        _formState.update {
            it.copy(
                type = preset.type,
                categoryText = preset.category,
                descriptionText = preset.name,
                isRecurring = true,
                frequency = RecurringFrequency.MONTHLY
            )
        }
    }

    fun onCustomPresetSelected(type: TransactionType) {
        _formState.update {
            it.copy(
                type = type,
                categoryText = "",
                descriptionText = "",
                isRecurring = true
            )
        }
    }

    fun scanReceipt(bitmap: Bitmap) {
        scanReceiptInternal { scanner -> scanner.recognizeText(bitmap) }
    }

    fun scanReceipt(uri: Uri) {
        scanReceiptInternal { scanner -> scanner.recognizeText(uri) }
    }

    fun onOcrLaunchError(message: String) {
        _ocrState.value = ReceiptOcrState.Error(message)
    }

    fun clearOcrState() {
        _ocrState.value = ReceiptOcrState.Idle
    }

    fun clearReceiptDate() {
        _formState.update { it.copy(receiptDateMillis = null) }
    }

    fun clearSaveError() {
        if (_uiState.value is AddTransactionUiState.SaveError) {
            _uiState.value = AddTransactionUiState.Idle
        }
    }

    private fun scanReceiptInternal(recognize: suspend (ReceiptTextScanner) -> String) {
        if (_ocrState.value is ReceiptOcrState.Scanning || _uiState.value is AddTransactionUiState.Saving) {
            return
        }
        val scanner = ocrScanner
        if (scanner == null) {
            _ocrState.value = ReceiptOcrState.Error("Leitor de comprovantes indisponível.")
            return
        }

        _ocrState.value = ReceiptOcrState.Scanning
        viewModelScope.launch {
            try {
                val rawText = recognize(scanner)
                val parsed = ReceiptParser.parse(rawText)
                if (!parsed.hasAnyData) {
                    _ocrState.value = ReceiptOcrState.Error(
                        "Não foi possível identificar os dados do comprovante. Tente uma imagem mais nítida."
                    )
                    return@launch
                }

                applyParsedReceipt(parsed)
                _ocrState.value = ReceiptOcrState.Success(buildOcrSuccessMessage(parsed))
            } catch (e: CancellationException) {
                throw e
            } catch (cause: ReceiptOcrException) {
                _ocrState.value = ReceiptOcrState.Error(
                    cause.message ?: "Não foi possível ler o comprovante. Tente novamente."
                )
            } catch (_: OutOfMemoryError) {
                _ocrState.value = ReceiptOcrState.Error(ReceiptOcrScanner.IMAGE_TOO_LARGE_MESSAGE)
            } catch (cause: Exception) {
                _ocrState.value = ReceiptOcrState.Error(
                    UserErrorMessage.from(
                        cause,
                        "Não foi possível ler o comprovante. Tente novamente."
                    )
                )
            }
        }
    }

    private fun applyParsedReceipt(parsed: ParsedReceipt) {
        val resolvedCategory = parsed.suggestedCategory?.let { suggested ->
            categories.value.firstOrNull { it.equals(suggested, ignoreCase = true) }
                ?: categorySuggestions.add(suggested)
                ?: suggested
        }

        val formattedAmount = parsed.amount
            ?.toPlainString()
            ?.replace('.', ',')
            ?.take(24)

        _formState.update { current ->
            current.copy(
                amountText = formattedAmount ?: current.amountText,
                descriptionText = parsed.description?.take(500) ?: current.descriptionText,
                categoryText = resolvedCategory?.take(60) ?: current.categoryText,
                receiptDateMillis = parsed.dateMillis ?: current.receiptDateMillis
            )
        }

        if (_uiState.value is AddTransactionUiState.ValidationError) {
            _uiState.value = AddTransactionUiState.Idle
        }
    }

    private fun buildOcrSuccessMessage(parsed: ParsedReceipt): String {
        val fields = buildList {
            if (parsed.amount != null) add("valor")
            if (!parsed.description.isNullOrBlank()) add("descrição")
            if (!parsed.suggestedCategory.isNullOrBlank()) add("categoria")
            if (parsed.dateMillis != null) add("data")
        }
        if (fields.isEmpty()) return "Comprovante lido."
        val summary = when (fields.size) {
            1 -> fields.first()
            else -> fields.dropLast(1).joinToString(", ") + " e " + fields.last()
        }
        return "Comprovante lido ($summary). Revise antes de confirmar."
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
                val template = existing.recurringTransactionId
                    ?.let { recurringRepository.getById(it) }
                val effectiveTemplate = template?.let {
                    recurringRepository.getVersionAt(it.id, existing.timestamp)
                        ?.asRecurring(it) ?: it
                }

                _formState.value = AddTransactionFormState(
                    type = existing.type,
                    amountText = existing.amount.toPlainString(),
                    categoryText = existing.category,
                    descriptionText = if (effectiveTemplate != null) {
                        RecurringDescription.withoutAutomaticSuffix(existing.description)
                    } else {
                        existing.description
                    },
                    editingId = existing.id,
                    isRecurring = effectiveTemplate != null,
                    frequency = effectiveTemplate?.frequency ?: RecurringFrequency.MONTHLY,
                    dueDay = effectiveTemplate?.dueDay ?: 1,
                    dueMonth = effectiveTemplate?.dueMonth,
                    linkedRecurringId = template?.id
                )
            } catch (e: CancellationException) {
                throw e
            } catch (cause: Exception) {
                _uiState.value = AddTransactionUiState.SaveError(
                    message = UserErrorMessage.from(
                        cause,
                        "Não foi possível carregar o lançamento."
                    ),
                    cause = cause
                )
            }
        }
    }
    fun submit() {
        submit(scope = null)
    }

    fun chooseRecurringEditScope(scope: RecurringEditScope) {
        if (scope == RecurringEditScope.THIS_AND_FUTURE) {
            _uiState.value = AddTransactionUiState.AwaitingRecurringEditStart
        } else {
            submit(scope, null)
        }
    }

    fun chooseRecurringEditStart(start: RecurringEditStart) {
        submit(RecurringEditScope.THIS_AND_FUTURE, start)
    }

    private fun submit(
        scope: RecurringEditScope?,
        editStart: RecurringEditStart? = null
    ) {
        if (_uiState.value is AddTransactionUiState.Saving) return
        val validation = TransactionValidator.validate(_formState.value)
        if (validation is TransactionValidationResult.Invalid) {
            _uiState.value = AddTransactionUiState.ValidationError(validation.errors)
            return
        }

        val validated = (validation as TransactionValidationResult.Valid).transaction
        val editingId = _formState.value.editingId
        val form = _formState.value
        val linkedId = form.linkedRecurringId

        if (scope == null && editingId != null && form.isRecurring && linkedId != null) {
            _uiState.value = AddTransactionUiState.AwaitingRecurringEditChoice
            return
        }

        _uiState.value = AddTransactionUiState.Saving
        viewModelScope.launch {
            writeMutex.withLock {
                try {
                    if (editingId != null) {
                        val existing = repository.getById(editingId)
                            ?: error("Lançamento não encontrado.")
                        val description = if (form.isRecurring || existing.recurringTransactionId != null) {
                            RecurringDescription.withoutAutomaticSuffix(validated.description)
                        } else {
                            validated.description
                        }
                        val updated = existing.copy(
                            type = validated.type,
                            amount = validated.amount,
                            category = validated.category,
                            timestamp = form.receiptDateMillis ?: existing.timestamp,
                            description = description
                        )

                        val linkedId = form.linkedRecurringId ?: existing.recurringTransactionId

                        if (form.isRecurring && linkedId != null) {
                            if (scope == RecurringEditScope.THIS_TRANSACTION) {
                                repository.update(updated)
                            } else {
                                val template = recurringRepository.getById(linkedId)
                                    ?: error("Assinatura vinculada não encontrada.")
                                recurringRepository.updateTransactionAndVersion(
                                    transaction = updated,
                                    version = RecurringTransactionVersionEntity.from(
                                        template.copy(
                                        name = RecurringDescription.templateName(
                                            validated.description,
                                            validated.category
                                        ),
                                        amount = validated.amount,
                                        category = validated.category,
                                        type = validated.type,
                                        frequency = form.frequency,
                                        dueDay = form.dueDay,
                                        dueMonth = form.dueMonth
                                        ),
                                        effectiveAt = maxOf(
                                            RecurringEffectivePeriod.monthStart(
                                                System.currentTimeMillis(),
                                                if (editStart == RecurringEditStart.NEXT_MONTH) 1 else 0
                                            ),
                                            template.createdAt
                                        )
                                    )
                                )
                            }
                        } else if (form.isRecurring && linkedId == null) {
                            val template = RecurringTransactionEntity.create(
                                name = RecurringDescription.templateName(
                                    validated.description,
                                    validated.category
                                ),
                                amount = validated.amount,
                                dueDay = form.dueDay,
                                category = validated.category,
                                type = validated.type,
                                frequency = form.frequency,
                                dueMonth = form.dueMonth
                            )
                            val (linkedTransaction, linkedTemplate) = linkInitialOccurrence(updated, template)
                            recurringRepository.updateTransactionAndInsertTemplate(linkedTransaction, linkedTemplate)
                        } else if (linkedId != null) {
                            recurringRepository.updateTransactionAndDeactivateTemplate(updated, linkedId)
                        } else {
                            repository.update(updated)
                        }
                    } else {
                        if (form.isRecurring) {
                            val template = RecurringTransactionEntity.create(
                                name = RecurringDescription.templateName(
                                    validated.description,
                                    validated.category
                                ),
                                amount = validated.amount,
                                dueDay = form.dueDay,
                                category = validated.category,
                                type = validated.type,
                                frequency = form.frequency,
                                dueMonth = form.dueMonth
                            )
                            val transaction = TransactionEntity.create(
                                type = validated.type,
                                amount = validated.amount,
                                category = validated.category,
                                timestamp = form.receiptDateMillis ?: System.currentTimeMillis(),
                                description = RecurringDescription.withoutAutomaticSuffix(
                                    validated.description
                                )
                            )
                            val (linkedTransaction, linkedTemplate) = linkInitialOccurrence(transaction, template)
                            recurringRepository.insertTransactionAndTemplate(linkedTransaction, linkedTemplate)
                        } else {
                            repository.insert(
                                TransactionEntity.create(
                                    type = validated.type,
                                    amount = validated.amount,
                                    category = validated.category,
                                    timestamp = form.receiptDateMillis ?: System.currentTimeMillis(),
                                    description = validated.description
                                )
                            )
                        }
                    }
                    _uiState.value = AddTransactionUiState.Saved
                } catch (e: CancellationException) {
                    throw e
                } catch (cause: Exception) {
                    _uiState.value = AddTransactionUiState.SaveError(
                        message = UserErrorMessage.from(
                            cause,
                            "Não foi possível salvar a transação."
                        ),
                        cause = cause
                    )
                }
            }
        }
    }

    fun reset() {
        _uiState.value = AddTransactionUiState.Idle
        _ocrState.value = ReceiptOcrState.Idle
        _formState.value = AddTransactionFormState()
    }

    override fun onCleared() {
        ocrScanner?.close()
        super.onCleared()
    }

    private fun linkInitialOccurrence(
        transaction: TransactionEntity,
        template: RecurringTransactionEntity
    ): Pair<TransactionEntity, RecurringTransactionEntity> {
        val calendar = Calendar.getInstance().apply { timeInMillis = transaction.timestamp }
        if (!RecurringDueDate.isDueToday(template, calendar)) {
            return transaction.copy(recurringTransactionId = template.id) to template
        }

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
                AddTransactionViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context),
                    ocrScanner = ReceiptOcrScanner(context.applicationContext)
                )
            }
        }
    }
}
