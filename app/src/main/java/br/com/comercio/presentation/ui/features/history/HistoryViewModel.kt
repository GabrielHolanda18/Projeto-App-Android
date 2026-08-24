package br.com.comercio.presentation.ui.features.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.com.comercio.data.repository.RepositoryProvider
import br.com.comercio.domain.model.TransactionListItem
import br.com.comercio.domain.recurring.RecurringPeriodKey
import br.com.comercio.domain.repository.RecurringTransactionRepository
import br.com.comercio.domain.repository.TransactionRepository
import br.com.comercio.presentation.ui.common.MonthPeriod
import br.com.comercio.presentation.ui.common.UiState
import br.com.comercio.presentation.ui.common.UserErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val repository: TransactionRepository,
    private val recurringRepository: RecurringTransactionRepository
) : ViewModel() {

    private val referenceMillis = System.currentTimeMillis()

    private val _selectedPeriod = MutableStateFlow(currentMonth(referenceMillis))
    val selectedPeriod: StateFlow<MonthPeriod> = _selectedPeriod.asStateFlow()

    val uiState: StateFlow<UiState<Map<String, List<TransactionListItem>>>> =
        _selectedPeriod
            .flatMapLatest { period ->
                val (start, end) = period.bounds(referenceMillis) ?: (0L to Long.MAX_VALUE)
                repository.observeMonthRows(start, end)
            }
            .distinctUntilChanged()
            .map { rows ->
                val grouped = rows.groupBy { friendlyDate(it.transaction.timestamp) }
                UiState.Success<Map<String, List<TransactionListItem>>>(grouped) as UiState<Map<String, List<TransactionListItem>>>
            }
            .catch {
                emit(
                    UiState.Error(
                        UserErrorMessage.from(it, "Não foi possível carregar o histórico."),
                        it
                    )
                )
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    fun selectPeriod(period: MonthPeriod) {
        _selectedPeriod.value = period
    }

    fun deleteItem(item: TransactionListItem) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (item.isProjected) {
                    val recurringId = item.recurringId ?: return@withContext
                    val template = recurringRepository.getById(recurringId)
                        ?: return@withContext
                    val calendar = java.util.Calendar.getInstance().apply {
                        timeInMillis = item.transaction.timestamp
                    }
                    val periodKey = RecurringPeriodKey.forTimestamp(
                        template.frequency, calendar
                    )
                    recurringRepository.excludePeriod(recurringId, periodKey)
                } else {
                    repository.deleteById(item.transaction.id)
                }
            }
        }
    }

    suspend fun confirmProjection(item: TransactionListItem) {
        val recurringId = item.recurringId ?: return
        withContext(Dispatchers.IO) {
            recurringRepository.materializeProjection(
                recurringId = recurringId,
                timestamp = item.transaction.timestamp
            )
        }
    }

    companion object {
        private fun currentMonth(reference: Long): MonthPeriod {
            val ordinal = java.util.Calendar.getInstance()
                .apply { timeInMillis = reference }
                .get(java.util.Calendar.MONTH)
            return MonthPeriod.entries[ordinal]
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val context = checkNotNull(
                    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) { "Application não disponível" }
                HistoryViewModel(
                    repository = RepositoryProvider.provideTransactionRepository(context),
                    recurringRepository = RepositoryProvider.provideRecurringTransactionRepository(context)
                )
            }
        }
    }
}
